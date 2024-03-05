CREATE TABLE terc
(
    code         CHAR(7),
    voivodeship  CHAR(2)    NOT NULL,
    district     CHAR(2)    NULL,
    community    CHAR(2)    NULL,
    category   CHAR(1)    NULL,
    name       VARCHAR(250) NOT NULL,
    type       VARCHAR(100)  NOT NULL,
    year     smallint         NOT NULL,
    CONSTRAINT "teryt_dictionary_pk" PRIMARY KEY (code, year)
);

CREATE UNIQUE INDEX terc_idx ON terc (code, voivodeship, district, community, category, name, type);
