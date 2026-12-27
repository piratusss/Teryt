-- Last check of each official source, see DataSyncService.
CREATE TABLE source_check
(
    dataset          VARCHAR(32) PRIMARY KEY,
    available_date   DATE,
    version          VARCHAR(16),
    update_available BOOLEAN,
    differences      INTEGER,
    suspicious       BOOLEAN,
    error            TEXT,
    checked_at       TIMESTAMP NOT NULL
);
