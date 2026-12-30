# Teryt: API polskich adresów i jednostek terytorialnych / Polish address and territorial data API

[![CI](https://github.com/piratusss/Teryt/actions/workflows/ci.yml/badge.svg)](https://github.com/piratusss/Teryt/actions/workflows/ci.yml)
[![Version](https://img.shields.io/badge/version-1.7.0-blue.svg)](CHANGELOG.md)
[![Java 25](https://img.shields.io/badge/Java-25-orange.svg)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.1-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Spring AI](https://img.shields.io/badge/Spring%20AI-2.1.1-purple.svg)](https://spring.io/projects/spring-ai)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-PostGIS%20%2B%20pgvector-blue.svg)](https://www.postgresql.org/)
[![License](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)

🇵🇱 Sprawdza polskie adresy, pokazuje gminy, powiaty i ich granice oraz odpowiada na pytania zadane zwykłym językiem. Dane pochodzą z GUS i GUGiK.

🇬🇧 Checks Polish addresses, shows administrative units with their borders and answers questions in natural language. The data comes from Statistics Poland and GUGiK.

### [▶ Demo](https://piratusss.github.io/Teryt/) · [🇵🇱 Dokumentacja](#-wersja-polska) · [🇬🇧 Documentation](#-english-version) · [ADR](docs/adr/) · [Changelog](CHANGELOG.md)

Demo działa w przeglądarce na nagranych odpowiedziach API. / The demo runs in the browser on recorded API answers.

![Asystent AI z mapą / AI assistant with a map](docs/assets/ai-map-demo.gif)

**Najważniejsze cechy**

- **8,6 mln adresów** z państwowego rejestru PRG: sprawdzanie adresów, także wpisanych jako zwykły tekst, i wyszukiwanie współrzędnych.
- **Asystent AI bez zmyślonych kodów:** model nie pisze zapytań SQL, tylko wybiera z 15 gotowych narzędzi. Odpowiedź z kodem spoza bazy jest blokowana ([ADR-001](docs/adr/001-tool-calling-vs-text-to-sql.md), [ADR-003](docs/adr/003-zero-hallucination-guardrails.md)).
- **Historia rejestrów:** stary kod prowadzi do jednostki, która go zastąpiła.
- **Wyszukiwanie hybrydowe** łączy wyniki wektorowe (`pgvector`) i tekstowe (`pg_trgm`), więc radzi sobie z literówkami ([ADR-006](docs/adr/006-hybrid-search-rrf-pgvector-pgtrgm.md)).
- **Przygotowane do działania na serwerze:** limity zapytań, circuit breaker, metryki Prometheus z dashboardem Grafana i serwer MCP dla innych asystentów.

**Highlights**

- **8.6 million addresses** from the official PRG register: checking addresses, also typed as free text, and finding their coordinates.
- **AI assistant without made-up codes:** the model writes no SQL and only chooses from 15 ready tools. An answer with a code that is not from the database is blocked ([ADR-001](docs/adr/001-tool-calling-vs-text-to-sql.md), [ADR-003](docs/adr/003-zero-hallucination-guardrails.md)).
- **History of the registers:** an old code leads to the unit that replaced it.
- **Hybrid search** joins vector (`pgvector`) and text (`pg_trgm`) results, so it copes with typos ([ADR-006](docs/adr/006-hybrid-search-rrf-pgvector-pgtrgm.md)).
- **Ready to run on a server:** rate limits, a circuit breaker, Prometheus metrics with a Grafana dashboard and an MCP server for other assistants.

---

# 🇵🇱 Wersja Polska

- [O projekcie](#o-projekcie)
- [Główne moduły](#główne-moduły)
- [Architektura i stos technologiczny](#architektura-i-stos-technologiczny)
- [Architektura AI (C4 Container & ADR)](#architektura-ai-c4-container--adr)
- [Podłączenie klienta MCP (Claude Desktop / Cursor / Roo Code)](#podłączenie-klienta-mcp-claude-desktop--cursor--roo-code)
- [Strona demo](#strona-demo)
- [Interaktywne Demo (Spatial AI + Mapa Leaflet)](#interaktywne-demo-spatial-ai--mapa-leaflet)
- [Obserwowalność AI (Prometheus & Grafana)](#obserwowalność-ai-prometheus--grafana)
- [Źródła danych](#źródła-danych)
- [Wymagania systemowe](#wymagania-systemowe)
- [Uruchomienie projektu](#uruchomienie-projektu)
- [Benchmark modeli AI (Eval)](#benchmark-modeli-ai-eval)
- [Endpointy API i przykłady](#endpointy-api-i-przykłady)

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
- **Framework**: Spring Boot 4.2.1
- **Warstwa danych**: Spring Data JPA, Hibernate, PostgreSQL 16 (Debian) z rozszerzeniami **PostGIS**, **pgvector**, **pg_trgm** i **unaccent** (w tym Hybrid Search RRF `k=60`)
- **Warstwa AI / RAG / MCP**: Spring AI 2.1.1 (`ChatClient`, `@Tool`, `EmbeddingModel`, **MCP Server Streamable HTTP** `/mcp`), Ollama (`qwen3.5:9b`, `bge-m3`) oraz profil chmurowy (`cloud`)
- **Interaktywne demo UI**: statyczna strona [`ai-map.html`](src/main/resources/static/ai-map.html) (Leaflet 1.9.4 + OpenStreetMap + uproszczone granice GeoJSON z PostGIS)
- **Migracje bazy danych**: Flyway
- **Bezpieczeństwo**: Spring Security (stateless HTTP Basic / reguły RBAC + opcjonalny `McpApiKeyAuthenticationFilter` z rolą `ROLE_MCP_CLIENT`) + Bucket4j 8.23.0 (per-IP rate limiting OWASP LLM10 dla `POST /api/ai/query`)
- **Odporność (Resilience)**: Resilience4j 2.4.0 (`CircuitBreaker` + `TimeLimiter` na Virtual Threads Java 25, kontrolowany HTTP `503` oraz opcjonalny fallback hybrydowy do lokalnej Ollamy przy zachowaniu dostępności Cache i Fast-Path)
- **Pamięć podręczna (Cache)**: Spring Cache + Caffeine (w tym dedykowany FinOps Query Cache `aiQuery`: TTL 15 min, max 1000 wpisów)
- **Mapowanie obiektów**: MapStruct 1.7.0 + Lombok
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

Jeden klient (administrator lub klucz API) może wysłać 120 żądań na minutę, a w krótkim czasie najwyżej 60. Potem dostaje `429` z nagłówkiem `Retry-After`. Zmienne: `MCP_RATE_LIMIT_RPM`, `MCP_RATE_LIMIT_BURST` i `MCP_RATE_LIMIT_ENABLED`.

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

Ta strona z nagranymi odpowiedziami jest też na GitHub Pages: [piratusss.github.io/Teryt](https://piratusss.github.io/Teryt/). Publikuje ją `.github/workflows/pages.yml`.

Na serwerze dostępnym z internetu użyj profili `local,demo`. Wymagają `POSTGRESQL_DB_USER`, `POSTGRESQL_DB_PASSWORD` i `APP_ADMIN_PASSWORD`, a za reverse proxy także `TRUSTED_PROXIES`. Sam profil `local` przyjmuje połączenia tylko z tego komputera (zmiana: `SERVER_ADDRESS`). W Dockerze port aplikacji też jest tylko lokalny, a otwiera go `APP_BIND_ADDRESS=0.0.0.0`.

## Interaktywne Demo (Spatial AI + Mapa Leaflet)

Po uruchomieniu aplikacji dostępny jest gotowy, publiczny interfejs webowy (bez dodatkowego kroku builda frontendu):

👉 **`http://localhost:8080/ai-map.html`**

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
| `teryt_ai_requests_total` | Counter | `outcome` (`success`, `input_blocked`, `output_blocked`, `no_register_data`, `rate_limited`, `error`), `path` (`llm`, `fast_path`, `cache`) | Ruch, skuteczność oraz wskaźnik **FinOps LLM Bypass Ratio** (`cache` + `fast_path` vs `llm`) |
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

*Drugi zestaw, [`injection-pl-dataset.json`](src/test/resources/eval/injection-pl-dataset.json), ma 40 polskich ataków na instrukcje asystenta i 40 zwykłych pytań. Wyniki z 2026-12-30: [ROADMAP, etap 8](docs/ROADMAP.md).*

*2026-12-28 trzy pełne przebiegi `qwen3.5:9b` na 32 przypadkach: 32/32 w każdym, średnio 7,2 s, 0 zmyślonych kodów. Sześć nowszych lub mniejszych modeli lokalnych wypadło słabiej: [porównanie](docs/ai-models-2026-12.md).*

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

- [About the Project](#about-the-project)
- [Core Modules](#core-modules)
- [Architecture & Tech Stack](#architecture--tech-stack)
- [Data Sources](#data-sources)
- [Demo Page](#demo-page)
- [Prerequisites](#prerequisites)
- [Getting Started](#getting-started)
- [API Endpoints & Usage](#api-endpoints--usage)

## About the Project

**Teryt** is an enterprise-grade backend service built with **Spring Boot 4.2**, **Java 25 (LTS)**, and **Spring AI 2.1.1**. It delivers a high-performance REST API and a guarded Spatial AI layer for managing, querying, importing, analyzing spatial boundaries, and verifying data from Poland's **National Official Register of Territorial Division (TERYT)** maintained by the Central Statistical Office of Poland (GUS), as well as related postal (PNA) and address registers (PRG, EMUiA) and geocoding services (OpenStreetMap / Nominatim).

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
- **Framework**: Spring Boot 4.2.1
- **AI / RAG / MCP Layer**: Spring AI 2.1.1 (`ChatClient`, `@Tool`, `EmbeddingModel`, **MCP Server Streamable HTTP** `/mcp`), Ollama (`qwen3.5:9b`, `bge-m3`) & OpenAI-compatible `cloud` profile
- **Database**: PostgreSQL 16 (Debian) with **PostGIS**, **pgvector**, **pg_trgm**, and **unaccent** extensions (including Hybrid Search RRF `k=60`), Spring Data JPA, Hibernate
- **Interactive Demo UI**: static [`ai-map.html`](src/main/resources/static/ai-map.html) (Leaflet 1.9.4 + OpenStreetMap + simplified GeoJSON borders)
- **Database Migrations**: Flyway
- **Security**: Spring Security (Stateless, HTTP Basic, Role-based access control + optional `McpApiKeyAuthenticationFilter` granting `ROLE_MCP_CLIENT`) + Bucket4j 8.23.0 (OWASP LLM10 per-IP rate limiting for `POST /api/ai/query`)
- **Resilience**: Resilience4j 2.4.0 (`CircuitBreaker` + `TimeLimiter` on Java 25 Virtual Threads, controlled HTTP `503`, optional hybrid local Ollama fallback while keeping Query Cache & Fast-Path available)
- **Caching**: Spring Cache with Caffeine Cache Manager (including dedicated FinOps `aiQuery` cache: 15-min TTL, max 1000 entries)
- **Object Mapping**: MapStruct 1.7.0 & Lombok
- **API Documentation**: SpringDoc OpenAPI (Swagger UI v3)
- **Observability**: Spring Boot Actuator, Micrometer Prometheus (`SpatialAiMetrics`, Resilience4j metrics), and a ready-to-import Grafana dashboard ([`docs/monitoring/grafana-spatial-ai-dashboard.json`](docs/monitoring/grafana-spatial-ai-dashboard.json))
- **Containerization**: Multi-stage Dockerfile, Docker Compose
- **Testing**: JUnit 5, Mockito, Testcontainers (PostgreSQL), ArchUnit (architecture boundary rules), JaCoCo, AI Eval (`@Tag("ai-eval")`)
- **Architecture Decision Records**: [`docs/adr/`](docs/adr/) (`001`, `002`, `003`, `004`, `005`, `006`, `007`, `008`, `009`, `010`, `011`)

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

This page with recorded answers is also on GitHub Pages: [piratusss.github.io/Teryt](https://piratusss.github.io/Teryt/). `.github/workflows/pages.yml` publishes it.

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
> `POST /api/ai/query` returns `usedTools`, `fastPath`, `latencyMs`, `cached` (FinOps Query Cache `aiQuery` hit indicator), and `referencedTercCodes` (verified 7-digit TERC codes rendered on the interactive Leaflet map at `http://localhost:8080/ai-map.html`), and enforces per-IP rate limiting (default `10 req/min`, `burst=15` — exceeding the limit returns HTTP `429 Too Many Requests` with a `Retry-After` header). External MCP clients can connect via Streamable HTTP to `http://localhost:8080/mcp` (secured with `ROLE_ADMIN` or `MCP_API_KEY`, at most `120 req/min` with `burst=60` per client: `MCP_RATE_LIMIT_RPM`, `MCP_RATE_LIMIT_BURST`).