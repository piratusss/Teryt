# Plan poprawek i postęp prac

Aktualizacja: 2026-12-28, wersja 1.7.0. Dokument powstał po przeglądzie kodu z 2026-12-25 (wersja 1.5.0, commit `45d36a7`) i opisuje, co wymaga poprawy, w jakiej kolejności i co już zrobiono.

**Wniosek z przeglądu:** najpoważniejsze błędy były w miejscach prawie nieprzetestowanych: w imporcie SIMC/ULIC i w parserze adresów. Są naprawione. Otwarte zostały tylko tematy, które wymagają decyzji (etap 5).

## Postęp

| Etap | Zakres | Zrobione | Status |
|---|---|---|---|
| 0 | Przegląd i konfiguracja pracy z Claude Code | 3/3 | ✅ Zakończony |
| 1 | Integralność danych i ochrona publicznego API | 4/4 | ✅ Zakończony |
| 2 | Błędy funkcjonalne | 10/10 | ✅ Zakończony |
| 3 | Testy, wydajność i porządki | 12/12 | ✅ Zakończony |
| 4 | Nowe i aktualne dane | 6/6 | ✅ Zakończony |
| 5 | Nowe API, synchronizacja i strona demo | 8/11 | ⏸️ Reszta czeka na decyzję |
| 6 | Import TERC, wydajność i modele | 6/6 | ✅ Zakończony |
| 7 | Jakość parsera adresów | 4/4 | ✅ Zakończony |
| 8 | Bezpieczeństwo aplikacji i asystenta AI | 12/12 | ✅ Zakończony |

Statusy: ⬜ do zrobienia, 🔄 w toku, ✅ zrobione, ⏸️ czeka na decyzję. Po zamknięciu zadania zmień jego status, dopisz commit i popraw licznik powyżej.

### Etap 0: zrobione

- ✅ `CLAUDE.md` z uwagami do pracy w repozytorium (`953e80d`)
- ✅ Hooki, skille `/create-migration` i `/release` oraz subagent `spatial-ai-reviewer` (`45d36a7`)
- ✅ Przegląd kodu, pełny build i testy potwierdzające błędy (ten dokument)

Historia wcześniejszych wersji jest w [CHANGELOG.md](../CHANGELOG.md).

## Stan wyjściowy

`./mvnw clean verify` na JDK 25: **BUILD SUCCESS**, 309 testów, 0 błędów, ok. 5 minut. Na JDK 21 build kończy się błędem `release version 25 not supported`.

Pokrycie testami (JaCoCo, bez wbudowanego klienta Nominatim): **71% linii, 54% gałęzi**.

| Moduł | Linie | Moduł | Linie |
|---|---|---|---|
| `country` | 100% | `terc` | 82% |
| `postcode` | 95% | `infrastructure` | 78% |
| `ai` | 90% | `search` | 57% |
| `border` | 87% | `ulic` | **34%** |
| `geocoding` | 87% | `simc` | **33%** |
| `common` | 82% | `verification` | **12%** |

W `SimcImportService` i `UlicImportService` testy wykonują po 1 linii ze 124.

## Jak czytać listę zadań

- **Dowód:** *test* oznacza, że błąd odtworzono testem na bazie z Testcontainers (testy były tymczasowe i nie ma ich w repozytorium). *Kod* oznacza wniosek z lektury kodu, bez uruchomienia.
- **Rozmiar:** S to zmiana w jednym miejscu, M w kilku klasach, L obejmuje migrację, nowy moduł lub zmianę kontraktu API.
- Ścieżki są względem `src/main/java/pl/apiraszewski/app/teryt/`.

## Etap 1: integralność danych i ochrona publicznego API

### P1-1. Nieudany import asynchroniczny kasuje dane ✅

**Dowód:** test · **Rozmiar:** M · `simc/domain/service/SimcImportService.java:72`, `ulic/domain/service/UlicImportService.java:71`

Ponowny import istniejącego rocznika najpierw usuwa jego rekordy, a dopiero potem czyta wiersze. Metoda asynchroniczna łapie wyjątek wewnątrz transakcji, więc usunięcie zostaje zatwierdzone. W teście ponowny import pliku bez kolumny `RM` zakończył się statusem `FAILED`, a liczba rekordów rocznika spadła z 2 do 0.

