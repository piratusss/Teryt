-- Nearest address to a point (GET /v1/address/reverse). About a minute for the whole country.
CREATE INDEX idx_buildings_geom ON buildings USING GIST (geom);
