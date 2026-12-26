-- Official address points from PRG (GUGiK), loaded by the admin import endpoint, not by a migration.
-- "buildings" was never filled before, so the new NOT NULL columns need no defaults.
ALTER TABLE buildings
    ALTER COLUMN id TYPE BIGINT,
    ADD COLUMN prg_id        UUID                  NOT NULL,
    ADD COLUMN house_no_norm VARCHAR(20)           NOT NULL,
    ADD COLUMN post_code     VARCHAR(6),
    ADD COLUMN geom          GEOMETRY(Point, 4326) NOT NULL,
    ADD COLUMN version_date  DATE;
ALTER SEQUENCE buildings_id_seq AS BIGINT;

DROP INDEX idx_simc;
DROP INDEX idx_ulic;
DROP INDEX idx_teryt;
DROP INDEX idx_house_no;
CREATE UNIQUE INDEX uq_buildings_prg_id ON buildings (prg_id);
CREATE INDEX idx_buildings_address ON buildings (simc, ulic, house_no_norm);

CREATE TABLE building_import
(
    voivodeship CHAR(2) PRIMARY KEY,
    source_file VARCHAR(255) NOT NULL,
    imported_at TIMESTAMP    NOT NULL,
    loaded      INTEGER      NOT NULL,
    rejected    INTEGER      NOT NULL
);

CREATE TABLE building_import_rejection
(
    id          BIGSERIAL PRIMARY KEY,
    voivodeship CHAR(2)     NOT NULL REFERENCES building_import (voivodeship) ON DELETE CASCADE,
    prg_id      UUID,
    reason      VARCHAR(20) NOT NULL,
    simc        VARCHAR(20),
    place       VARCHAR(100),
    street      VARCHAR(205),
    house_no    VARCHAR(50)
);
CREATE INDEX idx_building_import_rejection_voivodeship ON building_import_rejection (voivodeship);