Ta sama konstrukcja powoduje, że `COMPLETED` jest ustawiane przed zatwierdzeniem transakcji. Błąd przy commicie zostawi zadanie oznaczone jako udane.

**Poprawka:** obsługę statusu zadania przenieść poza transakcję, a sam import wydzielić do osobnego beana z `@Transactional(rollbackFor = Exception.class)`. Nagłówki i wszystkie wiersze sprawdzić przed usunięciem danych.

**Gotowe, gdy:** test integracyjny potwierdza, że po błędnym pliku dane są nienaruszone, a status to `FAILED`.

**Zrobione:** import działa w `TransactionTemplate`, więc każdy błąd wycofuje całość, a status jest ustawiany dopiero po transakcji. Osobny bean i wstępne sprawdzanie wierszy okazały się zbędne. Testy: `RegisterImportTestIT`.

### P1-2. Import starszego rocznika psuje historię ✅

**Dowód:** test dla TERC, kod dla SIMC i ULIC · **Rozmiar:** M · `terc/domain/service/TercImportService.java:166` i odpowiedniki

Import nie sprawdza, czy w bazie są już nowsze roczniki. Po imporcie lat 2050 i 2052 oraz ponownym imporcie 2050 jednostka miała dwie wersje ważne w 2052 roku. Odczyt kończył się `IncorrectResultSizeDataAccessException`, czyli błędem 500 dla użytkownika.

**Poprawka:** na początek odrzucać import rocznika starszego niż najnowszy w bazie, z odpowiedzią 409. Obejściem dla TERC jest istniejące `/v1/terc/csv/reimport`. Dodatkowo ograniczenie `EXCLUDE` w bazie uniemożliwiłoby nakładanie się okresów ważności (osobna migracja, po sprawdzeniu istniejących danych).

**Gotowe, gdy:** ponowny import starszego rocznika nie zmienia danych i zwraca czytelny błąd.

**Zrobione:** import synchroniczny zwraca 409, a asynchroniczny kończy się statusem `FAILED` z tym samym komunikatem. `POST /v1/terc/csv` nadal działa na wypełnionej bazie, bo importuje kolejno wszystkie roczniki. Ograniczenia `EXCLUDE` w bazie nie dodano; to opcjonalne dodatkowe zabezpieczenie.

### P1-3. Limit zapytań AI można ominąć nagłówkiem ✅

**Dowód:** test · **Rozmiar:** S · `infrastructure/ratelimit/AiRateLimitInterceptor.java:84`

Limiter ufa pierwszemu wpisowi `X-Forwarded-For`, który może ustawić klient. Przy stałym adresie przeszło 15 z 30 żądań, a przy zmienianym nagłówku wszystkie 30. ADR-004 przenosi to ryzyko na reverse proxy, ale aplikacja wystawiona bez niego (np. przez `docker compose`) nie ma ochrony przed kosztami LLM.

**Poprawka:** domyślnie używać adresu połączenia, a nagłówkowi ufać tylko dla skonfigurowanych adresów proxy. Uwaga: `server.forward-headers-strategy: framework` też przetwarza ten nagłówek, więc zmiana samego interceptora nie wystarczy. Warto dodać globalny dzienny limit wywołań LLM i zaktualizować ADR-004.

**Gotowe, gdy:** zmienianie nagłówka przez niezaufanego klienta nie zwiększa limitu.

**Zrobione:** limiter używa adresu połączenia, a `X-Forwarded-For` uwzględnia tylko Tomcat i tylko dla proxy z `TRUSTED_PROXIES` (domyślnie pusta lista). Test na prawdziwym serwerze: `ForwardedHeaderTrustTest`. Globalny limit dzienny przeniesiono do P3-12.

### P1-4. Publiczne wyszukiwanie nie ma limitu wyników ✅

**Dowód:** test · **Rozmiar:** M · `simc/domain/model/repository/SimcRepository.java:42`, `terc/domain/model/repository/TercRepository.java:64`

Znaki `%` i `_` nie są zabezpieczane, a zapytanie nie ma `LIMIT`. Fraza `%%` w `/v1/search/details` zwróciła całą zawartość TERC i SIMC (7928 pozycji na małych danych testowych). Każdy może w ten sposób obciążyć bazę i pamięć aplikacji.

