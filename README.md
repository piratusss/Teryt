# Teryt — Serwis Danych Terytorialnych i Adresowych / Territorial and Address Data Service

[![Java 21](https://img.shields.io/badge/Java-21-orange.svg)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.16-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-PostGIS-blue.svg)](https://www.postgresql.org/)
[![License](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)

* [🇵🇱 Wersja Polska](#-wersja-polska)
  * [O projekcie](#o-projekcie)
  * [Główne moduły](#główne-moduły)
  * [Architektura i stos technologiczny](#architektura-i-stos-technologiczny)
  * [Wersje i historia zmian](#wersje-i-historia-zmian)
    * [Wersja 1.0.0 (Stan z Git)](#wersja-100-stan-z-git)
    * [Wersja 1.1.0 (Aktualne zmiany niezatwierdzone)](#wersja-110-aktualne-zmiany-niezatwierdzone)
  * [Wymagania systemowe](#wymagania-systemowe)
  * [Uruchomienie projektu](#uruchomienie-projektu)
  * [Endpointy API i przykłady](#endpointy-api-i-przykłady)
* [🇬🇧 English Version](#-english-version)
  * [About the Project](#about-the-project)
  * [Core Modules](#core-modules)
  * [Architecture & Tech Stack](#architecture--tech-stack)
  * [Versions & Changelog](#versions--changelog)
    * [Version 1.0.0 (Committed State)](#version-100-committed-state)
    * [Version 1.1.0 (Uncommitted Changes)](#version-110-uncommitted-changes)
  * [Prerequisites](#prerequisites)
  * [Getting Started](#getting-started)
  * [API Endpoints & Usage](#api-endpoints--usage)

---

# 🇵🇱 Wersja Polska

## O projekcie

**Teryt** to nowoczesna usługa backendowa zbudowana w oparciu o framework **Spring Boot 3** oraz **Java 21**. Aplikacja zapewnia kompleksowe API do zarządzania, importu, wyszukiwania, analizy przestrzennej oraz weryfikacji danych z **Krajowego Rejestru Urzędowego Podziału Terytorialnego Kraju (TERYT)**, prowadzonego przez Główny Urząd Statystyczny (GUS), a także powiązanych rejestrów adresowych (PRG, kody pocztowe PNA) i geolokalizacyjnych (OpenStreetMap / Nominatim).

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

3. **ULIC (Centralny Katalog Ulic)**
   - Rejestr ulic, placów, rond, alei w podziale na miejscowości i gminy.
   - Wyszukiwanie ulic według identyfikatorów i nazw.

4. **Border (Granice Administracyjne / GIS)**
   - Geometrie granic województw, powiatów i gmin.
   - Przechowywanie danych w formacie przestrzennym (PostGIS / WKT / GeoJSON).
   - Wsparcie dla systemów mapowych i analityki geoprzestrzennej.

5. **PostCode (Kody Pocztowe)**
   - Powiązanie kodów Pocztowych Numerów Adresowych (PNA) z jednostkami TERC, miejscowościami i ulicami.

6. **Verification (Weryfikacja Adresów)**
   - Walidacja istnienia adresu oraz numeru porządkowego budynku w oparciu o bazy referencyjne.
   - Zbiorcza weryfikacja wielu numerów dla danej ulicy/miejscowości.

7. **Search (Wyszukiwarka Globalna)**
   - Elastyczne wyszukiwanie jednostek terytorialnych z automatycznym uzupełnianiem hierarchii (pełna ścieżka od województwa po gminę).

8. **Country (Katalog Państw)**
   - Słownik państw świata z kodami ISO i nazwami.

9. **Geocoding (Integracja Nominatim / OSM)**
   - Klient usługi geokodowania Nominatim umożliwiający zamianę adresów na współrzędne geograficzne i odwrotnie.

---

## Architektura i stos technologiczny

- **Język i środowisko uruchomieniowe**: Java 21 (Eclipse Temurin)
- **Framework**: Spring Boot 3.5.16 (poprzednio 3.2.3)
- **Warstwa danych**: Spring Data JPA, Hibernate, PostgreSQL z rozszerzeniem PostGIS
- **Migracje bazy danych**: Flyway
- **Bezpieczeństwo**: Spring Security (stateless HTTP Basic / reguły RBAC)
- **Pamięć podręczna (Cache)**: Spring Cache + Caffeine (zastąpiło in-memory Guava Cache)
- **Mapowanie obiektów**: MapStruct 1.6.3 + Lombok
- **Dokumentacja API**: SpringDoc OpenAPI (Swagger UI v3)
- **Metryki i monitoring**: Spring Boot Actuator + Micrometer Prometheus
- **Konteneryzacja**: Multi-stage Dockerfile, Docker Compose
- **Testy**: JUnit 5, Mockito, Testcontainers (PostgreSQL), ArchUnit (testy architektury warstwowej), JaCoCo

---

## Wersje i historia zmian

### Wersja 1.0.0 (Stan z Git)
*Wersja bazowa zarejestrowana w historii repozytorium git.*

- **Fundament aplikacji**: Wstępna implementacja oparta o Spring Boot 3.2.3 i Java 21.
- **Implementacja modułów**: Bazowe kontrolery i serwisy dla TERC, SIMC, ULIC, Border, PostCode, Country, Geocoding, Search, Verification.
- **Model danych TERC**: Tradycyjny klucz złożony `(code, year)` — każdy rok importu tworzył pełną kopię danych w tabeli `terc`.
- **Pamięć podręczna**: Własna generyczna klasa pomocnicza `CacheStore<T>` bazująca na Google Guava Cache.
- **Baza danych**: Skrypty migracyjne Flyway tworzące podstawowe tabele terytorialne w PostgreSQL.
- **Brak autoryzacji**: Endpointy administracyjne importu danych były otwarte.
- **Testy**: Testy jednostkowe oraz integracyjne z wykorzystaniem kontenerów Testcontainers (PostgreSQL).

---

### Wersja 1.1.0 (Aktualne zmiany niezatwierdzone)
*Najnowsza wersja wprowadzająca istotne optymalizacje wydajnościowe, model temporalny oraz zabezpieczenia.*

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

## Wymagania systemowe

- **Java**: JDK 21 (rekomendowany Eclipse Temurin 21)
- **Maven**: 3.9+ (lub dołączony wrapper `mvnw`)
- **Docker & Docker Compose**: do uruchomienia bazy PostgreSQL/PostGIS

---

## Uruchomienie projektu

### 1. Uruchomienie bazy danych (Docker)
```bash
docker-compose up -d db-postgresql
```

### 2. Budowanie i uruchomienie aplikacji lokalnie
```bash
# Uruchomienie z profilem local
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

### 3. Uruchomienie całości w kontenerach Docker
```bash
docker-compose up --build
```

Aplikacja będzie dostępna pod adresem: `http://localhost:8080`.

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

#### Import pliku TERC CSV (wymaga uprawnień ADMIN):
```bash
curl -X POST "http://localhost:8080/v1/terc/csv/import" \
     -u admin:admin \
     -F "file=@TERC_Urzedowy_2025.csv"
```

---
---

# 🇬🇧 English Version

## About the Project

**Teryt** is an enterprise-grade backend service built with **Spring Boot 3** and **Java 21**. It delivers a high-performance REST API for managing, querying, importing, analyzing spatial boundaries, and verifying data from Poland's **National Official Register of Territorial Division (TERYT)** maintained by the Central Statistical Office of Poland (GUS), as well as related postal (PNA) and address registers (PRG, EMUiA) and geocoding services (OpenStreetMap / Nominatim).

Key problems solved:
- **Historical versioning** of administrative divisions (border changes, municipality merges and dissolutions across years).
- **High-performance hierarchical search** (Voivodeship → District → Commune → Locality → Street).
- **Address & building number verification** against official reference datasets.
- **GIS boundary management** (spatial geometries) for maps and analytical processing.

---

## Core Modules

1. **TERC (Territorial Division Registry)**
   - Voivodeships (1st tier), Districts/Powiaty (2nd tier), and Communes/Gminy (3rd tier).
   - Complete hierarchical paths and TERC code representations.
   - Deep search with full path resolution (`search/details`).
   - Official CSV import with historical tracking.

2. **SIMC (System of Locality Identifiers and Names)**
   - Catalog of standard localities and sub-localities (settlements, hamlets, city districts).
   - Linking localities to their respective TERC entities.

3. **ULIC (Central Street Catalog)**
   - Official register of streets, squares, and avenues linked to cities and communes.

4. **Border (Administrative GIS Boundaries)**
   - Vector geometries for Polish administrative boundaries.
   - Spatial storage using PostGIS / WKT / GeoJSON for map rendering and GIS calculations.

5. **PostCode (Postal Codes)**
   - Mapping Polish Postal Code Numbers (PNA) to territorial units and streets.

6. **Verification (Address Verification)**
   - Verifies whether specific building house numbers exist for a given TERYT, SIMC, and ULIC combination.
   - Batch verification support for high-throughput validations.

7. **Search (Global Search Engine)**
   - Unified search across territorial entities with automatic path enrichment.

8. **Country (Countries Directory)**
   - Global country directory with ISO codes and multi-lingual naming.

9. **Geocoding (Nominatim / OSM Integration)**
   - Nominatim geocoding client for converting addresses to geographic coordinates.

---

## Architecture & Tech Stack

- **Runtime & Language**: Java 21 (Eclipse Temurin)
- **Framework**: Spring Boot 3.5.16 (upgraded from 3.2.3)
- **Database**: PostgreSQL with PostGIS extension, Spring Data JPA, Hibernate
- **Database Migrations**: Flyway
- **Security**: Spring Security (Stateless, HTTP Basic, Role-based access control)
- **Caching**: Spring Cache with Caffeine Cache Manager (replacing legacy Guava cache)
- **Object Mapping**: MapStruct 1.6.3 & Lombok
- **API Documentation**: SpringDoc OpenAPI (Swagger UI v3)
- **Observability**: Spring Boot Actuator & Micrometer Prometheus
- **Containerization**: Multi-stage Dockerfile, Docker Compose
- **Testing**: JUnit 5, Mockito, Testcontainers (PostgreSQL), ArchUnit (architecture boundary rules), JaCoCo

---

## Versions & Changelog

### Version 1.0.0 (Committed State)
*The baseline release recorded in the repository commit history.*

- **Foundation**: Initial architecture on Spring Boot 3.2.3 and Java 21.
- **Module Set**: Initial implementations of TERC, SIMC, ULIC, Border, PostCode, Country, Geocoding, Search, and Verification modules.
- **Data Model**: Classical composite key `(code, year)` for TERC — importing a new year created a full duplicate set of all territorial rows.
- **Caching**: Custom `CacheStore<T>` wrapper implemented using Google Guava Cache.
- **Flyway Migrations**: Baseline database schemas for territorial registers.
- **Security**: Unrestricted administrative endpoints.
- **Testing**: Integration tests running against real PostgreSQL containers via Testcontainers.

---

### Version 1.1.0 (Uncommitted Changes)
*The current working release delivering temporal data modeling, Spring Security, modern caching, and architecture governance.*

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

## Prerequisites

- **Java**: JDK 21 (Eclipse Temurin 21 recommended)
- **Maven**: 3.9+ (or use the included `./mvnw` wrapper)
- **Docker & Docker Compose**: for local PostgreSQL/PostGIS database execution

---

## Getting Started

### 1. Start Database Container
```bash
docker-compose up -d db-postgresql
```

### 2. Run the Application Locally
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

### 3. Run Entire Stack with Docker Compose
```bash
docker-compose up --build
```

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

#### Import TERC CSV file (Requires ADMIN credentials):
```bash
curl -X POST "http://localhost:8080/v1/terc/csv/import" \
     -u admin:admin \
     -F "file=@TERC_Urzedowy_2025.csv"
```