-- user.followed / user.unfollowed (and user.registered / user.updated) are separate topics, so they can
-- arrive out of order. Each replica row keeps the time of the change it reflects, and older events are
-- ignored. An unfollow keeps the row as a tombstone (active = false) so a late, older follow can't revive it.
-- Rows written before this migration have null times; any timestamped event replaces them.
alter table follows add column active boolean not null default true;
alter table follows add column changed_at timestamptz;
alter table authors add column updated_at timestamptz;

drop index follows_followee_idx;
create index follows_followee_idx on follows (followee_id) where active;