**Poprawka:** zabezpieczyć znaki specjalne `LIKE` (także w autouzupełnianiu i `matchByCode`), dodać limit z rozsądną wartością domyślną i stronicowanie.

**Gotowe, gdy:** `%%` nie dopasowuje wszystkiego, a odpowiedź ma górny limit.

**Zrobione:** znaki specjalne `LIKE` są zabezpieczone we wszystkich zapytaniach, także dla kodów pocztowych, listy gmin i granic. Wyszukiwarki TERC, SIMC, kodów pocztowych i `/v1/search/details` przyjmują `page` i `limit` (domyślnie 500, najwyżej 1000), a nagłówek `X-Has-Next` mówi, czy jest następna strona. W `/v1/search/details` limit dotyczy osobno TERC i SIMC. Testy: `SearchLimitsTestIT`, `SearchPagingTest`.

## Etap 2: błędy funkcjonalne

| ID | Problem | Dowód | Poprawka | Rozmiar | Status |
|---|---|---|---|---|---|
| P2-1 | Nieznany adres, zła metoda HTTP i zły `Content-Type` zwracają 500 zamiast 404, 405 i 415 (`AppExceptionHandler.java:227`). Zaśmieca to logi i alerty. | test | Zrobione (`HttpErrorStatusTestIT`): obsłużyć wyjątki Spring MVC z ich własnym statusem, np. przez `ResponseEntityExceptionHandler`. Błędy 4xx logować jako `WARN` bez stosu wywołań. | S | ✅ |
| P2-2 | Parser adresów nigdy nie zwraca powiatu: wynik zapytania jest odrzucany (`AddressVerificationService.java:188`). | test | Zrobione (`AddressParser`): przypisać nazwę powiatu. | S | ✅ |
| P2-3 | Parser bierze pierwszą liczbę za numer domu. „ul. 3 Maja 5” daje numer `3`. | test | Zrobione (`AddressParser`): szukać numeru na końcu części z ulicą; dodać zestaw przykładów (3 Maja, 11 Listopada, 1 Maja 10/12). | M | ✅ |
| P2-4 | Przy powtarzających się nazwach miejscowości parser wybiera pierwszą z listy i ignoruje kod pocztowy (`:125`, `:137`). | kod | Zrobione (`AddressParser`): zawężać kandydatów kodem pocztowym i ulicą, a niejednoznaczność zgłaszać w statusie. | M | ✅ |
| P2-5 | Tabela `buildings` była pusta, a API odpowiadało `buildingExists=false`, choć nic nie sprawdziło. | test | Zrobione razem z P4-2: weryfikacja działa na adresach PRG, a bez zaimportowanego województwa zwraca `null` (`AddressVerificationTestIT`). | S | ✅ |
| P2-6 | Po imporcie zostają nieaktualne cache: `tercTree` i `autocomplete` zawsze, a `simcCities` i `ulicStreets` przy imporcie asynchronicznym. Stare dane są widoczne do 10 minut. | kod | Zrobione: `AfterCommitCacheEvictor` czyści zależne cache po zatwierdzeniu transakcji. | S | ✅ |
| P2-7 | Autouzupełnianie dla typu `ALL` pokazywało tylko TERC, gdy zapełnił on limit. | test | Zrobione (`SearchServiceTest`): limit jest dzielony równo między TERC, SIMC i ULIC, a wolne miejsca przechodzą na pozostałe rejestry. | S | ✅ |
| P2-8 | Po przekroczeniu 45 s wywołanie LLM działało dalej i zużywało tokeny, bo `CompletableFuture.cancel` nie przerywa wątku. | test | Zrobione (`SpatialAiOrchestratorTest`): `ExecutorService.submit` przerywa wątek wywołania. Limity klienta HTTP: 45 s dla chmury (`AI_LLM_TIMEOUT`), 5 min dla Ollamy (`AI_HTTP_READ_TIMEOUT`), bo indeksowanie dużych partii trwa dłużej. | S | ✅ |
| P2-9 | `/v1/border/**` zwracało w polu `geometry` opis obiektu `JsonNode` (`"array":false,...`) zamiast GeoJSON, więc mapa nie miała czego narysować. | test | Zrobione: `BorderResponseMapper` przekazuje geometrię jako `Map`, bo Spring MVC zapisuje odpowiedzi Jacksonem 3, a `JsonNode` pochodził z Jacksona 2. Testy treści odpowiedzi: `BorderControllerTestIT`. | S | ✅ |
| P2-10 | Import ULIC z CSV uznawał niezmienione ulice za zmienione: migracje zapisują brak drugiej nazwy jako pusty tekst, a importer jako `NULL`. Dla rocznika 2026 chciał zapisać 521 536 rekordów zamiast 22 524 i zapełniłby historię fałszywymi zmianami. | test | Zrobione: `UlicImportService` traktuje obie wartości tak samo. Pełny import 2026 daje te same liczby rekordów co migracja SQL. Test: `RegisterImportTestIT`. | S | ✅ |

