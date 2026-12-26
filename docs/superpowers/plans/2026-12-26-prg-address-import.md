# PRG Address Import Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Załadować adresy PRG do `buildings` i oprzeć na nich weryfikację adresów.

**Architecture:** Czytnik StAX zamienia plik GML z archiwum na strumień rekordów. Serwis ładuje je przez `COPY` do tabeli tymczasowej i jednym `INSERT ... SELECT` do `buildings`, po województwie na transakcję. Weryfikacja korzysta z nowego klucza `(simc, ulic, house_no_norm)`.

**Tech Stack:** Java 25, Spring Boot 4.2, StAX z JDK, pgjdbc `PGCopyOutputStream`, PostGIS, Testcontainers. Bez nowych zależności.

**Spec:** `docs/superpowers/specs/2026-12-26-prg-address-import-design.md`

## Global Constraints

- Maven wymaga `JAVA_HOME='C:\Users\Adria\.jdks\corretto-25.0.3'`; w PowerShell argumenty `-D` z kropką w cudzysłowie.
- Reguły `ArchitectureTest`: `domain` nie zależy od `endpoint`, `endpoint` nie sięga do `repository`, nazwy `*Service`, `*Repository`, `*Controller` w swoich pakietach.
- Plik GML i archiwum nigdy nie są wczytywane do pamięci w całości.
- StAX: `SUPPORT_DTD=false`, `IS_SUPPORTING_EXTERNAL_ENTITIES=false`.
- „Aktualny” rejestr to `year_to IS NULL`.
- `data/` jest w `.gitignore`; żaden commit nie zawiera danych PRG poza małym plikiem testowym.
- Commit po zadaniu dopiero po zgodzie użytkownika.

Skróty ścieżek: `J` = `src/main/java/pl/apiraszewski/app/teryt`, `T` = `src/test/java/pl/apiraszewski/app/teryt`.

## Review Focus

1. Import przy pustej lub niepasującej tabeli SIMC: stare adresy zostają, zadanie `FAILED` (Task 3).
2. Ucięty lub uszkodzony plik GML: bieżące województwo bez zmian (Task 3).
3. `file=../../etc/passwd` lub ścieżka bezwzględna: `400`, nic nie jest otwierane (Task 4).
4. Nieznana ulica w miejscowości z adresami bez ulic: brak fałszywego `true` (Task 5).
5. Klient podaje `12a` i `12A` w jednym zapytaniu: dwie pozycje w odpowiedzi, bez wyjątku (Task 5).

---

### Task 1: Schemat i ujednolicanie numerów

**Files:**
- Create: `src/main/resources/db/migration/V202612261300__Extend_buildings_with_prg.sql`
- Create: `J/verification/domain/model/HouseNumber.java`
- Modify: `J/verification/domain/model/entity/BuildingEntity.java`
- Test: `T/verification/domain/model/HouseNumberTest.java`

**Interfaces:**
- Produces: `static String HouseNumber.normalize(String raw)`; tabele z kroku 3.

- [ ] **Step 1: Test**

```java
@ParameterizedTest
@CsvSource({"12a,12A", "' 34 A ',34A", "10/12,10/12", "2-oficyna,2-OFICYNA", "5ł,5Ł"})
void normalizes(String raw, String expected) {
  assertEquals(expected, HouseNumber.normalize(raw));
}
```

- [ ] **Step 2:** `.\mvnw.cmd test "-Dtest=HouseNumberTest"`. Oczekiwane: błąd kompilacji.
- [ ] **Step 3: Implementacja.** `normalize` usuwa `\s+` i zmienia na wielkie litery z `Locale.ROOT`; `null` zwraca `null`. Migracja:

