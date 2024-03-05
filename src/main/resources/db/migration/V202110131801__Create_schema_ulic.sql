CREATE TABLE ulic
(
    code         CHAR(7)    NOT NULL,
    voivodeship  CHAR(2)    NOT NULL,
    district     CHAR(2)    NULL,
    community    CHAR(2)    NULL,
    category   CHAR(1)    NULL,
    sym       VARCHAR(7)  NOT NULL,
    sym_ul       VARCHAR(7)  NOT NULL,
    type       VARCHAR(5) NOT NULL,
    name_1       VARCHAR(100)  NOT NULL,
    name_2       VARCHAR(100)  NULL,
    year     smallint         NOT NULL

);

CREATE UNIQUE INDEX ulic_idx ON ulic (voivodeship, district, community, category, sym, sym_ul, type, name_1, name_2);