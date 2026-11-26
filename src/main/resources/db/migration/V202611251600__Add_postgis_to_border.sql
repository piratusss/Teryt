-- Enable PostGIS extension if not present
CREATE EXTENSION IF NOT EXISTS postgis;

-- Add spatial PostGIS geometry column and GIST index to border
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'border' AND column_name = 'geom'
    ) THEN
        ALTER TABLE border ADD COLUMN geom GEOMETRY(Geometry, 4326);

        -- Convert existing text geometries into PostGIS Geometry
        UPDATE border 
        SET geom = ST_SetSRID(ST_GeomFromGeoJSON(geometry), 4326) 
        WHERE geom IS NULL AND geometry IS NOT NULL AND geometry <> '';

        -- Create spatial GiST index for fast spatial queries (e.g. ST_Contains, ST_Intersects)
        CREATE INDEX IF NOT EXISTS idx_border_geom_gist ON border USING GIST(geom);
    END IF;
END $$;

-- Trigger to automatically populate and sync geom on INSERT or UPDATE from geometry GeoJSON text
CREATE OR REPLACE FUNCTION update_border_geom()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.geometry IS NOT NULL AND NEW.geometry <> '' THEN
        BEGIN
            NEW.geom := ST_SetSRID(ST_GeomFromGeoJSON(NEW.geometry), 4326);
        EXCEPTION WHEN OTHERS THEN
            NEW.geom := NULL;
        END;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_border_update_geom ON border;
CREATE TRIGGER trg_border_update_geom
BEFORE INSERT OR UPDATE ON border
FOR EACH ROW
EXECUTE FUNCTION update_border_geom();