```sql
ALTER TABLE buildings
    ALTER COLUMN id TYPE BIGINT,
    ADD COLUMN prg_id        UUID                  NOT NULL,
    ADD COLUMN house_no_norm VARCHAR(20)           NOT NULL,
    ADD COLUMN post_code     VARCHAR(6),
    ADD COLUMN geom          GEOMETRY(Point, 4326) NOT NULL,
    ADD COLUMN version_date  DATE;
ALTER SEQUENCE buildings_id_seq AS BIGINT;

DROP INDEX idx_simc;
DROP INDEX idx_ulic;
DROP INDEX idx_teryt;
DROP INDEX idx_house_no;
CREATE UNIQUE INDEX uq_buildings_prg_id ON buildings (prg_id);
CREATE INDEX idx_buildings_address ON buildings (simc, ulic, house_no_norm);

CREATE TABLE building_import
(
    voivodeship CHAR(2) PRIMARY KEY,
    source_file VARCHAR(255) NOT NULL,
    imported_at TIMESTAMP    NOT NULL,
    loaded      INTEGER      NOT NULL,
    rejected    INTEGER      NOT NULL
);

CREATE TABLE building_import_rejection
(
    id          BIGSERIAL PRIMARY KEY,
    voivodeship CHAR(2)     NOT NULL REFERENCES building_import (voivodeship) ON DELETE CASCADE,
    prg_id      UUID,
    reason      VARCHAR(20) NOT NULL,
    simc        VARCHAR(20),
    place       VARCHAR(100),
    street      VARCHAR(205),
    house_no    VARCHAR(50)
);
CREATE INDEX idx_building_import_rejection_voivodeship ON building_import_rejection (voivodeship);
```

W encji dodać `prgId`, `houseNoNorm`, `postCode`, `versionDate`; `geom` pominąć, bo zapis idzie przez `COPY`.

- [ ] **Step 4:** `.\mvnw.cmd test "-Dtest=HouseNumberTest,AddressParserTestIT"`. Oczekiwane: PASS, co potwierdza też migrację na danych testowych.
- [ ] **Step 5: Commit** `Extend buildings table for PRG addresses`

### Task 2: Czytnik GML

**Files:**
- Create: `J/verification/domain/model/PrgAddress.java`, `J/verification/domain/service/PrgAddressReader.java`
- Create: `src/test/resources/prg/02_test.gml`
- Test: `T/verification/domain/service/PrgAddressReaderTest.java`

**Interfaces:**
- Produces:
  - `record PrgAddress(UUID prgId, String simc, String placeName, String ulic, String streetName, String houseNumber, String postCode, Double northing, Double easting, LocalDate versionDate)`; puste elementy są `null`, wartości nieoczyszczone.
  - `@Component PrgAddressReader` z `void read(InputStream gml, Consumer<PrgAddress> consumer) throws XMLStreamException`.

Plik testowy ma format z PRG (`gml:featureMember`, przestrzenie `prgad` i `gml`) i te adresy:

| # | Miejscowość (SIMC, TERYT PRG) | Ulica (ULIC) | Numer | Kod | Uwagi |
|---|---|---|---|---|---|
| 1 | Bolesławiec (0935989, 0201011) | Polna (17011) | `7a` | `59-700` | `gml:pos` = `274352 391551` |
| 2 | Tomisław (0191856, 0201053) | – | `5` | `null` | tekst „null” |
| 3 | Wrocław (0986283, 0264011) | Powstańców Śląskich (17366) | `10/12` | `00-000` | |
| 4 | Bolesławiec | Akacjowa & Dębowa (pusty) | `1` | `59-700` | w XML `&amp;` |
| 5 | Templewo PGR (pusty) | – | `1` | `59-700` | do odrzucenia |
| 6 | Bolesławiec | Polna (17011) | `10/12` | `59-700` | |

Dane testowe nie mają ulic Wrocławia, ale kod 17366 występuje w nich w innej miejscowości, więc adres nr 3 zachowa `ulic`. Testy `/parse` używają dlatego Bolesławca.

