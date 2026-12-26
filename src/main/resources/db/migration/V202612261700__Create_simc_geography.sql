-- Location and inflection of localities from the National Register of Geographical Names (PRNG, GUGiK), by the SIMC symbol.
-- "genitive" is written as in PRNG: a full word or an ending after a hyphen ("-mowa").
CREATE TABLE simc_geography
(
    symbol    VARCHAR(7) PRIMARY KEY,
    longitude DOUBLE PRECISION NOT NULL,
    latitude  DOUBLE PRECISION NOT NULL,
    genitive  VARCHAR(50),
    adjective VARCHAR(50)
);
