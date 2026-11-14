-- Transactional outbox: events saved in the same transaction as the data change, relayed to Kafka by
-- OutboxRelay (common module). seq gives the send order; sent rows are deleted after a week.
create table outbox (
    seq        bigint generated always as identity primary key,
    id         uuid         not null unique,
    topic      varchar(100) not null,
    key        varchar(100),
    payload    jsonb        not null,
    created_at timestamptz  not null default now(),
    sent_at    timestamptz
);
create index outbox_unsent_idx on outbox (seq) where sent_at is null;
