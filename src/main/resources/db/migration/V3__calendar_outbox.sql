-- Calendar events that Google does not know the latest state of yet. A row is written in the same
-- transaction as the task change and removed after a successful call (see CalendarOutbox).
CREATE TABLE calendar_outbox (
    event_id        VARCHAR(255) PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    version         BIGINT NOT NULL DEFAULT 0,
    attempts        INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX idx_task_calendar_event_id ON task (calendar_event_id);