- [ ] **Step 1: Testy**
  - `readsAddressWithStreetAndPlace`: pierwszy rekord ma `simc="0935989"`, `ulic="17011"`, `streetName="Polna"`, `houseNumber="7a"`, `northing=274352.0`, `easting=391551.0`.
  - `readsAllAddressesInOrder`: 6 rekordów; nr 2 ma `ulic` i `streetName` `null`; nr 4 ma `streetName="Akacjowa & Dębowa"` i `ulic=null`; nr 5 ma `simc=null`.
  - `rejectsDanglingReference`: `href` do nieistniejącej miejscowości rzuca `IllegalStateException` z tym `href` w komunikacie.
  - `doesNotResolveExternalEntities`: dokument z `<!DOCTYPE ... SYSTEM "file:///...">` nie zwraca treści pliku.
  - `failsOnTruncatedFile`: pierwsza połowa pliku testowego rzuca `XMLStreamException`.
- [ ] **Step 2:** `.\mvnw.cmd test "-Dtest=PrgAddressReaderTest"`. Oczekiwane: błąd kompilacji.
- [ ] **Step 3: Implementacja.** `XMLStreamReader`; miejscowości i ulice w `HashMap` po `gml:id`; adres jest przekazywany przy końcu `AD_PunktAdresowy`. `adres2` w ulicach pomijać bez zapamiętywania. `versionDate` to 10 pierwszych znaków `poczatekWersjiObiektu`.
- [ ] **Step 4:** To samo polecenie. Oczekiwane: PASS.
- [ ] **Step 5: Commit** `Add streaming reader for PRG address files`

### Task 3: Ładowanie województwa

**Files:**
- Create: `J/verification/domain/model/repository/BuildingImportRepository.java` (`@Repository`, `JdbcTemplate`)
- Create: `J/verification/domain/service/BuildingImportService.java`
- Create: `J/verification/domain/model/BuildingImportReport.java`
- Test: `T/verification/domain/service/BuildingImportServiceTestIT.java`

**Interfaces:**
- Consumes: `PrgAddressReader.read`, `HouseNumber.normalize`.
- Produces:
  - `record BuildingImportReport(String voivodeship, String sourceFile, LocalDateTime importedAt, int loaded, int rejected, List<Rejection> rejections)` z `record Rejection(UUID prgId, String reason, String simc, String place, String street, String houseNo)`.
  - `BuildingImportReport BuildingImportService.importVoivodeship(String voivodeship, String sourceFile, InputStream gml)`, jedna transakcja z `TransactionTemplate`.
  - `List<BuildingImportReport> BuildingImportService.getReports()`, najwyżej 1000 odrzuceń na województwo.
  - `boolean BuildingImportRepository.isImported(String voivodeship)`.
  - Powody: `NO_SIMC`, `UNKNOWN_SIMC`, `BAD_HOUSE_NUMBER` (brak lub ponad 20 znaków), `NO_LOCATION`.
  - `double BuildingImportService.MAX_REJECTED_RATIO = 0.01`, stosowany od 1000 adresów w pliku; mniejsze pliki sprawdza tylko warunek „załadowano 0”.

- [ ] **Step 1: Testy**
  - `loadsAddressesWithRegisterCodes`: raport `loaded=5`, `rejected=1`, powód `NO_SIMC`. Tomisław ma `teryt='0201052'` (z SIMC, nie `0201053`) i `post_code IS NULL`. Adres nr 1 ma `house_no='7a'`, `house_no_norm='7A'`, a `ST_X(geom)` i `ST_Y(geom)` to `17.475939` i `50.326332` z dokładnością `1e-6`. Adres nr 4 ma `ulic IS NULL` i `street='Akacjowa & Dębowa'`.
  - `repeatedImportReplacesVoivodeship`: drugi import daje nadal 5 wierszy i jeden wpis w `building_import`.
  - `importKeepsOtherVoivodeships`: ręcznie wstawiony wiersz z `voivodeship='16'` zostaje.
  - `keepsOldDataWhenNothingMatchesRegister`: po poprawnym imporcie plik wyłącznie z adresem nr 5 rzuca `IllegalStateException`, a 5 wierszy zostaje.
  - `keepsOldDataWhenFileIsTruncated`: to samo dla uciętego pliku.

  Dwa ostatnie potrzebują prawdziwego rollbacku: `@Transactional(propagation = NOT_SUPPORTED)` na metodzie i czyszczenie obu tabel w `@AfterEach`.
