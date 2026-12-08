# ADR-001: Deterministyczne Tool Calling (`@Tool`) na PostGIS zamiast Text-to-SQL

- **Status:** Zaakceptowano
- **Data:** 2026-12-08
- **Zakres:** Warstwa AI / integracja LLM z bazą danych TERC i PostGIS (`TercSpatialTools`, `TercSpatialRepository`)

---

## Context (Kontekst)

Projekt **Teryt** udostępnia warstwę zapytań w języku naturalnym (`POST /api/ai/query`) nad urzędowym rejestrem podziału terytorialnego Polski (**TERC**) oraz geometriami granic administracyjnych (**PostGIS**). Architektura bazy danych ma kilka istotnych cech domenowych i wydajnościowych:

1. **Model temporalny (SCD Type 2):** Tabela `terc` nie przechowuje unikalnych kodów — ten sam kod TERC może mieć wiele wersji historycznych z przedziałami ważności `(year_from, year_to)` i kluczem głównym `UUID`.
2. **Niejednorodna reprezentacja kodów i geometrii:** Kody TERC w tabeli `terc` i `border` są przechowywane jako `CHAR(7)` dopełnione spacjami po prawej stronie (np. `'14     '` dla województwa, `'1465   '` dla powiatu, `'1465011'` dla gminy). Miasta na prawach powiatu (np. Warszawa `1465`) posiadają geometrię granic przypisaną pod 7-cyfrowym kodem gminy (`1465011`), a dzielnice/delegatury nie mają osobnych poligonów w `border`.
3. **Złożoność i koszt zapytań przestrzennych PostGIS:** Poprawne obliczenie odległości w kilometrach (`ST_DWithin` na typie `geography`), powierzchni (`ST_Area`), sąsiedztwa (`ST_Touches` / `ST_Intersects`) oraz centroidów (`ST_PointOnSurface` / `ST_Centroid`) wymaga precyzyjnych rzutowań układów współrzędnych (EPSG:4326) i wykorzystania indeksów GiST (`idx_border_geom_gist`).
4. **Ograniczenia okna kontekstowego i ryzyko bezpieczeństwa:** Lokalne modele LLM (np. `qwen3.5:9b`, `num-ctx: 8192`) oraz modele chmurowe narażone na generowanie surowego SQL (**Text-to-SQL**) stwarzają ryzyko:
   - generowania błędnych złączeń temporalnych lub pomijania filtrów rocznika,
   - przeciążenia bazy danych (DoS CPU/I/O) przez zapytania przestrzenne bez limitów (`LIMIT`) lub na dużych promieniach,
   - zwrócenia surowych geometrii WKB/GeoJSON (pojedynczy poligon potrafi ważyć kilka MB), co natychmiast przepełnia kontekst modelu,
   - podatności na SQL Injection / nieautoryzowane operacje przy manipulacji promptem.

---

## Decision (Decyzja)

Odrzuciliśmy podejście **Text-to-SQL** na rzecz zamkniętego, silnie typowanego i deterministycznego zestawu narzędzi Spring AI `@Tool` w komponencie [`TercSpatialTools`](../../src/main/java/pl/apiraszewski/app/teryt/ai/tool/TercSpatialTools.java):

1. **`searchTercSemantic(String query)`** — wyszukiwanie semantyczne w `pgvector` (`terc_embeddings`) zwracające maksymalnie `TOP 5` kandydatów (`TercSemanticCandidate`).
2. **`getUnitDetails(String tercCode)`** — pobranie oficjalnych atrybutów jednostki oraz wyliczonych przez PostGIS współrzędnych centroidu i powierzchni w km² (`TercUnitDetailsDto`).
3. **`findUnitsInRadius(String tercCode, double radiusKm)`** — zapytanie PostGIS `ST_DWithin` zwracające jednostki tego samego szczebla (`TercUnitsInRadiusDto`).
4. **`findAdjacentUnits(String tercCode)`** — zapytanie PostGIS `ST_Touches` / `ST_Intersects` zwracające bezpośrednich sąsiadów tego samego szczebla (`TercAdjacentUnitsDto`).

Dodatkowo narzucono twarde zasady inżynieryjne:
- **Twarde limity bezpieczeństwa po stronie kodu i SQL:** `radiusKm ∈ (0, 100.0]`, `LIMIT 50` dla zapytań przestrzennych, `TOP 5` dla wyszukiwania semantycznego, maksymalna długość zapytania `500` znaków.
- **Lekkie kontrakty DTO:** żadne narzędzie nie zwraca surowych geometrii WKB ani GeoJSON — kontekst LLM pozostaje przewidywalny i oszczędny tokenowo.
- **Sparametryzowane zapytania natywne:** cała logika temporalna (`resolveLatestYear`), obsługa miast na prawach powiatu i indeksów GiST pozostaje hermetycznie zamknięta w [`TercSpatialRepository`](../../src/main/java/pl/apiraszewski/app/teryt/border/domain/model/repository/TercSpatialRepository.java).

---

## Consequences (Konsekwencje)

### Pozytywne
- **Determinizm i poprawność domenowa:** Zapytania do PostGIS i modelu SCD Type 2 są zawsze identyczne, zweryfikowane testami integracyjnymi (`TercSpatialToolsTestIT`) i korzystają z indeksów GiST/HNSW.
- **Bezpieczeństwo (Security by Design):** LLM nie ma bezpośredniego dostępu do interpretera SQL ani schematu bazy danych — eliminuje to całą klasę ataków SQL Injection oraz kosztownych zapytań bez limitów.
- **FinOps i stabilność kontekstu:** Brak surowych geometrii w odpowiedziach narzędzi utrzymuje zużycie tokenów pod kontrolą i pozwala na stabilną pracę lokalnych modeli klasy 9B (`qwen3.5:9b`).
- **Łatwa ewolucja schematu bazy:** Refaktoryzacja tabel czy migracje Flyway wymagają aktualizacji wyłącznie warstwy repozytorium, bez przeuczania promptów SQL.

### Negatywne i kompromisy (Trade-offs)
- **Ograniczona elastyczność ad-hoc:** Użytkownik może zadawać pytania wyłącznie w zakresie analitycznym pokrytym przez zestaw narzędzi `@Tool` (oraz ich kombinacje wieloetapowe). Nowy typ analizy (np. agregacja powierzchni całego województwa według typu gminy) wymaga zaprojektowania i wdrożenia kolejnego narzędzia.
- **Wrażliwość na jakość opisów narzędzi:** Skuteczność wyboru narzędzi przez LLM zależy od precyzji opisów `@Tool` i `@ToolParam` w języku polskim, co wymaga ciągłej weryfikacji testami ewaluacyjnymi (`SpatialAiEvalTestIT`).
