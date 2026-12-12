-- user.registered and user.updated are separate topics and can arrive out of order. Keep the time of the
-- profile version each row reflects and ignore older events. Rows from before this have a null time.
alter table users add column updated_at timestamptz;
