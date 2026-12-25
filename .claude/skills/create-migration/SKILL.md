---
name: create-migration
description: Create a new Flyway migration for the Teryt database and verify it against the integration tests.
argument-hint: <what the migration should change>
disable-model-invocation: true
---

# Create a Flyway migration

Requested change: $ARGUMENTS

If no change is given above, ask what the migration should do.

1. **Pick the directory.**
   - Schema (tables, columns, indexes, functions, triggers): `src/main/resources/db/migration/`
   - Production and local seed data: `src/main/resources/db/data/`
   - Integration test seed data: `src/test/resources/db/testdata/`

2. **Pick the version.** Name the file `VYYYYMMDDHHMM__Short_description.sql` using the current time (`date +%Y%m%d%H%M`). The version must be higher than every existing one, because Flyway runs `migration` together with `data` (or `testdata`) as one ordered sequence. Find the highest:

   ```bash
   ls src/main/resources/db/migration src/main/resources/db/data src/test/resources/db/testdata | grep '^V' | sort -V | tail -1
   ```

3. **Write the SQL.** Never edit a committed migration. Respect the domain invariants in AGENTS.md section 4, in particular:
   - `terc`, `simc` and `ulic` are temporal: business codes are not unique across years.
   - TERC codes are `CHAR(7)`, right-padded with spaces.
   - `border.geom` is filled by a trigger from `geometry`; do not write to it directly.
   - `terc_embeddings.embedding` is `vector(1024)`. Changing its dimension also means changing `AI_EMBEDDING_DIMENSIONS` and reindexing.
   - Trigram indexes need `immutable_unaccent(...)`, not `unaccent(...)`.

4. **Keep the rest in step.** Update affected JPA entities and native queries. If existing test data would violate the new schema, add a migration to `db/testdata` too. Do not read the large seed files whole.

5. **Verify.** With Docker running, run the integration tests of the affected module, plus a full context start:

   ```bash
   ./mvnw test -Dtest='TerytApplicationTestIT,<affected *TestIT classes>'
   ```

   `testIT` does not load `db/data`, so passing tests do not prove a data migration works. For those, also start the app with the `local` profile, and say so if you did not. This applies the migration to the user's local database, so ask first.

6. **Report** the file created, the tests run with their results, and anything left unverified. Do not commit unless asked.
