-- 1. Enable pg_trgm and unaccent extensions
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS unaccent;

-- 2. Create IMMUTABLE wrapper for unaccent (required because unaccent is STABLE by default in PostgreSQL)
CREATE OR REPLACE FUNCTION immutable_unaccent(text)
  RETURNS text AS
$func$
SELECT public.unaccent('public.unaccent', $1)
$func$ LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT;

-- 3. Create Trigram and Unaccent indexes for SIMC
DO $$
BEGIN
    IF EXISTS (SELECT FROM information_schema.tables WHERE table_name = 'simc') THEN
        CREATE INDEX IF NOT EXISTS idx_simc_name_trgm ON simc USING gin (lower(name) gin_trgm_ops);
        CREATE INDEX IF NOT EXISTS idx_simc_name_unaccent_trgm ON simc USING gin (immutable_unaccent(lower(name)) gin_trgm_ops);
    END IF;
END $$;

-- 4. Create Trigram and Unaccent indexes for ULIC
DO $$
BEGIN
    IF EXISTS (SELECT FROM information_schema.tables WHERE table_name = 'ulic') THEN
        CREATE INDEX IF NOT EXISTS idx_ulic_name1_trgm ON ulic USING gin (lower(name_1) gin_trgm_ops);
        CREATE INDEX IF NOT EXISTS idx_ulic_name1_unaccent_trgm ON ulic USING gin (immutable_unaccent(lower(name_1)) gin_trgm_ops);
    END IF;
END $$;

-- 5. Create Trigram and Unaccent indexes for TERC
DO $$
BEGIN
    IF EXISTS (SELECT FROM information_schema.tables WHERE table_name = 'terc') THEN
        CREATE INDEX IF NOT EXISTS idx_terc_name_trgm ON terc USING gin (lower(name) gin_trgm_ops);
        CREATE INDEX IF NOT EXISTS idx_terc_name_unaccent_trgm ON terc USING gin (immutable_unaccent(lower(name)) gin_trgm_ops);
    END IF;
END $$;
