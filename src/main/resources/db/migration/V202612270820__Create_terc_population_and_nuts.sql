-- Population of units by year. Kept apart from terc_statistics, which also needs the area and holds the newest state only.
CREATE TABLE terc_population
(
    terc_code  CHAR(7)  NOT NULL,
    year       SMALLINT NOT NULL,
    population INTEGER  NOT NULL,
    PRIMARY KEY (terc_code, year)
);

-- European statistical units. In Poland every NUTS 3 unit is a group of whole districts (powiat).
CREATE TABLE nuts
(
    code  VARCHAR(5) PRIMARY KEY,
    level SMALLINT     NOT NULL,
    name  VARCHAR(100) NOT NULL
);

CREATE TABLE terc_nuts
(
    district_code CHAR(4) PRIMARY KEY,
    nuts3         VARCHAR(5) NOT NULL REFERENCES nuts (code)
);

CREATE INDEX idx_terc_nuts_nuts3 ON terc_nuts (nuts3);
