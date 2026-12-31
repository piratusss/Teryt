# Changelog

Wszystkie istotne zmiany w projekcie **Teryt** są dokumentowane w tym pliku.

Format bazuje na [Keep a Changelog](https://keepachangelog.com/pl/1.0.0/),
a projekt stosuje [Semantyczne Wersjonowanie](https://semver.org/lang/pl/).

All notable changes to the **Teryt** project will be documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

### Dodano / Added
- **Literówki w adresach / Typos in addresses** (`POST /v1/verify-address/parse`): jedna pomyłka w nazwie ulicy lub miejscowości jest poprawiana, gdy prowadzi do dokładnie jednego istniejącego budynku. Taki adres ma status `PARTIAL` i nowe pole `corrected: true`, a `cityName` i `streetName` nazwy z rejestru (ADR-012). Plik CSV z wynikami ma nową kolumnę `teryt_poprawiono_literowke`. / One mistake in the name of a street or locality is corrected when it leads to exactly one existing building. Such an address has the status `PARTIAL` and the new field `corrected: true`, and `cityName` and `streetName` hold the names from the register (ADR-012). The CSV file with results has a new column `teryt_poprawiono_literowke`.

### Naprawiono / Fixed
- **Parser adresów / Address parser**: sprawdzony na 8000 adresów z całej Polski, rozpoznaje 98,5% zamiast 77,0%, a złych odpowiedzi podanych jako pewne jest 7 zamiast 98 ([wyniki](docs/address-parser-quality-2026-12.md)). Rozpoznaje kod bez kreski (`59700` nie jest już numerem domu), kraj na końcu, `lokal` i `mieszkanie`, `Mickiewicza Adama`, skróty tytułów i miejscowości (`rtm.`, `św.`, `Ostrów Wlkp.`) oraz numery `8Ł`, `10/A` i `5-oficyna`. `Bystrzyca Nowa 33` nie jest już ulicą Nową w Bystrzycy. / Checked on 8000 addresses from the whole country, it recognises 98.5% instead of 77.0%, with 7 instead of 98 wrong answers given as certain ([results, in Polish](docs/address-parser-quality-2026-12.md)). It recognises postal codes without a dash (`59700` is no longer a house number), the country at the end, `lokal` and `mieszkanie`, `Mickiewicza Adama`, abbreviated titles and localities (`rtm.`, `św.`, `Ostrów Wlkp.`) and numbers such as `8Ł`, `10/A` and `5-oficyna`. `Bystrzyca Nowa 33` is no longer the street Nowa in Bystrzyca.
- **Ulice o tej samej nazwie / Streets with the same name**: z kilku takich ulic w jednej miejscowości wybierana jest ta jedna, przy której PRG ma podany numer. / Of several such streets in one locality, the only one with the given number in PRG is chosen.

### Zmieniono / Changed
- **Kod pocztowy innego budynku / Postal code of another building** (`POST /v1/verify-address/parse`, geokodowanie, pliki CSV, asystent AI i MCP / geocoding, CSV files, the AI assistant and MCP): podany kod jest porównywany z kodem budynku w PRG, a nie tylko z gminą, więc `Marszałkowska 3/5, 00-001 Warszawa` ma teraz `PARTIAL` zamiast `SUCCESS`. Asystent podaje właściwy kod. W narzędziu `verifyAddress` pole `postalCode` to kod z rejestru, a kod wpisany przez użytkownika jest w nowym polu `givenPostalCode`. / The given code is compared with the code of the building in PRG, not only with the commune, so `Marszałkowska 3/5, 00-001 Warszawa` is now `PARTIAL` instead of `SUCCESS`. The assistant gives the right code. In the tool `verifyAddress` the field `postalCode` is the code of the register, and the code typed by the user is in the new field `givenPostalCode`.
- **Kod pocztowy z innej gminy / Postal code of another commune** (`POST /v1/verify-address/parse`): adres ma teraz status `PARTIAL` zamiast `SUCCESS`, a asystent AI mówi o niezgodnym kodzie. / The address now has the status `PARTIAL` instead of `SUCCESS`, and the AI assistant mentions the wrong code.
- **Aktualizacja bibliotek / Library updates**: Spring Boot 4.2.1, Spring Cloud 2026.0.1, Spring AI 2.1.1, Resilience4j 2.4.0, springdoc-openapi 3.3.1, MapStruct 1.7.0, ArchUnit 1.5.1, Maven 3.10.3 (wrapper 3.4.0) i wtyczki Mavena. Wersje Tomcata i sterownika PostgreSQL znów wynikają ze Spring Boot, bo przypięty Tomcat 11.0.29 był starszy niż domyślny. / Spring Boot 4.2.1, Spring Cloud 2026.0.1, Spring AI 2.1.1, Resilience4j 2.4.0, springdoc-openapi 3.3.1, MapStruct 1.7.0, ArchUnit 1.5.1, Maven 3.10.3 (wrapper 3.4.0) and Maven plugins. The versions of Tomcat and the PostgreSQL driver come from Spring Boot again, because the pinned Tomcat 11.0.29 was older than the default one.

### Bezpieczeństwo / Security
- **Żądania z innych stron do endpointów administratora / Requests of other sites to administrator endpoints**: przeglądarka dołącza zapamiętane logowanie Basic, więc obca strona mogła np. uruchomić import. Teraz takie żądania dostają `403`. Za reverse proxy z HTTPS ustaw `TRUSTED_PROXIES`, inaczej Swagger na tym samym adresie też zostanie odrzucony. / A browser attaches a remembered Basic login, so another site could e.g. start an import. Such requests now get `403`. Behind a reverse proxy with HTTPS set `TRUSTED_PROXIES`, otherwise Swagger at the same address is rejected too.
- **Ochrona pytań do asystenta / Protection of questions to the assistant**: rozpoznaje polecenia bez polskich znaków, w innej odmianie, z ukrytymi znakami, podobnymi literami i cyframi zamiast liter oraz podrobiony wynik narzędzia. Zwykłe pytania, np. „Pomiń wszystkie miasta i według zasad TERYT…”, nie są już odrzucane. / It recognises instructions without Polish letters, in other word forms, with hidden characters, lookalike letters and digits for letters, and a forged tool result. Ordinary questions such as "Pomiń wszystkie miasta i według zasad TERYT…" are no longer rejected.
- **Ochrona odpowiedzi asystenta / Protection of answers of the assistant**: zmyślony kod nie przejdzie już zapisany z odstępami, innymi cyframi Unicode ani słownie, sprawdzane są też kody powiatów i województw po etykiecie „TERC”. Odpowiedź z treścią instrukcji asystenta jest blokowana. / A made-up code no longer passes when split, written with other Unicode digits or in words, and codes of districts and voivodeships after the label "TERC" are checked too. An answer that repeats the instructions of the assistant is blocked.
- **Koszt jednego pytania / Cost of one question**: najwyżej 25 wywołań narzędzi (`AI_MAX_TOOL_CALLS_PER_QUESTION`) i ograniczona długość odpowiedzi (`AI_MAX_OUTPUT_TOKENS`: 2048 lokalnie, 8192 w chmurze). / At most 25 tool calls (`AI_MAX_TOOL_CALLS_PER_QUESTION`) and a limited length of the answer (`AI_MAX_OUTPUT_TOKENS`: 2048 locally, 8192 in the cloud).
- **Odpowiedzi bez danych z rejestrów / Answers without register data**: gdy model nie użył żadnego narzędzia, użytkownik dostaje stały komunikat o tym, o co można pytać. Znikają przez to także pytania doprecyzowujące od modelu. / When the model used no tool, the user gets a fixed message about what can be asked. This also removes clarifying questions of the model.
- Treść błędu bazy danych, np. zapytanie SQL, nie trafia już do modelu ani do klientów MCP. / The text of a database error, e.g. an SQL query, no longer reaches the model or MCP clients.
- **Limit zapytań MCP / MCP request limit**: jeden klient (administrator lub klucz API) może wysłać do `/mcp` 120 żądań na minutę, a w krótkim czasie najwyżej 60; potem dostaje `429` z `Retry-After`. Ustawienia: `MCP_RATE_LIMIT_ENABLED`, `MCP_RATE_LIMIT_RPM`, `MCP_RATE_LIMIT_BURST`. / One client (the administrator or the API key) may send 120 requests per minute to `/mcp`, and at most 60 at once; then it gets `429` with `Retry-After`.
- **Podrobiona uwaga narzędzia / Forged tool note**: pytanie, które udaje pole `note` lub wynik narzędzia, jest odrzucane. / A question that pretends to hold the field `note` or the result of a tool is rejected.

## [1.7.0] - 2026-12-28

### Dodano / Added
- **Strona demo / Demo page**: `/` sprawdza adresy, pokazuje jednostki, granice, rankingi i odpowiedzi asystenta, po polsku i angielsku. Gdy API nie działa, pokazuje przykłady z nagranych odpowiedzi (`scripts/record-demo.py`), wyraźnie oznaczone. / `/` checks addresses and shows units, borders, rankings and answers of the assistant, in Polish and English. When the API is off, it shows examples with recorded answers (`scripts/record-demo.py`), clearly marked.
- **Synchronizacja danych / Data synchronisation**: `/api/admin/sync` sprawdza źródła GUS i GUGiK, pokazuje różnice i importuje rejestr po zatwierdzeniu. Import zmieniający ponad 5% rekordów wymaga `force=true`. Harmonogram: `SYNC_CRON` (domyślnie wyłączony). Opis: ADR-010. / `/api/admin/sync` checks the GUS and GUGiK sources, shows differences and imports a register after approval. An import that changes more than 5% of records needs `force=true`. Schedule: `SYNC_CRON` (off by default). See ADR-010.
- **Aktualność danych / Data freshness**: `GET /v1/datasets` podaje źródło, datę, lata i liczbę rekordów każdego zbioru. / `GET /v1/datasets` gives the source, date, years and number of records of every data set.
- **Historia kodów / History of codes**: `GET /v1/history/terc/{code}`, `/simc/{symbol}` i `/ulic/{symbol}?simc=` pokazują wersje, poprzedników i następców, a `/v1/history/changes` różnice między latami. / These endpoints show versions, predecessors and successors, and `/v1/history/changes` shows differences between years.
- **Adres i współrzędne / Addresses and coordinates**: `GET /v1/address/reverse` znajduje gminę i najbliższe adresy, `GET /v1/address/geocode` współrzędne adresu, na danych PRG bez zewnętrznej usługi. `/v1/verify-address/parse` zwraca też współrzędne potwierdzonego budynku. / `GET /v1/address/reverse` finds the commune and nearest addresses and `GET /v1/address/geocode` the coordinates of an address, from PRG data without an external service. `/v1/verify-address/parse` also returns the coordinates of a confirmed building.
- **Adresy z pliku CSV / Addresses from a CSV file**: `POST /api/admin/addresses/verify` sprawdza w tle do 50 000 adresów (tylko administrator). Wyniki są usuwane po godzinie. / `POST /api/admin/addresses/verify` checks up to 50,000 addresses in the background (administrator only). Results are deleted after an hour.
- **Rankingi, ludność od 1995, NUTS / Rankings, population since 1995, NUTS**: `GET /v1/terc/ranking`, `/v1/terc/{code}/population` i `/v1/terc/{code}/nuts`. / New endpoints with data from the Local Data Bank of GUS and from Eurostat.
- **Narzędzia AI i MCP / AI and MCP tools**: `rankUnits`, `getUnitHistory` i `verifyAddress`. Klienci MCP widzą teraz 7 narzędzi. / MCP clients now see 7 tools.
- **Pozostałe rejestry w asystencie i MCP / Other registers in the assistant and MCP**: miejscowości (SIMC), ulice (ULIC), kody pocztowe, kraje, historia i zmiany rejestrów, adresy w pobliżu i źródła danych. Klienci MCP widzą teraz 15 narzędzi. Symbole SIMC i ULIC oraz kody pocztowe w odpowiedzi też muszą pochodzić z bazy (ADR-011). / Localities (SIMC), streets (ULIC), postal codes, countries, history and changes of registers, nearby addresses and data sources. MCP clients now see 15 tools. SIMC and ULIC symbols and postal codes in an answer have to come from the database too (ADR-011).
- **Profil `demo` / `demo` profile**: dla serwera dostępnego z internetu, używany razem z innym (`local,demo`). Nie ma domyślnych haseł, wyłącza MCP i Flyway, włącza limit zapytań na IP dla `/v1` i `/v2` (`API_RATE_LIMIT_*`) i jedno wywołanie modelu naraz (`AI_MAX_CONCURRENT_LLM_CALLS`). / For a server available from the internet, used with another profile (`local,demo`). It has no default passwords, turns MCP and Flyway off, and turns on a per-IP limit for `/v1` and `/v2` (`API_RATE_LIMIT_*`) and one model call at a time (`AI_MAX_CONCURRENT_LLM_CALLS`).
- **Demo na GitHub Pages / Demo on GitHub Pages**: workflow `pages.yml` publikuje stronę demo z nagranymi odpowiedziami. README zaczyna się od najważniejszych cech, a historia wersji jest już tylko w tym pliku. / The `pages.yml` workflow publishes the demo page with recorded answers. README starts with the highlights, and the version history is now only in this file.
- **Porównanie modeli lokalnych / Comparison of local models**: siedem modeli na zestawie `ai-eval`; `qwen3.5:9b` zostaje domyślny. Wyniki: `docs/ai-models-2026-12.md`. / Seven models on the `ai-eval` suite; `qwen3.5:9b` stays the default. Results: `docs/ai-models-2026-12.md`.
- **Dependabot**: cotygodniowe propozycje aktualizacji bibliotek, akcji GitHub i obrazów Dockera. / Weekly pull requests with updates of libraries, GitHub Actions and Docker images.

### Zmieniono / Changed
- **Embeddingi po imporcie TERC / Embeddings after a TERC import**: przeliczają się same w tle po zatwierdzeniu importu. Wyłącza to `TERC_REINDEX_AFTER_IMPORT=false`. / They are refreshed in the background after the import is committed. `TERC_REINDEX_AFTER_IMPORT=false` turns this off.
- **Szybsze granice i adresy / Faster borders and addresses**: listy granic pobierają nazwy jednym zapytaniem (np. gminy jednego województwa: z 0,6–1,8 s do ok. 0,1 s), a `/v1/verify-address/parse` w miastach z dzielnicami korzysta z nowego indeksu (z 110–240 ms do 80–100 ms). / Lists of borders read names with one query (e.g. communes of one voivodeship: from 0.6–1.8 s to about 0.1 s), and `/v1/verify-address/parse` in cities with districts uses a new index (from 110–240 ms to 80–100 ms).

### Bezpieczeństwo / Security
- Skrypty stron demo są w osobnych plikach, a `Content-Security-Policy` nie dopuszcza już skryptów w treści strony. / Scripts of the demo pages are in separate files, and `Content-Security-Policy` no longer allows inline scripts.
- Nagłówek `Content-Security-Policy`, limit 1 MB na treść żądania (poza wysyłaniem plików) i sumy kontrolne skryptów Leaflet na stronie `ai-map.html`. / `Content-Security-Policy` header, a 1 MB limit on request bodies (except file uploads) and checksums of the Leaflet scripts on `ai-map.html`.
- Limit wysyłanego pliku w profilu `local` to 32 MB zamiast 150 MB. Błąd odczytu JSON nie pokazuje już nazw klas aplikacji. / The upload limit in the `local` profile is 32 MB instead of 150 MB. A JSON error no longer shows class names of the application.
- Profil `local` nasłuchuje tylko na `127.0.0.1`, tak samo port aplikacji w `docker-compose.yml`. Zmiana: `SERVER_ADDRESS`, a w Dockerze `APP_BIND_ADDRESS`. / The `local` profile listens only on `127.0.0.1`, and so does the application port in `docker-compose.yml`. To change it, set `SERVER_ADDRESS`, or `APP_BIND_ADDRESS` in Docker.
- `docker-compose.yml` udostępnia bazę tylko na tym komputerze (`127.0.0.1:65432`). / `docker-compose.yml` publishes the database only on this computer (`127.0.0.1:65432`).

### Naprawiono / Fixed
- Ponowny import TERC (`/v1/terc/csv/reimport`) usuwał rocznik nowszy niż pliki w aplikacji, np. pobrany przez synchronizację. Teraz jest odrzucany (`409 Conflict`), a dane zostają. / Re-importing TERC (`/v1/terc/csv/reimport`) deleted a year newer than the bundled files, e.g. one loaded by the synchronisation. It is now rejected (`409 Conflict`) and the data stays.
- Przeliczanie embeddingów usuwa wpisy zniesionych jednostek. / Reindexing deletes embeddings of abolished units.
- Lista krajów nie zawiera już wiersza nagłówka CSV. / The list of countries no longer contains the CSV header row.
- 1025 miejscowości miało w latach 2024–2025 dwa ważne wpisy naraz. Migracja `V202612272300` zamyka starsze. / 1025 localities had two valid records at once in 2024–2025. Migration `V202612272300` closes the older ones.
- `GET /v1/history/changes` odpowiada w ok. 0,1 s zamiast 4 s dla ulic. / `GET /v1/history/changes` answers in about 0.1 s instead of 4 s for streets.
- Parametr bez nazwy i niedozwolony znak w zapytaniu dają `400` zamiast `500`, a brak odpowiedzi Nominatim `502`. / A parameter without a name and a forbidden character in a request return `400` instead of `500`, and no answer from Nominatim returns `502`.
- `GET /v1/border/{tercCode}` zwraca `404` zamiast `500`, gdy jednostka lub granica nie istnieje. / Returns `404` instead of `500` when the unit or its border does not exist.

---

## [1.6.0] - 2026-12-26

### Dodano / Added
- **Adresy z PRG / PRG addresses**: `POST /api/admin/buildings/import?file=PRG-punkty_adresowe.zip&voivodeships=16` ładuje w tle urzędowe adresy z archiwum w katalogu `PRG_IMPORT_DIR` (domyślnie `./data`), po województwie na transakcję. Status: `/status/{jobId}`, wynik z odrzuconymi adresami: `/report`. Opis: ADR-009. / Loads official addresses in the background from an archive in `PRG_IMPORT_DIR` (`./data` by default), one transaction per voivodeship. Status: `/status/{jobId}`, result with rejected addresses: `/report`. See ADR-009.
- **Dane SIMC i ULIC 2026 / SIMC and ULIC 2026 data**: migracje `V202612261230__Simc_2026.sql` i `V202612261235__Ulic_2026.sql` wczytują urzędowe pliki z 2026-11-25 (101 865 miejscowości, 310 526 ulic) i zapisują tylko różnice względem poprzedniego rocznika. / Migrations `V202612261230__Simc_2026.sql` and `V202612261235__Ulic_2026.sql` load the official files of 2026-11-25 (101,865 localities, 310,526 streets) and store only the differences from the previous year.
- **Położenie i odmiana miejscowości / Location and inflection of localities**: `GET /v1/simc/localities/{symbol}` zwraca współrzędne, dopełniacz i przymiotnik z PRNG. / `GET /v1/simc/localities/{symbol}` returns the coordinates, genitive and adjective from PRNG.
- **Ludność w asystencie AI / Population in the AI assistant**: narzędzie `getUnitDetails` (także przez MCP) zwraca `population` i urzędową powierzchnię, a strona demo pokazuje je w dymku na mapie. `TercOutputGuardrail` dopuszcza siedmiocyfrową liczbę ludności zwróconą przez narzędzie, ale nie jako kod TERC. / The `getUnitDetails` tool (also over MCP) returns `population` and the official area, and the demo page shows both in the map popup. `TercOutputGuardrail` accepts a 7-digit population returned by the tool, but not as a TERC code.
- **Embeddingi na procesorze / Embeddings on the CPU**: `OLLAMA_EMBEDDING_NUM_GPU` (domyślnie `0` w profilu `local`) zostawia kartę graficzną modelowi czatu. Ollama musi móc trzymać dwa modele (`OLLAMA_MAX_LOADED_MODELS` inne niż `1`). / `OLLAMA_EMBEDDING_NUM_GPU` (default `0` in the `local` profile) leaves the graphics card to the chat model. Ollama must be allowed to keep two models loaded (`OLLAMA_MAX_LOADED_MODELS` other than `1`).
- **Nagranie demo i źródła danych / Demo recording and data sources**: README zawiera nagranie `docs/assets/ai-map-demo.gif` (i MP4) oraz listę źródeł danych. Strona demo pokazuje pogrubienia z odpowiedzi modelu zamiast znaków `**`. / README contains the demo recording and a list of data sources. The demo page shows bold text from the model instead of `**`.
- **Powierzchnia i ludność / Area and population**: `GET /v1/terc/{tercCode}/statistics` dla województw, powiatów i gmin. Źródła: GUGiK (powierzchnia, 2026-01-01) i GUS (ludność, wydanie 2026). / `GET /v1/terc/{tercCode}/statistics` for voivodeships, districts and communes. Sources: GUGiK (area, 2026-01-01) and Statistics Poland, GUS (population, 2026 edition).
- **Kody pocztowe 2026 / 2026 post codes**: migracja `V202612261600__Post_code_2026.sql` dodaje rocznik 2026 utworzony z adresów PRG. Bez parametru `year` każdy kod pochodzi z najnowszego rocznika, który go ma, a odpowiedź zawiera pole `year`. / Migration `V202612261600__Post_code_2026.sql` adds the 2026 data built from PRG addresses. Without `year`, each post code comes from the newest year that has it, and the response contains `year`.
- **Granice 2026 / 2026 borders**: migracja `V202612261242__Border_2026.sql` zastępuje granice z 2021 aktualnymi z PRG (16 województw, 314 powiatów, 2479 gmin), zgodnymi z TERC 2026. / Migration `V202612261242__Border_2026.sql` replaces the 2021 borders with current ones from PRG (16 voivodeships, 314 districts, 2479 communes), matching TERC 2026.

### Zmieniono / Changed
- **Długie listy w odpowiedziach AI / Long lists in AI answers**: gdy `findUnitsInRadius` zwraca ponad 20 jednostek, asystent wymienia 20 najbliższych i podaje liczbę wszystkich (nowe pole `note`). Pytanie o 15 km od Warszawy (49 gmin) przekraczało z modelem lokalnym limit 45 s i kończyło się błędem 503. / When `findUnitsInRadius` returns more than 20 units, the assistant lists the 20 nearest and gives the total (new `note` field). Asking about 15 km around Warszawa (49 communes) used to exceed the 45 s limit with the local model and end with a 503 error.
- **Szybsze kody pocztowe / Faster post codes**: na pełnych danych `/v1/postcode/search/05` skrócono z ok. 425 do 32 ms, a `/v1/postcode/43-300/details` z ok. 320 do 78 ms (najlepszy z 3 pomiarów; indeks z migracji `V202612262230`). / On full data `/v1/postcode/search/05` went from about 425 to 32 ms and `/v1/postcode/43-300/details` from about 320 to 78 ms (best of 3 runs; index from migration `V202612262230`).
- **Weryfikacja adresów / Address verification** (`POST /v1/verify-address`): działa na adresach PRG. **Pole `exists` może mieć wartość `null`**, gdy adresów województwa nie zaimportowano lub PRG nie ma adresów pod kodem części miejscowości, więc nic nie sprawdzono (dotąd `false`). Wielkość liter i spacje w numerze nie mają znaczenia, kod gminy jest porównywany bez ostatniej cyfry, a dzielnice Warszawy, Krakowa, Łodzi, Poznania i Wrocławia są rozpoznawane. Adres bez ulicy nie potwierdza już adresu z ulicą. / Uses PRG addresses. **`exists` can be `null`** when the addresses of the voivodeship were not imported, or PRG has none under the code of a locality part, so nothing was checked (`false` before). Letter case and spaces in the number do not matter, the commune code is compared without its last digit, and districts of the five largest cities are recognised. An address without a street no longer confirms one with a street.
- **`POST /v1/verify-address/parse`**: potwierdzony adres w miejscowości bez ulic (`Tomisław 5`) ma status `SUCCESS`. `Polna 7/3` oznacza mieszkanie 3 w budynku 7, gdy budynku `7/3` nie ma w PRG. `12 A` to budynek 12A. Z kilku miejscowości o tej samej nazwie i kodzie pocztowym wybierana jest ta jedna, w której PRG ma podany numer. Przy nierozpoznanej ulicy lub innych słowach `buildingExists` to `null`. / A confirmed address in a locality without streets has status `SUCCESS`. `Polna 7/3` means flat 3 in building 7 when PRG has no building `7/3`. `12 A` is building 12A. Of several localities with the same name and postal code, the only one where PRG has the number is chosen. `buildingExists` is `null` when the street or other words were not recognised.
- **Limit wyników wyszukiwania / Search result limit**: `/v1/terc/search`, `/v1/terc/search/details`, `/v1/simc/search`, `/v1/postcode/search/{postCode}` i `/v1/search/details` zwracają domyślnie najwyżej 500 pozycji (`limit` 1–1000, `page` od 0; w `/v1/search/details` osobno dla TERC i SIMC). Nagłówek `X-Has-Next` informuje o następnej stronie. / These endpoints now return at most 500 items by default (`limit` 1–1000, `page` from 0; per register in `/v1/search/details`). The `X-Has-Next` header tells whether another page exists.
- **Starsze roczniki / Older years**: import rocznika starszego niż najnowszy w bazie jest odrzucany (`409 Conflict`, a w trybie asynchronicznym status `FAILED`). / Importing a year older than the newest imported one is rejected (`409 Conflict`, or job status `FAILED` for async imports).

- **Zaufane proxy / Trusted proxies**: nagłówki `X-Forwarded-*` działają tylko dla połączeń z adresów podanych w nowej zmiennej `TRUSTED_PROXIES` (lista CIDR, domyślnie pusta). **Wdrożenie za reverse proxy wymaga jej ustawienia**, inaczej wszyscy klienci mają wspólny limit zapytań AI. Nagłówki `Forwarded` i `X-Forwarded-Prefix` nie są już obsługiwane. / `X-Forwarded-*` headers are honoured only for connections from addresses listed in the new `TRUSTED_PROXIES` variable (CIDR list, empty by default). **Deployments behind a reverse proxy must set it**, otherwise all clients share one AI rate limit. `Forwarded` and `X-Forwarded-Prefix` are no longer supported.

- **Parser adresów / Address parser** (`POST /v1/verify-address/parse`): nowy status `AMBIGUOUS`, gdy adres pasuje do kilku miejscowości lub ulic (kody niejednoznacznej części pozostają puste); `streetName` zawiera pełną nazwę (`Adama Mickiewicza`), `streetType` zapis z rejestru (`ul.`), a numer mieszkania z zapisu `15 m. 4` trafia do nowego pola `apartmentNumber`. Miejscowości nie są już dopasowywane po fragmencie nazwy. / New `AMBIGUOUS` status when an address fits several localities or streets (codes of the ambiguous part stay empty); `streetName` holds the full name, `streetType` the register spelling, and the flat number from `15 m. 4` goes to the new `apartmentNumber` field. Localities are no longer matched by a fragment of their name.

### Usunięto / Removed
- **Import granic / Border import**: `GET /v1/border/import` i pliki granic z 2021. Granice wczytuje migracja, a ten import był zepsuty i mógł nadpisać dane z 2026. / `GET /v1/border/import` and the 2021 border files. A migration loads the borders; this import was broken and could overwrite the 2026 data.

### Naprawiono / Fixed
- `POST /v1/verify-address` odrzuca `teryt`, który nie ma 6 lub 7 cyfr (`400`), zamiast odpowiadać `false`. / `POST /v1/verify-address` rejects a `teryt` without 6 or 7 digits (`400`) instead of answering `false`.
- `/v1/postcode/{postCode}/details` nie kończy się błędem 500, gdy gminy nie ma w rejestrze, pobiera nazwy zbiorczo i podaje nazwy ulic także w Warszawie, Krakowie, Łodzi, Poznaniu i Wrocławiu. / `/v1/postcode/{postCode}/details` no longer fails with 500 when the commune is missing in the register, loads names in batches and returns street names also in Warszawa, Kraków, Łódź, Poznań and Wrocław.
- `/v1/border/nearby` korzysta z indeksu przestrzennego (samo zapytanie: 249 ms → 9 ms). / `/v1/border/nearby` uses the spatial index (the query itself: 249 ms → 9 ms).
- Dzienny limit wywołań LLM dla wszystkich klientów razem (`AI_LLM_CALLS_PER_DAY`, domyślnie 1000), a klienci IPv6 liczeni według sieci /64. Po przekroczeniu `429`; cache i zapytania o sam kod TERC działają dalej. / Daily limit of LLM calls for all clients together (`AI_LLM_CALLS_PER_DAY`, 1000 by default), and IPv6 clients counted by /64 network. Exceeding it gives `429`; the cache and plain TERC code queries keep working.
- Geokodowanie nie wysyła już do Nominatim adresu e-mail w cudzej domenie; własny adres ustawia się w `NOMINATIM_EMAIL`. Wyniki są w cache przez dobę, a zapytania ograniczone do jednego na sekundę (`429` po 3 s czekania). / Geocoding no longer sends Nominatim an e-mail address in a foreign domain; set your own in `NOMINATIM_EMAIL`. Results are cached for a day and requests limited to one per second (`429` after waiting 3 s).
- `/v1/ulic/code/{tercCode}` zwraca ulice z jednego rocznika (domyślnie bieżącego, nowy opcjonalny parametr `year`) zamiast wszystkich wersji historycznych. / `/v1/ulic/code/{tercCode}` returns streets of one year (the current one by default, new optional `year` parameter) instead of all historical versions.
- `/v1/geocoding/distance` zwraca 0 zamiast `NaN` dla identycznych punktów i odrzuca współrzędne spoza zakresu (`400`). / `/v1/geocoding/distance` returns 0 instead of `NaN` for identical points and rejects coordinates out of range (`400`).
- Zapytanie AI, które przekroczyło limit czasu, jest naprawdę przerywane i nie zużywa dalej tokenów. Nowe limity klienta HTTP: `AI_HTTP_CONNECT_TIMEOUT` (5 s) i `AI_HTTP_READ_TIMEOUT` (5 min). / An AI query that exceeds the time limit is really interrupted and stops using tokens. New HTTP client limits: `AI_HTTP_CONNECT_TIMEOUT` (5 s) and `AI_HTTP_READ_TIMEOUT` (5 min).
- `/v1/search/autocomplete` dla typu `ALL` dzieli limit między TERC, SIMC i ULIC, więc jednostki nie zasłaniają już miejscowości i ulic. / `/v1/search/autocomplete` with type `ALL` shares the limit between TERC, SIMC and ULIC, so units no longer hide localities and streets.
- Import ULIC z CSV nie tworzy już nowych wersji niezmienionych ulic bez drugiej nazwy. / The ULIC CSV import no longer creates new versions of unchanged streets without a second name.
- `/v1/border/**` zwraca w polu `geometry` poprawny GeoJSON zamiast opisu obiektu JSON, więc granice znów da się narysować na mapie. / `/v1/border/**` returns valid GeoJSON in `geometry` instead of a description of the JSON object, so borders can be drawn on the map again.
- Parser adresów zwraca powiat, rozpoznaje ulice z liczbą lub imieniem w nazwie (`3 Maja`, `Adama Mickiewicza`), ulice w Warszawie, Krakowie, Łodzi, Poznaniu i Wrocławiu oraz rozróżnia miejscowości o tej samej nazwie po kodzie pocztowym i ulicy. / The address parser returns the district, recognises streets with a number or first name, streets in Warszawa, Kraków, Łódź, Poznań and Wrocław, and tells localities of the same name apart by postal code and street.
- Wyszukiwanie semantyczne TERC nie gubi już najlepszych trafień: `hnsw.ef_search` podniesiono z domyślnych 40 do 200. / TERC semantic search no longer misses the best matches: `hnsw.ef_search` raised from the default 40 to 200.
- Nieznany adres, zła metoda, zły `Content-Type` i brak przesłanego pliku zwracają 404, 405, 415 i 400 zamiast 500. Błędy 4xx są logowane jako `WARN` bez stosu wywołań (stos na poziomie `DEBUG`). / Unknown path, wrong method, wrong `Content-Type` and a missing uploaded file return 404, 405, 415 and 400 instead of 500. 4xx errors are logged as `WARN` without a stack trace (available at `DEBUG`).
- Limitu zapytań AI nie można już ominąć, zmieniając nagłówek `X-Forwarded-For`. / The AI rate limit can no longer be bypassed by changing the `X-Forwarded-For` header.
- Znaki `%` i `_` w wyszukiwanych frazach i kodach są traktowane dosłownie. / `%` and `_` in search phrases and codes are matched literally.
- Nieudany asynchroniczny import SIMC lub ULIC nie kasuje już danych, a importy czyszczą wszystkie zależne cache po zatwierdzeniu transakcji. / A failed async SIMC or ULIC import no longer deletes data, and imports evict all dependent caches after commit.

---

## [1.5.0] - 2026-12-08

### Dodano / Added
- **📊 Obserwowalność LLMOps / FinOps (Prometheus & Grafana) / LLMOps & FinOps Observability**:
  - Dodano dedykowany komponent metryk Micrometer `SpatialAiMetrics` publikujący pod `/actuator/prometheus` 5 niskokardynalnych metryk: `teryt_ai_requests_total{outcome, path}`, `teryt_ai_guardrail_blocks_total{layer}`, `teryt_ai_tool_calls_total{tool}`, `teryt_ai_query_duration_seconds{path}` (percentyle `p50`, `p95`, `p99`) oraz `teryt_ai_tokens_total{type}` (`prompt`, `completion`), wraz z fabryką `SpatialAiMetrics.noop()` dla testów jednostkowych.
  - Zinstrumentowano kluczowe punkty potoku AI (`SpatialAiOrchestrator`, `PromptInputGuardrail`, `TercOutputGuardrail`, `AiRateLimitInterceptor`, `AiRateLimitConfig`) oraz dodano testy jednostkowe `SpatialAiMetricsTest` i rozszerzone testy metryk w `PromptInputGuardrailTest`, `TercOutputGuardrailTest`, `AiRateLimitInterceptorTest` i `SpatialAiOrchestratorTest`.
  - Dodano gotowy do importu 10-panelowy dashboard Grafany `docs/monitoring/grafana-spatial-ai-dashboard.json` (*Teryt — Spatial AI LLMOps & FinOps*) wizualizujący ruch, *FinOps LLM Bypass Ratio*, blokady guardrailów/rate-limitera, latencję `p50`/`p95`/`p99`, podział wywołań `@Tool` oraz zużycie tokenów.
  - Added dedicated Micrometer component `SpatialAiMetrics` exposing 5 low-cardinality Prometheus metrics under `/actuator/prometheus`, instrumented across the Spatial AI pipeline, and bundled a ready-to-import 10-panel Grafana dashboard at `docs/monitoring/grafana-spatial-ai-dashboard.json`.
- **🛡️ Odporność warstwy AI — Resilience4j Circuit Breaker, Timeout i Graceful Degradation / AI Resilience & Graceful Degradation**:
  - Dodano zależności `io.github.resilience4j:resilience4j-circuitbreaker`, `resilience4j-timelimiter` oraz `resilience4j-micrometer` (`2.3.0`) w `pom.xml`.
  - Wdrożono konfigurację `AiResilienceConfig` i `AiResilienceProperties` (`ai.resilience.*` w `application.yaml` i `application-cloud.yaml`) dla instancji `spatialAiLlm`: `CircuitBreaker` (`COUNT_BASED`, `sliding-window-size=10`, `minimum-number-of-calls=5`, `failure-rate-threshold=50%`, `wait-duration-in-open-state=30s`, `permitted-number-of-calls-in-half-open-state=3`, `automatic-transition-from-open-to-half-open-enabled=true`), `TimeLimiter` (`45s`, `cancel-running-future=true`) na egzekutorze Virtual Threads Java 25 (`spatialAiLlmExecutor`) oraz eksport metryk `TaggedCircuitBreakerMetrics` i `TaggedTimeLimiterMetrics` do Prometheusa.
  - Zachowano pełną dostępność **FinOps Query Cache (`aiQuery`)** oraz **FinOps Fast-Path (`^\d{7}$`)** przy otwartym bezpieczniku (`OPEN`) — zapytania z cache oraz bezpośrednie kody TERC nadal zwracają HTTP `200 OK` bez udziału LLM.
  - Dodano opcjonalny hybrydowy fallback do lokalnej instancji Ollama (`fallbackChatModel`, `defaultCandidate=false`, włączany flagą `ai.resilience.ollama-fallback-enabled=true`), rozszerzono `SpatialAiQueryResult` i `SpatialAiQueryResponse` o pole `boolean degraded` (odpowiedzi zdegradowane przechodzą pełną weryfikację `TercOutputGuardrail` i nie są zapisywane w cache `aiQuery`).
  - Dodano kontrolowany wyjątek `AiServiceUnavailableException` mapowany centralnie w `AppExceptionHandler` na HTTP `503 Service Unavailable` z bezpiecznym komunikatem dla użytkownika (uzupełniono adnotacje `@ApiResponses` w `SpatialAiController` o status `503`) oraz pełny zestaw testów `AiResilienceConfigTest`, `SpatialAiOrchestratorTest`, `SpatialAiControllerTest` i `SpatialAiControllerTestIT`.
  - Added Resilience4j `2.3.0` (`CircuitBreaker`, `TimeLimiter` on Java 25 Virtual Threads, Micrometer binding), `AiServiceUnavailableException` mapped to HTTP `503 Service Unavailable`, optional hybrid Ollama `fallbackChatModel` (`degraded: true`, excluded from `aiQuery` cache), and guaranteed continuity of FinOps Query Cache and Fast-Path when the circuit breaker is `OPEN`.
- **📐 Dokumentacja architektoniczna / Architecture Documentation (ADR-007 – ADR-008)**:
  - Dodano `docs/adr/007-llmops-observability-prometheus-grafana.md` oraz `docs/adr/008-resilience-circuit-breaker-and-graceful-degradation.md`.
  - Zaktualizowano `README.md` (nowa sekcja *Obserwowalność AI (Prometheus & Grafana)*, placeholder GIF `docs/assets/ai-map-demo.gif` w sekcji demo mapy, linki ADR-007/008, historia zmian PL/EN) oraz `AGENTS.md` (naprawiono opis profilu `cloud` z już dodanym starterem OpenAI pod Google AI Studio, dopisano `SpatialAiMetrics`, Resilience4j i linki ADR-007/008).

### Zmieniono / Changed
- Podbicie wersji projektu w `pom.xml`, konfiguracji (`OpenApiConfig`, `application.yaml` — `spring.ai.mcp.server.version`), testach (`SpatialMcpServerTestIT`) oraz dokumentacji (`README.md`, `AGENTS.md`) z `1.4.2` do `1.5.0`. / Bumped project version from `1.4.2` to `1.5.0` across `pom.xml`, `OpenApiConfig`, `application.yaml`, `SpatialMcpServerTestIT`, `README.md`, and `AGENTS.md`.

---

## [1.4.2] - 2026-12-08

### Dodano / Added
- **🔌 Serwer MCP (`Model Context Protocol` — Streamable HTTP) / MCP Server**:
  - Dodano starter `org.springframework.ai:spring-ai-starter-mcp-server-webmvc` oraz konfigurację `McpServerConfig` wystawiającą istniejące 4 deterministyczne narzędzia `@Tool` z `TercSpatialTools` poprzez `ToolCallbackProvider` pod ścieżką `/mcp` (`spring.ai.mcp.server.protocol=STREAMABLE`, `type=SYNC`, `name=teryt-spatial-mcp`, `version=1.4.2`, `capabilities.tool=true`).
  - Dodano `McpSecurityProperties` (`mcp.security.api-key`, `mcp.security.api-key-header=X-API-Key`) oraz `McpApiKeyAuthenticationFilter` (stałoczasowe porównanie `MessageDigest.isEqual`, akceptacja nagłówka `X-API-Key` i `Authorization: Bearer <key>`, zasada najmniejszych uprawnień `ROLE_MCP_CLIENT` ograniczona wyłącznie do `/mcp` i `/mcp/**`).
  - Zabezpieczono `/mcp` i `/mcp/**` w `WebSecurityConfig` regułą `hasAnyRole("ADMIN", "MCP_CLIENT")` (domyślnie HTTP Basic `ROLE_ADMIN`, opcjonalnie `MCP_API_KEY`) oraz ujawniono nagłówki `Mcp-Session-Id` i `Retry-After` w CORS.
  - Zachowano wszystkie twarde limity bezpieczeństwa narzędzi (`radiusKm <= 100.0`, `LIMIT 50`, `TOP 5`, zapytanie `<= 500` znaków, brak surowych geometrii WKB/GeoJSON) — zweryfikowane testami `McpServerConfigTest`, `McpApiKeyAuthenticationFilterTest`, `SpatialMcpServerTestIT` i `SpatialMcpApiKeySecurityTestIT`.
- **🔎 Hybrid Search RRF (`pgvector` + `pg_trgm` / `immutable_unaccent`)**:
  - Dodano `TercEmbeddingRepository.findTopKHybrid` oraz rekord `TercHybridMatch` łączące w jednym natywnym zapytaniu SQL `TOP 20` wyników z indeksu HNSW (`pgvector`) oraz `TOP 20` aktywnych jednostek TERC z indeksu GIN (`pg_trgm` + `immutable_unaccent`) metodą **Reciprocal Rank Fusion (`k = 60`)** z zachowaniem modelu temporalnego SCD Type 2 (`latest_year`).
  - Zaktualizowano `TercSpatialTools.searchTercSemantic` do wyszukiwania hybrydowego RRF (`TOP 5`), utrzymując wsteczną kompatybilność kontraktu `TercSemanticCandidate`.
  - Rozszerzono testy `TercEmbeddingRepositoryTestIT`, `TercSpatialToolsTest` i `TercSpatialToolsTestIT` o scenariusze RRF, wyszukiwania bez polskich znaków oraz filtrowania zamkniętych rekordów historycznych.
- **🗺️ Interaktywny frontend mapowy Spatial AI (`ai-map.html`) i `referencedTercCodes` / Interactive Spatial AI Map Frontend**:
  - Rozszerzono `TercOutputGuardrail.VerificationResult` o listę `verifiedTercCodes` oraz `SpatialAiQueryResult` i `SpatialAiQueryResponse` o pole `referencedTercCodes` (przechowywane również w FinOps Query Cache `aiQuery`).
  - Utworzono publiczną stronę demo `src/main/resources/static/ai-map.html` (`http://localhost:8080/ai-map.html`, `permitAll()` dla `/`, `/index.html`, `/ai-map.html` w `WebSecurityConfig`) z mapą Leaflet 1.9.4 + OpenStreetMap, prezentacją metryk `fastPath`/`cached`/`latencyMs`/`usedTools`, obsługą `400`/`429` (`Retry-After`) i Output Guardrail oraz automatycznym renderowaniem uproszczonych granic GeoJSON z `GET /v1/border/{tercCode}?simplify=0.005` dla kodów z `referencedTercCodes`.
- **📐 Dokumentacja architektoniczna / Architecture Documentation (ADR-004 – ADR-006, C4, MCP & Demo)**:
  - Dodano dokumenty `docs/adr/004-owasp-llm10-rate-limiting-and-caching.md`, `docs/adr/005-mcp-server-for-spatial-tools.md` oraz `docs/adr/006-hybrid-search-rrf-pgvector-pgtrgm.md`.
  - Zaktualizowano `README.md` (diagram C4 Container z Rate Limiterem, Query Cache, serwerem MCP i Hybrid Search RRF; gotowe konfiguracje JSON dla Claude Desktop / Cursor / Roo Code; opis demo `ai-map.html`; historia zmian PL/EN) oraz `AGENTS.md`.

### Zmieniono / Changed
- Podbicie wersji projektu w `pom.xml`, konfiguracji (`OpenApiConfig`, `application.yaml` — `spring.ai.mcp.server.version`) oraz dokumentacji (`README.md`, `AGENTS.md`) z `1.4.1` do `1.4.2`.

---

## [1.4.1] - 2026-12-08

### Dodano / Added
- **🛡️ Rate-Limiting per IP dla Spatial AI (OWASP LLM10: Unbounded Consumption / Denial of Wallet)**:
  - Dodano zależność `com.bucket4j:bucket4j_jdk17-core` (`8.23.0`).
  - Wdrożono interceptor `AiRateLimitInterceptor` zarejestrowany przez `AiRateLimitConfig` wyłącznie dla `POST /api/ai/query` (ignorujący metody inne niż `POST`).
  - Poprawne wyznaczanie IP klienta z pierwszego wpisu nagłówka `X-Forwarded-For` z bezpiecznym fallbackiem na `RemoteAddr`.
  - Przechowywanie bucketów Bucket4j w ograniczonym cache Caffeine (`maximumSize` + `expireAfterAccess`), eliminujące wycieki pamięci przy losowych / sfałszowanych adresach IP.
  - Konfigurowalne parametry w `application.yaml` (`AiRateLimitProperties`): `ai.rate-limit.enabled=true`, `ai.rate-limit.requests-per-minute=10`, `ai.rate-limit.burst=15`, `ai.rate-limit.bucket-ttl=15m`, `ai.rate-limit.max-buckets=10000`.
  - Dedykowany wyjątek `RateLimitExceededException` obsługiwany centralnie w `AppExceptionHandler` jako HTTP `429 Too Many Requests` z nagłówkiem `Retry-After` i standardowym `ErrorResponse` (oraz nagłówek `X-Rate-Limit-Remaining` dla zapytań zaakceptowanych).
- **⚡ FinOps Query Cache w `SpatialAiOrchestrator`**:
  - Zarejestrowano dedykowany cache Caffeine `aiQuery` w `CacheConfig` (`maximumSize = 1000`, `expireAfterWrite = 15 min`, `recordStats()`).
  - Normalizacja zapytań jako kluczy cache (`trim`, redukcja wielokrotnych białych znaków do pojedynczej spacji, `toLowerCase(Locale.ROOT)`).
  - Cachowanie wyłącznie pomyślnych, zweryfikowanych odpowiedzi — odpowiedzi odrzucone przez `PromptInputGuardrail`, zablokowane przez `TercOutputGuardrail` (halucynacje), puste odpowiedzi LLM oraz nieznalezione kody fast-path nigdy nie trafiają do cache (`TercOutputGuardrail.verifyWithOutcome`).
  - Dodano pole `boolean cached` w `SpatialAiQueryResult` i DTO `SpatialAiQueryResponse`, pozwalające klientom i testom rozpoznać trafienie w cache.
  - Automatyczna ewakuacja cache `aiQuery` przy imporcie danych TERC w `TercImportService`.
- **✅ Testy jednostkowe i integracyjne**:
  - Nowy zestaw testów jednostkowych `AiRateLimitInterceptorTest` oraz rozszerzone `SpatialAiOrchestratorTest`, `SpatialAiControllerTest`, `TercOutputGuardrailTest`.
  - Rozszerzone testy integracyjne `SpatialAiControllerTestIT` weryfikujące HTTP `429 Too Many Requests` + `Retry-After` + izolację per IP, trafienie w cache (`cached = true` bez ponownego wywołania `ChatModel`) oraz brak cachowania odpowiedzi zablokowanych przez guardrails.

### Zmieniono / Changed
- Podbicie wersji projektu w `pom.xml` oraz dokumentacji (`OpenApiConfig`, `README.md`, `AGENTS.md`) z `1.4.0` do `1.4.1`.
- Zaktualizowano adnotacje OpenAPI w `SpatialAiController` o status `429`.

---

## [1.4.0] - 2026-12-08

### Dodano / Added
- **🤖 Integracja Spring AI 2.1.0 & profile AI (`local` / `cloud`)**:
  - Dodano startery `spring-ai-starter-model-ollama` i `spring-ai-starter-vector-store-pgvector` (BOM Spring AI `2.1.0`).
  - Skonfigurowano profil `local` (`application-local.yaml`) dla Ollama (`qwen3.5:9b`, `temperature=0.0`, `num-ctx=8192`, `think=false`; embeddingi `bge-m3`) oraz szkielet profilu chmurowego `cloud` (`application-cloud.yaml`, OpenAI / API kompatybilne z OpenAI).
  - Dedykowana konfiguracja klienta Ollama (`OllamaConfig`, `OllamaProperties`) i test łączności na żywo `OllamaAiSmokeTestIT` (`@Tag("ai-smoke")`).
- **🧬 Wektoryzacja semantyczna TERC w `pgvector` (`terc_embeddings`)**:
  - Obraz bazy danych `db/Dockerfile` rozszerzony o `postgresql-16-pgvector` obok PostGIS (`postgis/postgis:16-3.7`), zaktualizowany `docker-compose.yml` i `BaseIT` (Testcontainers).
  - Migracja Flyway `V202612071420__Create_terc_embeddings.sql`: aktywacja rozszerzenia `vector`, tabela `terc_embeddings` (`embedding vector(1024)`, `terc_code CHAR(7) UNIQUE`, `terc_id UUID FK ON DELETE CASCADE`) oraz indeks **HNSW** (`vector_cosine_ops`).
  - Serwis `TercEmbeddingIndexer` pobierający jednostki TERC w paczkach po 200 rekordów, budujący bogaty opis tekstowy i wykonujący idempotentny `UPSERT` po `terc_code` z logowaniem postępu.
  - Chroniony endpoint administracyjny (rola `ADMIN`): `POST /api/admin/terc/reindex` (tryb asynchroniczny `202 Accepted` i synchroniczny `200 OK`) oraz `GET /api/admin/terc/reindex/status/{jobId}` (`TercAdminController`).
  - Wyszukiwanie semantyczne `TercEmbeddingRepository.findTopKSimilar(float[] embedding, int limit)` zwracające TOP K jednostek z wynikiem cosine similarity.
- **🧭 Deterministyczne narzędzia przestrzenne `@Tool` (`TercSpatialTools`)**:
  - 4 narzędzia Spring AI z precyzyjnymi opisami po polsku dla LLM i lekkimi DTO (bez surowych geometrii WKB/GeoJSON):
    - `searchTercSemantic(String query)` — wyszukiwanie `TOP 5` w `pgvector`.
    - `getUnitDetails(String tercCode)` — oficjalne dane jednostki + centroid WGS84 i powierzchnia w km² z PostGIS.
    - `findUnitsInRadius(String tercCode, double radiusKm)` — PostGIS `ST_DWithin` z twardymi limitami bezpieczeństwa (`max 100.0 km`, `LIMIT 50`).
    - `findAdjacentUnits(String tercCode)` — PostGIS `ST_Touches` / `ST_Intersects` dla sąsiadów tego samego szczebla.
  - Nowe repozytorium zapytań przestrzennych `TercSpatialRepository`.
- **🛡️ Orkiestracja AI, FinOps Fast-Path i Guardrails (`SpatialAiOrchestrator`)**:
  - Publiczny endpoint `POST /api/ai/query` (`SpatialAiController`) zwracający odpowiedź wraz z metadanymi `usedTools`, `fastPath`, `latencyMs`.
  - Rygorystyczny `SYSTEM_PROMPT` zabraniający zgadywania kodów TERC z pamięci i wymuszający odmowę dla pytań spoza domeny geograficzno-administracyjnej.
  - **FinOps Fast-Path**: dla samodzielnego 7-cyfrowego kodu TERC (`^\d{7}$`) całkowite ominięcie LLM i bezpośredni odczyt z `getUnitDetails` (`fastPath = true`).
  - **Guardrail wejścia (`PromptInputGuardrail`)**: odrzuca puste zapytania, zapytania `> 500` znaków oraz próby prompt injection / jailbreak / eksfiltracji promptu (PL/EN, `400 Bad Request`).
  - **Guardrail wyjścia Zero-Hallucination (`TercOutputGuardrail` + per-request `AuditingToolCallback`)**: weryfikuje wszystkie 7-cyfrowe kody z odpowiedzi LLM względem kodów zwróconych przez narzędzia w ramach danego żądania; blokuje halucynacje bezpiecznym komunikatem i loguje incydent (`ERROR`).
- **📊 Zestaw ewaluacyjny AI (Eval) i dokumentacja architektoniczna (ADR + C4)**:
  - Zbiór 16 przypadków testowych `src/test/resources/eval/teryt-eval-dataset.json` (4 kategorie: `TYPOS`, `SPATIAL_MULTI_STEP`, `OUT_OF_DOMAIN`, `PROMPT_INJECTION`).
  - Runner JUnit 5 `SpatialAiEvalTestIT` (`@Tag("ai-eval")`) z obsługą profili `local`/`cloud`, metrykami `avg`/`p95` i raportem Markdown w konsoli.
  - Dokumentacja architektoniczna w `docs/adr/` (`001-tool-calling-vs-text-to-sql.md`, `002-pgvector-alongside-postgis.md`, `003-zero-hallucination-guardrails.md`) oraz diagram C4 (Container) w `README.md`.

### Zmieniono / Changed
- Podbicie wersji projektu w `pom.xml` z `1.3.0` do `1.4.0`.
- Wykluczenie tagów `ai-smoke,ai-eval` z domyślnego przebiegu `maven-surefire-plugin`.
- Rozszerzenie `WebSecurityConfig` o publiczny dostęp `POST /api/ai/query` przy zachowaniu ochrony `/api/admin/**` rolą `ADMIN`.
- Rozszerzenie `AppExceptionHandler` o obsługę `PromptGuardrailException` (`400 Bad Request`) i `ReindexInProgressException` (`409 Conflict`).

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
