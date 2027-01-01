-- Removed notifications are only hidden, so their dedupe key still stops the same reminder from coming back.
alter table notification add column dismissed_at timestamptz;
