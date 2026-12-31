# AGENTS.md — Teryt Project Guide

Project context and engineering conventions for AI coding agents working in this repository.

## 1. Project Overview

**Teryt** (`pl.apiraszewski.app:teryt`, v1.7.0) is a Polish territorial, administrative, and address data REST service built on **Java 25**, **Spring Boot 4.2.1**, **Spring AI 2.1.1**, and **PostgreSQL 16** (with **PostGIS 3.7**, **pgvector**, **pg_trgm**, and **unaccent**).

It exposes:
- Official Polish registers: **TERC** (territorial units), **SIMC** (localities), **ULIC** (streets), **Border** (administrative polygons), **PostCode**, **Country**, **Geocoding** (Nominatim), **Search / Autocomplete**, and **Address Verification / Parsing**.
- **Spatial AI & MCP** (`POST /api/ai/query`, `/mcp`, `/ai-map.html`): natural-language queries backed by Hybrid Search RRF (`pgvector` + `pg_trgm`/`immutable_unaccent`), deterministic PostGIS `@Tool` calls (also exposed via a Spring AI Streamable HTTP MCP Server), per-IP Bucket4j rate limiting (OWASP LLM10), FinOps Caffeine query cache, Resilience4j Circuit Breaker & TimeLimiter with graceful degradation, dedicated Prometheus/Grafana LLMOps observability (`SpatialAiMetrics`), a fail-closed zero-hallucination guardrail pipeline (`referencedTercCodes`), and an interactive Leaflet map demo (`ai-map.html`).

Key reference docs:
- Architecture Decision Records: [docs/adr/001-tool-calling-vs-text-to-sql.md](docs/adr/001-tool-calling-vs-text-to-sql.md), [docs/adr/002-pgvector-alongside-postgis.md](docs/adr/002-pgvector-alongside-postgis.md), [docs/adr/003-zero-hallucination-guardrails.md](docs/adr/003-zero-hallucination-guardrails.md), [docs/adr/004-owasp-llm10-rate-limiting-and-caching.md](docs/adr/004-owasp-llm10-rate-limiting-and-caching.md), [docs/adr/005-mcp-server-for-spatial-tools.md](docs/adr/005-mcp-server-for-spatial-tools.md), [docs/adr/006-hybrid-search-rrf-pgvector-pgtrgm.md](docs/adr/006-hybrid-search-rrf-pgvector-pgtrgm.md), [docs/adr/007-llmops-observability-prometheus-grafana.md](docs/adr/007-llmops-observability-prometheus-grafana.md), [docs/adr/008-resilience-circuit-breaker-and-graceful-degradation.md](docs/adr/008-resilience-circuit-breaker-and-graceful-degradation.md), [docs/adr/009-prg-address-import.md](docs/adr/009-prg-address-import.md), [docs/adr/010-data-synchronisation.md](docs/adr/010-data-synchronisation.md), [docs/adr/011-registers-in-the-assistant.md](docs/adr/011-registers-in-the-assistant.md), [docs/adr/012-address-typo-correction.md](docs/adr/012-address-typo-correction.md)
- Full API & setup documentation: [README.md](README.md)

---

## 2. Build, Run & Test Commands

Use `./mvnw` on Linux/macOS or `.\mvnw.cmd` on Windows PowerShell.