- [ ] **Step 2:** `.\mvnw.cmd test "-Dtest=BuildingImportServiceTestIT"`. Oczekiwane: błąd kompilacji.
- [ ] **Step 3: Implementacja.** Kolejność w transakcji:
  1. `CREATE TEMP TABLE IF NOT EXISTS prg_stage (...) ON COMMIT DROP`, potem `TRUNCATE prg_stage`.
  2. `COPY prg_stage FROM STDIN` przez `PGCopyOutputStream` na połączeniu z `JdbcTemplate.execute(ConnectionCallback)` po `unwrap(PGConnection.class)`. Format tekstowy: `\N` dla `null`, ucieczka `\`, tabulatora i końców linii. Przy wyjątku przerwać `COPY`.
  3. `ANALYZE prg_stage`, usunięcie wierszy województwa z `buildings` i `building_import`.
  4. Zapis z rejestrami:

```sql
INSERT INTO buildings (prg_id, teryt, voivodeship, district, community, simc, location,
                       ulic, street, house_no, house_no_norm, post_code, geom, version_date)
SELECT p.prg_id, s.code, s.voivodeship, s.district, s.community, s.symbol, p.place,
       u.sym_ul, p.street, p.house_no, p.house_no_norm,
       CASE WHEN p.post_code ~ '^\d{2}-\d{3}$' AND p.post_code <> '00-000' THEN p.post_code END,
       ST_Transform(ST_SetSRID(ST_MakePoint(p.easting, p.northing), 2180), 4326), p.version_date
