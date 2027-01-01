-- Remembers that an item is still only a suggestion while it is in an order waiting for the owner.
alter table shopping_item add column suggested boolean not null default false;
update shopping_item set suggested = true where status = 'PROPOSED';
