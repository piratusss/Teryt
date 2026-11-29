# Changelog

Wszystkie istotne zmiany w projekcie **Teryt** są dokumentowane w tym pliku.

Format bazuje na [Keep a Changelog](https://keepachangelog.com/pl/1.0.0/),
a projekt stosuje [Semantyczne Wersjonowanie](https://semver.org/lang/pl/).

All notable changes to the **Teryt** project will be documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [1.3.0] - 2026-11-29

### Dodano / Added
- **⚡ Wydajność: Indeksy trigramowe (`pg_trgm`) i obsługa bez polskich znaków (`unaccent`)**:
  - Migracja Flyway `V202611291400__Add_trgm_unaccent_and_spatial_indexes.sql`:
    - Aktywacja rozszerzeń `pg_trgm` oraz `unaccent`.
    - Funkcja pomocnicza `immutable_unaccent(text)` umożliwiająca indeksowanie zapytań bez znaków diakrytycznych.
    - Indeksy GIN trigramowe dla `simc (name)`, `ulic (name_1)` oraz `terc (name)` dla wariantów standardowych i unaccented.
    - Drastyczne przyspieszenie zapytań `LIKE '%fraza%'` (z kilkuset ms do pojedynczych ms).
  - Zapytania wyszukiwania w repozytoriach `SimcRepository`, `UlicRepository` i `TercRepository` wzbogacone o dopasowanie `unaccent` i limity.
- **⚡ Kompresja odpowiedzi HTTP (GZIP)**:
  - Włączono kompresję HTTP (`server.compression.enabled=true`) w `application.yaml` dla `application/json`, `application/geo+json` i `text/plain`.
  - Redukcja rozmiaru transferu wielkich odpowiedzi GeoJSON i list terytorialnych o 75–85%.
- **🔍 Wyszukiwarka Autocomplete / Typeahead**:
  - Nowy lekki endpoint `GET /v1/search/autocomplete?phrase={phrase}&limit=10&type=ALL` (obsługa również parametru `?q=`).
  - Zwraca zwarte podpowiedzi (`AutocompleteItem` / `AutocompleteResponse`) dla TERC, SIMC i ULIC ze ścieżką hierarchiczną (`sublabel`).
  - Nowa pamięć podręczna `autocomplete` w `CacheConfig`.
- **🏛️ Hierarchiczne Drzewo Terytorialne (TERC Tree & Children)**:
  - `GET /v1/terc/tree` oraz `GET /v2/terc/tree`: zwraca pełne, zagnieżdżone drzewo jednostek podziału administracyjnego (Województwo -> Powiaty -> Gminy) w jednym zapytaniu.
  - `GET /v1/terc/{code}/children` oraz `GET /v2/terc/{code}/children`: bezpośrednie pobieranie elementów podrzędnych dla danego kodu TERC (województwo -> powiaty, powiat -> gminy).
  - Model węzła drzewa `TercTreeNode` oraz buforowanie w Caffeine (`tercTree`).
- **🗺️ Rozszerzenie PostGIS (BBOX, Centroid, Simplify, Nearby)**:
  - `GET /v1/border/{tercCode}?simplify=0.005`: upraszczanie topologii geometrii granic w PostGIS (`ST_SimplifyPreserveTopology`), radykalnie zmniejszające wagę GeoJSON dla urządzeń mobilnych i map wektorowych.
  - Nowy endpoint `GET /v1/border/nearby?lat={lat}&lon={lon}&radiusKm=10&limit=10` wyszukujący granice w zadanym promieniu z użyciem PostGIS `ST_DWithin`.
  - Wzbogacenie odpowiedzi `BorderResponse` o standardowy prostokąt otaczający GeoJSON `bbox: [minLon, minLat, maxLon, maxLat]` oraz wyliczony punkt środkowy `centroid: {lat, lon}`.
- **📮 Inteligentny Parser Adresu (`/v1/verify-address/parse`)**:
  - Nowy endpoint `POST /v1/verify-address/parse` przyjmujący surowy, niestrukturyzowany ciąg adresu (np. `"ul. Marszałkowska 10/12, 00-001 Warszawa"`).
  - Automatyczna ekstrakcja kodu pocztowego, numeru budynku/lokalu, cechy ulicy oraz dopasowanie miejscowości (SIMC) i ulicy (ULIC).
  - Weryfikacja istnienia budynku w krajowej bazie referencyjnej oraz rozwiązanie pełnej hierarchii TERC.

---

## [1.2.0] - 2026-11-28

### Dodano / Added
- **Model temporalny dla SIMC i ULIC (SCD Type 2)**:
  - Migracja Flyway `V202611251610__Convert_simc_and_ulic_to_temporal.sql`: zastąpienie kluczy złożonych identyfikatorami UUID oraz przedziałami ważności `year_from` i `year_to`.
  - Tabele ewidencji roczników `simc_year` i `ulic_year` wraz z encjami `SimcYearEntity`, `UlicYearEntity` oraz repozytoriami `SimcYearRepository`, `UlicYearRepository`.
  - Indeksy wyszukiwania i temporalne: `idx_simc_temporal`, `idx_simc_code`, `idx_simc_name`, `idx_simc_hierarchy` oraz `idx_ulic_temporal`, `idx_ulic_code`, `idx_ulic_name`, `idx_ulic_hierarchy`.
  - Inteligentny import różnicowy (delta import) w `SimcImportService` i `UlicImportService` z zamykaniem przedziałów ważności (`year_to`) dla rekordów zmodyfikowanych lub usuniętych.
  - Zapis wsadowy `saveInBatches` z okresowym czyszczeniem `EntityManager` (`flush` i `clear`), zapobiegający problemom z pamięcią przy importowaniu setek tysięcy wierszy.
- **Wyszukiwanie przestrzenne PostGIS (Point-in-Polygon)**:
  - Migracja Flyway `V202611251600__Add_postgis_to_border.sql`: włączenie rozszerzenia PostGIS, dodanie natywnej kolumny `geom GEOMETRY(Geometry, 4326)` do tabeli `border` oraz przestrzennego indeksu GiST `idx_border_geom_gist`.
  - Trigger `trg_border_update_geom` synchronizujący automatycznie binarną geometrię PostGIS z tekstu GeoJSON podczas operacji `INSERT` lub `UPDATE`.
  - Nowy endpoint `GET /v1/border/locate?lat={lat}&lon={lon}` wyszukujący jednostki administracyjne zawierające podane współrzędne GPS za pomocą `ST_Contains`.
  - Metody `BorderRepository.findByCoordinates` oraz `BorderService.findByCoordinates`.
- **Asynchroniczny import danych i monitorowanie zadań (`ImportJobTracker`)**:
  - Konfiguracja `AsyncConfig` z dedykowaną pulą wątków `importTaskExecutor` (`ThreadPoolTaskExecutor`, `@EnableAsync`).
  - Serwis `ImportJobTracker` i model `ImportJobInfo` do monitorowania postępu zadań w tle (`PENDING`, `IN_PROGRESS`, `COMPLETED`, `FAILED`).
  - Asynchroniczne endpointy importu:
    - `POST /v1/simc/csv/upload-async`
    - `GET /v1/simc/csv/status/{jobId}`
    - `POST /v1/ulic/csv/upload-async`
    - `GET /v1/ulic/csv/status/{jobId}`
  - Endpointy wsadowego importu TERC w `TercImportController`: `POST /v1/terc/csv` (import wszystkich dostępnych plików z zasobów) oraz `POST /v1/terc/csv/reimport` (czyszczenie i ponowny pełny import).
- **Refaktoryzacja wyszukiwarki globalnej (SearchService)**:
  - Wydzielenie logiki budowy ścieżek hierarchicznych z `SearchController` do serwisu domenowego `SearchService`.
  - Model domenowy `SearchItem` oraz mapper `SearchResponseMapper` wygenerowany przez MapStruct.
  - Optymalizacja wsadowa `TercService.getNamesByTercCodes` eliminująca problem N+1 przy rozwiązywaniu nazw jednostek TERC.
  - Zestaw testów jednostkowych `SearchServiceTest`.
- **Nowe dane urzędowe i narzędzia**:
  - Oficjalne pliki CSV TERC dla lat: 2017, 2018, 2019, 2020, 2022, 2023, 2025 oraz 2026-11-25.
  - Oficjalny plik SIMC `SIMC_Urzedowy_2026-11-25.csv`.
  - Skompilowana migracja danych temporalnych TERC `V202611251430__Reimport_terc.sql`.
  - Skrypt `scripts/generate_terc_sql.py` w języku Python do automatycznego generowania migracji delta SQL z plików CSV.

### Zmieniono / Changed
- **Migracja do Spring Boot 4.2.0**:
  - Podniesienie wersji nadrzędnej `spring-boot-starter-parent` do `4.2.0` (Spring Framework 7, Hibernate 7, Jakarta EE 11).
  - Aktualizacja `spring-cloud-dependencies` do wersji `2026.0.0` oraz `springdoc-openapi-starter-webmvc-ui` do wersji `3.2.1`.
  - Dodanie modularnych zależności Spring Boot 4: `spring-boot-starter-flyway` (dla autokonfiguracji Flyway) oraz `spring-boot-starter-webmvc-test`.
  - Migracja adnotacji testowych z `@MockBean` na natywne `@MockitoBean` (`org.springframework.test.context.bean.override.mockito.MockitoBean`).
  - Aktualizacja pakietów adnotacji testowych MockMvc na `org.springframework.boot.webmvc.test.autoconfigure`.
  - Usunięcie przestarzałych importów i adnotacji JUnit 4 (`@RunWith(SpringRunner.class)`, `@Ignore`) na rzecz czystego JUnit 5 Jupiter.
- Encyjne modele danych `SimcEntity` oraz `UlicEntity` zaktualizowane do struktury temporalnej (`id UUID`, `yearFrom`, `yearTo`).
- Repozytoria `SimcRepository` i `UlicRepository` dostosowane do zapytań z zakresem temporalnym (`findBy...AndYear`, `findActiveByYear`).
- Kontroler `SearchController` uproszczony do delegacji do `SearchService` i `SearchResponseMapper`.
- Doprecyzowano reguły autoryzacji w `WebSecurityConfig` dla endpointów importowych `/v1/*/csv/**` oraz `/v1/*/import/**` (wymagana rola `ADMIN`).
- Zabezpieczono maper `BorderResponseMapper` przed pustymi wartościami TERC (`null safety`).
- Rozszerzono testy: `BorderControllerTestIT`, `BorderControllerTest`, `SimcServiceTest`, `UlicServiceTest`, `TercControllerTestIT`, `TercTemporalDeltaTestIT`.

### Usunięto / Removed
- Przestarzałe klasy kluczy złożonych: `SimcEntityPK`, `UlicEntityPK`, `TercEntityPK`.
- Usunięto stary plik `TERC_Adresowy_2021-10-08.csv`.

---

## [1.1.0] - 2026-11-24

### Dodano / Added
- **Model temporalny TERC**:
  - Migracja Flyway `V202611241530__Convert_terc_to_temporal.sql`: zastąpienie klucza złożonego `(code, year)` kluczem UUID oraz przedziałami `year_from`, `year_to`.
  - Tabela `terc_year` do ewidencjonowania roczników (`TercYearEntity`, `TercYearRepository`).
  - Indeksy `idx_terc_temporal`, `idx_terc_hierarchy`, `idx_terc_name`.
  - Inteligentny import różnicowy (SCD Type 2) w `TercImportService` z deduplikacją i zamykaniem okresu ważności.
  - Test integracyjny logiki delty: `TercTemporalDeltaTestIT`.
- **Bezpieczeństwo (Spring Security)**:
  - Konfiguracja `WebSecurityConfig` z bezstanowym zarządzaniem sesjami (`STATELESS`).
  - Publiczny dostęp do odczytu (`GET /v1/**`), weryfikacji adresów (`/v1/verify-address/**`), OpenAPI (`/swagger-ui/**`) i Actuatora (`/actuator/**`).
  - Zabezpieczenie endpointów importu rolą `ADMIN` i autoryzacją HTTP Basic.
- **Pamięć podręczna**:
  - Integracja `CaffeineCacheManager` z adnotacją `@EnableCaching` i deklaratywnym `@Cacheable`.
- **Architektura i jakość kodu**:
  - Testy architektoniczne **ArchUnit** (`ArchitectureTest`) weryfikujące separację warstw domain i endpoint.
  - Klasa pomocnicza `TerytCodeUtil` wraz z testami `TerytCodeUtilTest`.
  - Integracja metryk Prometheus (`micrometer-registry-prometheus`).
  - Automatyzacja CI: workflow GitHub Actions (`.github/workflows/ci.yml`).

### Zmieniono / Changed
- Aktualizacja stosu technologicznego:
  - Spring Boot `3.2.3` → `3.5.16`
  - Spring Cloud `2023.0.0` → `2025.0.3`
  - MapStruct `1.5.5.Final` → `1.6.3`
  - Testcontainers `1.19.6` → `1.21.4`
  - OWASP Dependency Check `9.0.9` → `13.0.0`
- Poprawiono literówkę w nazwach pakietów: `enpoint` → `endpoint`.
- Przeniesiono mappery DTO z warstwy domeny do warstwy endpoint.
- Zoptymalizowano `Dockerfile` (multi-stage build, nieuprzywilejowany użytkownik `appuser`).
- Zaktualizowano `docker-compose.yml` do obrazu `postgis/postgis:16-3.4-alpine` z mechanizmem `healthcheck`.

### Usunięto / Removed
- Przestarzała klasa `CacheStore` bazująca na bibliotece Google Guava Cache.

---

## [1.0.0] - 2024-03-21

### Dodano / Added
- Początkowa wersja aplikacji serwisu TERYT w oparciu o Spring Boot 3.2.3 oraz Java 21.
- Główne moduły funkcjonalne:
  - **TERC**: jednostki podziału terytorialnego (województwa, powiaty, gminy).
  - **SIMC**: katalog miejscowości.
  - **ULIC**: katalog ulic.
  - **Border**: granice administracyjne w GeoJSON/WKT.
  - **PostCode**: kody pocztowe PNA.
  - **Country**: rejestr państw.
  - **Geocoding**: klient usługi geokodowania Nominatim / OSM.
  - **Verification**: weryfikacja poprawności adresów i numerów budynków.
  - **Search**: wyszukiwarka jednostek ze ścieżką hierarchiczną.
- Tradycyjny model danych z kluczami złożonymi `(code, year)` powielającymi rekordy przy każdym imporcie rocznika.
- Własna pamięć podręczna `CacheStore` bazująca na Google Guava.
- Migracje Flyway inicjalizujące schemat bazy PostgreSQL.
- Testy jednostkowe oraz integracyjne z wykorzystaniem kontenerów Testcontainers.