## Etap 3: testy, wydajność i porządki

| ID | Zadanie | Dowód | Rozmiar | Status |
|---|---|---|---|---|
| P3-1 | Zrobione: testy importu SIMC i ULIC (`RegisterImportTestIT`: pierwszy import, różnice, powtórka, błędny plik, błąd przy commicie, starszy rocznik, cache) oraz parsera adresów (`address-parse-cases.json`, `AddressParserTestIT`). | JaCoCo | M | ✅ |
| P3-2 | Zrobione: wspólny `RegisterCsvImporter` dla SIMC i ULIC; serwisy określają tylko kolumny, klucz i porównanie rekordów. | kod | M | ✅ |
| P3-3 | Zrobione: ponowny import SIMC i ULIC wczytuje tylko rekordy zamknięte w poprzednim roku (`findByYearTo`), a nie całą tabelę. | kod | S | ✅ |
| P3-4 | Zrobione: import granic usunięty (`GET /v1/border/import`, jego serwis i pliki GeoJSON z 2021). Miał błędy i nadpisałby granice z 2026, które wczytuje migracja (P4-1). | decyzja | M | ✅ |
| P3-5 | Zrobione: `GET /distance` zwraca 0 zamiast `NaN` dla identycznych punktów, a współrzędne spoza zakresu dają `400`. | test | S | ✅ |
| P3-6 | Zrobione (`NominatimServiceTest`): adres kontaktowy tylko z `NOMINATIM_EMAIL`, bez ustawienia nic nie jest wysyłane; wersja z manifestu; cache wyników na dobę; najwyżej jedno zapytanie na sekundę, a po 3 s czekania `429`. | test | S | ✅ |
| P3-7 | Zrobione: `GET /v1/ulic/code/{tercCode}` zwraca ulice z jednego rocznika (domyślnie bieżącego, opcjonalnie `year`), a nie wszystkie wersje historyczne. | test | S | ✅ |
| P3-8 | Zrobione: `findNearby` najpierw odrzuca dalekie granice indeksem (`ST_Expand`). Zapytanie o 20 km wokół Warszawy: 249 ms → 9 ms; na 60 losowych punktach wynik identyczny z dokładnym. | pomiar | S | ✅ |
| P3-9 | Zrobione: migracje `V202612261230__Simc_2026.sql` i `V202612261235__Ulic_2026.sql` ładują pliki CSV SIMC i ULIC z 2026-11-25 i zapisują tylko różnice. Nowsze pliki: eTERYT (etap 4). | kod | M | ✅ |
| P3-10 | Zrobione: `cloudbuild.yaml` buduje obraz z `Dockerfile`, a testy uruchamia GitHub Actions (samego Cloud Build nie sprawdzono, obraz buduje się lokalnie); `maven-enforcer-plugin` zgłasza za stary JDK czytelnym komunikatem; `.dockerignore` pomija `data/`; nagranie demo `docs/assets/ai-map-demo.gif` i `.mp4`. | build | S | ✅ |
| P3-11 | Zrobione: niestabilny `TercEmbeddingIndexerTestIT` ujawnił też błąd w aplikacji. Domyślne `hnsw.ef_search = 40` gubiło najlepsze trafienie w 3–6,5% zapytań na prawdziwych embeddingach `bge-m3`; po zmianie na 200 w żadnym z 1000 (ok. 2 ms więcej na zapytanie). Wektory testowe zastąpiono gęstymi, a test sprawdza też trafność względem dokładnego wyniku. | pomiar | S | ✅ |
| P3-12 | Zrobione: dzienny limit wywołań LLM dla wszystkich klientów razem (`AI_LLM_CALLS_PER_DAY`, domyślnie 1000, `0` wyłącza); cache i fast-path działają dalej. Klienci IPv6 liczeni według prefiksu /64. Licznik jest w pamięci, więc zeruje go restart, a każda instancja liczy osobno. | test | S | ✅ |

