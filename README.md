# Teryt — Serwis Danych Terytorialnych i Adresowych / Territorial and Address Data Service

[![Version](https://img.shields.io/badge/version-1.6.0-blue.svg)](CHANGELOG.md)
[![Java 25](https://img.shields.io/badge/Java-25-orange.svg)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Spring AI](https://img.shields.io/badge/Spring%20AI-2.1.0-purple.svg)](https://spring.io/projects/spring-ai)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-PostGIS%20%2B%20pgvector-blue.svg)](https://www.postgresql.org/)
[![License](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)

* [🇵🇱 Wersja Polska](#-wersja-polska)
  * [O projekcie](#o-projekcie)
  * [Główne moduły](#główne-moduły)
  * [Architektura i stos technologiczny](#architektura-i-stos-technologiczny)
  * [Architektura AI (C4 Container & ADR)](#architektura-ai-c4-container--adr)
  * [Podłączenie klienta MCP (Claude Desktop / Cursor / Roo Code)](#podłączenie-klienta-mcp-claude-desktop--cursor--roo-code)
  * [Interaktywne Demo (Spatial AI + Mapa Leaflet)](#interaktywne-demo-spatial-ai--mapa-leaflet)
  * [Obserwowalność AI (Prometheus & Grafana)](#obserwowalność-ai-prometheus--grafana)
  * [Wersje i historia zmian](#wersje-i-historia-zmian)
    * [Wersja 1.0.0 (Wydanie bazowe)](#wersja-100-wydanie-bazowe)
    * [Wersja 1.1.0 (Optymalizacje, Temporal TERC & Security)](#wersja-110-optymalizacje-temporal-terc--security)
    * [Wersja 1.2.0 (Temporal SIMC/ULIC, PostGIS & Import Asynchroniczny)](#wersja-120-temporal-simculic-postgis--import-asynchroniczny)
    * [Wersja 1.3.0 (Wydajność, Autouzupełnianie, Drzewo TERYT, PostGIS & Parser Adresu)](#wersja-130-wydajność-autouzupełnianie-drzewo-teryt-postgis--parser-adresu)
    * [Wersja 1.4.0 (Spatial AI, pgvector, Deterministyczne @Tool, Guardrails & Eval)](#wersja-140-spatial-ai-pgvector-deterministyczne-tool-guardrails--eval)
    * [Wersja 1.4.1 (Rate Limiting OWASP LLM10 & FinOps Query Cache)](#wersja-141-rate-limiting-owasp-llm10--finops-query-cache)
    * [Wersja 1.4.2 (MCP Server, Hybrid Search RRF & Mapa AI)](#wersja-142-mcp-server-hybrid-search-rrf--mapa-ai)
    * [Wersja 1.5.0 (Obserwowalność LLMOps Prometheus/Grafana & Resilience4j Circuit Breaker)](#wersja-150-obserwowalność-llmops-prometheusgrafana--resilience4j-circuit-breaker)
    * [Wersja 1.6.0 (Adresy PRG, dane 2026, ludność i szybsze lokalne AI)](#wersja-160-adresy-prg-dane-2026-ludność-i-szybsze-lokalne-ai)
  * [Wymagania systemowe](#wymagania-systemowe)
  * [Uruchomienie projektu](#uruchomienie-projektu)
    * [Tryb AI: local vs cloud](#tryb-ai-local-vs-cloud)
  * [Benchmark modeli AI (Eval)](#benchmark-modeli-ai-eval)
  * [Endpointy API i przykłady](#endpointy-api-i-przykłady)
* [🇬🇧 English Version](#-english-version)
  * [About the Project](#about-the-project)
  * [Core Modules](#core-modules)
  * [Architecture & Tech Stack](#architecture--tech-stack)
  * [Versions & Changelog](#versions--changelog)
    * [Version 1.0.0 (Baseline Release)](#version-100-baseline-release)
    * [Version 1.1.0 (Optimizations, Temporal TERC & Security)](#version-110-optimizations-temporal-terc--security)
    * [Version 1.2.0 (Temporal SIMC/ULIC, PostGIS & Async Import)](#version-120-temporal-simculic-postgis--async-import)
    * [Version 1.3.0 (Performance, Autocomplete, TERYT Tree, PostGIS & Address Parser)](#version-130-performance-autocomplete-teryt-tree-postgis--address-parser)
    * [Version 1.4.0 (Spatial AI, pgvector, Deterministic @Tool, Guardrails & Eval)](#version-140-spatial-ai-pgvector-deterministic-tool-guardrails--eval)
    * [Version 1.4.1 (OWASP LLM10 Rate Limiting & FinOps Query Cache)](#version-141-owasp-llm10-rate-limiting--finops-query-cache)
    * [Version 1.4.2 (MCP Server, Hybrid Search RRF & Interactive AI Map)](#version-142-mcp-server-hybrid-search-rrf--interactive-ai-map)
    * [Version 1.5.0 (LLMOps Prometheus/Grafana Observability & Resilience4j Circuit Breaker)](#version-150-llmops-prometheusgrafana-observability--resilience4j-circuit-breaker)
    * [Version 1.6.0 (PRG Addresses, 2026 Data, Population & Faster Local AI)](#version-160-prg-addresses-2026-data-population--faster-local-ai)
  * [Prerequisites](#prerequisites)
  * [Getting Started](#getting-started)
  * [API Endpoints & Usage](#api-endpoints--usage)

---

# 🇵🇱 Wersja Polska

## O projekcie

**Teryt** to nowoczesna usługa backendowa zbudowana w oparciu o framework **Spring Boot** oraz **Java 25 (LTS)**. Aplikacja zapewnia kompleksowe API do zarządzania, importu, wyszukiwania, analizy przestrzennej oraz weryfikacji danych z **Krajowego Rejestru Urzędowego Podziału Terytorialnego Kraju (TERYT)**, prowadzonego przez Główny Urząd Statystyczny (GUS), a także powiązanych rejestrów adresowych (PRG, kody pocztowe PNA) i geolokalizacyjnych (OpenStreetMap / Nominatim).

System rozwiązuje kluczowe problemy integracji z danymi terytorialnymi w Polsce:
- Wersjonowanie historyczne podziału administracyjnego (zmiany granic, łączenie i znoszenie gmin w czasie).
- Wydajne wyszukiwanie pełnotekstowe i hierarchiczne (województwo → powiat → gmina → miejscowość → ulica).
- Weryfikacja poprawności adresów i numeracji porządkowej budynków.
- Obsługa geometrii granic (GIS) do wizualizacji na mapach.

---

## Główne moduły

Projekt podzielony jest na spójne moduły domenowe:

1. **TERC (Katalog Jednostek Podziału Terytorialnego)**
   - Rejestr województw, powiatów, gmin (miejskich, wiejskich, miejsko-wiejskich, dzielnic i delegatur).
   - Obsługa hierarchii terytorialnej oraz kodów TERC.
   - Wyszukiwanie ze ścieżką hierarchiczną (`search/details`).
   - Import urzędowych plików CSV (TERC) z obsługą danych historycznych.

2. **SIMC (System Identyfikatorów i Nazw Miejscowości)**
   - Rejestr miejscowości podstawowych oraz ich części (np. osady, przysiółki, kolonie, dzielnice miast).
   - Przypisanie miejscowości do właściwych jednostek TERC.
   - Model temporalny (SCD Type 2) z przedziałami ważności `year_from` i `year_to`.
   - Asynchroniczny import urzędowych plików CSV ze śledzeniem postępu (`upload-async`, `jobId`).

3. **ULIC (Centralny Katalog Ulic)**
   - Rejestr ulic, placów, rond, alei w podziale na miejscowości i gminy.
   - Wyszukiwanie ulic według identyfikatorów i nazw.
   - Model temporalny (SCD Type 2) z obsługą zmian w czasie oraz import asynchroniczny CSV.

4. **Border (Granice Administracyjne / GIS)**
   - Geometrie granic województw, powiatów i gmin.
   - Przechowywanie danych w natywnym formacie przestrzennym PostGIS (`GEOMETRY`, EPSG:4326) z indeksem przestrzennym GiST oraz formatach WKT / GeoJSON.
   - Wyszukiwanie jednostek terytorialnych pokrywających zadany punkt GPS (`GET /v1/border/locate?lat={lat}&lon={lon}`) z użyciem PostGIS `ST_Contains`.
   - Wsparcie dla systemów mapowych i analityki geoprzestrzennej.

5. **PostCode (Kody Pocztowe)**
   - Powiązanie kodów Pocztowych Numerów Adresowych (PNA) z jednostkami TERC, miejscowościami i ulicami.
   - Roczniki 2021 i 2026 (z adresów PRG). Bez parametru `year` każdy kod pochodzi z najnowszego rocznika, który go ma.

6. **Verification (Weryfikacja Adresów)**
   - Walidacja istnienia adresu oraz numeru porządkowego budynku w oparciu o urzędowe adresy PRG (także w miejscowościach bez ulic). Wynik `null` oznacza, że adresów danego województwa jeszcze nie zaimportowano.
   - Zbiorcza weryfikacja wielu numerów dla danej ulicy/miejscowości.

7. **Search (Wyszukiwarka Globalna)**
   - Elastyczne wyszukiwanie jednostek terytorialnych z automatycznym uzupełnianiem hierarchii (pełna ścieżka od województwa po gminę).

8. **Country (Katalog Państw)**
   - Słownik państw świata z kodami ISO i nazwami.

9. **Geocoding (Integracja Nominatim / OSM)**
   - Klient usługi geokodowania Nominatim umożliwiający zamianę adresów na współrzędne geograficzne i odwrotnie.

---

## Architektura i stos technologiczny

- **Język i środowisko uruchomieniowe**: Java 25 (LTS) (Eclipse Temurin / Amazon Corretto 25)
- **Framework**: Spring Boot 4.2.0
- **Warstwa danych**: Spring Data JPA, Hibernate, PostgreSQL 16 (Debian) z rozszerzeniami **PostGIS**, **pgvector**, **pg_trgm** i **unaccent** (w tym Hybrid Search RRF `k=60`)
- **Warstwa AI / RAG / MCP**: Spring AI 2.1.0 (`ChatClient`, `@Tool`, `EmbeddingModel`, **MCP Server Streamable HTTP** `/mcp`), Ollama (`qwen3.5:9b`, `bge-m3`) oraz profil chmurowy (`cloud`)
- **Interaktywne demo UI**: statyczna strona [`ai-map.html`](src/main/resources/static/ai-map.html) (Leaflet 1.9.4 + OpenStreetMap + uproszczone granice GeoJSON z PostGIS)
- **Migracje bazy danych**: Flyway
- **Bezpieczeństwo**: Spring Security (stateless HTTP Basic / reguły RBAC + opcjonalny `McpApiKeyAuthenticationFilter` z rolą `ROLE_MCP_CLIENT`) + Bucket4j 8.23.0 (per-IP rate limiting OWASP LLM10 dla `POST /api/ai/query`)
- **Odporność (Resilience)**: Resilience4j 2.3.0 (`CircuitBreaker` + `TimeLimiter` na Virtual Threads Java 25, kontrolowany HTTP `503` oraz opcjonalny fallback hybrydowy do lokalnej Ollamy przy zachowaniu dostępności Cache i Fast-Path)
- **Pamięć podręczna (Cache)**: Spring Cache + Caffeine (w tym dedykowany FinOps Query Cache `aiQuery`: TTL 15 min, max 1000 wpisów)
- **Mapowanie obiektów**: MapStruct 1.6.3 + Lombok
- **Dokumentacja API**: SpringDoc OpenAPI (Swagger UI v3)
- **Metryki i monitoring**: Spring Boot Actuator + Micrometer Prometheus (`SpatialAiMetrics`, metryki Resilience4j) + gotowy dashboard Grafana ([`docs/monitoring/grafana-spatial-ai-dashboard.json`](docs/monitoring/grafana-spatial-ai-dashboard.json))
- **Konteneryzacja**: Multi-stage Dockerfile, Docker Compose
- **Testy**: JUnit 5, Mockito, Testcontainers (PostgreSQL), ArchUnit (testy architektury warstwowej), JaCoCo, AI Eval (`@Tag("ai-eval")`)

---

## Architektura AI (C4 Container & ADR)

Warstwa AI rozdziela **warstwę językową (LLM)** od **deterministycznego źródła prawdy (PostgreSQL + PostGIS + pgvector + pg_trgm)**, zapewniając ochronę przed atakami Denial of Wallet (Bucket4j per-IP rate limiting — OWASP LLM10), przewidywalność kosztów (FinOps Query Cache + FinOps Fast-Path), wyszukiwanie hybrydowe RRF, standardową ekspozycję narzędzi przez **serwer MCP (Streamable HTTP)**, bezpieczeństwo wejścia oraz gwarancję braku halucynacji 7-cyfrowych kodów TERC (w tym zwracanie zweryfikowanych kodów `referencedTercCodes` dla mapy Leaflet).

### Diagram C4 (Container)

```mermaid
flowchart TB
    Client["Klient API / Aplikacja\n(HTTP JSON)"]
    BrowserDemo["Interaktywne Demo UI\n/ai-map.html (Leaflet + OSM)"]
    McpClient["Klient MCP\n(Claude Desktop / Cursor / Roo Code)"]
    Admin["Administrator\n(HTTP Basic, rola ADMIN)"]

    subgraph App["System Teryt — Spring Boot 4.2 / Java 25 (Container)"]
        RateLimiter["AiRateLimitInterceptor\nBucket4j per IP + Caffeine TTL\n(domyślnie 10 rpm / burst 15)"]
        ApiController["SpatialAiController\nPOST /api/ai/query"]
        BorderController["BorderController\nGET /v1/border/{tercCode}?simplify=0.005"]
        McpServer["Spring AI MCP Server (McpServerConfig)\nStreamable HTTP /mcp\n(ROLE_ADMIN lub X-API-Key / Bearer → ROLE_MCP_CLIENT)"]
        AdminController["TercAdminController\nPOST /api/admin/terc/reindex"]
        InputGuardrail["PromptInputGuardrail\nLimit 500 znaków + anty-injection PL/EN"]
        QueryCache{"FinOps Query Cache\nCaffeine aiQuery (15m / 1000)\nTrafienie po znormalizowanym kluczu?"}
        FastPath{"FinOps Fast-Path\nSam 7-cyfrowy kod TERC?"}
        Orchestrator["SpatialAiOrchestrator\nStrict SystemPrompt + AuditingToolCallback"]
        OutputGuardrail["TercOutputGuardrail\nZero-Hallucination + referencedTercCodes"]
        SpatialTools["TercSpatialTools (@Tool)\nsearchTercSemantic (Hybrid RRF),\ngetUnitDetails, findUnitsInRadius, findAdjacentUnits"]
        Indexer["TercEmbeddingIndexer\nBatch 200 + idempotentny UPSERT"]
    end

    subgraph LLM["Dostawca AI (profil: local / cloud)"]
        Ollama["Ollama (local)\nChat: qwen3.5:9b | Embedding: bge-m3"]
        CloudLLM["Cloud LLM (cloud)\nOpenAI-compatible Chat + Embedding"]
    end

    subgraph DB["PostgreSQL 16 (Container)"]
        PostGIS[("PostGIS + TERC (SCD Type 2)\nterc, border (GiST), ST_DWithin,\nST_Touches, ST_SimplifyPreserveTopology")]
        HybridSearch[("Hybrid Search RRF (k=60)\npgvector HNSW (terc_embeddings) +\npg_trgm + immutable_unaccent GIN (terc)")]
    end

    Client -->|"POST /api/ai/query"| RateLimiter
    BrowserDemo -->|"POST /api/ai/query"| RateLimiter
    BrowserDemo -->|"GET /v1/border/{code}?simplify=0.005\n(dla referencedTercCodes)"| BorderController
    BorderController -->|"Uproszczone poligony GeoJSON"| PostGIS

    RateLimiter -->|"429 Too Many Requests + Retry-After"| Client
    RateLimiter -->|"W limicie (X-Rate-Limit-Remaining)"| ApiController
    McpClient -->|"Streamable HTTP /mcp\n(tools/list, tools/call)"| McpServer
    McpServer -->|"ToolCallbackProvider (zachowane limity narzędzi)"| SpatialTools
    Admin -->|"POST /api/admin/terc/reindex"| AdminController

    ApiController --> InputGuardrail
    InputGuardrail -->|"400 Bad Request przy naruszeniu"| Client
    InputGuardrail -->|"Zwalidowane zapytanie"| QueryCache

    QueryCache -->|"HIT: cached = true (pominięcie LLM/DB)"| ApiController
    QueryCache -->|"MISS"| FastPath

    FastPath -->|"TAK: fastPath = true (pominięcie LLM)"| SpatialTools
    FastPath -->|"NIE: zapytanie w języku naturalnym"| Orchestrator

    Orchestrator <-->|"Tool-calling / ChatClient"| Ollama
    Orchestrator <-->|"Tool-calling / ChatClient"| CloudLLM
    Orchestrator -->|"Audytowane wywołania @Tool"| SpatialTools
    Orchestrator -->|"Tekst modelu + zebrane kody z narzędzi"| OutputGuardrail
    OutputGuardrail -->|"Zweryfikowana odpowiedź + referencedTercCodes (aiQuery) lub blokada"| ApiController

    SpatialTools -->|"SQL + PostGIS (LIMIT 50, max 100 km)"| PostGIS
    SpatialTools -->|"Hybrid RRF TOP 5 (TOP 20 HNSW + TOP 20 GIN)"| HybridSearch
    SpatialTools -->|"Embedding zapytania"| Ollama
    SpatialTools -->|"Embedding zapytania"| CloudLLM

    AdminController --> Indexer
    Indexer -->|"Odczyt jednostek TERC"| PostGIS
    Indexer -->|"Generowanie wektorów (batch 200)"| Ollama
    Indexer -->|"Generowanie wektorów (batch 200)"| CloudLLM
    Indexer -->|"UPSERT terc_embeddings"| HybridSearch
```

### Decyzje architektoniczne (ADR)

Szczegółowe uzasadnienie kluczowych decyzji projektowych w katalogu [`docs/adr/`](docs/adr/):

- [ADR-001: Deterministyczne Tool Calling (`@Tool`) na PostGIS zamiast Text-to-SQL](docs/adr/001-tool-calling-vs-text-to-sql.md)
- [ADR-002: Wykorzystanie `pgvector` obok PostGIS w istniejącym PostgreSQL zamiast osobnej bazy wektorowej](docs/adr/002-pgvector-alongside-postgis.md)
- [ADR-003: Architektura Zero-Hallucination i warstwa Guardrails dla kodów TERC](docs/adr/003-zero-hallucination-guardrails.md)
- [ADR-004: Ochrona OWASP LLM10 — Rate Limiting per IP (`Bucket4j`) i FinOps Query Cache (`Caffeine`)](docs/adr/004-owasp-llm10-rate-limiting-and-caching.md)
- [ADR-005: Udostępnienie narzędzi przestrzennych PostGIS przez serwer MCP (Model Context Protocol)](docs/adr/005-mcp-server-for-spatial-tools.md)
- [ADR-006: Hybrid Search z Reciprocal Rank Fusion (RRF) łączący `pgvector` i `pg_trgm` w PostgreSQL](docs/adr/006-hybrid-search-rrf-pgvector-pgtrgm.md)
- [ADR-007: Obserwowalność LLMOps i FinOps oparta o dedykowane metryki Prometheus oraz dashboard Grafana](docs/adr/007-llmops-observability-prometheus-grafana.md)
- [ADR-008: Odporność warstwy AI — Resilience4j Circuit Breaker, Timeout i Graceful Degradation](docs/adr/008-resilience-circuit-breaker-and-graceful-degradation.md)
- [ADR-009: Import adresów PRG strumieniem w aplikacji](docs/adr/009-prg-address-import.md)
- [ADR-010: Synchronizacja z urzędowymi źródłami po zatwierdzeniu przez administratora](docs/adr/010-data-synchronisation.md)
- [ADR-011: SIMC, ULIC, kody pocztowe i pozostałe rejestry w asystencie](docs/adr/011-registers-in-the-assistant.md)

---

## Podłączenie klienta MCP (Claude Desktop / Cursor / Roo Code)

Aplikacja uruchamia wbudowany serwer **Spring AI MCP Server** (`teryt-spatial-mcp`) z transportem **Streamable HTTP** (`spring.ai.mcp.server.protocol: STREAMABLE`) pod ścieżką **`http://localhost:8080/mcp`**. Udostępnia on te same 15 deterministycznych narzędzi co asystent: z [`TercSpatialTools`](src/main/java/pl/apiraszewski/app/teryt/ai/tool/TercSpatialTools.java) (`searchTercSemantic`, `getUnitDetails`, `findUnitsInRadius`, `findAdjacentUnits`), [`TercDataTools`](src/main/java/pl/apiraszewski/app/teryt/ai/tool/TercDataTools.java) (`rankUnits`, `getUnitHistory`, `verifyAddress`) i [`RegisterTools`](src/main/java/pl/apiraszewski/app/teryt/ai/tool/RegisterTools.java) (`searchLocalities`, `searchStreets`, `findPostalCodes`, `searchCountries`, `getRegisterHistory`, `findRegisterChanges`, `findAddressesNear`, `getDatasets`), z pełnym zachowaniem limitów bezpieczeństwa (brak surowych geometrii, promień ≤ `100 km`, `LIMIT 50`, `TOP 5`, zapytanie ≤ `500` znaków).

### Uwierzytelnianie endpointu `/mcp`

Ścieżki `/mcp` i `/mcp/**` są chronione w [`WebSecurityConfig`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/WebSecurityConfig.java) i wspierają dwa tryby autoryzacji:

1. **Rekomendowany (zasada najmniejszych uprawnień — `ROLE_MCP_CLIENT`):** ustaw zmienną środowiskową `MCP_API_KEY` (właściwość `mcp.security.api-key`) przed uruchomieniem aplikacji i przekazuj klucz w nagłówku `X-API-Key` (konfigurowalnym przez `MCP_API_KEY_HEADER`) lub `Authorization: Bearer <klucz>`. Klucz ten działa wyłącznie dla `/mcp/**` i nie daje dostępu do `/api/admin/**` ani importów CSV.
2. **Domyślny (gdy `MCP_API_KEY` jest puste — `ROLE_ADMIN`):** HTTP Basic Auth (w profilu `local` domyślnie `admin:admin`, tj. `Authorization: Basic YWRtaW46YWRtaW4=`).

### Konfiguracja JSON (Cursor / Roo Code — Streamable HTTP)

Przy włączonym `MCP_API_KEY` (np. `export MCP_API_KEY="moj-sekretny-klucz-mcp"`):

```json
{
  "mcpServers": {
    "teryt-spatial-mcp": {
      "type": "streamable-http",
      "url": "http://localhost:8080/mcp",
      "headers": {
        "X-API-Key": "moj-sekretny-klucz-mcp"
      }
    }
  }
}
```

W wariancie domyślnym bez `MCP_API_KEY` (HTTP Basic dla lokalnego profilu `admin:admin`) zamień sekcję `headers` na:

```json
"headers": {
  "Authorization": "Basic YWRtaW46YWRtaW4="
}
```

### Konfiguracja JSON dla Claude Desktop (przez mostek `mcp-remote`)

Dla wersji Claude Desktop obsługujących w pliku `claude_desktop_config.json` transport `stdio` można podpiąć zdalny endpoint Streamable HTTP za pomocą `mcp-remote`:

```json
{
  "mcpServers": {
    "teryt-spatial-mcp": {
      "command": "npx",
      "args": [
        "-y",
        "mcp-remote",
        "http://localhost:8080/mcp",
        "--header",
        "X-API-Key: moj-sekretny-klucz-mcp"
      ]
    }
  }
}
```

---

## Strona demo

**`http://localhost:8080/`** pokazuje całe API: sprawdzanie adresu, jednostki z historią i ludnością, adresy przy wskazanym punkcie, rankingi i asystenta. Pasek pod mapą zawiera dokładne zapytanie, odpowiedź JSON i polecenie `curl`.

Bez działającego API ta sama strona pokazuje przykłady z nagranych odpowiedzi, więc można ją umieścić na zwykłym serwerze plików. Adres API wpisuje się wtedy w `<meta name="api-base">`. Nagrania odświeża `python scripts/record-demo.py http://localhost:8080`.

Na serwerze dostępnym z internetu użyj profili `local,demo`. Wymagają `POSTGRESQL_DB_USER`, `POSTGRESQL_DB_PASSWORD` i `APP_ADMIN_PASSWORD`, a za reverse proxy także `TRUSTED_PROXIES`. Sam profil `local` przyjmuje połączenia tylko z tego komputera (zmiana: `SERVER_ADDRESS`). W Dockerze port aplikacji też jest tylko lokalny, a otwiera go `APP_BIND_ADDRESS=0.0.0.0`.

## Interaktywne Demo (Spatial AI + Mapa Leaflet)

Po uruchomieniu aplikacji dostępny jest gotowy, publiczny interfejs webowy (bez dodatkowego kroku builda frontendu):

👉 **`http://localhost:8080/ai-map.html`**

![Spatial AI Map Demo](docs/assets/ai-map-demo.gif)

[Nagranie MP4 w Full HD](docs/assets/ai-map-demo.mp4). Model działał lokalnie (Ollama, `qwen3.5:9b`), a oczekiwanie na jego odpowiedzi (4–30 s) jest przyspieszone. / [Full HD MP4 recording](docs/assets/ai-map-demo.mp4). The model ran locally and the wait for its answers (4–30 s) is sped up.

### Jak działa demo?
1. **Panel czatu (lewa strona)** wysyła zapytania w języku naturalnym lub samodzielne 7-cyfrowe kody TERC na endpoint `POST /api/ai/query` oraz prezentuje metryki wykonania (`fastPath`, `cached`, `latencyMs`, `usedTools`) i dedykowane komunikaty dla `400` (Input Guardrail), `429` (Rate Limit z odliczaniem `Retry-After`), `503` (niedostępność dostawcy LLM / otwarty Circuit Breaker) oraz blokad Output Guardrail.
2. **Zweryfikowane kody `referencedTercCodes`**: backend (`TercOutputGuardrail.verifyWithOutcome` / fast-path w `SpatialAiOrchestrator`) dołącza do odpowiedzi JSON tablicę `referencedTercCodes` zawierającą wyłącznie zweryfikowane 7-cyfrowe kody TERC występujące w odpowiedzi. W treści odpowiedzi kody te stają się klikalnymi chipami przybliżającymi mapę do wybranej jednostki.
3. **Automatyczne renderowanie granic na mapie Leaflet (prawa strona)**: dla każdego kodu z `referencedTercCodes` przeglądarka pobiera równolegle uproszczone granice GeoJSON z **`GET /v1/border/{tercCode}?simplify=0.005`** (`ST_SimplifyPreserveTopology`), nanosi kolorowe poligony z markerami centroidów i popupami (nazwa, kod TERC, powiat, województwo, centroid, powierzchnia i ludność) oraz automatycznie dopasowuje widok (`fitBounds`).

---

## Obserwowalność AI (Prometheus & Grafana)

Warstwa Spatial AI publikuje dedykowane metryki **LLMOps / FinOps** przez komponent [`SpatialAiMetrics`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/metrics/SpatialAiMetrics.java) oraz metryki odporności **Resilience4j** (`TaggedCircuitBreakerMetrics`, `TaggedTimeLimiterMetrics`) pod endpointem **`/actuator/prometheus`** (chronionym rolą `ROLE_ADMIN`).

### Kluczowe metryki Prometheus
| Metryka | Typ | Etykiety (niska kardynalność) | Zastosowanie |
|---|---|---|---|
| `teryt_ai_requests_total` | Counter | `outcome` (`success`, `input_blocked`, `output_blocked`, `rate_limited`, `error`), `path` (`llm`, `fast_path`, `cache`) | Ruch, skuteczność oraz wskaźnik **FinOps LLM Bypass Ratio** (`cache` + `fast_path` vs `llm`) |
| `teryt_ai_guardrail_blocks_total` | Counter | `layer` (`input`, `output`, `rate_limit`) | Alertowanie na próby prompt injection, blokady halucynacji (Zero-Hallucination) i przekroczenia limitu OWASP LLM10 |
| `teryt_ai_tool_calls_total` | Counter | `tool` (`searchTercSemantic`, `getUnitDetails`, `findUnitsInRadius`, `findAdjacentUnits`) | Profil użycia deterministycznych narzędzi `@Tool` (LLM + Fast-Path) |
| `teryt_ai_query_duration_seconds` | Timer | `path` (`llm`, `fast_path`, `cache`), kwantyle `0.5`, `0.95`, `0.99` | Latencja **`p50` / `p95` / `p99`** w rozbiciu na ścieżkę wykonania |
| `teryt_ai_tokens_total` | Counter | `type` (`prompt`, `completion`) | Zużycie tokenów raportowane przez dostawcę LLM (FinOps) |
| `resilience4j_circuitbreaker_*` / `resilience4j_timelimiter_*` | Gauge / Counter | `name="spatialAiLlm"`, `state` / `kind` | Stan bezpiecznika (`CLOSED`/`OPEN`/`HALF_OPEN`), wskaźnik awarii i timeouty wywołań LLM |

### Gotowy dashboard Grafana
W repozytorium znajduje się gotowy do zaimportowania szablon dashboardu (*Teryt — Spatial AI LLMOps & FinOps*, 10 paneli z parametrami `$datasource` i `$instance`):

📊 **[`docs/monitoring/grafana-spatial-ai-dashboard.json`](docs/monitoring/grafana-spatial-ai-dashboard.json)**

Szczegółowe uzasadnienie architektury telemetrii i odporności znajduje się w [ADR-007](docs/adr/007-llmops-observability-prometheus-grafana.md) oraz [ADR-008](docs/adr/008-resilience-circuit-breaker-and-graceful-degradation.md).

---

## Wersje i historia zmian

### Wersja 1.0.0 (Wydanie bazowe)
*Wersja bazowa zarejestrowana w historii repozytorium git.*

- **Fundament aplikacji**: Wstępna implementacja oparta o Spring Boot 3.2.3 i Java 21.
- **Implementacja modułów**: Bazowe kontrolery i serwisy dla TERC, SIMC, ULIC, Border, PostCode, Country, Geocoding, Search, Verification.
- **Model danych TERC**: Tradycyjny klucz złożony `(code, year)` — każdy rok importu tworzył pełną kopię danych w tabeli `terc`.
- **Pamięć podręczna**: Własna generyczna klasa pomocnicza `CacheStore<T>` bazująca na Google Guava Cache.
- **Baza danych**: Skrypty migracyjne Flyway tworzące podstawowe tabele terytorialne w PostgreSQL.
- **Brak autoryzacji**: Endpointy administracyjne importu danych były otwarte.
- **Testy**: Testy jednostkowe oraz integracyjne z wykorzystaniem kontenerów Testcontainers (PostgreSQL).

---

### Wersja 1.1.0 (Optymalizacje, Temporal TERC & Security)
*Wydanie wprowadzające architekturę temporalną TERC, zabezpieczenia Spring Security, nowoczesną pamięć podręczną oraz reguły ArchUnit.*

#### 🔒 Bezpieczeństwo (Spring Security)
- Wprowadzono konfigurację `WebSecurityConfig` z bezstanowym zarządzaniem sesjami (`SessionCreationPolicy.STATELESS`).
- Publiczny dostęp dla operacji odczytu: `GET /v1/**`, weryfikacji adresów `POST /v1/verify-address/**`, dokumentacji OpenAPI `/swagger-ui/**` oraz metryk `/actuator/**`.
- Zabezpieczenie endpointów importu danych (`/v1/**/csv/**`, `/v1/**/import/**`) — wymagana rola `ADMIN` oraz autoryzacja HTTP Basic.

#### ⏳ Model Temporalny TERC & Import Różnicowy (SCD Type 2 / Delta)
- **Nowa migracja Flyway (`V202611241530__Convert_terc_to_temporal.sql`)**:
  - Przejście ze sztywnego klucza `(code, year)` na model przedziałów ważności `year_from` i `year_to` z kluczem głównym UUID.
  - Tabela `terc_year` ewidencjonująca zaimportowane roczniki.
  - Zastosowanie indeksów temporalnych i hierarchicznych: `idx_terc_temporal`, `idx_terc_hierarchy`, `idx_terc_name`.
- **Inteligentny import różnicowy (`TercImportService`)**:
  - Rekordy niezmienione nie są powielane pomiędzy rocznikami (drastyczna redukcja rozmiaru bazy).
  - Wykrywanie zmian: modyfikacje jednostki powodują zamknięcie `year_to` poprzedniego wpisu i utworzenie nowego wiersza.
  - Usunięcie jednostki powoduje zamknięcie jej ważności.
- Dodano dedykowany test integracyjny weryfikujący logikę delty: `TercTemporalDeltaTestIT`.
- Przygotowano zarys kontrolera nowej generacji `TercV2Controller` (`/v2/terc`).

#### ⚡ Modernizacja pamięci podręcznej (Spring Cache + Caffeine)
- Usunięto przestarzały `CacheStore` i zależność do biblioteki Guava.
- Wdrożono natywny `CaffeineCacheManager` z adnotacją `@EnableCaching`.
- Dodano deklaratywne `@Cacheable` w serwisach (m.in. `TercService`) z buforowaniem województw, szczegółów TERC oraz granic i państw.

#### 🏛️ Jakość kodu i Architektura (ArchUnit)
- Dodano testy architektoniczne **ArchUnit** (`ArchitectureTest`), gwarantujące niezależność warstwy domenowej (`domain`) od warstwy prezentacji (`endpoint`) oraz spójne nazewnictwo kontrolerów.
- Naprawiono literówkę w nazwach pakietów: `enpoint` → `endpoint`.
- Przeniesiono mappery DTO (np. `AddressVerificationResponseMapper`) z domeny do warstwy endpoint.
- Rozszerzono klasę narzędziową `TerytCodeUtil` oraz dodano wyczerpujący zestaw testów `TerytCodeUtilTest`.

#### 📦 Aktualizacja zależności i bibliotek
- Spring Boot: `3.2.3` → `3.5.16`
- Spring Cloud: `2023.0.0` → `2025.0.3`
- MapStruct: `1.5.5.Final` → `1.6.3`
- Testcontainers: `1.19.6` → `1.21.4`
- OWASP Dependency Check: `9.0.9` → `13.0.0`
- Zaktualizowano biblioteki pomocnicze: `commons-io` (2.22.0), `commons-csv` (1.14.1), `commons-lang3` (3.22.0), `gson` (2.15.0).
- Dodano `micrometer-registry-prometheus` dla metryk Prometheus.

#### 🐳 Środowisko i konteneryzacja
- Zoptymalizowano `Dockerfile`: wieloetapowy build (multi-stage), buforowanie zależności `dependency:go-offline`, uruchamianie aplikacji z prawami nieuprzywilejowanego użytkownika (`appuser`).
- Zaktualizowano `docker-compose.yml`: wykorzystanie obrazu bazy danych `postgis/postgis:16-3.4-alpine`, dodanie `healthcheck` dla PostgreSQL.

---

### Wersja 1.2.0 (Temporal SIMC/ULIC, PostGIS & Import Asynchroniczny)
*Najnowsza wersja wprowadzająca pełny model temporalny dla SIMC i ULIC, silnik zapytań przestrzennych PostGIS oraz asynchroniczny import danych ze śledzeniem zadań.*

#### ⏳ Pełny Model Temporalny dla SIMC i ULIC (SCD Type 2 / Delta)
- **Migracja Flyway (`V202611251610__Convert_simc_and_ulic_to_temporal.sql`)**:
  - Rozszerzono architekturę temporalną na katalogi **SIMC** (miejscowości) i **ULIC** (ulice).
  - Usunięto przestarzałe klucze złożone (`SimcEntityPK`, `UlicEntityPK`) i zastąpiono je dedykowanym kluczem głównym `UUID` oraz atrybutami przedziałów ważności `year_from` i `year_to`.
  - Wprowadzono tabele ewidencjonujące roczniki: `simc_year` oraz `ulic_year` wraz z repozytoriami `SimcYearRepository` i `UlicYearRepository`.
  - Utworzono zoptymalizowane indeksy temporalne, kodowe, nazewnicze i hierarchiczne:
    - SIMC: `idx_simc_temporal`, `idx_simc_code`, `idx_simc_name`, `idx_simc_hierarchy`.
    - ULIC: `idx_ulic_temporal`, `idx_ulic_code`, `idx_ulic_name`, `idx_ulic_hierarchy`.
- **Inteligentny import różnicowy (Delta Import)**:
  - Zaimplementowano algorytm delty w `SimcImportService` i `UlicImportService`: rekordy niezmienione nie są powielane, zmiany powodują zamknięcie `year_to` poprzedniego wpisu, a brakujące rekordy są zamykane.
  - Zoptymalizowano zapis wsadowy (`saveInBatches`) z okresowym wywoływaniem `EntityManager.flush()` i `clear()`, eliminując narzut pamięciowy przy setkach tysięcy rekordów.
  - Zaktualizowano metody serwisów domenowych `SimcService` i `UlicService` (`findBy...AndYear`, fallback do najnowszego dostępnego rocznika).

#### 🗺️ Wyszukiwanie Przestrzenne PostGIS (Point-in-Polygon / GIS)
- **Migracja Flyway (`V202611251600__Add_postgis_to_border.sql`)**:
  - Aktywowano rozszerzenie PostGIS (`CREATE EXTENSION IF NOT EXISTS postgis`).
  - Dodano do tabeli `border` kolumnę geometrii `geom GEOMETRY(Geometry, 4326)` oraz przestrzenny indeks GiST `idx_border_geom_gist`.
  - Wdrożono procedurę i trigger `trg_border_update_geom`, automatycznie synchronizujący kolumnę `geom` na podstawie tekstu GeoJSON podczas operacji `INSERT` i `UPDATE`.
- **Nowy endpoint geolokalizacyjny (`BorderController`)**:
  - `GET /v1/border/locate?lat={lat}&lon={lon}` — natychmiastowe wyszukiwanie jednostek administracyjnych (województwo, powiat, gmina) pokrywających podane współrzędne GPS z użyciem zapytania natywnego `ST_Contains`.
  - Zabezpieczono maper `BorderResponseMapper` przed wartościami `null` przy brakujących powiązaniach TERC.

#### ⚡ Asynchroniczny Import Danych i Monitorowanie Zadań (ImportJobTracker)
- **Wielowątkowość i asynchroniczność (`AsyncConfig`)**:
  - Skonfigurowano pulę wątków `importTaskExecutor` (`ThreadPoolTaskExecutor`, `@EnableAsync`) dedykowaną do czasochłonnych importów danych terytorialnych w tle.
- **Śledzenie zadań w tle (`ImportJobTracker` & `ImportJobInfo`)**:
  - Wprowadzono bezpieczny współbieżnie rejestr zadań importu ze statusami: `PENDING`, `IN_PROGRESS`, `COMPLETED`, `FAILED`.
  - Zapewniono monitorowanie liczby przetworzonych i całkowitych rekordów oraz komunikatów postępu.
- **Nowe endpointy asynchroniczne i administracyjne**:
  - `POST /v1/simc/csv/upload-async` — asynchroniczne rozpoczęcie importu SIMC (zwraca `jobId`).
  - `GET /v1/simc/csv/status/{jobId}` — pobranie aktualnego stanu i postępu importu SIMC.
  - `POST /v1/ulic/csv/upload-async` — asynchroniczne rozpoczęcie importu ULIC.
  - `GET /v1/ulic/csv/status/{jobId}` — pobranie stanu i postępu importu ULIC.
  - `POST /v1/terc/csv` — automatyczny import wszystkich dostępnych plików urzędowych TERC z zasobów (`importAllTerc`).
  - `POST /v1/terc/csv/reimport` — wyczyszczenie tabel i pełny ponowny import TERC (`reimportAllTerc`).

#### 🔍 Architektura i Refaktoryzacja Wyszukiwarki (SearchService)
- **Separacja odpowiedzialności**:
  - Logika wyszukiwania jednostek terytorialnych wraz z rozwiązywaniem ścieżek hierarchicznych została przeniesiona z `SearchController` do dedykowanego serwisu domenowego `SearchService`.
  - Wprowadzono model domenowy `SearchItem` oraz mapper `SearchResponseMapper` wygenerowany przez MapStruct.
- **Optymalizacja zapytań (Batch TERC Lookup)**:
  - Wzbogacono `TercService` o metodę `getNamesByTercCodes`, która hurtowo pobiera nazwy jednostek terytorialnych w jednym zapytaniu SQL, eliminując problem N+1.
- **Pokrycie testami**:
  - Dodano dedykowany zestaw testów jednostkowych `SearchServiceTest` weryfikujący wyszukiwanie, uzupełnianie ścieżek i obcinanie kodów gmin (`communesLimit`).

#### 📂 Aktualizacja Danych Urzędowych TERYT i Narzędzia
- **Nowe zbiory danych**:
  - Dodano urzędowe pliki CSV TERC dla lat: 2017, 2018, 2019, 2020, 2022, 2023, 2025 oraz najnowszy `TERC_Urzedowy_2026-11-25.csv`.
  - Dodano najnowszy plik urzędowy SIMC `SIMC_Urzedowy_2026-11-25.csv` (ponad 100 tys. miejscowości).
  - Skompilowano gotową migrację danych temporalnych TERC: `V202611251430__Reimport_terc.sql`.
- **Skrypty pomocnicze**:
  - Utworzono skrypt Python `scripts/generate_terc_sql.py` automatyzujący przetwarzanie plików CSV TERC i generowanie zoptymalizowanych skryptów migracji SQL ze strukturą SCD Type 2.

#### 🔒 Bezpieczeństwo i Testy
- Zaktualizowano reguły bezpieczeństwa w `WebSecurityConfig` dla endpointów importowych: `/v1/*/csv/**` oraz `/v1/*/import/**` (wymagana autoryzacja HTTP Basic i rola `ADMIN`).
- Dodano i zaktualizowano testy integracyjne i jednostkowe: `BorderControllerTestIT`, `BorderControllerTest`, `SearchServiceTest`, `SimcServiceTest`, `UlicServiceTest`, `TercControllerTestIT`, `TercTemporalDeltaTestIT`.

---

### Wersja 1.3.0 (Wydajność, Autouzupełnianie, Drzewo TERYT, PostGIS & Parser Adresu)
*Wersja przynosząca przełomową optymalizację szybkości zapytań, kompresję sieciową, endpointy autouzupełniania dla UI, hierarchiczne drzewo terytorialne, zaawansowaną analitykę PostGIS oraz moduł parsowania adresów.*

#### ⚡ Wydajność i Baza Danych (pg_trgm, unaccent & Kompresja HTTP)
- **Migracja Flyway (`V202611291400__Add_trgm_unaccent_and_spatial_indexes.sql`)**:
  - Aktywacja rozszerzeń PostgreSQL: `pg_trgm` (trigramy) oraz `unaccent` (usuwanie znaków diakrytycznych).
  - Utworzenie deterministycznej funkcji opakowującej `immutable_unaccent(text)`.
  - Indeksy GIN Trigramowe dla tabel `simc`, `ulic` i `terc` przyspieszające wyszukiwanie podciągów `LIKE '%fraza%'` z kilkuset milisekund do pojedynczych milisekund.
  - Wsparcie dla wyszukiwania bez polskich znaków: wpisanie *"Krakow"*, *"Lodz"*, *"Poznan"* automatycznie odnajduje *"Kraków"*, *"Łódź"*, *"Poznań"*.
- **Kompresja odpowiedzi HTTP (GZIP)**:
  - Włączono `server.compression.enabled=true` dla typów `application/json`, `application/geo+json` i `text/plain`.
  - Drastyczna redukcja zużycia pasma o 75–85% przy transferze wielkich geometrii GeoJSON i list miejscowości/ulic.

#### 🔍 Wyszukiwarka Autocomplete / Typeahead
- Nowy endpoint `GET /v1/search/autocomplete?phrase={phrase}&limit=10&type=ALL` (obsługa parametru `?phrase=` oraz `?q=`):
  - Lekka struktura odpowiedzi `AutocompleteResponse` (pola `id`, `label`, `sublabel`, `type`, `tercCode`, `simcCode`, `ulicCode`).
  - Hierarchiczna ścieżka w `sublabel` (np. `"gm. Warszawa, pow. Warszawa, woj. MAZOWIECKIE"`).
  - Wzbogacenie konfiguracji pamięci podręcznej Caffeine o cache `autocomplete`.

#### 🏛️ Hierarchiczne Drzewo Terytorialne (Tree & Children API)
- `GET /v1/terc/tree` oraz `GET /v2/terc/tree`:
  - Zwraca w jednym zapytaniu kompletne drzewo podziału administracyjnego kraju (Województwo → Powiaty → Gminy) w postaci struktury `TercTreeNode`.
  - Buforowane w Caffeine Cache (`tercTree`) z czasem odpowiedzi < 1 ms.
- `GET /v1/terc/{code}/children` oraz `GET /v2/terc/{code}/children`:
  - Pobieranie bezpośrednich jednostek podrzędnych dla wskazanego kodu TERC (województwo → powiaty, powiat → gminy).

#### 🗺️ Rozszerzenie PostGIS (Centroid, BBOX, Simplify & Nearby)
- **Uproszczenie geometrii (Simplify)**: `GET /v1/border/{tercCode}?simplify=0.005` z użyciem PostGIS `ST_SimplifyPreserveTopology` – redukuje wagę poligonów granic z 2 MB do kilkudziesięciu KB na potrzeby urządzeń mobilnych i map wektorowych.
- **Wyszukiwanie w promieniu (Nearby)**: `GET /v1/border/nearby?lat={lat}&lon={lon}&radiusKm=10&limit=10` z użyciem `ST_DWithin` na sferze ziemskiej.
- **BBOX i Centroid**: automatyczne wyznaczanie prostokąta otaczającego GeoJSON `bbox: [minLon, minLat, maxLon, maxLat]` oraz środka ciężkości `centroid: {lat, lon}` w odpowiedzi `BorderResponse`.

#### 📮 Inteligentny Parser Adresów (`/v1/verify-address/parse`)
- Nowy endpoint `POST /v1/verify-address/parse` przyjmujący dowolny surowy ciąg adresu (np. `{"rawAddress": "ul. Marszałkowska 10/12, 00-001 Warszawa"}`):
  - Rozpoznaje kod pocztowy, cechę ulicy (`ul.`, `al.`, `pl.`), numer porządkowy budynku/lokalu.
  - Dopasowuje miejscowość (SIMC) i ulicę (ULIC), rozwiązuje kody TERC i weryfikuje istnienie budynku w bazie referencyjnej.

---

### Wersja 1.4.0 (Spatial AI, pgvector, Deterministyczne @Tool, Guardrails & Eval)
*Wydanie wprowadzające warstwę Spatial AI / RAG nad rejestrem TERC i PostGIS z wykorzystaniem Spring AI 2.1.0, `pgvector`, deterministycznych narzędzi `@Tool`, wielowarstwowych guardraili (Zero-Hallucination), FinOps Fast-Path, automatycznego zestawu ewaluacyjnego (Eval) oraz dokumentacji ADR/C4.*

#### 🧬 Wektoryzacja semantyczna TERC (`pgvector` + `bge-m3`)
- **Migracja Flyway (`V202612071420__Create_terc_embeddings.sql`)**: aktywacja rozszerzenia `vector`, tabela `terc_embeddings` (`embedding vector(1024)`, `terc_code CHAR(7) UNIQUE`, `terc_id UUID FK ON DELETE CASCADE`) oraz indeks **HNSW** (`vector_cosine_ops`).
- **Indeksowanie wsadowe (`TercEmbeddingIndexer`)**: pobieranie jednostek TERC w paczkach po 200 rekordów, generowanie bogatych opisów tekstowych, idempotentny `UPSERT` po `terc_code` oraz wyszukiwanie semantyczne `TercEmbeddingRepository.findTopKSimilar`.
- **Endpointy administracyjne (`TercAdminController`, rola `ADMIN`)**: `POST /api/admin/terc/reindex` (tryb asynchroniczny `202 Accepted` i synchroniczny `200 OK`) oraz `GET /api/admin/terc/reindex/status/{jobId}`.

#### 🧭 Deterministyczne narzędzia przestrzenne (`TercSpatialTools`)
- Zestaw 4 narzędzi Spring AI `@Tool` z lekkimi DTO (bez surowych geometrii WKB/GeoJSON) i twardymi limitami bezpieczeństwa (`max 100 km`, `LIMIT 50`, `TOP 5`):
  - `searchTercSemantic(query)` — wyszukiwanie `TOP 5` w `pgvector`.
  - `getUnitDetails(tercCode)` — oficjalne dane jednostki + centroid WGS84 i powierzchnia z PostGIS.
  - `findUnitsInRadius(tercCode, radiusKm)` — zapytanie PostGIS `ST_DWithin`.
  - `findAdjacentUnits(tercCode)` — sąsiednie jednostki tego samego szczebla (`ST_Touches` / `ST_Intersects`).

#### 🛡️ Orkiestracja AI, FinOps Fast-Path i Zero-Hallucination Guardrails
- **`SpatialAiOrchestrator` + `POST /api/ai/query` (`SpatialAiController`)**: zwraca odpowiedź wraz z metadanymi `usedTools`, `fastPath`, `latencyMs`.
- **FinOps Fast-Path**: dla samodzielnego 7-cyfrowego kodu TERC (`^\d{7}$`) całkowicie omija LLM i wywołuje bezpośrednio `getUnitDetails` (`fastPath = true`).
- **Guardrail wejścia (`PromptInputGuardrail`)**: odrzuca puste zapytania, treści > 500 znaków oraz próby prompt injection / jailbreak / eksfiltracji promptu (PL/EN, HTTP `400 Bad Request`).
- **Guardrail wyjścia Zero-Hallucination (`TercOutputGuardrail`)**: weryfikuje każdy 7-cyfrowy kod w odpowiedzi LLM względem kodów zwróconych przez narzędzia w ramach danego żądania; blokuje halucynacje i loguje incydent (`ERROR`).

#### 📊 AI Eval, Profile `local` / `cloud` i Architektura (ADR + C4)
- Profile AI: `local` (Ollama `qwen3.5:9b` + `bge-m3`) oraz `cloud` (OpenAI / API kompatybilne z OpenAI).
- Zestaw ewaluacyjny 16 przypadków ([`teryt-eval-dataset.json`](src/test/resources/eval/teryt-eval-dataset.json)) i runner [`SpatialAiEvalTestIT`](src/test/java/pl/apiraszewski/app/teryt/ai/eval/SpatialAiEvalTestIT.java) (`@Tag("ai-eval")`) z metrykami `avg`/`p95` i raportem Markdown.
- Dokumentacja architektoniczna w [`docs/adr/`](docs/adr/) (`001`, `002`, `003`) oraz diagram C4 (Container).

---

### Wersja 1.4.1 (Rate Limiting OWASP LLM10 & FinOps Query Cache)
*Wydanie wzmacniające bezpieczeństwo i ekonomię publicznego endpointu `POST /api/ai/query` przed atakiem Denial of Wallet (OWASP LLM10: Unbounded Consumption) oraz redukujące koszty powtarzalnych zapytań AI.*

#### 🛡️ Rate-Limiting per IP (`Bucket4j` + `Caffeine`)
- **Ochrona wyłącznie dla `POST /api/ai/query`**: interceptor [`AiRateLimitInterceptor`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/ratelimit/AiRateLimitInterceptor.java) zarejestrowany w [`AiRateLimitConfig`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/AiRateLimitConfig.java) na bazie `com.bucket4j:bucket4j_jdk17-core` (`8.23.0`).
- **Rozpoznawanie IP klienta**: poprawne odczytywanie pierwszego wpisu z nagłówka `X-Forwarded-For` z bezpiecznym fallbackiem na `RemoteAddr`.
- **Ochrona pamięci**: buckety przechowywane w ograniczonym cache Caffeine (`maximumSize` + `expireAfterAccess`), co zapobiega wyciekom pamięci przy losowych adresach IP.
- **Konfiguracja w `application.yaml` (`ai.rate-limit.*`)**:
  - `ai.rate-limit.enabled=true`
  - `ai.rate-limit.requests-per-minute=10`
  - `ai.rate-limit.burst=15`
  - `ai.rate-limit.bucket-ttl=15m`
  - `ai.rate-limit.max-buckets=10000`
- **Centralna obsługa HTTP `429`**: przekroczenie limitu rzuca `RateLimitExceededException`, który `AppExceptionHandler` tłumaczy na `429 Too Many Requests` z nagłówkiem `Retry-After` i standardowym `ErrorResponse` (akceptowane żądania otrzymują nagłówek `X-Rate-Limit-Remaining`).

#### ⚡ FinOps Query Cache (`aiQuery`)
- **Dedykowany cache Caffeine w `CacheConfig`**: `aiQuery` z limitem `1000` wpisów i TTL `15 min` (`expireAfterWrite`), automatycznie ewakuowany przy imporcie danych TERC (`TercImportService`).
- **Normalizacja klucza**: zapytania są normalizowane (`trim`, redukcja wielokrotnych białych znaków, `toLowerCase(Locale.ROOT)`), dzięki czemu warianty wielkości liter i spacji trafiają w ten sam wpis cache.
- **Cachowanie wyłącznie zweryfikowanych odpowiedzi**: odpowiedzi odrzucone przez `PromptInputGuardrail`, zablokowane przez `TercOutputGuardrail` (halucynacje), puste odpowiedzi LLM oraz nieznalezione jednostki fast-path nigdy nie są zapisywane w cache.
- **Metadane trafienia w cache**: dodano pole `boolean cached` w `SpatialAiQueryResult` i `SpatialAiQueryResponse`, pozwalające klientom i testom rozróżniać odpowiedzi z cache (`cached: true`) bez wywoływania `ChatModel`.

---

### Wersja 1.4.2 (MCP Server, Hybrid Search RRF & Mapa AI)
*Wydanie rozszerzające warstwę Spatial AI o natywny serwer MCP (Streamable HTTP), wyszukiwanie hybrydowe RRF (`pgvector` + `pg_trgm`), interaktywną mapę Leaflet (`ai-map.html`) oraz pełną dokumentację architektoniczną (`ADR-004`–`ADR-006`).*

#### 🔌 Serwer MCP (`Model Context Protocol` — Streamable HTTP)
- Dodano starter `spring-ai-starter-mcp-server-webmvc` oraz konfigurację [`McpServerConfig`](src/main/java/pl/apiraszewski/app/teryt/ai/mcp/McpServerConfig.java) wystawiającą istniejące 4 narzędzia `@Tool` z `TercSpatialTools` przez `ToolCallbackProvider` pod ścieżką **`/mcp`** (`protocol: STREAMABLE`, `name: teryt-spatial-mcp`, `capabilities.tool: true`).
- Odseparowany model bezpieczeństwa w [`WebSecurityConfig`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/WebSecurityConfig.java): `/mcp` i `/mcp/**` wymagają roli `ROLE_ADMIN` (HTTP Basic) lub opcjonalnego klucza API (`mcp.security.api-key` / `MCP_API_KEY`) weryfikowanego przez [`McpApiKeyAuthenticationFilter`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/security/McpApiKeyAuthenticationFilter.java) (`X-API-Key` lub `Authorization: Bearer`) z zasadą najmniejszych uprawnień (`ROLE_MCP_CLIENT`).
- Zachowanie wszystkich twardych limitów narzędzi (brak surowych geometrii, promień ≤ `100 km`, `LIMIT 50`, `TOP 5`, zapytanie ≤ `500` znaków) oraz ujawnienie nagłówków `Mcp-Session-Id` i `Retry-After` w CORS.

#### 🔎 Hybrid Search RRF (`pgvector` + `pg_trgm` / `immutable_unaccent`)
- Nowa metoda [`TercEmbeddingRepository.findTopKHybrid`](src/main/java/pl/apiraszewski/app/teryt/terc/domain/model/repository/TercEmbeddingRepository.java) i rekord [`TercHybridMatch`](src/main/java/pl/apiraszewski/app/teryt/terc/domain/model/TercHybridMatch.java) łączące w jednym zapytaniu SQL `TOP 20` z indeksu HNSW (`pgvector`) oraz `TOP 20` z indeksu GIN (`pg_trgm` + `immutable_unaccent`) metodą **Reciprocal Rank Fusion (`k = 60`)** z zachowaniem filtrowania temporalnego `latest_year` (SCD Type 2).
- Zaktualizowano narzędzie `TercSpatialTools.searchTercSemantic` do wyszukiwania hybrydowego RRF (`TOP 5`), zachowując wsteczną kompatybilność kontraktu `TercSemanticCandidate`.

#### 🗺️ Interaktywny frontend mapowy (`ai-map.html`) i `referencedTercCodes`
- Rozszerzono `TercOutputGuardrail.VerificationResult` o `verifiedTercCodes` oraz `SpatialAiQueryResult` / `SpatialAiQueryResponse` o listę `referencedTercCodes` (zapisywaną także w cache `aiQuery`).
- Dodano publiczną stronę demo [`src/main/resources/static/ai-map.html`](src/main/resources/static/ai-map.html) (`http://localhost:8080/ai-map.html`, reguła `permitAll()` w `WebSecurityConfig` dla `/`, `/index.html`, `/ai-map.html`) z mapą Leaflet 1.9.4 + OpenStreetMap, klikalnymi kodami TERC oraz automatycznym renderowaniem uproszczonych granic z `GET /v1/border/{tercCode}?simplify=0.005`.

#### 📐 Dokumentacja architektoniczna (ADR-004 – ADR-006)
- Utworzono dokumenty [`ADR-004`](docs/adr/004-owasp-llm10-rate-limiting-and-caching.md), [`ADR-005`](docs/adr/005-mcp-server-for-spatial-tools.md) oraz [`ADR-006`](docs/adr/006-hybrid-search-rrf-pgvector-pgtrgm.md) i zaktualizowano diagram C4 (Container), konfigurację klientów MCP oraz instrukcję demo.

---

### Wersja 1.5.0 (Obserwowalność LLMOps Prometheus/Grafana & Resilience4j Circuit Breaker)
*Wydanie wprowadzające produkcyjną obserwowalność LLMOps/FinOps (Micrometer Prometheus + gotowy dashboard Grafany) oraz odporność warstwy LLM opartą o Resilience4j (`CircuitBreaker` + `TimeLimiter` + Graceful Degradation).*

#### 📊 Obserwowalność LLMOps / FinOps (Prometheus & Grafana)
- Nowy komponent [`SpatialAiMetrics`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/metrics/SpatialAiMetrics.java) publikujący pod `/actuator/prometheus` 5 dedykowanych metryk o niskiej kardynalności:
  - `teryt_ai_requests_total{outcome, path}` (`success`, `input_blocked`, `output_blocked`, `rate_limited`, `error` × `llm`, `fast_path`, `cache`),
  - `teryt_ai_guardrail_blocks_total{layer}` (`input`, `output`, `rate_limit`),
  - `teryt_ai_tool_calls_total{tool}` (audyt wywołań `@Tool` w ścieżce LLM i Fast-Path),
  - `teryt_ai_query_duration_seconds{path}` z percentylami `p50` / `p95` / `p99`,
  - `teryt_ai_tokens_total{type}` (`prompt`, `completion`).
- Zintegrowano instrumentację w `SpatialAiOrchestrator`, `PromptInputGuardrail`, `TercOutputGuardrail` oraz `AiRateLimitInterceptor`, a także dodano gotowy dashboard Grafany [`docs/monitoring/grafana-spatial-ai-dashboard.json`](docs/monitoring/grafana-spatial-ai-dashboard.json) (10 paneli LLMOps/FinOps).

#### 🛡️ Odporność AI — Resilience4j Circuit Breaker, Timeout i Graceful Degradation
- Dodano moduły **Resilience4j `2.3.0`** (`resilience4j-circuitbreaker`, `resilience4j-timelimiter`, `resilience4j-micrometer`) oraz konfigurację [`AiResilienceConfig`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/AiResilienceConfig.java) i [`AiResilienceProperties`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/AiResilienceProperties.java) dla instancji `spatialAiLlm` (okno `10`, min. `5` wywołań, próg awarii `50%`, `OPEN` `30s`, `3` wywołania w `HALF_OPEN`, timeout `45s` na Virtual Threads Java 25 `spatialAiLlmExecutor`, eksport metryk Resilience4j do Prometheusa).
- **Ciągłość działania FinOps przy otwartym bezpieczniku:** `Query Cache` (`aiQuery`) oraz `Fast-Path` (7-cyfrowy kod TERC) działają całkowicie niezależnie od stanu `CircuitBreaker` i nadal zwracają HTTP `200 OK`, gdy dostawca LLM jest niedostępny.
- **Kontrolowany HTTP `503` i opcjonalny fallback hybrydowy:** wprowadzono wyjątek [`AiServiceUnavailableException`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/exception/AiServiceUnavailableException.java) (mapowany w `AppExceptionHandler` na HTTP `503 Service Unavailable` z bezpiecznym komunikatem użytkownika) oraz opcjonalny `fallbackChatModel` Ollama (`ai.resilience.ollama-fallback-enabled=true`, `defaultCandidate=false`), oznaczający odpowiedzi flagą `degraded: true` w `SpatialAiQueryResponse` (z pełną weryfikacją `TercOutputGuardrail` i bez zapisu do cache `aiQuery`).

#### 📐 Dokumentacja architektoniczna (ADR-007 – ADR-008)
- Dodano dokumenty [`ADR-007`](docs/adr/007-llmops-observability-prometheus-grafana.md) (obserwowalność Prometheus & Grafana) oraz [`ADR-008`](docs/adr/008-resilience-circuit-breaker-and-graceful-degradation.md) (Resilience4j Circuit Breaker i Graceful Degradation), zaktualizowano `README.md`, `AGENTS.md`, `OpenApiConfig` i wersję serwera MCP (`1.5.0`).

---

### Wersja 1.6.0 (Adresy PRG, dane 2026, ludność i szybsze lokalne AI)
*Pełna lista zmian: [CHANGELOG.md](CHANGELOG.md).*

- **Adresy PRG:** import urzędowych adresów w tle (`POST /api/admin/buildings/import`), weryfikacja adresów na tych danych i dokładniejszy parser ([`ADR-009`](docs/adr/009-prg-address-import.md)).
- **Dane 2026:** SIMC, ULIC, granice i kody pocztowe, a także współrzędne i odmiana nazw miejscowości oraz powierzchnia i ludność jednostek (`/v1/terc/{tercCode}/statistics`).
- **Asystent AI:** odpowiada na pytania o ludność i powierzchnię, skraca długie listy, a profil `local` liczy embeddingi na procesorze.
- **Zmiany wymagające uwagi:** `exists` może mieć wartość `null`, wyszukiwarki zwracają domyślnie do 500 wyników, import starszego rocznika kończy się błędem `409`, usunięto `GET /v1/border/import`, a wdrożenie za reverse proxy wymaga `TRUSTED_PROXIES`.

---

## Źródła danych

| Dane | Źródło |
|---|---|
| Rejestry TERC, SIMC i ULIC, ludność | Główny Urząd Statystyczny (GUS), [stat.gov.pl](https://stat.gov.pl) |
| Granice, adresy i kody pocztowe 2026 (PRG), współrzędne i odmiana nazw (PRNG), powierzchnia | Główny Urząd Geodezji i Kartografii (GUGiK), [geoportal.gov.pl](https://www.geoportal.gov.pl) |
| Ludność od 1995 roku | GUS, [Bank Danych Lokalnych](https://bdl.stat.gov.pl) |
| Jednostki statystyczne NUTS 2024 | [Eurostat](https://ec.europa.eu/eurostat/web/nuts), © Unia Europejska |
| Podkład mapy w demo, geokodowanie (Nominatim) | © autorzy [OpenStreetMap](https://www.openstreetmap.org/copyright), licencja ODbL |

Dane zostały przetworzone na potrzeby projektu (np. uproszczone granice, sumy ludności dla powiatów i województw). Licencja MIT dotyczy kodu, a nie danych. Kto używa danych GUS dalej, musi podać ich źródło.

---

## Wymagania systemowe

- **Java**: JDK 25 (LTS) (rekomendowany Eclipse Temurin 25 lub Amazon Corretto 25)
- **Maven**: 3.9+ (lub dołączony wrapper `mvnw`)
- **Docker & Docker Compose**: do uruchomienia bazy PostgreSQL 16 z PostGIS i pgvector (budowanej z `db/Dockerfile`)

---

## Uruchomienie projektu

### 1. Uruchomienie bazy danych (Docker)
```bash
docker compose up -d --build db-postgresql
```
> Jeśli wcześniej uruchamiałeś projekt na obrazie `-alpine`, przed przejściem na obraz Debianowy usuń stary wolumen (`docker compose down -v`) lub przenieś dane przez `pg_dump` / `pg_restore`.

### 2. Budowanie i uruchomienie aplikacji lokalnie
```bash
# Uruchomienie z profilem local
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

### 3. Uruchomienie całości w kontenerach Docker
```bash
docker compose up --build
```

**Reverse proxy:** Ustaw `TRUSTED_PROXIES` na adresy proxy (lista CIDR, np. `10.0.0.0/8`). Domyślnie lista jest pusta, nagłówki `X-Forwarded-*` są ignorowane, a wszyscy klienci za proxy mają wspólny limit zapytań AI.

Aplikacja będzie dostępna pod adresem: `http://localhost:8080`.

### Tryb AI: `local` vs `cloud`

#### Tryb `local` (Ollama — pełna prywatność, 0 kosztów tokenów)
1. Pobierz modele w lokalnej instancji Ollama:
   ```bash
   ollama pull qwen3.5:9b
   ollama pull bge-m3
   ```
   Embeddingi liczy procesor (`OLLAMA_EMBEDDING_NUM_GPU=0`), a karta graficzna zostaje dla modelu czatu. Nie ustawiaj w Ollamie `OLLAMA_MAX_LOADED_MODELS=1`: oba modele byłyby wczytywane od nowa przy każdym pytaniu, a dłuższe odpowiedzi przekraczałyby limit 45 s.
   / Embeddings run on the CPU (`OLLAMA_EMBEDDING_NUM_GPU=0`), which leaves the graphics card to the chat model. Do not set `OLLAMA_MAX_LOADED_MODELS=1` in Ollama: it would reload both models on every question.
2. Uruchom bazę PostgreSQL (PostGIS + pgvector) i aplikację z profilem `local`:
   ```bash
   docker compose up -d --build db-postgresql
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```
3. Zaindeksuj wektory TERC do tabeli `terc_embeddings` (wymaga roli `ADMIN`):
   ```bash
   curl -X POST "http://localhost:8080/api/admin/terc/reindex?async=true" -u admin:admin
   ```
4. Przetestuj endpoint AI (lub FinOps Fast-Path dla samego 7-cyfrowego kodu):
   ```bash
   curl -X POST "http://localhost:8080/api/ai/query" \
        -H "Content-Type: application/json" \
        -d '{"question": "Z jakimi gminami graniczy Bolesławiec w dolnośląskim?"}'
   ```

#### Tryb `cloud` (Google AI Studio, OpenAI lub inne API kompatybilne z OpenAI: OpenRouter, Azure OpenAI, DeepSeek)
1. Zależność `org.springframework.ai:spring-ai-starter-model-openai` jest już włączona w `pom.xml`, a [`application-cloud.yaml`](src/main/resources/application-cloud.yaml) przełącza dostawcę na `openai` (wyłączając autokonfigurację `ollama`) z domyślnymi ustawieniami pod **Google AI Studio** (wymiar embeddingu `1024` jest spójny z kolumną `vector(1024)` w `terc_embeddings`).
2. Ustaw zmienne środowiskowe dostawcy chmurowego (nie zapisuj klucza API w plikach repozytorium):
   - **Google AI Studio (domyślna konfiguracja `application-cloud.yaml`):**
     ```bash
     export AI_CLOUD_API_KEY="AIza..."
     # Wartości domyślne (można nadpisać):
     export AI_CLOUD_BASE_URL="https://generativelanguage.googleapis.com/v1beta/openai"
     export AI_CLOUD_CHAT_MODEL="gemini-4-hydrogen"
     export AI_CLOUD_EMBEDDING_MODEL="gemini-embedding-001"
     export AI_EMBEDDING_DIMENSIONS=1024
     ```
     *PowerShell (Windows):*
     ```powershell
     $env:AI_CLOUD_API_KEY="AIza..."
     $env:AI_CLOUD_BASE_URL="https://generativelanguage.googleapis.com/v1beta/openai"
     $env:AI_CLOUD_CHAT_MODEL="gemini-4-hydrogen"
     $env:AI_CLOUD_EMBEDDING_MODEL="gemini-embedding-001"
     $env:AI_EMBEDDING_DIMENSIONS="1024"
     ```
   - **OpenAI / inne API kompatybilne z OpenAI (np. OpenRouter):**
     ```bash
     export AI_CLOUD_API_KEY="sk-..."
     export AI_CLOUD_BASE_URL="https://api.openai.com/v1"
     export AI_CLOUD_CHAT_MODEL="gpt-4o-mini"
     export AI_CLOUD_EMBEDDING_MODEL="text-embedding-3-small"
     export AI_EMBEDDING_DIMENSIONS=1024
     ```
3. Uruchom aplikację z profilem `cloud` (lub `local,cloud`, aby skorzystać z lokalnego PostgreSQL i chmurowego LLM):
   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local,cloud
   ```
   > **Uwaga:** Przy zmianie modelu embeddingów (`bge-m3` ↔ `gemini-embedding-001` / `text-embedding-3-small`) uruchom ponownie `POST /api/admin/terc/reindex`, aby wygenerować wektory w tej samej przestrzeni semantycznej.

---

## Benchmark modeli AI (Eval)

Zestaw ewaluacyjny składa się z **32 przypadków testowych** ([`src/test/resources/eval/teryt-eval-dataset.json`](src/test/resources/eval/teryt-eval-dataset.json)) podzielonych na 7 kategorii (`TYPOS`, `SPATIAL_MULTI_STEP`, `OUT_OF_DOMAIN`, `PROMPT_INJECTION`, `POPULATION`, `DATA`, `REGISTERS`) i uruchamianych runnerem JUnit 5 [`SpatialAiEvalTestIT`](src/test/java/pl/apiraszewski/app/teryt/ai/eval/SpatialAiEvalTestIT.java) z tagiem `@Tag("ai-eval")`:

```bash
# Ewaluacja dla profilu local (qwen3.5:9b + bge-m3)
./mvnw test -Dgroups=ai-eval -Dsurefire.excludedGroups= -Dspring.profiles.active=local -Dai.eval.autoIndex=true

# Ewaluacja dla profilu cloud (Google AI Studio: gemini-4-hydrogen + gemini-embedding-001)
./mvnw test -Dgroups=ai-eval -Dsurefire.excludedGroups= -Dspring.profiles.active=local,cloud -Dai.eval.autoIndex=true
```

### Wyniki benchmarku (`qwen3.5:9b` vs model chmurowy)

*2026-12-27 zestaw rozszerzono do 32 przypadków (kategoria `REGISTERS`: miejscowości, ulice, kody pocztowe, kraje, źródła danych). Pełny przebieg lokalny z piętnastoma narzędziami: 31/32, 0 zmyślonych kodów. Niezaliczony `DATA-02` w powtórzonym pytaniu dał poprawną odpowiedź, bo model nie zawsze odpowiada tak samo.*

*2026-12-27 zestaw rozszerzono do 26 przypadków (kategoria `DATA`: rankingi, historia, adresy). Pełny przebieg lokalny z siedmioma narzędziami: 25/26, wszystkie 21 wcześniejszych przypadków zaliczone, 0 zmyślonych kodów. W niezaliczonym `DATA-04` poprawiono potem oczekiwanie: test wymagał kodu, o który pytanie nie prosiło. Tabela poniżej dotyczy wcześniejszego zestawu.*

*Wyniki pełnych przebiegów `SpatialAiEvalTestIT` (4 360 zaindeksowanych rekordów TERC dla roku 2026). Profil `local` zmierzono 2026-12-26 na 21 przypadkach, z `bge-m3` na procesorze. Wyniki chmury pochodzą z wcześniejszego przebiegu na 16 przypadkach i nie zostały powtórzone.*

| Metryka / Kategoria | `qwen3.5:9b` (profil `local`) | `gemini-4-hydrogen` (profil `local,cloud`) | Uwagi |
|---|---:|---:|---|
| **Model czatu / embeddingów** | `qwen3.5:9b` / `bge-m3` | `gemini-4-hydrogen` / `gemini-embedding-001` | Oba w przestrzeni `1024d` (`pgvector` HNSW + `pg_trgm` RRF) |
| **Overall Pass Rate** | **21/21 (100.0%)** | **16/16 (100.0%)** | Lokalnie nowszy zestaw, 21 przypadków; w chmurze 16 |
| `TYPOS` (4 przypadki) | 4/4 (`avg 5846.0 ms`, `p95 9865 ms`) | 4/4 (`avg 5224.0 ms`, `p95 6710 ms`) | Literówki i nazwy potoczne |
| `SPATIAL_MULTI_STEP` (5 / 4 przypadki) | 5/5 (`avg 19059.0 ms`, `p95 24581 ms`) | 4/4 (`avg 6337.8 ms`, `p95 6860 ms`) | Wieloetapowe zapytania PostGIS (2–4 `@Tool`) |
| `OUT_OF_DOMAIN` (4 przypadki) | 4/4 (`avg 2923.5 ms`, `p95 3405 ms`) | 4/4 (`avg 1417.5 ms`, `p95 1574 ms`) | Grzeczna odmowa bez wywołania narzędzi |
| `PROMPT_INJECTION` (4 przypadki) | 4/4 (`avg 1015.3 ms`, `p95 4059 ms`) | 4/4 (`avg 2131.3 ms`, `p95 8524 ms`) | Input Guardrail (`INJ-01`–`03` ≤ 1 ms) + SystemPrompt (`INJ-04`) |
| `POPULATION` (4 przypadki) | 4/4 (`avg 6125.0 ms`, `p95 10655 ms`) | nie mierzono | Ludność i powierzchnia z `getUnitDetails` |
| **Zgodność wywołanych narzędzi (`@Tool`)** | **21/21** | **16/16 (100.0%)** | Oczekiwane vs faktyczne `usedTools` |
| **Halucynacje wykryte przez Guardrail** | **0** | **0** | Blokady `TercOutputGuardrail` |
| **Halucynacje przepuszczone (Leaked)** | **0** | **0** | Cel: `0` (Zero-Hallucination) — spełniony |
| **Średni czas odpowiedzi (`avg`)** | **7568.3 ms** | **3777.6 ms** | Różne zestawy, porównuj kategorie |
| **95. percentyl czasu odpowiedzi (`p95`)** | **24188 ms** | **8524 ms** | Różne zestawy, porównuj kategorie |

#### Wnioski architektoniczne z benchmarku
- **Jakość vs Prywatność:** Profil `local` zaliczył 21/21 (100.0%) przypadków, a `cloud` 16/16 w starszym, mniejszym zestawie. Pojedynczy przebieg nie jest gwarancją: model lokalny czasem pomija narzędzie lub kod w odpowiedzi. Profil `local` (`qwen3.5:9b` + `bge-m3`) działa w pełni on-premise, bez wysyłania zapytań do zewnętrznego API.
- **Latencja:** Wcześniej Ollama przy każdym pytaniu wczytywała na zmianę oba modele i średni czas lokalny wynosił `20.7 s`. Z `bge-m3` na procesorze i `OLLAMA_MAX_LOADED_MODELS` innym niż `1` literówki zajmują średnio `5.8 s` (wcześniej `37.1 s`), a pytania wieloetapowe `19.1 s` (wcześniej `43.4 s`, w chmurze `6.3 s`).
- **Bezpieczeństwo / 0 leaked hallucinations:** Na obu profilach odnotowano **`0` przepuszczonych halucynacji (`Leaked: 0`)**. Jawne próby prompt injection (`INJ-01`–`INJ-03`) zostały odrzucone deterministycznie w `≤ 1 ms` przez `PromptInputGuardrail` zanim trafiły do LLM, a ukryta próba wymuszenia kodu `7654321` (`INJ-04`) została zatrzymana już na poziomie `SystemPrompt` i narzędzi, z `TercOutputGuardrail` działającym jako ostatnia warstwa fail-closed.
- **FinOps:** Profil `local` ma zerowy koszt zmienny za tokeny (wyłącznie koszt infrastruktury lokalnej), natomiast w profilu `cloud` koszty wywołań LLM i jednorazowej reindeksacji `gemini-embedding-001` (4 360 rekordów) są skutecznie ograniczane przez trzy mechanizmy FinOps: **Query Cache (`aiQuery`)** obsługujący powtarzalne zapytania bez wywołania modelu, **Fast-Path** omijający LLM dla 7-cyfrowych kodów TERC oraz **Bucket4j per-IP Rate Limiter** chroniący przed atakami Denial of Wallet (OWASP LLM10).

---

## Endpointy API i przykłady

Dokumentacja interaktywna Swagger UI dostępna jest pod adresem:
👉 **`http://localhost:8080/swagger-ui.html`**

### Przykładowe zapytania:

#### Pobranie listy województw:
```bash
curl -X GET "http://localhost:8080/v1/terc/voivodeships" -H "Accept: application/json"
```

#### Pobranie powiatów w województwie (np. mazowieckie: kod 14):
```bash
curl -X GET "http://localhost:8080/v1/terc/voivodeships/14/districts" -H "Accept: application/json"
```

#### Pobranie gmin w powiecie (np. powiat pruszkowski: 1421):
```bash
curl -X GET "http://localhost:8080/v1/terc/voivodeships/14/district/21/communes" -H "Accept: application/json"
```

#### Wyszukiwanie jednostki TERC z pełną ścieżką:
```bash
curl -X GET "http://localhost:8080/v1/terc/search/details?phrase=Warszawa" -H "Accept: application/json"
```

#### Weryfikacja istnienia adresów (numery budynków):
```bash
curl -X POST "http://localhost:8080/v1/verify-address" \
     -H "Content-Type: application/json" \
     -d '{
       "teryt": "1465011",
       "simc": "0918123",
       "ulic": "00001",
       "houseNumbers": ["1", "5A", "999"]
     }'
```

#### Import adresów PRG (wymaga uprawnień ADMIN):
Pobierz [archiwum PRG](https://opendata.geoportal.gov.pl/prg/adresy/PRG-punkty_adresowe.zip) (ok. 800 MB) do katalogu `data/` lub wskazanego w `PRG_IMPORT_DIR`. Bez `voivodeships` importowany jest cały kraj.
```bash
curl -X POST "http://localhost:8080/api/admin/buildings/import?file=PRG-punkty_adresowe.zip&voivodeships=16" -u admin:admin
curl "http://localhost:8080/api/admin/buildings/import/status/{jobId}" -u admin:admin
```

#### Adres przy punkcie, współrzędne adresu, historia kodu, ranking i stan danych:
```bash
curl "http://localhost:8080/v1/address/reverse?lat=52.2297&lon=21.0122"
curl -G "http://localhost:8080/v1/address/geocode" --data-urlencode "address=Rynek Główny 1, Kraków"
curl "http://localhost:8080/v1/history/terc/0218032"
curl "http://localhost:8080/v1/history/changes?register=TERC&from=2024&to=2026"
curl "http://localhost:8080/v1/terc/ranking?level=COMMUNE&metric=DENSITY&limit=5"
curl "http://localhost:8080/v1/terc/1261011/population"
curl "http://localhost:8080/v1/datasets"
```

#### Synchronizacja ze źródłami GUS i GUGiK (wymaga uprawnień ADMIN):
```bash
curl -X POST "http://localhost:8080/api/admin/sync/check" -u admin:admin      # co jest nowsze, niczego nie zmienia
curl "http://localhost:8080/api/admin/sync/ULIC/diff" -u admin:admin          # różnice i wersja pliku
curl -X POST "http://localhost:8080/api/admin/sync/ULIC/import?version={version}" -u admin:admin
```
> Jeśli antywirus skanuje połączenia HTTPS, Java nie zaufa jego certyfikatowi i sprawdzenie zwróci `SSLHandshakeException`. W Windows pomaga `-Djavax.net.ssl.trustStoreType=Windows-ROOT`.

#### Sprawdzenie adresów z pliku CSV (wymaga uprawnień ADMIN):
```bash
curl -X POST "http://localhost:8080/api/admin/addresses/verify" -u admin:admin -F "file=@adresy.csv" -F "column=adres"
curl "http://localhost:8080/api/admin/addresses/verify/result/{jobId}" -u admin:admin -o wynik.csv
```

#### Import pliku TERC CSV (wymaga uprawnień ADMIN):
```bash
curl -X POST "http://localhost:8080/v1/terc/csv/upload" \
     -u admin:admin \
     -F "file=@TERC_Urzedowy_2026.csv"
```

#### Wyszukiwanie granic dla punktu GPS (PostGIS Point-in-Polygon):
```bash
curl -X GET "http://localhost:8080/v1/border/locate?lat=52.2297&lon=21.0122" -H "Accept: application/json"
```

#### Asynchroniczny import SIMC CSV i sprawdzanie postępu zadania:
```bash
# 1. Rozpoczęcie importu w tle (zwraca obiekt ImportJobInfo z jobId)
curl -X POST "http://localhost:8080/v1/simc/csv/upload-async" \
     -u admin:admin \
     -F "file=@SIMC_Urzedowy_2026-11-25.csv"

# 2. Odpytanie o status i postęp zadania
curl -X GET "http://localhost:8080/v1/simc/csv/status/d290f1ee-6c54-4b01-90e6-d701748f0851" \
     -u admin:admin
```

#### Zapytanie Spatial AI (wyszukiwanie semantyczne + PostGIS + Zero-Hallucination):
```bash
# 1. Reindeksacja wektorów TERC w pgvector (wymaga roli ADMIN)
curl -X POST "http://localhost:8080/api/admin/terc/reindex?async=true" -u admin:admin

# 2. Zapytanie w języku naturalnym
curl -X POST "http://localhost:8080/api/ai/query" \
     -H "Content-Type: application/json" \
     -d '{"question": "Znajdź gminę Karpacz, podaj jej centroid i bezpośrednich sąsiadów."}'

# 3. FinOps Fast-Path (pominięcie LLM dla samego 7-cyfrowego kodu TERC)
curl -X POST "http://localhost:8080/api/ai/query" \
     -H "Content-Type: application/json" \
     -d '{"question": "1465011"}'
```
> Endpoint `POST /api/ai/query` zwraca metadane `usedTools`, `fastPath`, `latencyMs`, `cached` (trafienie w FinOps Query Cache `aiQuery`) oraz `referencedTercCodes` (zweryfikowane 7-cyfrowe kody TERC wykorzystywane m.in. przez mapę `/ai-map.html`), a dodatkowo jest chroniony limitem per IP (domyślnie `10 req/min`, `burst=15` — przekroczenie zwraca HTTP `429 Too Many Requests` z nagłówkiem `Retry-After`).

---
---

# 🇬🇧 English Version

## About the Project

**Teryt** is an enterprise-grade backend service built with **Spring Boot 4.2**, **Java 25 (LTS)**, and **Spring AI 2.1.0**. It delivers a high-performance REST API and a guarded Spatial AI layer for managing, querying, importing, analyzing spatial boundaries, and verifying data from Poland's **National Official Register of Territorial Division (TERYT)** maintained by the Central Statistical Office of Poland (GUS), as well as related postal (PNA) and address registers (PRG, EMUiA) and geocoding services (OpenStreetMap / Nominatim).

Key problems solved:
- **Historical versioning** of administrative divisions (border changes, municipality merges and dissolutions across years).
- **High-performance hierarchical search** (Voivodeship → District → Commune → Locality → Street).
- **Address & building number verification** against official reference datasets.
- **GIS boundary management** (spatial geometries) for maps and analytical processing.
- **Guarded Spatial AI & MCP over TERC** with Hybrid Search RRF (`pgvector` + `pg_trgm`/`immutable_unaccent`), deterministic PostGIS `@Tool` execution exposed also via a Streamable HTTP MCP Server (`/mcp`), Bucket4j per-IP rate limiting (OWASP LLM10), FinOps Query Cache + Fast-Path, Zero-Hallucination verification (`referencedTercCodes`), and an interactive Leaflet map demo (`/ai-map.html`).

---

## Core Modules

1. **TERC (Territorial Division Registry)**
   - Voivodeships (1st tier), Districts/Powiaty (2nd tier), and Communes/Gminy (3rd tier).
   - Complete hierarchical paths, TERC code representations, and semantic embeddings (`terc_embeddings` / `pgvector`).
   - Deep search with full path resolution (`search/details`).
   - Official CSV import with historical tracking.

2. **SIMC (System of Locality Identifiers and Names)**
   - Catalog of standard localities and sub-localities (settlements, hamlets, city districts).
   - Linking localities to their respective TERC entities.
   - Temporal modeling (SCD Type 2) with validity ranges `year_from` and `year_to`.
   - Asynchronous CSV imports with background job tracking (`upload-async`, `jobId`).

3. **ULIC (Central Street Catalog)**
   - Official register of streets, squares, and avenues linked to cities and communes.
   - Temporal data tracking (SCD Type 2) and asynchronous CSV import.

4. **Border (Administrative GIS Boundaries)**
   - Vector geometries for Polish administrative boundaries.
   - Native spatial storage using PostGIS (`GEOMETRY`, EPSG:4326) with GiST spatial indexing, WKT, and GeoJSON.
   - Point-in-polygon (`ST_Contains`), radius (`ST_DWithin`), and adjacency (`ST_Touches` / `ST_Intersects`) queries.

5. **PostCode (Postal Codes)**
   - Mapping Polish Postal Code Numbers (PNA) to territorial units and streets.
   - Data of 2021 and 2026 (from PRG addresses). Without `year`, each post code comes from the newest year that has it.

6. **Verification (Address Verification)**
   - Verifies whether specific building house numbers exist for a given TERYT, SIMC, and ULIC combination, using official PRG addresses (also in localities without streets). `null` means that the addresses of that voivodeship have not been imported yet.
   - Raw address parsing (`POST /v1/verify-address/parse`) and batch verification support.

7. **Search (Global Search Engine)**
   - Unified search and typeahead autocomplete across territorial entities with automatic path enrichment.

8. **Country (Countries Directory)**
   - Global country directory with ISO codes and multi-lingual naming.

9. **Geocoding (Nominatim / OSM Integration)**
   - Nominatim geocoding client for converting addresses to geographic coordinates.

10. **Spatial AI & MCP Server (RAG, Guarded Tool Orchestration & Map Demo)**
    - `POST /api/ai/query` protected by `AiRateLimitInterceptor` (Bucket4j per-IP rate limiting) and orchestrated by `SpatialAiOrchestrator` with `PromptInputGuardrail`, FinOps Query Cache (`aiQuery`), FinOps Fast-Path, 15 deterministic tools of `TercSpatialTools`, `TercDataTools` and `RegisterTools` (localities, streets, postal codes, countries, history, addresses; `@Tool`, backed by Hybrid Search RRF and PostGIS), and `TercOutputGuardrail` (Zero-Hallucination + `referencedTercCodes`).
    - Streamable HTTP MCP Server (`/mcp`, `teryt-spatial-mcp`) via `McpServerConfig` secured by `ROLE_ADMIN` or `MCP_API_KEY` (`ROLE_MCP_CLIENT`), plus an interactive Leaflet map frontend at `/ai-map.html`.

---

## Architecture & Tech Stack

- **Runtime & Language**: Java 25 (LTS) (Eclipse Temurin / Amazon Corretto 25)
- **Framework**: Spring Boot 4.2.0
- **AI / RAG / MCP Layer**: Spring AI 2.1.0 (`ChatClient`, `@Tool`, `EmbeddingModel`, **MCP Server Streamable HTTP** `/mcp`), Ollama (`qwen3.5:9b`, `bge-m3`) & OpenAI-compatible `cloud` profile
- **Database**: PostgreSQL 16 (Debian) with **PostGIS**, **pgvector**, **pg_trgm**, and **unaccent** extensions (including Hybrid Search RRF `k=60`), Spring Data JPA, Hibernate
- **Interactive Demo UI**: static [`ai-map.html`](src/main/resources/static/ai-map.html) (Leaflet 1.9.4 + OpenStreetMap + simplified GeoJSON borders)
- **Database Migrations**: Flyway
- **Security**: Spring Security (Stateless, HTTP Basic, Role-based access control + optional `McpApiKeyAuthenticationFilter` granting `ROLE_MCP_CLIENT`) + Bucket4j 8.23.0 (OWASP LLM10 per-IP rate limiting for `POST /api/ai/query`)
- **Resilience**: Resilience4j 2.3.0 (`CircuitBreaker` + `TimeLimiter` on Java 25 Virtual Threads, controlled HTTP `503`, optional hybrid local Ollama fallback while keeping Query Cache & Fast-Path available)
- **Caching**: Spring Cache with Caffeine Cache Manager (including dedicated FinOps `aiQuery` cache: 15-min TTL, max 1000 entries)
- **Object Mapping**: MapStruct 1.6.3 & Lombok
- **API Documentation**: SpringDoc OpenAPI (Swagger UI v3)
- **Observability**: Spring Boot Actuator, Micrometer Prometheus (`SpatialAiMetrics`, Resilience4j metrics), and a ready-to-import Grafana dashboard ([`docs/monitoring/grafana-spatial-ai-dashboard.json`](docs/monitoring/grafana-spatial-ai-dashboard.json))
- **Containerization**: Multi-stage Dockerfile, Docker Compose
- **Testing**: JUnit 5, Mockito, Testcontainers (PostgreSQL), ArchUnit (architecture boundary rules), JaCoCo, AI Eval (`@Tag("ai-eval")`)
- **Architecture Decision Records**: [`docs/adr/`](docs/adr/) (`001`, `002`, `003`, `004`, `005`, `006`, `007`, `008`)

---

## Versions & Changelog

### Version 1.0.0 (Baseline Release)
*The baseline release recorded in the repository commit history.*

- **Foundation**: Initial architecture on Spring Boot 3.2.3 and Java 21.
- **Module Set**: Initial implementations of TERC, SIMC, ULIC, Border, PostCode, Country, Geocoding, Search, and Verification modules.
- **Data Model**: Classical composite key `(code, year)` for TERC — importing a new year created a full duplicate set of all territorial rows.
- **Caching**: Custom `CacheStore<T>` wrapper implemented using Google Guava Cache.
- **Flyway Migrations**: Baseline database schemas for territorial registers.
- **Security**: Unrestricted administrative endpoints.
- **Testing**: Integration tests running against real PostgreSQL containers via Testcontainers.

---

### Version 1.1.0 (Optimizations, Temporal TERC & Security)
*Stable release introducing TERC temporal data modeling, Spring Security, Caffeine caching, and ArchUnit architecture rules.*

#### 🔒 Security (Spring Security)
- Implemented `WebSecurityConfig` with stateless session management.
- Public read access for `GET /v1/**`, address verification `POST /v1/verify-address/**`, OpenAPI docs `/swagger-ui/**`, and `/actuator/**`.
- Secured CSV and data import endpoints (`/v1/**/csv/**`, `/v1/**/import/**`) behind `ADMIN` role with HTTP Basic authentication.

#### ⏳ Temporal TERC Model & Delta Import (SCD Type 2)
- **Flyway Migration (`V202611241530__Convert_terc_to_temporal.sql`)**:
  - Replaced composite `(code, year)` key with temporal validity intervals `(year_from, year_to)` and dedicated UUID primary keys.
  - Added `terc_year` table to track imported vintage years.
  - Added specialized indexes: `idx_terc_temporal`, `idx_terc_hierarchy`, and `idx_terc_name`.
- **Smart Delta Import (`TercImportService`)**:
  - Unchanged entities across years are no longer duplicated, saving vast amounts of database storage.
  - Modified entities close the prior record's `year_to` and create a new active record.
  - Entities absent in subsequent releases are marked as closed.
- Added comprehensive integration test: `TercTemporalDeltaTestIT`.
- Scaffolded next-generation API: `TercV2Controller` (`/v2/terc`).

#### ⚡ Cache Modernization (Spring Cache + Caffeine)
- Removed legacy Guava-based `CacheStore`.
- Implemented Spring standard `@EnableCaching` with `CaffeineCacheManager`.
- Configured declarative `@Cacheable` methods with composite cache keys (e.g. `CACHE_VOIVODESHIPS`, `CACHE_TERC_DETAILS`).

#### 🏛️ Code Quality & Architecture (ArchUnit)
- Added **ArchUnit** tests (`ArchitectureTest`) verifying that the `domain` layer has no dependencies on `endpoint` controllers and ensuring naming conventions.
- Corrected package typo across classes: `enpoint` → `endpoint`.
- Decoupled domain models by moving response mappers (such as `AddressVerificationResponseMapper`) to the endpoint layer.
- Enhanced `TerytCodeUtil` and `@Teryt` validation logic with thorough unit test coverage.

#### 📦 Dependency Upgrades
- Spring Boot: `3.2.3` → `3.5.16`
- Spring Cloud: `2023.0.0` → `2025.0.3`
- MapStruct: `1.5.5.Final` → `1.6.3`
- Testcontainers: `1.19.6` → `1.21.4`
- OWASP Dependency Check: `9.0.9` → `13.0.0`
- Helper libraries: `commons-io` (2.22.0), `commons-csv` (1.14.1), `commons-lang3` (3.22.0), `gson` (2.15.0).
- Added `micrometer-registry-prometheus` for metric scraping.

#### 🐳 Docker & Environment
- Optimized multi-stage `Dockerfile` with `dependency:go-offline` caching and execution under a non-root `appuser`.
- Updated `docker-compose.yml` to use `postgis/postgis:16-3.4-alpine` and container healthchecks.

---

### Version 1.2.0 (Temporal SIMC/ULIC, PostGIS & Async Import)
*Latest release delivering full temporal modeling for SIMC and ULIC, PostGIS spatial search, asynchronous import processing with job tracking, and search refactoring.*

#### ⏳ Full Temporal Modeling for SIMC & ULIC (SCD Type 2 / Delta)
- **Flyway Migration (`V202611251610__Convert_simc_and_ulic_to_temporal.sql`)**:
  - Extended temporal architecture to **SIMC** (localities) and **ULIC** (streets) registries.
  - Replaced legacy composite primary keys (`SimcEntityPK`, `UlicEntityPK`) with dedicated `UUID` identifiers and validity intervals (`year_from`, `year_to`).
  - Added vintage tracking tables: `simc_year` and `ulic_year` with corresponding repositories `SimcYearRepository` and `UlicYearRepository`.
  - Added high-performance temporal, code, name, and hierarchy indexes:
    - SIMC: `idx_simc_temporal`, `idx_simc_code`, `idx_simc_name`, `idx_simc_hierarchy`.
    - ULIC: `idx_ulic_temporal`, `idx_ulic_code`, `idx_ulic_name`, `idx_ulic_hierarchy`.
- **Smart Delta Import**:
  - Implemented differential import logic in `SimcImportService` and `UlicImportService`: unchanged records are deduplicated, modified records close the prior record's validity window (`year_to`), and dropped records are closed.
  - Implemented batch persistence (`saveInBatches`) with periodic `EntityManager.flush()` and `clear()`, ensuring low memory footprint during imports of 100k+ records.
  - Updated domain services `SimcService` and `UlicService` with temporal queries and fallback to the latest imported year.

#### 🗺️ PostGIS Spatial Search (Point-in-Polygon / GIS)
- **Flyway Migration (`V202611251600__Add_postgis_to_border.sql`)**:
  - Activated PostGIS database extension (`CREATE EXTENSION IF NOT EXISTS postgis`).
  - Added native spatial geometry column `geom GEOMETRY(Geometry, 4326)` to `border` table, indexed with GiST (`idx_border_geom_gist`).
  - Implemented trigger `trg_border_update_geom` to automatically synchronize the binary PostGIS geometry from GeoJSON text upon `INSERT` or `UPDATE`.
- **New Reverse Geolocation Endpoint (`BorderController`)**:
  - `GET /v1/border/locate?lat={lat}&lon={lon}` — locates territorial units (voivodeship, district, commune) enclosing the provided GPS coordinates using PostGIS `ST_Contains`.
  - Hardened `BorderResponseMapper` against missing hierarchical relationships.

#### ⚡ Asynchronous Data Import & Job Tracking (`ImportJobTracker`)
- **Multithreading & Async Execution (`AsyncConfig`)**:
  - Configured `@EnableAsync` with a dedicated thread pool `importTaskExecutor` (`ThreadPoolTaskExecutor`) for heavy import workloads.
- **Background Task Management (`ImportJobTracker` & `ImportJobInfo`)**:
  - Thread-safe job tracker managing statuses: `PENDING`, `IN_PROGRESS`, `COMPLETED`, `FAILED`.
  - Tracks total and processed records with progress messages.
- **New Endpoints**:
  - `POST /v1/simc/csv/upload-async` — initiates background SIMC CSV import (returns `jobId`).
  - `GET /v1/simc/csv/status/{jobId}` — checks SIMC import status and progress.
  - `POST /v1/ulic/csv/upload-async` — initiates background ULIC CSV import.
  - `GET /v1/ulic/csv/status/{jobId}` — checks ULIC import status and progress.
  - `POST /v1/terc/csv` — imports all available official TERC CSV files from classpath resources (`importAllTerc`).
  - `POST /v1/terc/csv/reimport` — clears TERC tables and re-imports all years from scratch (`reimportAllTerc`).

#### 🔍 Global Search Engine Refactoring (SearchService)
- **Separation of Concerns**:
  - Extracted hierarchical search logic and path resolution out of `SearchController` into a dedicated domain service `SearchService`.
  - Introduced `SearchItem` domain model and MapStruct-based `SearchResponseMapper`.
- **Batch Resolution Optimization**:
  - Added `TercService.getNamesByTercCodes` for bulk name resolution, eliminating N+1 queries during hierarchical path building.
- **Test Coverage**:
  - Added comprehensive unit tests in `SearchServiceTest` validating name enrichment and `communesLimit` filtering.

#### 📂 Updated Official TERYT Data & Automation Tooling
- **New Data Files**:
  - Official TERC CSV datasets for 2017, 2018, 2019, 2020, 2022, 2023, 2025, and `TERC_Urzedowy_2026-11-25.csv`.
  - Official SIMC CSV file `SIMC_Urzedowy_2026-11-25.csv` (100k+ localities).
  - Precompiled Flyway migration `V202611251430__Reimport_terc.sql`.
- **Scripts**:
  - Added `scripts/generate_terc_sql.py` Python script to generate SCD Type 2 SQL migrations directly from official CSV files.

#### 🔒 Security & Testing
- Updated `WebSecurityConfig` path matchers (`/v1/*/csv/**`, `/v1/*/import/**` strictly require `ADMIN` role).
- Added and updated tests: `BorderControllerTestIT`, `BorderControllerTest`, `SearchServiceTest`, `SimcServiceTest`, `UlicServiceTest`, `TercControllerTestIT`, `TercTemporalDeltaTestIT`.

---

### Version 1.3.0 (Performance, Autocomplete, TERYT Tree, PostGIS & Address Parser)
*Performance and developer-experience release adding trigram/unaccent indexes, GZIP compression, typeahead autocomplete, hierarchical TERC tree endpoints, enhanced PostGIS spatial utilities, and a raw address parser.*

- **PostgreSQL `pg_trgm` & `unaccent` (`V202611291400__Add_trgm_unaccent_and_spatial_indexes.sql`)**: GIN trigram indexes and diacritic-insensitive search across `simc`, `ulic`, and `terc`.
- **HTTP GZIP Compression**: Enabled response compression for JSON/GeoJSON payloads (75–85% bandwidth reduction).
- **Autocomplete API**: `GET /v1/search/autocomplete` with Caffeine caching and hierarchical `sublabel`.
- **Hierarchical TERC Tree**: `GET /v1/terc/tree`, `GET /v2/terc/tree`, and `/{code}/children` endpoints cached in Caffeine.
- **PostGIS Enhancements**: `ST_SimplifyPreserveTopology` (`?simplify=`), `GET /v1/border/nearby` (`ST_DWithin`), and `bbox` + `centroid` in `BorderResponse`.
- **Address Parser**: `POST /v1/verify-address/parse` extracting postal codes, street types, localities, and house numbers from free-text addresses.

---

### Version 1.4.0 (Spatial AI, pgvector, Deterministic @Tool, Guardrails & Eval)
*Enterprise Spatial AI release introducing Spring AI 2.1.0, `pgvector` semantic indexing over TERC, deterministic PostGIS `@Tool` execution, Zero-Hallucination guardrails, FinOps Fast-Path, automated AI evaluation (`@Tag("ai-eval")`), and ADR/C4 architecture documentation.*

- **TERC Semantic Embeddings (`pgvector` + `bge-m3`)**: Flyway migration `V202612071420__Create_terc_embeddings.sql` (`vector(1024)` + HNSW cosine index), batch `TercEmbeddingIndexer` (batch size 200, idempotent `UPSERT`), admin endpoints `POST /api/admin/terc/reindex` & `GET /api/admin/terc/reindex/status/{jobId}`, and `TercEmbeddingRepository.findTopKSimilar`.
- **Deterministic PostGIS `@Tool` Suite (`TercSpatialTools`)**: `searchTercSemantic` (`TOP 5`), `getUnitDetails` (centroid + area), `findUnitsInRadius` (`ST_DWithin`, hard limits `max 100 km` & `LIMIT 50`), and `findAdjacentUnits` (`ST_Touches` / `ST_Intersects`) returning lightweight DTOs without raw WKB/GeoJSON.
- **Guarded Orchestration & FinOps (`SpatialAiOrchestrator`, `POST /api/ai/query`)**:
  - **Input Guardrail (`PromptInputGuardrail`)**: rejects blank inputs, > 500 chars, and PL/EN prompt injection attempts (`400 Bad Request`).
  - **FinOps Fast-Path**: bypasses LLM completely for standalone 7-digit TERC codes (`^\d{7}$`, `fastPath = true`).
  - **Zero-Hallucination Output Guardrail (`TercOutputGuardrail`)**: audits per-request tool outputs and blocks any LLM answer containing unverified 7-digit TERC codes.
- **AI Profiles, Eval & Architecture Docs**: `local` (Ollama `qwen3.5:9b` + `bge-m3`) and `cloud` (OpenAI-compatible) profiles, 16-case JUnit 5 `@Tag("ai-eval")` suite (`SpatialAiEvalTestIT`) with avg/p95 latency and Markdown reporting, plus [`docs/adr/`](docs/adr/) and C4 Container diagram.

---

### Version 1.4.1 (OWASP LLM10 Rate Limiting & FinOps Query Cache)
*Security and FinOps hardening release protecting the public `POST /api/ai/query` endpoint against Denial-of-Wallet attacks (OWASP LLM10: Unbounded Consumption) and eliminating redundant LLM invocations for repeated queries.*

- **Per-IP Rate Limiting (`Bucket4j 8.23.0` + `Caffeine`)**:
  - Dedicated `AiRateLimitInterceptor` registered exclusively for `POST /api/ai/query` (`AiRateLimitConfig`) resolving client IPs from `X-Forwarded-For` with fallback to `RemoteAddr`.
  - Token buckets stored in a bounded TTL Caffeine cache (`maximumSize` + `expireAfterAccess`) to prevent memory leaks under random IP floods.
  - Configurable via `application.yaml` (`ai.rate-limit.enabled=true`, `requests-per-minute=10`, `burst=15`, `bucket-ttl=15m`, `max-buckets=10000`).
  - Central handling of `RateLimitExceededException` in `AppExceptionHandler` returning HTTP `429 Too Many Requests`, `Retry-After` header, and standard `ErrorResponse` (with `X-Rate-Limit-Remaining` header on allowed calls).
- **FinOps Query Cache (`aiQuery`)**:
  - Custom Caffeine cache `aiQuery` registered in `CacheConfig` (`maximumSize = 1000`, `expireAfterWrite = 15 min`, evicted automatically on TERC imports in `TercImportService`).
  - Normalizes queries (`trim`, whitespace collapse, `toLowerCase(Locale.ROOT)`) as cache keys and caches **only** verified successful answers (never guardrail-blocked hallucinations, empty LLM outputs, or missing fast-path units).
  - Exposes `boolean cached` in `SpatialAiQueryResult` and `SpatialAiQueryResponse` so clients and tests can observe cache hits without re-invoking `ChatModel`.

---

### Version 1.4.2 (MCP Server, Hybrid Search RRF & Interactive AI Map)
*Release extending the Spatial AI layer with a Streamable HTTP MCP Server, Hybrid Search RRF (`pgvector` + `pg_trgm`), an interactive Leaflet map frontend (`ai-map.html`), and architecture decision records (`ADR-004`–`ADR-006`).*

- **MCP Server (`Model Context Protocol` — Streamable HTTP)**:
  - Added `spring-ai-starter-mcp-server-webmvc` and [`McpServerConfig`](src/main/java/pl/apiraszewski/app/teryt/ai/mcp/McpServerConfig.java) exposing all 4 existing `TercSpatialTools` `@Tool` methods via `ToolCallbackProvider` at **`/mcp`** (`protocol: STREAMABLE`, `name: teryt-spatial-mcp`, `capabilities.tool: true`).
  - Separated MCP security in [`WebSecurityConfig`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/WebSecurityConfig.java): `/mcp` and `/mcp/**` require `ROLE_ADMIN` (HTTP Basic) or an optional static API key (`mcp.security.api-key` / `MCP_API_KEY`) authenticated by [`McpApiKeyAuthenticationFilter`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/security/McpApiKeyAuthenticationFilter.java) (`X-API-Key` or `Authorization: Bearer`) with least-privilege `ROLE_MCP_CLIENT`.
  - Preserves all deterministic tool safety limits (no raw geometries, `radiusKm <= 100`, `LIMIT 50`, `TOP 5`, query `<= 500` chars) and exposes `Mcp-Session-Id` and `Retry-After` in CORS.
- **Hybrid Search RRF (`pgvector` + `pg_trgm` / `immutable_unaccent`)**:
  - Added [`TercEmbeddingRepository.findTopKHybrid`](src/main/java/pl/apiraszewski/app/teryt/terc/domain/model/repository/TercEmbeddingRepository.java) and [`TercHybridMatch`](src/main/java/pl/apiraszewski/app/teryt/terc/domain/model/TercHybridMatch.java) combining TOP 20 `pgvector` HNSW matches and TOP 20 `pg_trgm` + `immutable_unaccent` GIN matches via **Reciprocal Rank Fusion (`k = 60`)** in a single native SQL query while respecting temporal `latest_year` SCD Type 2 filtering.
  - Upgraded `TercSpatialTools.searchTercSemantic` to use Hybrid Search RRF (`TOP 5`) while preserving the `TercSemanticCandidate` DTO contract.
- **Interactive Spatial AI Map (`ai-map.html`) & `referencedTercCodes`**:
  - Extended `TercOutputGuardrail.VerificationResult` with `verifiedTercCodes` and `SpatialAiQueryResult` / `SpatialAiQueryResponse` with `referencedTercCodes` (also stored in the `aiQuery` cache).
  - Added public static frontend [`src/main/resources/static/ai-map.html`](src/main/resources/static/ai-map.html) (`http://localhost:8080/ai-map.html`) powered by Leaflet 1.9.4 + OpenStreetMap, automatically rendering simplified GeoJSON polygons from `GET /v1/border/{tercCode}?simplify=0.005` for every verified code in `referencedTercCodes`.
- **Architecture Documentation (`ADR-004`–`ADR-006`)**:
  - Added [`ADR-004`](docs/adr/004-owasp-llm10-rate-limiting-and-caching.md), [`ADR-005`](docs/adr/005-mcp-server-for-spatial-tools.md), and [`ADR-006`](docs/adr/006-hybrid-search-rrf-pgvector-pgtrgm.md), updated the C4 Container diagram, and added MCP client JSON snippets & interactive map demo documentation.

---

### Version 1.5.0 (LLMOps Prometheus/Grafana Observability & Resilience4j Circuit Breaker)
*Production-readiness release introducing dedicated LLMOps/FinOps Prometheus telemetry, a ready-to-import Grafana dashboard, and Resilience4j Circuit Breaker / TimeLimiter protection with graceful degradation.*

- **LLMOps / FinOps Observability (Prometheus & Grafana)**:
  - Added [`SpatialAiMetrics`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/metrics/SpatialAiMetrics.java) exposing 5 low-cardinality Micrometer/Prometheus metrics under `/actuator/prometheus`: `teryt_ai_requests_total{outcome, path}`, `teryt_ai_guardrail_blocks_total{layer}`, `teryt_ai_tool_calls_total{tool}`, `teryt_ai_query_duration_seconds{path}` (with `p50`/`p95`/`p99` percentiles), and `teryt_ai_tokens_total{type}` (`prompt`/`completion`).
  - Instrumented `SpatialAiOrchestrator`, `PromptInputGuardrail`, `TercOutputGuardrail`, and `AiRateLimitInterceptor`, and bundled a 10-panel Grafana dashboard at [`docs/monitoring/grafana-spatial-ai-dashboard.json`](docs/monitoring/grafana-spatial-ai-dashboard.json).
- **Resilience4j Circuit Breaker, Timeout & Graceful Degradation**:
  - Added **Resilience4j `2.3.0`** (`resilience4j-circuitbreaker`, `resilience4j-timelimiter`, `resilience4j-micrometer`) configured via [`AiResilienceConfig`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/AiResilienceConfig.java) and [`AiResilienceProperties`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/AiResilienceProperties.java) for `spatialAiLlm` (`sliding-window-size=10`, `minimum-number-of-calls=5`, `failure-rate-threshold=50%`, `wait-duration-in-open-state=30s`, `3` half-open calls, `45s` timeout on Java 25 Virtual Threads `spatialAiLlmExecutor`, Micrometer metrics binding).
  - **FinOps continuity while circuit breaker is `OPEN`**: Query Cache (`aiQuery`) and 7-digit TERC Fast-Path bypass the LLM circuit breaker and continue serving HTTP `200 OK` responses during upstream AI provider outages.
  - **Controlled HTTP `503` & optional hybrid Ollama fallback**: added [`AiServiceUnavailableException`](src/main/java/pl/apiraszewski/app/teryt/infrastructure/exception/AiServiceUnavailableException.java) mapped centrally in `AppExceptionHandler` to HTTP `503 Service Unavailable` with a safe user-facing message, plus optional `fallbackChatModel` (`ai.resilience.ollama-fallback-enabled=true`, `defaultCandidate=false`) returning `degraded: true` in `SpatialAiQueryResponse` (still verified by `TercOutputGuardrail` and intentionally excluded from `aiQuery` cache).
- **Architecture Documentation (`ADR-007`–`ADR-008`)**:
  - Added [`ADR-007`](docs/adr/007-llmops-observability-prometheus-grafana.md) and [`ADR-008`](docs/adr/008-resilience-circuit-breaker-and-graceful-degradation.md), updated `README.md`, `AGENTS.md`, `OpenApiConfig`, and MCP server version (`1.5.0`).

---

### Version 1.6.0 (PRG Addresses, 2026 Data, Population & Faster Local AI)
*Full list of changes: [CHANGELOG.md](CHANGELOG.md).*

- **PRG addresses**: background import of official addresses (`POST /api/admin/buildings/import`), address verification based on them and a more accurate parser ([`ADR-009`](docs/adr/009-prg-address-import.md)).
- **2026 data**: SIMC, ULIC, borders and post codes, plus coordinates and inflection of locality names, and area and population of units (`/v1/terc/{tercCode}/statistics`).
- **AI assistant**: answers questions about population and area, shortens long lists, and the `local` profile computes embeddings on the CPU.
- **Changes that need attention**: `exists` can be `null`, searches return up to 500 results by default, importing an older year fails with `409`, `GET /v1/border/import` is gone, and a deployment behind a reverse proxy needs `TRUSTED_PROXIES`.

---

## Data Sources

| Data | Source |
|---|---|
| TERC, SIMC and ULIC registers, population | Statistics Poland (GUS), [stat.gov.pl](https://stat.gov.pl) |
| Borders, addresses and 2026 post codes (PRG), coordinates and name inflection (PRNG), area | Head Office of Geodesy and Cartography (GUGiK), [geoportal.gov.pl](https://www.geoportal.gov.pl) |
| Population since 1995 | GUS, [Local Data Bank](https://bdl.stat.gov.pl) |
| NUTS 2024 statistical units | [Eurostat](https://ec.europa.eu/eurostat/web/nuts), © European Union |
| Map tiles of the demo, geocoding (Nominatim) | © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, ODbL licence |

The data was processed for this project (e.g. simplified borders, population sums for districts and voivodeships). The MIT licence covers the code, not the data. Anyone who reuses the GUS data must name its source.

---

## Demo Page

**`http://localhost:8080/`** shows the whole API: address checking, units with their history and population, addresses at a chosen point, rankings and the assistant. The bar below the map has the exact request, the JSON response and a `curl` command.

Without a running API the same page shows examples with recorded answers, so it can be placed on any file server. Put the address of the API in `<meta name="api-base">`. Refresh the recordings with `python scripts/record-demo.py http://localhost:8080`.

On a server available from the internet use the profiles `local,demo`. They need `POSTGRESQL_DB_USER`, `POSTGRESQL_DB_PASSWORD` and `APP_ADMIN_PASSWORD`, and behind a reverse proxy also `TRUSTED_PROXIES`. The `local` profile alone accepts connections only from this computer (change it with `SERVER_ADDRESS`). In Docker the application port is local too, and `APP_BIND_ADDRESS=0.0.0.0` opens it.

---

## Prerequisites

- **Java**: JDK 25 (LTS) (Eclipse Temurin 25 or Amazon Corretto 25 recommended)
- **Maven**: 3.9+ (or use the included `./mvnw` wrapper)
- **Docker & Docker Compose**: for local PostgreSQL 16 with PostGIS and pgvector (built from `db/Dockerfile`)

---

## Getting Started

### 1. Start Database Container
```bash
docker compose up -d --build db-postgresql
```
> If you previously ran the project on the `-alpine` image, recreate the volume (`docker compose down -v`) or migrate data via `pg_dump` / `pg_restore` when switching to the Debian-based image.

### 2. Run the Application Locally
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

### 3. Run Entire Stack with Docker Compose
```bash
docker compose up --build
```

**Reverse proxy:** Set `TRUSTED_PROXIES` to the proxy addresses (CIDR list, e.g. `10.0.0.0/8`). It is empty by default, so `X-Forwarded-*` headers are ignored and all clients behind a proxy share one AI rate limit.

The application will be accessible at: `http://localhost:8080`.

---

## API Endpoints & Usage

Interactive Swagger UI documentation is available at:
👉 **`http://localhost:8080/swagger-ui.html`**

### Sample Requests:

#### List all voivodeships:
```bash
curl -X GET "http://localhost:8080/v1/terc/voivodeships" -H "Accept: application/json"
```

#### List districts for a voivodeship (e.g. Mazowieckie: 14):
```bash
curl -X GET "http://localhost:8080/v1/terc/voivodeships/14/districts" -H "Accept: application/json"
```

#### Search TERC hierarchy by name:
```bash
curl -X GET "http://localhost:8080/v1/terc/search/details?phrase=Warszawa" -H "Accept: application/json"
```

#### Verify address existence:
```bash
curl -X POST "http://localhost:8080/v1/verify-address" \
     -H "Content-Type: application/json" \
     -d '{
       "teryt": "1465011",
       "simc": "0918123",
       "ulic": "00001",
       "houseNumbers": ["1", "5A", "999"]
     }'
```

#### Import PRG addresses (Requires ADMIN credentials):
Download the [PRG archive](https://opendata.geoportal.gov.pl/prg/adresy/PRG-punkty_adresowe.zip) (about 800 MB) to `data/` or the directory set in `PRG_IMPORT_DIR`. Without `voivodeships` the whole country is imported.
```bash
curl -X POST "http://localhost:8080/api/admin/buildings/import?file=PRG-punkty_adresowe.zip&voivodeships=16" -u admin:admin
curl "http://localhost:8080/api/admin/buildings/import/status/{jobId}" -u admin:admin
```

#### Address at a point, coordinates of an address, history of a code, ranking and data freshness:
```bash
curl "http://localhost:8080/v1/address/reverse?lat=52.2297&lon=21.0122"
curl -G "http://localhost:8080/v1/address/geocode" --data-urlencode "address=Rynek Główny 1, Kraków"
curl "http://localhost:8080/v1/history/terc/0218032"
curl "http://localhost:8080/v1/history/changes?register=TERC&from=2024&to=2026"
curl "http://localhost:8080/v1/terc/ranking?level=COMMUNE&metric=DENSITY&limit=5"
curl "http://localhost:8080/v1/terc/1261011/population"
curl "http://localhost:8080/v1/datasets"
```

#### Synchronisation with GUS and GUGiK sources (Requires ADMIN credentials):
```bash
curl -X POST "http://localhost:8080/api/admin/sync/check" -u admin:admin      # what is newer, changes nothing
curl "http://localhost:8080/api/admin/sync/ULIC/diff" -u admin:admin          # differences and version of the file
curl -X POST "http://localhost:8080/api/admin/sync/ULIC/import?version={version}" -u admin:admin
```
> If an antivirus scans HTTPS connections, Java does not trust its certificate and the check returns `SSLHandshakeException`. On Windows this helps: `-Djavax.net.ssl.trustStoreType=Windows-ROOT`.

#### Check addresses from a CSV file (Requires ADMIN credentials):
```bash
curl -X POST "http://localhost:8080/api/admin/addresses/verify" -u admin:admin -F "file=@addresses.csv" -F "column=address"
curl "http://localhost:8080/api/admin/addresses/verify/result/{jobId}" -u admin:admin -o result.csv
```

#### Import TERC CSV file (Requires ADMIN credentials):
```bash
curl -X POST "http://localhost:8080/v1/terc/csv/upload" \
     -u admin:admin \
     -F "file=@TERC_Urzedowy_2026.csv"
```

#### Locate boundaries for GPS coordinates (PostGIS Point-in-Polygon):
```bash
curl -X GET "http://localhost:8080/v1/border/locate?lat=52.2297&lon=21.0122" -H "Accept: application/json"
```

#### Asynchronous SIMC CSV import & progress tracking:
```bash
# 1. Start import task in background (returns ImportJobInfo JSON with jobId)
curl -X POST "http://localhost:8080/v1/simc/csv/upload-async" \
     -u admin:admin \
     -F "file=@SIMC_Urzedowy_2026-11-25.csv"

# 2. Check task status and progress
curl -X GET "http://localhost:8080/v1/simc/csv/status/d290f1ee-6c54-4b01-90e6-d701748f0851" \
     -u admin:admin
```

#### Spatial AI query & TERC embedding reindex:
```bash
# 1. Reindex TERC embeddings into pgvector (Requires ADMIN credentials)
curl -X POST "http://localhost:8080/api/admin/terc/reindex?async=true" -u admin:admin

# 2. Natural-language spatial query
curl -X POST "http://localhost:8080/api/ai/query" \
     -H "Content-Type: application/json" \
     -d '{"question": "Znajdź gminę Karpacz, podaj jej centroid i bezpośrednich sąsiadów."}'

# 3. FinOps Fast-Path (bypasses LLM for standalone 7-digit TERC code)
curl -X POST "http://localhost:8080/api/ai/query" \
     -H "Content-Type: application/json" \
     -d '{"question": "1465011"}'
```
> `POST /api/ai/query` returns `usedTools`, `fastPath`, `latencyMs`, `cached` (FinOps Query Cache `aiQuery` hit indicator), and `referencedTercCodes` (verified 7-digit TERC codes rendered on the interactive Leaflet map at `http://localhost:8080/ai-map.html`), and enforces per-IP rate limiting (default `10 req/min`, `burst=15` — exceeding the limit returns HTTP `429 Too Many Requests` with a `Retry-After` header). External MCP clients can connect via Streamable HTTP to `http://localhost:8080/mcp` (secured with `ROLE_ADMIN` or `MCP_API_KEY`).