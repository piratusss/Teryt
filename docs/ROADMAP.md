# Plan poprawek i postęp prac

Stan na 2026-12-25, wersja 1.5.0, commit `45d36a7`. Dokument powstał po przeglądzie kodu i opisuje, co wymaga poprawy, w jakiej kolejności i co już zrobiono.

**Najważniejszy wniosek:** projekt buduje się i przechodzi testy, a warstwa AI jest dobrze pokryta testami. Najpoważniejsze błędy są w miejscach prawie nieprzetestowanych: w imporcie SIMC/ULIC i w parserze adresów. Pierwszą rzeczą do naprawy jest utrata danych przy nieudanym imporcie asynchronicznym (P1-1).

## Postęp

| Etap | Zakres | Zrobione | Status |
|---|---|---|---|
| 0 | Przegląd i konfiguracja pracy z Claude Code | 3/3 | ✅ Zakończony |
| 1 | Integralność danych i ochrona publicznego API | 4/4 | ✅ Zakończony |
| 2 | Błędy funkcjonalne | 5/8 | 🔄 W toku |
| 3 | Testy, wydajność i porządki | 1/12 | 🔄 W toku |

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
| P2-5 | Tabela `buildings` jest pusta, a w repozytorium nie ma jej importu. API odpowiada `buildingExists=false`, choć nic nie sprawdziło. | test | Bez danych zwracać `null` lub osobny status. Docelowo dodać import punktów adresowych. | S / L | ⏸️ |
| P2-6 | Po imporcie zostają nieaktualne cache: `tercTree` i `autocomplete` zawsze, a `simcCities` i `ulicStreets` przy imporcie asynchronicznym. Stare dane są widoczne do 10 minut. | kod | Zrobione: `AfterCommitCacheEvictor` czyści zależne cache po zatwierdzeniu transakcji. | S | ✅ |
| P2-7 | Autouzupełnianie dla typu `ALL` pokazuje tylko TERC, gdy zapełni on limit (`SearchService.java:215`). Dla „wa”, „no” i „ko” nie było ani jednej miejscowości czy ulicy. | test | Dzielić limit między rejestry lub sortować wspólnie według trafności. | S | ⬜ |
| P2-8 | Po przekroczeniu 45 s wywołanie LLM działa dalej i zużywa tokeny, mimo `cancel-running-future: true` (`SpatialAiOrchestrator.java:347`). `CompletableFuture.cancel` nie przerywa wątku. | test mechanizmu | Użyć `llmCallExecutor.submit(...)`, którego `Future` przerywa wątek, i ustawić limity czasu klienta HTTP. | S | ⬜ |

## Etap 3: testy, wydajność i porządki

| ID | Zadanie | Dowód | Rozmiar | Status |
|---|---|---|---|---|
| P3-1 | Testy importu SIMC i ULIC (pierwszy import, delta, powtórka, błędny plik) oraz parsera adresów. Testy dla P1-1, P1-2 i P2-2–P2-4 powstają razem z poprawkami. Gotowe: błędny plik, błąd przy commicie, starszy rocznik i cache oraz parser adresów (`address-parse-cases.json`, `AddressParserTestIT`). | JaCoCo | M | 🔄 |
| P3-2 | Wspólny mechanizm importu dla SIMC i ULIC. Klasy są niemal identyczne, więc każdą poprawkę trzeba dziś robić dwa razy. Robić po P3-1. | kod | M | ⬜ |
| P3-3 | Ponowny import wczytuje całą tabelę przez `findAll()` (`SimcImportService.java:116` i odpowiednik w ULIC). Dodać `findByYearTo`, jak w TERC. | kod | S | ⬜ |
| P3-4 | Import granic: drugi import kończy się błędem unikalności, brak jednostki powoduje `NullPointerException`, a operacja zapisu jest pod `GET`. Zmienić na `POST` i upsert. Zmienia kontrakt API. | test / kod | M | ⬜ |
| P3-5 | `GET /distance` zwraca `NaN` dla części identycznych punktów (24 z 1000). Ograniczyć argument `acos` do [-1, 1], dodać walidację współrzędnych i brakujący `return` w `GeoCodingController.java:106`. | test | S | ⬜ |
| P3-6 | Nominatim: domyślny e-mail to `contact@teryt.gov.pl`, czyli adres w cudzej domenie rządowej, a `User-Agent` podaje wersję 1.3.0. Wymagać konfiguracji, brać wersję z builda, dodać cache i limit zapytań. | kod | S | ⬜ |
| P3-7 | `UlicService.streetsByTercCode` pomija rok i zwraca wszystkie wersje historyczne ulic. | kod | S | ⬜ |
| P3-8 | `findNearby` liczy odległość na `geography`, a indeks GiST jest tylko na `geometry`. Potwierdzić przez `EXPLAIN ANALYZE`, potem dodać indeks lub wstępny filtr `ST_Expand`. | kod | S | ⬜ |
| P3-9 | Dane: jest plik SIMC 2026, ale żadna migracja go nie ładuje. ULIC kończy się na 2024. Lokalnie TERC 2026 łączy się więc z SIMC i ULIC 2024. | kod | M | ⬜ |
| P3-10 | Porządki: `cloudbuild.yaml` (JDK 17, `teryt-1.0.0.jar`) zaktualizować lub usunąć; wymusić JDK 25 przez `maven-enforcer-plugin`, żeby błąd był czytelny; dodać brakujący plik `docs/assets/ai-map-demo.gif`, do którego odsyła README. | build | S | ⬜ |
| P3-11 | Zrobione: niestabilny `TercEmbeddingIndexerTestIT` ujawnił też błąd w aplikacji. Domyślne `hnsw.ef_search = 40` gubiło najlepsze trafienie w 3–6,5% zapytań na prawdziwych embeddingach `bge-m3`; po zmianie na 200 w żadnym z 1000 (ok. 2 ms więcej na zapytanie). Wektory testowe zastąpiono gęstymi, a test sprawdza też trafność względem dokładnego wyniku. | pomiar | S | ✅ |
| P3-12 | Limit na adres IP nie chroni przed wieloma adresami naraz (np. botnet albo zmiana adresu w ramach własnej sieci IPv6). Dodać globalny dzienny limit wywołań LLM i liczyć IPv6 według prefiksu /64. | kod | S | ⬜ |