```bash
# Full build + unit + integration tests (requires Docker for Testcontainers)
./mvnw clean verify -B

# Fast unit tests only (excludes *TestIT integration tests)
./mvnw test -Dtest='!*TestIT'

# Single test class or method
./mvnw test -Dtest=TercServiceTest
./mvnw test -Dtest=SpatialAiControllerTestIT#fastPathShouldResolveSevenDigitTercCodeDirectlyFromPostGisWithoutCallingLlm

# Architecture rules check (fast, no Docker)
./mvnw test -Dtest=ArchitectureTest

# Live Ollama smoke test (requires local Ollama with qwen3.5:9b + bge-m3)
./mvnw test -Dgroups=ai-smoke -Dsurefire.excludedGroups=

# Automated AI Eval suites (32 cases in teryt-eval-dataset.json, 80 in injection-pl-dataset.json, both in src/test/resources/eval)
./mvnw test -Dgroups=ai-eval -Dsurefire.excludedGroups= -Dspring.profiles.active=local
# Optional eval flags: -Dai.eval.autoIndex=true -Dai.eval.minPassRate=0.75

# Start PostgreSQL (PostGIS + pgvector) locally on port 65432
docker compose up -d db-postgresql

# Run application locally (connects to localhost:65432/teryt, Ollama localhost:11434)
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Important Maven/CI notes:
- **Surefire runs both `*Test.java` and `*TestIT.java`** (`maven-failsafe-plugin` is intentionally disabled in `pom.xml`).
- JUnit tags `ai-smoke` and `ai-eval` are excluded by default via `<surefire.excludedGroups>ai-smoke,ai-eval</surefire.excludedGroups>`.
- Default profile is `build-jar`; `build-war` skips tests (`maven.test.skip=true`).
- JaCoCo XML report is generated during `package` at `target/site/jacoco/jacoco.xml`.

---

## 3. Repository & Module Map

Base package: `pl.apiraszewski.app.teryt`

Each feature module follows a vertical slice layout: `endpoint/` (controllers, DTOs, endpoint mappers) → `domain/` (`service/`, `model/`, `model/entity/`, `model/repository/`, `mapper/`).

| Package | Responsibility | Primary Routes |
|---|---|---|
| `terc` | TERC units (voivodeships, districts, communes), hierarchy tree, area and population (`terc_statistics`, `terc_population` since 1995), rankings, NUTS (`terc_nuts`), temporal delta CSV import, pgvector embeddings, Hybrid Search RRF (`TercEmbeddingRepository`, `TercHybridMatch`) & reindex | `/v1/terc/**`, `/v2/terc/**`, `/v1/terc/csv/**`, `/api/admin/terc/reindex/**` |
| `simc` | Cities & localities (temporal SCD2), coordinates and inflection from PRNG (`simc_geography`), sync/async CSV import | `/v1/simc/**`, `/v1/simc/csv/**` |
| `ulic` | Streets (temporal SCD2), sync/async CSV import | `/v1/ulic/**`, `/v1/ulic/csv/**` |
| `border` | Administrative polygons, PostGIS spatial queries (`locate`, `nearby`, `TercSpatialRepository`); the borders come from a Flyway migration | `/v1/border/**` |
| `ai` | Natural-language spatial assistant, `SpatialAiOrchestrator`, `TercSpatialTools` (`@Tool`), input/output guardrails, Spring AI MCP Server (`McpServerConfig`), static demo pages (`index.html`, `ai-map.html`) | `POST /api/ai/query`, `/mcp`, `/ai-map.html` |
| `search` | Cross-register search & trigram/unaccent autocomplete | `/v1/search/details`, `/v1/search/autocomplete` |
| `verification` | PRG address import (`BuildingImportJobService`, `PrgAddressReader`) and building/address verification, geocoding in both directions on PRG data, CSV batches & free-text address parsing (`AddressParser`; example cases in `src/test/resources/address/address-parse-cases.json`) | `POST /v1/verify-address`, `POST /v1/verify-address/parse`, `/v1/address/**`, `/api/admin/addresses/**`, `/api/admin/buildings/import/**` |
| `postcode` | Polish postal codes lookup; without `year` each code comes from the newest year that has it (2026 has no addresses for some 2021 codes) | `/v1/postcode/**` |
| `dataset` | Sources, dates and sizes of the served data (`dataset_version`) | `/v1/datasets` |
| `history` | Versions, predecessors and successors of register codes, differences between years | `/v1/history/**` |
| `sync` | Checks GUS and GUGiK sources, compares register files with the data, imports an approved version (ADR-010) | `/api/admin/sync/**` |
| `country` | Countries dictionary & search | `/v1/countries/**` |
| `geocoding` | Nominatim HTTP client (Gson) & distance calculations | `/v1/geocoding/**` |
| `common` | Shared `TerytCodeUtil`, `MunicipalityType`, async `ImportJobTracker` | — |
| `infrastructure` | Security (`WebSecurityConfig`, `McpApiKeyAuthenticationFilter`, `McpSecurityProperties`), Caffeine cache, Bucket4j per-IP AI rate limiting (`AiRateLimitInterceptor`), Resilience4j Circuit Breaker & TimeLimiter + optional Ollama fallback (`AiResilienceConfig`, `AiResilienceProperties`), LLMOps Prometheus metrics (`SpatialAiMetrics`), Async executors, Ollama `RestClient`, Jackson, JPA converters, `@Teryt` validator, `AppExceptionHandler` | — |

### Enforced ArchUnit Rules (`ArchitectureTest`)
Never violate these rules — CI will fail:
1. `..domain..` MUST NOT depend on `..endpoint..`.
2. `@RestController` classes in `..endpoint..` MUST have names ending with `Controller`.
3. Classes ending with `Service` MUST reside in `..service..`.
4. Classes ending with `Repository` MUST reside in `..repository..`.
5. `..endpoint..` MUST NOT depend directly on `..repository..` (always go through a service).

---

## 4. Core Domain & Database Invariants

1. **Temporal Data Model (SCD Type 2) on `terc`, `simc`, `ulic`:**
   - Primary key is `id UUID`. Business codes (e.g., `terc.code`) are **not unique across years**.
   - Validity intervals use `year_from` and nullable `year_to` (`year_to IS NULL` or `year_from <= :year AND (year_to IS NULL OR year_to >= :year)`).
   - Imports only move forwards: a year older than the newest imported one is rejected with `NewerYearImportedException` (`409 Conflict`), because it would create overlapping validity periods. Only `importAllTerc()` may revisit older years, as it re-imports all of them in order. `reimportAllTerc()` is rejected the same way when the database has a newer year than the bundled files, because it would lose that year.
   - Always filter by resolved year (`TercYearRepository` / `SimcYearRepository` / `UlicYearRepository`) — never assume one row per code.
   - ULIC quirks: `3 Maja` is stored as `name_1 = "Maja"`, `name_2 = "3"`; the street type may be part of `name_1` (`Aleje Jerozolimskie`); streets of Warszawa, Kraków, Łódź, Poznań and Wrocław belong to districts (SIMC `rm` 95/98), not to the city.
2. **`TercCode` Value Object (`CHAR(7)` right-padded):**
   - `TercCode` validates 2–7 digits and right-pads to 7 characters with spaces (`String.format("%-7s", trimCode)`), e.g., `'14     '`, `'1465   '`, `'1465011'`.
   - Persisted automatically via `@Converter(autoApply = true)` in `TercCodeConverter`; `toString()` returns trimmed code.
   - Cities with powiat rights (e.g., Warsaw `1465`) store border polygons under the 7-digit commune code (`1465011`). Keep spatial lookup logic inside `TercSpatialRepository`.
   - SIMC and ULIC share the CSV delta import in `RegisterCsvImporter` (`common.service`); `SimcImportService` and `UlicImportService` only define columns, record key and comparison.
3. **PostGIS `border` Table:**
   - Column `geom GEOMETRY(Geometry, 4326)` with GiST index `idx_border_geom_gist`.
   - Trigger `trg_border_update_geom` automatically populates `geom` from the GeoJSON text column `geometry` on `INSERT`/`UPDATE`.
   - Use `geography` casts (`ST_DWithin`, `ST_Area`) for metric calculations in km/km².
4. **`pgvector` Embeddings (`terc_embeddings`):**
   - `embedding vector(1024)` (`bge-m3`) with HNSW cosine index (`vector_cosine_ops`), `uq_terc_embeddings_terc_code` (`CHAR(7)`), and FK `terc_id -> terc(id) ON DELETE CASCADE`. Vector queries must run after `configureHnswSearch()` (`hnsw.ef_search = 200`); the default of 40 misses best matches. Stub embeddings in tests with dense vectors, not sparse ones.
   - Spring AI pgvector schema auto-init is disabled (`spring.ai.vectorstore.pgvector.initialize-schema: false`); schema is managed strictly by Flyway.
   - Reindexing is idempotent (`INSERT ... ON CONFLICT (terc_code) DO UPDATE`), runs in batches of 200 on `embeddingTaskExecutor`, and blocks concurrent runs with `ReindexInProgressException` (`409 Conflict`). It also deletes embeddings of units that are no longer active.
   - A TERC import publishes `TercImportedEvent`, and `TercReindexAfterImportListener` starts reindexing after the commit (`terc.reindex-after-import`, off in `testIT`). A request made during a run is queued, not rejected.
5. **Search Indexes (`pg_trgm` + `unaccent`):**
   - Uses custom `IMMUTABLE` SQL wrapper `immutable_unaccent(text)` with GIN trigram indexes on `terc`, `simc`, `ulic`.
6. **PRG addresses (`buildings`):**
   - Filled only by `POST /api/admin/buildings/import` from an archive in `prg.import.directory` (`data/`, git-ignored), never by Flyway. Each voivodeship is replaced in one transaction; `building_import` records what was loaded.
   - `teryt` comes from SIMC, because PRG marks parts of urban-rural communes with `3` instead of `4`/`5`. Addresses of Warszawa, Kraków, Łódź, Poznań and Wrocław belong to the city, so map districts with `SimcService.cityOf`.
   - An address without a street is `ulic IS NULL AND street IS NULL`; `ulic IS NULL` alone can be a street without a valid code. Compare numbers through `HouseNumber.normalize`.
   - No import for a voivodeship, a locality part without own addresses, or unrecognised words in `/parse` mean `null` (not checked), never `false` or `true`. See ADR-009.
   - `/parse` corrects a typo only when it leads to exactly one existing building, and then the status is `PARTIAL`, never `SUCCESS`, with `corrected: true` (ADR-012). A postal code other than the codes of the building in PRG also gives `PARTIAL`; when the building has none, only the commune is compared, and a code missing in the register changes nothing. Spellings that the registers mix ("gen.", "Generała") belong in `NameAbbreviations`.
7. **Flyway Migration Split:**
   - Schema migrations: `src/main/resources/db/migration/` (version format `VYYYYMMDDHHMM__Description.sql`).
   - Prod/local seed data: `src/main/resources/db/data/`.
   - Integration test seed data (`testIT` profile): `src/test/resources/db/testdata/`.
   - When adding a schema migration, keep `db/testdata` compatible so `BaseIT` boots cleanly.

---

## 5. Spatial AI Architecture & Guardrails

Read ADRs `001`–`008` and `011` before modifying anything under `pl.apiraszewski.app.teryt.ai`:

- **Deterministic `@Tool` only — NO Text-to-SQL:** All LLM and MCP database access goes exclusively through `TercSpatialTools`, `TercDataTools` and `RegisterTools`:
  - `searchTercSemantic(query)` (**Hybrid Search RRF**, `TOP 5`, query `<= 500` chars): calls `TercEmbeddingRepository.findTopKHybrid` combining `TOP 20` `pgvector` HNSW cosine matches and `TOP 20` `pg_trgm` + `immutable_unaccent` GIN lexical matches on active SCD2 TERC records (`latest_year`) via Reciprocal Rank Fusion (`k = 60`, `TercHybridMatch` mapped to `TercSemanticCandidate` with rounded `rrfScore`).
  - `getUnitDetails(tercCode)` (centroid from PostGIS; official area and population from `terc_statistics`, area computed from the border when missing)
  - `findUnitsInRadius(tercCode, radiusKm)` (`radiusKm ∈ (0, 100.0]`, `LIMIT 50`)
  - `findAdjacentUnits(tercCode)` (`LIMIT 50`)
  - `rankUnits(level, metric, descending, withinTercCode, limit)` (max 20 units, sorted by the database)
  - `getUnitHistory(tercCode)` (versions, successors, population of every fifth year)
  - `verifyAddress(address)` (PRG; `buildingExists` is `TAK`, `NIE` or `NIE_SPRAWDZONO`; `postalCode` is the code of the register, `givenPostalCode` the one typed by the user; `note` tells about a corrected typo or a wrong postal code)
  - `RegisterTools` (ADR-011): `searchLocalities` (SIMC), `searchStreets` (ULIC), `findPostalCodes`, `searchCountries`, `getRegisterHistory`, `findRegisterChanges`, `findAddressesNear`, `getDatasets`. Lists hold at most 20 records plus the `total` and a `note` that the list is partial.
  - Return codes only in fields that `ToolFacts` knows (`tercCode`, `sourceTercCode`, `simcCode`, `ulicCode`, postal codes, `population` and counts): the output guardrail blocks an answer with any other 7-digit number. A SIMC symbol passes only next to the word "SIMC".
- **No raw geometries in tool DTOs:** Never return WKB/GeoJSON from `@Tool` methods; keep DTOs lightweight for 8k-context local models (`qwen3.5:9b`, `num-ctx: 8192`, `temperature: 0.0`, `think: false`).
- **Safety, Resilience & FinOps Pipeline (`AiRateLimitInterceptor` + `SpatialAiOrchestrator`):**
  1. `AiRateLimitInterceptor` (Bucket4j + bounded TTL Caffeine cache, registered via `AiRateLimitConfig` exclusively for `POST /api/ai/query`): per-IP token bucket keyed by `getRemoteAddr()` (IPv6 by /64 network; never read `X-Forwarded-For` in code: Tomcat applies it only for proxies listed in `TRUSTED_PROXIES`, empty by default), configured via `ai.rate-limit.*` (`requests-per-minute=10`, `burst=15`, `bucket-ttl=15m`, `max-buckets=10000`). Allowed requests receive `X-Rate-Limit-Remaining`; exceeding the limit throws `RateLimitExceededException` → HTTP `429 Too Many Requests` with `Retry-After` header and `ErrorResponse`.
  2. `PromptInputGuardrail`: blocks blank inputs, `> 500` chars, and PL/EN prompt-injection patterns (`PromptGuardrailException` → HTTP `400`). Patterns run on the text and on its folded form (`GuardrailText.fold`: no accents, invisible characters, lookalike letters), so write Polish patterns without accents. Every change must pass `PromptInputGuardrailDatasetTest` (`eval/injection-pl-dataset.json`): no ordinary question may be blocked. The model obeys a forged `note` whatever the system prompt says (measured), so the rule `fake_tool_note` rejects it.
  3. **FinOps Query Cache (`CacheConfig.CACHE_AI_QUERY` = `"aiQuery"`, max 1000 entries, 15-min write TTL)**: normalizes validated query (`trim`, collapse `\s+`, `toLowerCase(Locale.ROOT)`) and caches **only** verified, non-degraded successful responses (including `referencedTercCodes`; never guardrail-blocked hallucinations, empty LLM outputs, degraded fallback responses, or missing fast-path units). Cache hits bypass LLM/tools and return `cached = true` in `SpatialAiQueryResult` / `SpatialAiQueryResponse`, remaining fully available even when the LLM Circuit Breaker is `OPEN`.
  4. **FinOps Fast-Path**: standalone 7-digit TERC code (`^\d{7}$`) bypasses the LLM completely and calls `getUnitDetails` directly (`fastPath = true`, populating `referencedTercCodes` with the verified code), remaining fully available even when the LLM Circuit Breaker is `OPEN`.
  5. **Resilience4j Circuit Breaker & TimeLimiter (`AiResilienceConfig`, `AiResilienceProperties`, instance `spatialAiLlm`)**: protects LLM calls with a `COUNT_BASED` circuit breaker (`sliding-window-size=10`, `minimum-number-of-calls=5`, `failure-rate-threshold=50%`, `wait-duration-in-open-state=30s`, `permitted-number-of-calls-in-half-open-state=3`, `automatic-transition-from-open-to-half-open-enabled=true`) and a `TimeLimiter` (`45s`, `cancel-running-future=true`) executed on Java 25 Virtual Threads (`spatialAiLlmExecutor`). When `ai.resilience.ollama-fallback-enabled=true` (and `fallback-enabled=true`), failures or `OPEN` state transparently route to a local Ollama `fallbackChatModel` (`defaultCandidate = false`, returning `degraded = true`, still verified by `TercOutputGuardrail` and skipped from `aiQuery` cache). Without an active healthy fallback, throws `AiServiceUnavailableException` → HTTP `503 Service Unavailable` with a safe user-facing message.
     `LlmCallLimit` (`ai.rate-limit.llm-calls-per-day=1000`, `0` = off) caps LLM calls of all clients together and is checked only on the LLM path, so the cache and fast-path keep working; exceeding it gives HTTP `429`. `max-concurrent-llm-calls` (`0` = off, `1` in profile `demo`) rejects further questions with `429` while the model is busy.
  6. **Per-Request `AuditingToolCallback`**: wraps every tool invocation per request (no shared mutable state) to track `usedTools`, record `teryt_ai_tool_calls_total`, and extract trusted TERC codes from `"tercCode"` / `"sourceTercCode"` JSON fields. It stops a question after `ai.resilience.max-tool-calls-per-question` calls (25) without counting it as a model failure. `SafeToolCallback` wraps the tools of the assistant and of MCP and passes on only messages of `IllegalArgumentException` and `YearDataNotExistsException`; create callbacks with `SafeToolCallback.from`.
  7. An answer given without any tool call is replaced with `NO_REGISTER_DATA_MESSAGE` and not cached (outcome `no_register_data`), so stub a tool call in tests that expect the answer of the model. `PromptLeakDetector` blocks an answer that repeats six words in a row of the system prompt; a prompt line that a refusal may quote belongs in `PUBLIC_PROMPT_LINES`. `TercOutputGuardrail` (fail-closed) also checks codes split with separators, written in words or in other Unicode digits, and 2-, 4- and 6-digit codes after the label "TERC". It extracts every standalone 7-digit number `(?<!\d)(\d{7})(?!\d)` from the LLM response via `verifyWithOutcome(...)`; if any code was not returned by a tool in that request (as a TERC code, or as a `population` value that the answer does not present as a code), blocks the output with `VERIFICATION_BLOCKED_MESSAGE`, marks `verified = false` (skipping cache write and clearing `referencedTercCodes`), increments `teryt_ai_guardrail_blocks_total{layer="output"}`, and logs an `ERROR` security incident. Verified 7-digit codes are returned in `VerificationResult.verifiedTercCodes` → `SpatialAiQueryResult.referencedTercCodes` / `SpatialAiQueryResponse.referencedTercCodes`.
- **LLMOps Observability (`SpatialAiMetrics` + Grafana Dashboard):**
  - `SpatialAiMetrics` exposes low-cardinality Micrometer/Prometheus metrics under `/actuator/prometheus`: `teryt_ai_requests_total{outcome, path}`, `teryt_ai_guardrail_blocks_total{layer}`, `teryt_ai_tool_calls_total{tool}`, `teryt_ai_query_duration_seconds{path}` (publishing `p50`/`p95`/`p99` percentiles), and `teryt_ai_tokens_total{type}` (`prompt`/`completion`). Resilience4j also binds `resilience4j_circuitbreaker_*` and `resilience4j_timelimiter_*` metrics to the same `MeterRegistry`.
  - Ready-to-import Grafana dashboard: `docs/monitoring/grafana-spatial-ai-dashboard.json` (`Teryt — Spatial AI LLMOps & FinOps`). Use `SpatialAiMetrics.noop()` in standalone unit tests.
- **Demo page (`src/main/resources/static/index.html`, `index.js`):** shows the public API; without it, answers from `demo-recordings.json`. After changing its examples or the API responses run `python scripts/record-demo.py <API address>`. API data is added to the page only as text, never as HTML.
- **Interactive Map Demo (`src/main/resources/static/ai-map.html`, `ai-map.js`):** Publicly accessible Leaflet 1.9.4 + OpenStreetMap frontend (`/ai-map.html`) querying `POST /api/ai/query`, displaying `fastPath`/`cached`/`latencyMs`/`usedTools` badges and `400`/`429` (`Retry-After`) states, and rendering simplified GeoJSON borders from `GET /v1/border/{tercCode}?simplify=0.005` for every code in `referencedTercCodes`.
- **MCP Server (`McpServerConfig`, `spring-ai-starter-mcp-server-webmvc`):**
  - Exposes all 15 `@Tool` methods of `TercSpatialTools`, `TercDataTools` and `RegisterTools` via `ToolCallbackProvider` (`SafeToolCallback`) over **Streamable HTTP** (`spring.ai.mcp.server.protocol: STREAMABLE`, `type: SYNC`, `name: teryt-spatial-mcp`, `version: 1.7.0`, endpoint `/mcp`, `capabilities.tool: true` only, `annotation-scanner.enabled: false`).
  - Preserves every tool safety limit (no raw geometries, `radiusKm <= 100`, `LIMIT 50`, `TOP 5`, query `<= 500` chars).
  - Security is strictly separated from public `/api/ai/query`: `/mcp` and `/mcp/**` require `ROLE_ADMIN` (HTTP Basic) or least-privilege `ROLE_MCP_CLIENT` granted by `McpApiKeyAuthenticationFilter` when `mcp.security.api-key` (`MCP_API_KEY`) is configured (accepting `X-API-Key` / `mcp.security.api-key-header` or `Authorization: Bearer <key>` via constant-time comparison).
  - `McpRateLimitInterceptor` (`mcp.rate-limit.*`, 120 per minute, burst 60) limits requests per logged-in client, not per IP; exceeding it gives HTTP `429`.
- **Profiles:** `demo` is added to another profile on a public server (`local,demo`): no default passwords, MCP and Flyway off, `api.rate-limit` on. `local` uses Ollama (`qwen3.5:9b` + `bge-m3` on the CPU: `ollama.embedding-num-gpu=0`, see `OllamaEmbeddingConfig`; Ollama needs `OLLAMA_MAX_LOADED_MODELS` other than 1, or it reloads both models on every question); `cloud` (`application-cloud.yaml`) uses the already-included `spring-ai-starter-model-openai` dependency preconfigured for **Google AI Studio** (`gemini-4-hydrogen` + `gemini-embedding-001` at `1024` dimensions via `https://generativelanguage.googleapis.com/v1beta/openai`) or any OpenAI-compatible API (`AI_CLOUD_API_KEY`, `AI_CLOUD_BASE_URL`), with optional hybrid local Ollama fallback (`ai.resilience.ollama-fallback-enabled=true`).

---

## 6. Cross-Cutting Engineering Conventions

- **Spring Boot 4.2.1 / Java 25 specifics:**
  - Use `@MockitoBean` (`org.springframework.test.context.bean.override.mockito.MockitoBean`), **not** deprecated `@MockBean`.
  - MockMvc auto-configuration package is `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc` (via `spring-boot-starter-webmvc-test`).
  - `spring.jpa.open-in-view: false` is enabled — do not rely on lazy JPA loading in controllers/mappers.
  - Prefer Java `record`s for value objects and immutable DTOs (e.g., `TercCode`, `TercHybridMatch`, `SpatialAiQueryResult`, tool DTOs).
- **Security (`WebSecurityConfig`):**
  - Stateless HTTP Basic Auth, CSRF disabled; `McpApiKeyAuthenticationFilter` runs before `BasicAuthenticationFilter` strictly for `/mcp` and `/mcp/**` when `mcp.security.api-key` is non-blank.
  - `ROLE_ADMIN` required for `/v1/*/csv/**`, `/v1/*/import/**`, `/v2/*/csv/**`, `/v2/*/import/**`, `/api/admin/**`, and `/actuator/**` (except `/actuator/health/**`, `/actuator/info`). Local default credentials: `admin` / `admin`.
  - `ROLE_ADMIN` or `ROLE_MCP_CLIENT` required for `/mcp` and `/mcp/**` (an MCP API key cannot access `/api/admin/**`, CSV imports, or `/actuator/**`).
  - Public: `/`, `/index.html`, `/index.js`, `/demo-recordings.json`, `/ai-map.html`, `/ai-map.js`, `GET /v1/**`, `GET /v2/**`, `POST /v1/verify-address/**`, `POST /v2/verify-address/**`, `POST /api/ai/query` (rate-limited per IP), `/swagger-ui/**`, `/v3/api-docs/**`, `/swagger-ui.html`.
  - `CONTENT_SECURITY_POLICY` allows only this server, `unpkg.com` (Leaflet) and OpenStreetMap tiles; extend it when a page loads something else. Inline scripts are blocked, so keep them in separate `.js` files. `RequestBodyLimitFilter` limits bodies other than file uploads to 1 MB.
  - `ADMIN_PATHS` in `WebSecurityConfig` reject every cross-origin request, because a browser attaches a remembered Basic login (CSRF). Add new administrator paths there too.
  - CORS exposes `Mcp-Session-Id`, `Retry-After` and `X-Has-Next` headers.
- **Public search queries:**
  - Escape user input in every `LIKE` with `:#{escape(#param)}` (JPQL also needs `ESCAPE :#{escapeCharacter()}`).
  - Return a `Slice` with a deterministic `ORDER BY`, built with `SearchPaging.of(page, limit)` (default 500, max 1000), and set the `X-Has-Next` header.
- **Caching (`CacheConfig`):**
  - Default Caffeine caches (`10_000` max entries, 10-minute write TTL): `voivodeships`, `tercDetails`, `voivodeshipsBorder`, `countries`, `simcCities`, `ulicStreets`, `tercTree`, `autocomplete`, `datasets`.
  - Custom Caffeine cache `aiQuery` (`1_000` max entries, 15-minute write TTL): verified FinOps AI query responses (evicted on TERC, SIMC, ULIC and PRG address imports).
  - Custom Caffeine cache `geocoding` (`10_000` max entries, 1-day write TTL): Nominatim results; `NominatimService` sends at most one request per second.
  - Register imports clear their dependent caches through `AfterCommitCacheEvictor`, not `@CacheEvict`, so readers cannot refill a cache with pre-commit data.
  - When adding/changing write or import flows, check if affected caches must be evicted.
- **Error Handling (`AppExceptionHandler`):**
  - Returns `ErrorResponse(code, message, uuid)` and redacts sensitive headers (`authorization`, `cookie`, `x-api-key`, etc.) + sanitizes CR/LF/TAB in logs.
  - Handles `RateLimitExceededException` as HTTP `429 Too Many Requests` with `Retry-After` header and `AiServiceUnavailableException` as HTTP `503 Service Unavailable`.
  - Spring MVC exceptions keep their own status (404, 405, 415...). Use `logClientError` (`WARN`, no stack trace) in 4xx handlers and `logError` for 5xx.
  - Add new domain exceptions centrally in `AppExceptionHandler` rather than catching them inside controllers.
- **MapStruct & Lombok:**
  - Mappers use `@Mapper(unmappedTargetPolicy = ReportingPolicy.ERROR)` and static `Mappers.getMapper(...)` instances.
  - Annotation processor order matters (Lombok + MapStruct); keep `pom.xml` `annotationProcessorPaths` intact.
- **Async Execution (`AsyncConfig`):**
  - Use `@Async("importTaskExecutor")` for background CSV imports (tracked via `ImportJobTracker`) and `@Async("embeddingTaskExecutor")` for pgvector reindexing.

---

## 7. Testing Guidelines

- **Unit tests (`*Test.java`):**
  - Pure JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`).
  - Test controllers with `MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new AppExceptionHandler(new StaticMessageSource())).build()` — avoid spinning up a full Spring context for controller unit tests.
- **Integration tests (`*TestIT.java`):**
  - Extend `BaseIT` (`@ActiveProfiles("testIT")`, `@Transactional`, `@AutoConfigureMockMvc`).
  - `BaseIT` builds and reuses a Testcontainers PostgreSQL image from `db/Dockerfile` (PostGIS 16-3.7 + pgvector) and mocks `NominatimServiceInterface`.
  - For AI/MCP integration tests (`SpatialAiControllerTestIT`, `TercSpatialToolsTestIT`, `TercEmbeddingIndexerTestIT`, `SpatialMcpServerTestIT`, `SpatialMcpApiKeySecurityTestIT`), mock `ChatModel` and/or `EmbeddingModel` via `@MockitoBean` so default CI runs without Ollama.
- **Live AI tests (`@Tag("ai-smoke")`, `@Tag("ai-eval")`):**
  - Must remain tagged so they stay excluded from default `./mvnw clean verify`.
  - Any eval change must preserve **0 leaked hallucinations** (`SpatialAiEvalTestIT`).

---

## 8. Quick Checklist Before Finishing a Task

1. Run targeted unit tests and `ArchitectureTest` (`./mvnw test -Dtest=ArchitectureTest,<YourTests>`).
2. If you touched repositories, Flyway migrations, PostGIS SQL, security, or endpoints, run relevant `*TestIT` classes (or `./mvnw clean verify -B` when Docker is available).
3. Verify no raw geometries leak into AI tool responses, no unverified 7-digit TERC codes bypass `TercOutputGuardrail`, and no new `domain -> endpoint` or `endpoint -> repository` dependencies were introduced.