FROM prg_stage p
JOIN simc s ON s.symbol = p.simc AND s.year_to IS NULL
LEFT JOIN (SELECT DISTINCT sym_ul FROM ulic WHERE year_to IS NULL AND sym_ul ~ '^\d{5}$') u ON u.sym_ul = p.ulic
WHERE p.house_no_norm IS NOT NULL AND p.easting IS NOT NULL AND p.northing IS NOT NULL;
```

  5. Zapis raportu i odrzuconych, potem bezpiecznik. `loaded + rejected` musi równać się liczbie rekordów z czytnika, inaczej wyjątek.
- [ ] **Step 4:** To samo polecenie. Oczekiwane: PASS.
- [ ] **Step 5: Commit** `Load PRG addresses into buildings`

### Task 4: Endpoint administratora

**Files:**
- Create: `J/verification/domain/service/BuildingImportJobService.java`, `J/verification/endpoint/BuildingImportController.java`
- Create: `J/infrastructure/config/PrgImportProperties.java` (`prg.import.directory`), `J/infrastructure/exception/ImportInProgressException.java`
- Modify: `AppExceptionHandler.java` (409, jak `ReindexInProgressException`), `application.yaml`, `docker-compose.yml` (`./data:/app/data:ro`)
- Test: `T/verification/endpoint/BuildingImportControllerTestIT.java`, `T/verification/domain/service/BuildingImportJobServiceTest.java`

**Interfaces:**
- Consumes: `BuildingImportService.importVoivodeship`, `getReports`, `ImportJobTracker`.
- Produces: `ImportJobInfo BuildingImportJobService.start(String file, Set<String> voivodeships)`; pusty zbiór oznacza wszystkie.

- [ ] **Step 1: Testy**
  - Jednostkowe, na małym zipie w `@TempDir`: `importsOnlyRequestedVoivodeships`; `importsAllWhenNoneRequested`; `rejectsFileOutsideDirectory` dla `../x.zip` i ścieżki bezwzględnej; `rejectsMissingVoivodeship`; `secondStartThrowsWhileRunning`; `releasesLockAfterFailure`; `failureMessageListsFinishedVoivodeships`.
  - HTTP: bez logowania `401`; admin `202` z `jobId`; `file=../../etc/passwd` `400`; nieznany `jobId` `404`; `GET /report` `200`.
- [ ] **Step 2:** `.\mvnw.cmd test "-Dtest=BuildingImportJobServiceTest,BuildingImportControllerTestIT"`. Oczekiwane: błąd kompilacji.
- [ ] **Step 3: Implementacja.** `start` sprawdza parametry i archiwum synchronicznie (`IllegalArgumentException` → `400`), zajmuje `AtomicBoolean` i zleca pracę do `importTaskExecutor` przez `execute`, nie przez `@Async` w tej samej klasie. Wpisy zip pasują do `^(\d{2})_.*\.gml$`. Blokada zwalniana w `finally`, także gdy executor odrzuci zadanie.
- [ ] **Step 4:** To samo polecenie oraz `"-Dtest=ArchitectureTest"`. Oczekiwane: PASS.
- [ ] **Step 5: Commit** `Add admin endpoint for the PRG address import`

### Task 5: Weryfikacja na danych PRG

**Files:**
- Modify: `J/verification/domain/service/AddressVerificationService.java`, `J/verification/domain/model/repository/AddressVerificationRepository.java`, `J/verification/endpoint/model/AddressVerificationResponse.java` (`Boolean exists`), `J/verification/endpoint/mapper/AddressVerificationResponseMapper.java`
- Modify: `J/simc/domain/model/repository/SimcRepository.java`, `J/simc/domain/service/SimcService.java`
- Delete: `BuildingExistsProjection.java`
- Test: `T/verification/domain/service/AddressVerificationServiceTest.java`, `T/verification/endpoint/AddressVerificationTestIT.java`

**Interfaces:**
- Consumes: `BuildingImportRepository.isImported`, `HouseNumber.normalize`.
- Produces:
  - `Optional<SimcEntity> SimcService.findCurrentBySymbol(String symbol)`
  - `SimcEntity SimcService.cityOf(SimcEntity place)`: miasto dla `rm` 95/98, inaczej ten sam obiekt.
  - `Set<String> AddressVerificationRepository.findOnStreet(String simc, String ulic, Collection<String> normalized)` i `findWithoutStreet(String simc, Collection<String> normalized)`.
  - `Map<String, Boolean> verifyAddressExists(...)` bez zmiany sygnatury; wartości mogą być `null`, więc `LinkedHashMap`, nie `Collectors.toMap`.

- [ ] **Step 1: Testy integracyjne** (po imporcie `02_test.gml` w `@BeforeEach`)

| Test | TERYT / SIMC / ULIC / numer | Wynik |
|---|---|---|
| `confirmsIgnoringCase` | 0201011 / 0935989 / 17011 / `7A`, `7a` | dwie pozycje `true` |
| `acceptsUrbanRuralCommuneCode` | 0201053 / 0191856 / – / `5` | `true` |
| `resolvesCityDistrict` | 0264039 / 0986544 / 17366 / `10/12` | `true` |
| `addressWithoutStreetDoesNotConfirmStreet` | 0201052 / 0191856 / 17011 / `5` | `false` |
| `blankStreetMeansNoStreet` | 0201052 / 0191856 / `""` / `5` | `true` |
| `streetWithoutCodeIsNotAddressWithoutStreet` | 0201011 / 0935989 / – / `1` | `false` |
| `wrongCommuneIsRejected` | 0202011 / 0935989 / 17011 / `7a` | `false` |
| `unknownPlaceIsRejected` | 0201011 / 9999999 / – / `1` | `false` |
| `returnsNullWithoutImport` | jak pierwszy, bez importu | `null` |

  Parser: `parseConfirmsKnownAddress` dla `ul. Polna 7a, 59-700 Bolesławiec` daje `buildingExists=true`; `parseConfirmsAddressInPlaceWithoutStreets` dla `Tomisław 5` daje `buildingExists=true`, `houseNumber=5`, `streetName=null`, `status=SUCCESS`; `parseDoesNotConfirmUnknownStreet` dla `ul. Nieistniejąca 5, Tomisław` daje `null`.
  Istniejący `testVerifyAddressExistsWithDuplicates` dostosować do nowych metod, zostawiając asercje.
- [ ] **Step 2:** `.\mvnw.cmd test "-Dtest=AddressVerificationServiceTest,AddressVerificationTestIT"`. Oczekiwane: FAIL.
- [ ] **Step 3: Implementacja** reguł 1–6 z sekcji „Weryfikacja” oraz statusu `SUCCESS` dla potwierdzonego adresu bez ulicy i `buildingExists=null`, gdy `parsed.street() == null && parsed.streetType() != null`.
- [ ] **Step 4:** To samo polecenie plus `AddressParserTestIT,AddressParserCasesTestIT`. Oczekiwane: PASS.
- [ ] **Step 5: Commit** `Verify addresses against PRG data`

### Task 6: Numer mieszkania po ukośniku

**Files:**
- Modify: `J/verification/domain/service/AddressVerificationService.java`
- Test: `T/verification/endpoint/AddressVerificationTestIT.java`

- [ ] **Step 1: Testy**
  - `ul. Polna 7a/3, Bolesławiec` → `houseNumber="7a"`, `apartmentNumber="3"`, `buildingExists=true`.
  - `ul. Polna 10/12, Bolesławiec` → `houseNumber="10/12"`, `apartmentNumber=null`, `buildingExists=true`.
  - `ul. Polna 99/3, Bolesławiec` → `houseNumber="99/3"`, `buildingExists=false`.
- [ ] **Step 2:** Uruchomić. Oczekiwane: pierwszy test FAIL.
- [ ] **Step 3: Implementacja.** Tylko gdy pełny numer dał `false`, zawiera jeden `/`, a `apartmentNumber` jest pusty: sprawdzić część przed `/`; przy `true` podmienić oba pola.
- [ ] **Step 4:** Uruchomić z `AddressParserCasesTestIT`. Oczekiwane: PASS.
- [ ] **Step 5: Commit** `Recognise flat numbers after a slash`

### Task 7: Pełne dane i dokumentacja

**Files:**
- Create: `docs/adr/009-prg-address-import.md`
- Modify: `CHANGELOG.md`, `README.md` (PL i EN), `docs/ROADMAP.md` (P2-5, P4-2), `AGENTS.md` (moduł `verification`, tabela `buildings`)

- [ ] **Step 1:** Jednorazowy kontener z pełnymi rejestrami (wszystkie `db/migration` i `db/data` w kolejności wersji przez `psql`), aplikacja z `--spring.flyway.enabled=false`. Nie używać `teryt-db`.
- [ ] **Step 2:** Import `voivodeships=16`. Oczekiwane: `COMPLETED`, `loaded + rejected = 231301`.
- [ ] **Step 3:** Import bez `voivodeships`. Oczekiwane: suma `loaded + rejected = 8645850`, `rejected = 175`, wszystkie `NO_SIMC`. Zapisać czas, `pg_total_relation_size('buildings')` i największe zużycie pamięci.
- [ ] **Step 4:** Sprawdzić przez API po jednym adresie z Warszawy (SIMC dzielnicy), z gminy miejsko-wiejskiej i ze wsi bez ulic oraz jeden nieistniejący. Numery wziąć z tabeli.
- [ ] **Step 5:** Pełny zestaw testów w trzech równoległych częściach `surefire:test` z osobnym `-DtempDir` po jednym `test-compile`. Oczekiwane: 0 błędów.
- [ ] **Step 6:** Dokumentacja: ADR z wariantami A/B/C, `CHANGELOG` z `exists: null` jako zmianą kontraktu, `ROADMAP` ze zmierzonym czasem i rozmiarem.
- [ ] **Step 7:** Usunąć kontener. **Commit** `Document the PRG address import`