## Gdzie wznowić prace (stan na 2026-12-26)

- Zrobione: cały etap 1, P2-1–P2-4, P2-6 i P3-11. Po przebudowie parsera przechodzą wszystkie 433 testy.
- Następne: **P2-7** (autouzupełnianie `ALL`), potem **P2-8** (przerywanie wywołań LLM). P2-5 czeka na decyzję z tabeli „Decyzje do podjęcia”.
- Zmiany z listy nie są jeszcze wydane; opisuje je sekcja `[Unreleased]` w `CHANGELOG.md`.

## Kolejność i zależności

1. ✅ **P1-1, P1-2 i P2-6 razem**, bo dotyczą tych samych klas importu.
2. ✅ **P1-4 i P1-3**, zanim aplikacja będzie dostępna publicznie.
3. ✅ **P2-1**, mała zmiana, która od razu porządkuje logi.
4. ✅ **P2-2, P2-3 i P2-4** jako jedna przebudowa parsera, poprzedzona zestawem przykładowych adresów.
5. Pozostałe zadania z etapu 2, potem etap 3. P3-2 dopiero po P3-1.

Etap 1 pasuje do wydania poprawkowego 1.5.1, a etap 2 do 1.6.0. Odrzucanie starszych roczników (P1-2), limit wyników (P1-4) i import granic przez `POST` (P3-4) zmieniają zachowanie API, więc trzeba je opisać w changelogu.

## Decyzje do podjęcia

| Zadanie | Pytanie | Rekomendacja |
|---|---|---|
| P2-5 | Skąd brać punkty adresowe i czy ta funkcja jest potrzebna? | Teraz zwracać „nie sprawdzono”, a import zaplanować osobno. |

## Co działa dobrze

- Dostęp LLM do bazy wyłącznie przez cztery parametryzowane narzędzia, z limitami obowiązującymi też dla MCP.
- Weryfikacja kodów TERC w odpowiedziach, osobna dla każdego żądania. Obejmuje kody 7-cyfrowe, zgodnie z ADR-003; kody powiatów i województw nie są sprawdzane.
- Rozdzielone uprawnienia administratora i klienta MCP oraz stałoczasowe porównanie klucza.
- Tekst odpowiedzi AI na stronie `ai-map.html` jest zabezpieczony przed wstrzyknięciem HTML.
- Reguły architektury pilnowane przez ArchUnit.

## Zakres przeglądu

Przejrzano serwisy, repozytoria, kod AI, bezpieczeństwo, konfigurację i migracje schematu. Pobieżnie potraktowano wbudowanego klienta Nominatim, mappery i część kontrolerów. Nie uruchamiano testów z prawdziwym LLM (`ai-smoke`, `ai-eval`), testów obciążeniowych ani skanu podatności zależności.
