-- Loaded addresses whose street has no code in the ULIC register, so they cannot be confirmed by street
ALTER TABLE building_import
    ADD COLUMN unknown_street INTEGER NOT NULL DEFAULT 0;
