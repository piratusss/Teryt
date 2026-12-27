-- The import of 2024 added new versions of 1025 localities without closing the previous ones, so both were valid
-- in 2024 and 2025. A version ends in the year before the next one starts.
UPDATE simc previous
SET year_to = following.year_from - 1
FROM (
    SELECT id, lead(year_from) OVER (PARTITION BY symbol ORDER BY year_from) AS year_from
    FROM simc
) following
WHERE following.id = previous.id
  AND following.year_from > previous.year_from
  AND (previous.year_to IS NULL OR previous.year_to >= following.year_from);
