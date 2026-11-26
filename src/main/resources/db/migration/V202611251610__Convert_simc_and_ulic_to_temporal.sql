-- 1. Create table for tracking supported / imported SIMC years
CREATE TABLE IF NOT EXISTS simc_year (
    year SMALLINT PRIMARY KEY,
    imported_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Populate simc_year with existing distinct years from simc if table exists
DO $$
BEGIN
    IF EXISTS (SELECT FROM information_schema.tables WHERE table_name = 'simc') THEN
        INSERT INTO simc_year (year)
        SELECT DISTINCT year FROM simc
        ON CONFLICT (year) DO NOTHING;

        IF NOT EXISTS (SELECT FROM information_schema.columns WHERE table_name = 'simc' AND column_name = 'year_from') THEN
            ALTER TABLE simc ADD COLUMN id UUID DEFAULT gen_random_uuid();
            UPDATE simc SET id = gen_random_uuid() WHERE id IS NULL;
            ALTER TABLE simc ALTER COLUMN id SET NOT NULL;

            ALTER TABLE simc ADD COLUMN year_from SMALLINT;
            ALTER TABLE simc ADD COLUMN year_to SMALLINT;

            UPDATE simc SET year_from = year;
            ALTER TABLE simc ALTER COLUMN year_from SET NOT NULL;

            -- Deduplicate identical records across years
            WITH duplicates AS (
                SELECT s_later.id AS later_id
                FROM simc s_later
                JOIN simc s_earlier ON s_earlier.symbol = s_later.symbol
                    AND s_earlier.symbol_pod = s_later.symbol_pod
                    AND s_earlier.year_from < s_later.year_from
                    AND s_earlier.code IS NOT DISTINCT FROM s_later.code
                    AND s_earlier.name IS NOT DISTINCT FROM s_later.name
                    AND s_earlier.category IS NOT DISTINCT FROM s_later.category
                    AND s_earlier.rm IS NOT DISTINCT FROM s_later.rm
                    AND s_earlier.mz IS NOT DISTINCT FROM s_later.mz
                    AND s_earlier.voivodeship IS NOT DISTINCT FROM s_later.voivodeship
                    AND s_earlier.district IS NOT DISTINCT FROM s_later.district
                    AND s_earlier.community IS NOT DISTINCT FROM s_later.community
            )
            DELETE FROM simc WHERE id IN (SELECT later_id FROM duplicates);

            -- Close validity for changed records
            WITH changed AS (
                SELECT s_earlier.id AS earlier_id, (MIN(s_later.year_from) - 1)::smallint AS new_year_to
                FROM simc s_earlier
                JOIN simc s_later ON s_earlier.symbol = s_later.symbol
                    AND s_earlier.symbol_pod = s_later.symbol_pod
                    AND s_earlier.year_from < s_later.year_from
                GROUP BY s_earlier.id
            )
            UPDATE simc
            SET year_to = changed.new_year_to
            FROM changed
            WHERE simc.id = changed.earlier_id;

            -- Drop old indexes
            DROP INDEX IF EXISTS simc_idx;
            DROP INDEX IF EXISTS simc_code_idx;
            DROP INDEX IF EXISTS simc_year_idx;
            DROP INDEX IF EXISTS simc_code_year_idx;

            -- Drop old year column
            ALTER TABLE simc DROP COLUMN year;

            -- Primary key
            ALTER TABLE simc ADD CONSTRAINT simc_pkey PRIMARY KEY (id);

            -- Temporal and search indexes
            CREATE INDEX idx_simc_temporal ON simc (symbol, symbol_pod, year_from, year_to);
            CREATE INDEX idx_simc_code ON simc (code, year_from, year_to);
            CREATE INDEX idx_simc_name ON simc (lower(name), year_from, year_to);
            CREATE INDEX idx_simc_hierarchy ON simc (voivodeship, district, community, year_from, year_to);
        END IF;
    END IF;
END $$;

-- 2. Create table for tracking supported / imported ULIC years
CREATE TABLE IF NOT EXISTS ulic_year (
    year SMALLINT PRIMARY KEY,
    imported_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Populate ulic_year with existing distinct years from ulic if table exists
DO $$
BEGIN
    IF EXISTS (SELECT FROM information_schema.tables WHERE table_name = 'ulic') THEN
        INSERT INTO ulic_year (year)
        SELECT DISTINCT year FROM ulic
        ON CONFLICT (year) DO NOTHING;

        IF NOT EXISTS (SELECT FROM information_schema.columns WHERE table_name = 'ulic' AND column_name = 'year_from') THEN
            ALTER TABLE ulic ADD COLUMN id UUID DEFAULT gen_random_uuid();
            UPDATE ulic SET id = gen_random_uuid() WHERE id IS NULL;
            ALTER TABLE ulic ALTER COLUMN id SET NOT NULL;

            ALTER TABLE ulic ADD COLUMN year_from SMALLINT;
            ALTER TABLE ulic ADD COLUMN year_to SMALLINT;

            UPDATE ulic SET year_from = year;
            ALTER TABLE ulic ALTER COLUMN year_from SET NOT NULL;

            -- Deduplicate identical records across years
            WITH duplicates AS (
                SELECT u_later.id AS later_id
                FROM ulic u_later
                JOIN ulic u_earlier ON u_earlier.sym = u_later.sym
                    AND u_earlier.sym_ul = u_later.sym_ul
                    AND u_earlier.year_from < u_later.year_from
                    AND u_earlier.code IS NOT DISTINCT FROM u_later.code
                    AND u_earlier.type IS NOT DISTINCT FROM u_later.type
                    AND u_earlier.name_1 IS NOT DISTINCT FROM u_later.name_1
                    AND u_earlier.name_2 IS NOT DISTINCT FROM u_later.name_2
                    AND u_earlier.category IS NOT DISTINCT FROM u_later.category
                    AND u_earlier.voivodeship IS NOT DISTINCT FROM u_later.voivodeship
                    AND u_earlier.district IS NOT DISTINCT FROM u_later.district
                    AND u_earlier.community IS NOT DISTINCT FROM u_later.community
            )
            DELETE FROM ulic WHERE id IN (SELECT later_id FROM duplicates);

            -- Close validity for changed records
            WITH changed AS (
                SELECT u_earlier.id AS earlier_id, (MIN(u_later.year_from) - 1)::smallint AS new_year_to
                FROM ulic u_earlier
                JOIN ulic u_later ON u_earlier.sym = u_later.sym
                    AND u_earlier.sym_ul = u_later.sym_ul
                    AND u_earlier.year_from < u_later.year_from
                GROUP BY u_earlier.id
            )
            UPDATE ulic
            SET year_to = changed.new_year_to
            FROM changed
            WHERE ulic.id = changed.earlier_id;

            -- Drop old indexes
            DROP INDEX IF EXISTS ulic_idx;
            DROP INDEX IF EXISTS ulic_code_idx;
            DROP INDEX IF EXISTS ulic_year_idx;
            DROP INDEX IF EXISTS ulic_code_year_idx;

            -- Drop old year column
            ALTER TABLE ulic DROP COLUMN year;

            -- Primary key
            ALTER TABLE ulic ADD CONSTRAINT ulic_pkey PRIMARY KEY (id);

            -- Temporal and search indexes
            CREATE INDEX idx_ulic_temporal ON ulic (sym, sym_ul, year_from, year_to);
            CREATE INDEX idx_ulic_code ON ulic (code, year_from, year_to);
            CREATE INDEX idx_ulic_name ON ulic (lower(name_1), year_from, year_to);
            CREATE INDEX idx_ulic_hierarchy ON ulic (voivodeship, district, community, year_from, year_to);
        END IF;
    END IF;
END $$;
