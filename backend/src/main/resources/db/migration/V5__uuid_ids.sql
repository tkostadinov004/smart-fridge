-- Who created a manual order. Orders created automatically have no creator.
alter table purchase_order add column created_by varchar(80);
update purchase_order o set created_by = a.actor
from audit_entry a
where a.order_id = o.id and a.action = 'Order created' and o.origin = 'MANUAL';

-- Replaces all numeric ids with UUIDs (version 7). The new ids of existing rows keep the old order and sort before
-- the ids of rows created later, because the lists are sorted by id.
create table uuid_map (
    tbl text   not null,
    old bigint not null,
    id  uuid   not null unique,
    primary key (tbl, old)
);

do $$
declare
    t      text;
    now_ms bigint := floor(extract(epoch from clock_timestamp()) * 1000);
begin
    for t in select table_name from information_schema.columns
             where table_schema = current_schema() and column_name = 'id' and is_identity = 'YES'
    loop
        execute format($sql$
            insert into uuid_map (tbl, old, id)
            select %1$L, s.old, (substr(s.ts, 1, 8) || '-' || substr(s.ts, 9, 4) || '-7' || substr(s.rnd, 16))::uuid
            from (select id as old, gen_random_uuid()::text as rnd,
                         lpad(to_hex($1 - 1 - max(id) over () + id), 12, '0') as ts
                  from %1$I) s
            $sql$, t) using now_ms;
    end loop;
end $$;

-- Ids that are part of texts and keys. Orders are shown by the last 8 characters of their id.
update notification n
set title = left(regexp_replace(n.title, '#' || m.old || '\M', '#' || upper(right(m.id::text, 8)), 'g'), 200),
    body  = left(regexp_replace(n.body, '#' || m.old || '\M', '#' || upper(right(m.id::text, 8)), 'g'), 600)
from uuid_map m where m.tbl = 'purchase_order' and m.old = n.order_id;

update audit_entry a
set detail = left(regexp_replace(a.detail, '#' || m.old || '\M', '#' || upper(right(m.id::text, 8)), 'g'), 600)
from uuid_map m where m.tbl = 'purchase_order' and m.old = a.order_id;

update fridge_event e set note = 'Order #' || upper(right(m.id::text, 8))
from uuid_map m where m.tbl = 'purchase_order' and e.note = 'Order #' || m.old;

update notification n set dedupe_key = split_part(n.dedupe_key, '-', 1) || '-' || m.id
from uuid_map m
where (m.tbl = 'fridge_item' and n.dedupe_key in ('expired-' || m.old, 'expiring-' || m.old))
   or (m.tbl = 'planned_use' and n.dedupe_key = 'plan-' || m.old);

update notification n
set dedupe_key = 'unavailable-' || m.id || substr(n.dedupe_key, length('unavailable-' || m.old) + 1)
from uuid_map m where m.tbl = 'product' and n.dedupe_key like 'unavailable-' || m.old || '-%';

update payment p set idempotency_key = 'order-' || m.id || substr(p.idempotency_key, length('order-' || m.old) + 1)
from uuid_map m
where m.tbl = 'purchase_order' and m.old = p.order_id and p.idempotency_key like 'order-' || m.old || '-%';

update payment p set idempotency_key = 'household-' || m.id || substr(p.idempotency_key, length('household-' || m.old) + 1)
from uuid_map m
where m.tbl = 'household' and m.old = p.household_id and p.idempotency_key like 'household-' || m.old || '-%';

create function uuid_of(t text, o bigint) returns uuid language sql stable
as 'select id from uuid_map where tbl = t and old = o';

-- Drops the foreign keys, changes the types of all id columns and restores the foreign keys.
do $$
declare
    fks jsonb;
    fk  jsonb;
    t   text;
begin
    select jsonb_agg(jsonb_build_object('name', c.conname, 'tbl', child.relname, 'parent', parent.relname,
                                        'col', a.attname, 'def', pg_get_constraintdef(c.oid)))
    into fks
    from pg_constraint c
    join pg_class child on child.oid = c.conrelid
    join pg_class parent on parent.oid = c.confrelid
    join pg_attribute a on a.attrelid = c.conrelid and a.attnum = c.conkey[1]
    where c.contype = 'f' and c.connamespace = current_schema()::regnamespace;

    for fk in select * from jsonb_array_elements(fks) loop
        execute format('alter table %I drop constraint %I', fk ->> 'tbl', fk ->> 'name');
    end loop;
    for t in select table_name from information_schema.columns
             where table_schema = current_schema() and column_name = 'id' and is_identity = 'YES'
    loop
        execute format('alter table %I alter column id drop identity', t);
        execute format('alter table %1$I alter column id type uuid using uuid_of(%1$L, id)', t);
        execute format('alter table %I alter column id set default gen_random_uuid()', t);
    end loop;
    for fk in select * from jsonb_array_elements(fks) loop
        execute format('alter table %1$I alter column %2$I type uuid using uuid_of(%3$L, %2$I)',
                       fk ->> 'tbl', fk ->> 'col', fk ->> 'parent');
    end loop;
    for fk in select * from jsonb_array_elements(fks) loop
        execute format('alter table %I add constraint %I %s', fk ->> 'tbl', fk ->> 'name', fk ->> 'def');
    end loop;
end $$;

-- These have no foreign key. References to merged drafts, which no longer exist, become null.
alter table notification alter column order_id type uuid using uuid_of('purchase_order', order_id);
alter table audit_entry alter column order_id type uuid using uuid_of('purchase_order', order_id);

drop function uuid_of(text, bigint);
drop table uuid_map;