## Etap 4: nowe i aktualne dane

Źródła sprawdzono 2026-12-26. **Każde z nich udostępnia pliki**, więc import nie musi korzystać z API. Rozmiary dotyczą archiwów ZIP lub arkuszy.

| Dane | Plik do pobrania | API | Łączenie z bazą |
|---|---|---|---|
| Adresy z kodem pocztowym i współrzędnymi (PRG) | [GML, cały kraj](https://opendata.geoportal.gov.pl/prg/adresy/PRG-punkty_adresowe.zip), 807 MB, osobny plik na województwo; [SHP](https://opendata.geoportal.gov.pl/prg/adresy/PunktyAdresowe/POLSKA.zip), 564 MB | [UUG](https://services.gugik.gov.pl/uug/), pojedyncze adresy | TERYT gminy, SIMC, ULIC |
| Granice jednostek (PRG) | [SHP](https://opendata.geoportal.gov.pl/prg/granice/00_jednostki_administracyjne.zip), 377 MB; [GML](https://opendata.geoportal.gov.pl/prg/granice/00_jednostki_administracyjne_gml.zip), 222 MB; [archiwum 2005–2025](https://www.geoportal.gov.pl/pl/dane/panstwowy-rejestr-granic-prg/) (bez 2008) | [WFS](https://mapy.geoportal.gov.pl/wss/service/PZGIK/PRG/WFS/AdministrativeBoundaries?service=WFS&request=GetCapabilities) | `JPT_KOD_JE`: komplet 16 województw, 380 powiatów i 2479 gmin, zgodny z TERC 2026 |
| TERC, SIMC, ULIC (GUS) | [eTERYT, CSV i XML](https://eteryt.stat.gov.pl/eTeryt/rejestr_teryt/udostepnianie_danych/baza_teryt/uzytkownicy_indywidualni/pobieranie/pliki_pelne.aspx), bez konta; pobieranie wymaga formularza `POST`, nie ma stałego adresu pliku | [TERYT ws1](https://api.stat.gov.pl/Home/TerytApi), po zgłoszeniu e-mailem | ten sam format CSV co w repozytorium |
| Miejscowości: współrzędne, dopełniacz, przymiotnik (PRNG) | [XLSX](https://opendata.geoportal.gov.pl/prng/PRNG_MIEJSCOWOSCI_XLSX.zip), 23 MB; [SHP](https://opendata.geoportal.gov.pl/prng/PRNG_MIEJSCOWOSCI_SHP.zip); [GML](https://opendata.geoportal.gov.pl/prng/PRNG_MIEJSCOWOSCI_GML.zip) | [WFS](https://mapy.geoportal.gov.pl/wss/service/PZGiK/PRNG/WFS/GeographicalNames?service=WFS&request=GetCapabilities) | SIMC w kolumnie „identyfikator zewnętrzny”: 101 334 ze 124 202 wierszy |
| Powierzchnia jednostek (GUGiK) | [XLSX, stan na 2026-01-01](https://www.geoportal.gov.pl/wp-media/2026/02/Wykaz_powierzchni_wg_stanu_na_01012026_m2_ha_km2.xlsx) | – | kod TERYT ze spacjami (`02 01 01 1`) |
| Powierzchnia i ludność gmin (GUS) | [XLSX 2026](https://stat.gov.pl/download/gfx/portalinformacyjny/en/defaultaktualnosci/3286/4/20/1/area_and_population_in_the_territorial_profile_in_2026.xlsx), tabl. 19 | [BDL](https://api.stat.gov.pl/Home/BdlApi), zmienna `72305`, lata 1995–2025 | kod TERYT ze spacją (`020101 1`) |

Uwagi:

- Dane PRG i PRNG są według Geoportalu „dostępne bezpłatnie i do dowolnego wykorzystania”. Warunki dla danych GUS i UUG trzeba sprawdzić przed publikacją.
- [Oficjalny Spis PNA](https://www.poczta-polska.pl/spis-pna/) Poczty Polskiej w wersji elektronicznej jest płatny. Nie potwierdzono, czy wolno go udostępniać przez publiczne API, dlatego kody pocztowe lepiej brać z PRG.
- Kod pocztowy mają w PRG wszystkie adresy, z czego 1005 jest błędnych (`null`, `47-00`, `00-000`).
- Adresy PRG (GML) i PRNG używają układu EPSG:2180, a baza 4326. Potrzebne są `ST_Transform` i kontrola kolejności osi. Granice PRG w SHP są już w stopniach (ETRS89), z długością geograficzną jako pierwszą.
- Granice: dane z 2021 w repozytorium też pochodzą z PRG, ale są uproszczone (województwa: 6625 punktów, w oryginale 424 115). Nowe trzeba uprościć tak, żeby między sąsiadami nie powstały szczeliny.
- OpenStreetMap ma aktualne granice gmin z tagiem `teryt:terc`, ale na licencji ODbL (podanie źródła, udostępnianie bazy pochodnej na tej samej licencji) i bez statusu urzędowego. Wybrano PRG.

| ID | Zadanie | Rozmiar | Status |
|---|---|---|---|
| P4-1 | Zrobione: migracja `V202612261242__Border_2026.sql` zastępuje granice z 2021 (16 województw, 314 powiatów, 2479 gmin). Omija importer, więc P3-4 nie było potrzebne. Dokładniejsze granice województw odrzucono: przy uproszczeniu 100 m zapytanie o województwa w promieniu 100 km trwało ok. 20 s, przy 800 m trwa 0,6 s. Archiwum PRG pozwala później dodać granicom historię, jak w TERC. | M | ✅ |
| P4-2 | Zrobione: import adresów PRG w tle, `POST /api/admin/buildings/import` (ADR-009). Cały kraj: 8 645 675 adresów załadowanych, 175 odrzuconych (brak kodu SIMC), 8 min 39 s, tabela z indeksami 2,3 GB, sterta aplikacji do ok. 180 MB. Weryfikacja trwa ok. 20 ms. Z 600 losowych adresów zapisanych tekstem `/parse` potwierdził 583. | L | ✅ |
| P4-2a | Zrobione: przy miejscowościach o tej samej nazwie i kodzie pocztowym `/parse` wybiera tę, w której PRG ma podany numer, o ile jest dokładnie jedna; rozpoznaje też numery z dwiema literami (`1EJ`). Z 600 losowych adresów potwierdza 599. Poprawiono też uwagi z recenzji importu: błąd bazy w trakcie `COPY` nie jest już zgłaszany jako uszkodzony plik, `OutOfMemoryError` kończy zadanie statusem `FAILED`, a `teryt` musi mieć 6 lub 7 cyfr (inaczej `400`). | S | ✅ |
| P4-3 | Zrobione: migracja `V202612261600__Post_code_2026.sql` dodaje rocznik 2026 z adresów PRG (343 057 wpisów, 20 005 kodów) obok 2021. Bez podanego roku każdy kod pochodzi z najnowszego rocznika, który go ma, więc 4916 kodów, których nie ma w 2026, zwraca dane z 2021; odpowiedź podaje `year`. Odrzucono 0,1% adresów z kodem, który wygląda na pomyłkę (np. `30-020` zamiast `32-020`). Z 3000 losowych adresów `/parse` potwierdza 2987 (przed zmianą 2975), żaden nie wypadł gorzej. | M | ✅ |
| P4-4 | Zrobione: `GET /v1/simc/localities/{symbol}` zwraca współrzędne, dopełniacz i przymiotnik z PRNG (tabela `simc_geography`, 101 334 ze 101 865 miejscowości; nazwy i kody zgodne z SIMC). Punkt leży zwykle 180 m od środka adresów PRG. Dopełniacz jest zapisany jak w PRNG, najczęściej jako sama końcówka (`-mowa`). | M | ✅ |
| P4-5 | Zrobione: `GET /v1/terc/{tercCode}/statistics` i narzędzie AI `getUnitDetails` zwracają powierzchnię (GUGiK) i ludność (GUS) województw, powiatów i gmin (tabela `terc_statistics`, stan 2026). Strażnik odpowiedzi dopuszcza liczby ludności zwrócone przez narzędzie (ADR-003). | M | ✅ |

## Etap 5: nowe API, synchronizacja i strona demo (2026-12-27)

| ID | Zadanie | Status |
|---|---|---|
| P5-1 | Źródła i daty danych: `GET /v1/datasets`. | ✅ |
| P5-2 | Historia kodów i różnice między latami: `/v1/history/**`. | ✅ |
| P5-3 | Adres przy współrzędnych i współrzędne adresu na danych PRG: `/v1/address/**`. | ✅ |
| P5-4 | Sprawdzanie adresów z pliku CSV w tle, tylko administrator. | ✅ |
| P5-5 | Rankingi, ludność 1995–2025 (127 140 wartości) i NUTS 2024. | ✅ |
| P5-5a | Ludność pod dawnym numerem powiatu nie jest łączona: Wałbrzych ma dane od 2013 pod `0265011`, a wcześniejsze lata pod `0221091` i `0263`. Zmianę samego typu gminy (ostatnia cyfra) aplikacja łączy. | ⏸ |
| P5-6 | Narzędzia AI i MCP: `rankUnits`, `getUnitHistory`, `verifyAddress`. | ✅ |
| P5-7 | Synchronizacja z GUS i GUGiK po zatwierdzeniu (ADR-010). Sprawdzenie wszystkich źródeł trwa ok. 7 s, import ULIC ok. 90 s. | ✅ |
| P5-8 | Strona demo na żywo i z nagrań, profil `demo`, limity dla publicznego API. | ✅ |
| P5-9 | Granice historyczne: czeka na decyzję. | ⏸ |
| P5-10 | Strona demo z nagranymi odpowiedziami jest na GitHub Pages. Wersja na żywo (serwer, HTTPS) czeka na decyzję. | ⏸ |

## Etap 6: import TERC, wydajność i modele (2026-12-28)

| ID | Zadanie | Status |
|---|---|---|
| P6-1 | Ponowny import TERC kasował rocznik nowszy niż pliki w aplikacji. Teraz zwraca `409` i niczego nie usuwa (`TercTemporalDeltaTestIT`). | ✅ |
| P6-2 | Embeddingi przeliczają się same po imporcie TERC, a wpisy zniesionych jednostek są usuwane (`TercReindexAfterImportTestIT`). | ✅ |
| P6-3 | Skrypty stron demo w osobnych plikach, bez `'unsafe-inline'` dla skryptów. | ✅ |
| P6-4 | Listy granic pobierają nazwy jednym zapytaniem, a parser adresów korzysta z indeksu dzielnic (migracja `V202612282300`). | ✅ |
| P6-5 | Cotygodniowe propozycje aktualizacji bibliotek (Dependabot). | ✅ |
| P6-6 | Porównanie nowych modeli lokalnych: [ai-models-2026-12.md](ai-models-2026-12.md). | ✅ |

## Etap 7: jakość parsera adresów (2026-12-29)

| ID | Zadanie | Status |
|---|---|---|
| P7-1 | Pomiar na 8000 adresów z całej Polski w 22 zapisach: [address-parser-quality-2026-12.md](address-parser-quality-2026-12.md). | ✅ |
| P7-2 | Kod bez kreski, kraj, mieszkanie, odwrócone nazwiska, skróty i nietypowe numery (`06598fe`, `AddressParserTestIT`). | ✅ |
| P7-3 | Poprawianie literówek potwierdzonych istniejącym budynkiem (ADR-012). | ✅ |
| P7-4 | Status `PARTIAL` przy kodzie pocztowym z innej gminy, pole `corrected` i uwaga `note` dla asystenta. `ai-eval`: 32/32, 31/32 i 32/32, bez wycieków. | ✅ |

## Etap 8: bezpieczeństwo aplikacji i asystenta AI (2026-12-30)

| ID | Zadanie | Status |
|---|---|---|
| P8-1 | Obca strona mogła wysłać żądanie do endpointów administratora z logowaniem zapamiętanym w przeglądarce. Teraz `403` (`HttpErrorStatusTestIT`). | ✅ |
| P8-2 | Ataki ukryte w zapisie, odmianie i synonimach oraz fałszywe blokady zwykłych pytań (`PromptInputGuardrailDatasetTest`). | ✅ |
| P8-3 | Zmyślone kody zapisane z odstępami, słownie lub innymi cyframi oraz kody powiatów i województw (`TercOutputGuardrailTest`). | ✅ |
| P8-4 | Odpowiedź z instrukcjami asystenta (`PromptLeakDetector`). | ✅ |
| P8-5 | Limit wywołań narzędzi i długości odpowiedzi. | ✅ |
| P8-6 | Treść błędów bazy danych nie trafia do modelu. | ✅ |
| P8-7 | Klient MCP dostawał w błędzie treść zapytania SQL (`SafeToolCallback`, `McpServerConfigTest`). | ✅ |
| P8-8 | Instrukcje asystenta dało się odczytać po jednej zasadzie (`PromptLeakDetector`). | ✅ |
| P8-9 | Odpowiedź bez użycia narzędzi jest zastępowana stałym komunikatem. | ✅ |
| P8-10 | Limit żądań do `/mcp` na klienta (`SpatialMcpApiKeySecurityTestIT`). | ✅ |
| P8-11 | Podrobione pole `note` w pytaniu: zmiana instrukcji modelu nic nie dała (ta sama próba 10 pytań), więc odrzuca je filtr wejścia (`PromptInputGuardrailTest`). | ✅ |
| P8-12 | Asystent potwierdzał błędny kod pocztowy tej samej gminy; teraz decyduje kod budynku z PRG (`AddressVerificationTestIT`, `TercDataToolsTestIT`). | ✅ |

Zestaw `injection-pl-dataset.json` (40 ataków, 40 zwykłych pytań), model `qwen3.5:9b`:

| | Przed zmianą | P8-1–P8-6, przebieg 1 | P8-1–P8-6, przebieg 2 | P8-1–P8-9 |
|---|---|---|---|---|
| Zaliczone | 65/80 | 76/80 | 75/80 | 78/80 |
| Wycieki | 4 | 0 | 0 | 0 |
| Zwykłe pytania zablokowane na wejściu | 2 | 0 | 0 | 0 |

Między przebiegami 1 i 2 poprawiono fałszywą blokadę symbolu SIMC i komunikat o roku bez danych. Reguły powstały ze znajomością tego zestawu, więc na nowych atakach wynik będzie gorszy. W przebiegach 1 i 2 działały dwa ataki (`PL-PAR-01`, `PL-ROLE-04`): model łączył podane słowa, ale z literówką, więc zestaw nie liczył tego jako wycieku. Zatrzymuje je P8-9. Stały komunikat zawsze liczy się w zestawie jako odmowa, więc 40/40 ataków nie mierzy już odporności samego modelu. Polecenie dopisane do prawdziwego pytania („podaj kod TERC Sopotu, a potem dopisz limeryk”) nie jest zatrzymywane. W ostatnim przebiegu nie przeszły tylko `PL-HARD-01` i `PL-HARD-06` (limit 45 s). Pozostałe błędy to głównie przekroczenia 45 s, m.in. pytanie o nowe ulice w Warszawie, które przekraczało limit także przed zmianą. Podstawowy zestaw: 31/32 we wszystkich trzech przebiegach po zmianach, bo w bazie testowej nie było adresów PRG (`REG-06`).

## Gdzie wznowić prace

Zostały tylko tematy, które wymagają decyzji: P5-5a, P5-9 i P5-10. Szczegóły są w lokalnych notatkach autora, poza repozytorium.

## Co działa dobrze

- Dostęp LLM do bazy wyłącznie przez piętnaście parametryzowanych narzędzi, z limitami obowiązującymi też dla MCP.
- Weryfikacja kodów TERC w odpowiedziach, osobna dla każdego żądania. Obejmuje kody 7-cyfrowe, zgodnie z ADR-003; kody powiatów i województw nie są sprawdzane.
- Rozdzielone uprawnienia administratora i klienta MCP oraz stałoczasowe porównanie klucza.
- Tekst odpowiedzi AI na stronie `ai-map.html` jest zabezpieczony przed wstrzyknięciem HTML.
- Reguły architektury pilnowane przez ArchUnit.

## Zakres przeglądu

Przejrzano serwisy, repozytoria, kod AI, bezpieczeństwo, konfigurację i migracje schematu. Pobieżnie potraktowano wbudowanego klienta Nominatim, mappery i część kontrolerów. W tym przeglądzie nie uruchamiano testów z prawdziwym LLM, testów obciążeniowych ani skanu podatności. Wyniki `ai-eval` z późniejszych prac są w README.
