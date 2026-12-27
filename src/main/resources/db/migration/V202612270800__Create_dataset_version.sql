-- State of data sets that carry no date of their own. Migrations and imports that replace such a data set update its row.
CREATE TABLE dataset_version
(
    dataset     VARCHAR(20) PRIMARY KEY,
    source_date DATE        NOT NULL,
    updated_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
