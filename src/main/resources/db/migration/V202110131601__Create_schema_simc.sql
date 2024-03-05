CREATE TABLE simc
(
    code         CHAR(7)    NOT NULL,
    voivodeship  CHAR(2)    NOT NULL,
    district     CHAR(2)    NOT NULL,
    community    CHAR(2)    NOT NULL,
    category   CHAR(1)    NOT NULL,
    rm   CHAR(2)    NOT NULL,
    mz   CHAR(1)    NOT NULL,
    name       VARCHAR(100) NOT NULL,
    symbol       VARCHAR(7)  NOT NULL,
    symbol_pod       VARCHAR(7)  NOT NULL,
    year     smallint         NOT NULL

);

CREATE UNIQUE INDEX simc_idx ON simc (code, voivodeship, district, community, category, rm, mz, name, symbol, symbol_pod);