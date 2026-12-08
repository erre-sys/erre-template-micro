-- Example of the template: notes. Replace this migration with the first table of the service
-- (and delete it) before the service reaches any database: Flyway migrations never change once run.
CREATE TABLE note (
    id         UUID         PRIMARY KEY,
    title      VARCHAR(80)  NOT NULL CHECK (length(trim(title)) > 0),
    body       VARCHAR(500) CHECK (body IS NULL OR length(trim(body)) > 0),
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL
);

-- The list shows the newest notes first.
CREATE INDEX note_created_at_idx ON note (created_at DESC, id);
