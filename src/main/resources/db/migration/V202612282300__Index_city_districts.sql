-- Address parsing looks up districts of five cities by voivodeship and district. Without this index PostgreSQL reads
-- the whole table for every address (35-90 ms); districts are only a few dozen of its rows.
CREATE INDEX idx_simc_city_district
    ON simc ((voivodeship::text || district::text), year_from)
    WHERE rm IN ('95', '98');
