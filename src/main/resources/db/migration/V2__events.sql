-- Events between services (ADR 0031).

-- Outbox: each event is stored with the change that caused it, in the same transaction, and a
-- scheduled task sends it to RabbitMQ. "position" keeps the order in which they were recorded.
CREATE TABLE outbox (
    position     BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id           UUID         NOT NULL UNIQUE,
    type         VARCHAR(150) NOT NULL,
    occurred_at  TIMESTAMPTZ  NOT NULL,
    payload      JSONB        NOT NULL,
    published_at TIMESTAMPTZ
);

-- What is still to be sent, in order.
CREATE INDEX outbox_pending_idx ON outbox (position) WHERE published_at IS NULL;

-- Events of other services already applied. The id is the primary key: a repeated event, even
-- one arriving twice at the same time, is applied only once.
CREATE TABLE processed_event (
    event_id     UUID         PRIMARY KEY,
    type         VARCHAR(150) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL
);
