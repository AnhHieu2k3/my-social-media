-- Ids of Kafka events already handled (from the event-id header), so redelivered events are skipped.
create table processed_events (
    event_id     uuid primary key,
    processed_at timestamptz not null default now()
);
