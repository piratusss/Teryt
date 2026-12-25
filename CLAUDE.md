# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

@AGENTS.md

AGENTS.md (imported above) is the shared source of truth for commands, architecture, domain invariants and conventions. Update shared guidance there; keep this file to the additions below.

## Commands on Windows PowerShell

Quote every `-D` argument that contains a dot, or PowerShell 5.1 splits it at the dot and Maven fails with an unknown lifecycle phase:

```powershell
.\mvnw.cmd test "-Dtest=TercServiceTest"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
.\mvnw.cmd test "-Dgroups=ai-eval" "-Dsurefire.excludedGroups=" "-Dspring.profiles.active=local"
```

There is no separate lint step. CI (`.github/workflows/ci.yml`) runs only `./mvnw clean verify -B`.

## Running the app

- A profile is required: `application.yaml` defines no datasource. `local` supplies the datasource, Flyway locations and admin user. `cloud` switches the AI provider, so combine them as `local,cloud` to use the local database with a cloud LLM.
- After first start, semantic search needs embeddings: `curl -X POST "http://localhost:8080/api/admin/terc/reindex?async=true" -u admin:admin`. Reindex again after changing the embedding model, because vectors from different models are not comparable.

## Repository gotchas

- `src/main/resources/db/data/` and `src/main/resources/border/` hold SQL and GeoJSON files of up to ~60 MB. Exclude them (and `src/test/resources/db/testdata/`) from searches, and never read them whole.
- `db/testdata` is not a full mirror of `db/data`: it has no 2024 TERC/SIMC/ULIC imports, so do not assume local query results match what integration tests see.
- `cloudbuild.yaml` is out of date (JDK 17 image, `teryt-1.0.0.jar`); do not use it as a reference for the build.

## Releases and docs

- A version bump touches `pom.xml`, `OpenApiConfig`, `application.yaml` (`spring.ai.mcp.server.version`), `SpatialMcpServerTestIT`, `README.md` and `AGENTS.md`.
- `CHANGELOG.md` and `README.md` are bilingual (Polish and English); update both languages. Architectural decisions go in `docs/adr/` as the next numbered ADR.
