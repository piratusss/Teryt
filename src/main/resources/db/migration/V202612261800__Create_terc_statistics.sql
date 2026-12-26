-- Official area (GUGiK) and population (GUS) of territorial units.
CREATE TABLE terc_statistics
(
    terc_code  CHAR(7)  NOT NULL,
    year       SMALLINT NOT NULL,
    area_m2    BIGINT   NOT NULL,
    population INTEGER,
    PRIMARY KEY (terc_code, year)
);
