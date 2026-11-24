-- Create table for tracking supported / imported TERC years
CREATE TABLE IF NOT EXISTS terc_year (
    year SMALLINT PRIMARY KEY,
    imported_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Populate terc_year with existing distinct years from terc if table exists
DO $$
BEGIN
    IF EXISTS (SELECT FROM information_schema.tables WHERE table_name = 'terc') THEN
        INSERT INTO terc_year (year)
        SELECT DISTINCT year FROM terc
        ON CONFLICT (year) DO NOTHING;

        -- Add UUID column with generated UUIDs if not exists
        IF NOT EXISTS (SELECT FROM information_schema.columns WHERE table_name = 'terc' AND column_name = 'year_from') THEN
            ALTER TABLE terc ADD COLUMN id UUID DEFAULT gen_random_uuid();
            UPDATE terc SET id = gen_random_uuid() WHERE id IS NULL;
            ALTER TABLE terc ALTER COLUMN id SET NOT NULL;

            -- Add year_from and year_to columns
            ALTER TABLE terc ADD COLUMN year_from SMALLINT;
            ALTER TABLE terc ADD COLUMN year_to SMALLINT;

            -- Migrate existing year to year_from
            UPDATE terc SET year_from = year;
            ALTER TABLE terc ALTER COLUMN year_from SET NOT NULL;

            -- Deduplicate identical records between earlier and later years
            WITH duplicates AS (
                SELECT t_later.id AS later_id
                FROM terc t_later
                JOIN terc t_earlier ON t_earlier.code = t_later.code
                    AND t_earlier.year_from < t_later.year_from
                    AND t_earlier.voivodeship IS NOT DISTINCT FROM t_later.voivodeship
                    AND t_earlier.district IS NOT DISTINCT FROM t_later.district
                    AND t_earlier.community IS NOT DISTINCT FROM t_later.community
                    AND t_earlier.category IS NOT DISTINCT FROM t_later.category
                    AND t_earlier.name IS NOT DISTINCT FROM t_later.name
                    AND t_earlier.type IS NOT DISTINCT FROM t_later.type
            )
            DELETE FROM terc WHERE id IN (SELECT later_id FROM duplicates);

            -- Close validity (year_to) for changed records
            WITH changed AS (
                SELECT t_earlier.id AS earlier_id, (MIN(t_later.year_from) - 1)::smallint AS new_year_to
                FROM terc t_earlier
                JOIN terc t_later ON t_earlier.code = t_later.code
                    AND t_earlier.year_from < t_later.year_from
                GROUP BY t_earlier.id
            )
            UPDATE terc
            SET year_to = changed.new_year_to
            FROM changed
            WHERE terc.id = changed.earlier_id;

            -- Drop old constraints and indexes on terc
            ALTER TABLE terc DROP CONSTRAINT IF EXISTS teryt_dictionary_pk;
            DROP INDEX IF EXISTS terc_idx;

            -- Drop old year column
            ALTER TABLE terc DROP COLUMN year;

            -- Set primary key on id
            ALTER TABLE terc ADD CONSTRAINT terc_pkey PRIMARY KEY (id);

            -- Add unique constraint on (code, year_from)
            ALTER TABLE terc ADD CONSTRAINT uq_terc_code_year_from UNIQUE (code, year_from);

            -- Add indexes for temporal lookups
            CREATE INDEX idx_terc_temporal ON terc (code, year_from, year_to);
            CREATE INDEX idx_terc_hierarchy ON terc (voivodeship, district, community, year_from, year_to);
            CREATE INDEX idx_terc_name ON terc (lower(name), year_from, year_to);
        END IF;
    END IF;
END $$;
