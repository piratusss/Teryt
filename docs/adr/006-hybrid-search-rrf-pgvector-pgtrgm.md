# ADR-006: Hybrid Search z Reciprocal Rank Fusion (RRF) łączący `pgvector` i `pg_trgm` w PostgreSQL

- **Status:** Zaakceptowano
- **Data:** 2026-12-08
- **Zakres:** Wyszukiwanie jednostek TERC w warstwie AI i MCP (`TercEmbeddingRepository.findTopKHybrid`, `TercHybridMatch`, `TercSpatialTools.searchTercSemantic`)

---

## Context (Kontekst)

W wersji `1.4.0` narzędzie `TercSpatialTools.searchTercSemantic(query)` korzystało wyłącznie z wyszukiwania wektorowego (`TercEmbeddingRepository.findTopKSimilar`) na tabeli `terc_embeddings` z indeksem HNSW (`pgvector`, model `bge-m3`, patrz [ADR-002](002-pgvector-alongside-postgis.md)). Praktyczne testy zapytań nad polskim rejestrem **TERC** ujawniły jednak komplementarne ograniczenia obu podejść wyszukiwania:

1. **Ograniczenia czystego wyszukiwania wektorowego (`pgvector`):**
   - Przy dokładnych, krótkich lub rzadkich nazwach miejscowości i gmin (np. *„Żołynia”*, *„Mściwojów”*, nazwy wpisane bez polskich znaków diakrytycznych jak *„Zolynia”*) gęste embeddingi mogą plasować właściwą jednostkę niżej niż semantycznie dominujące większe ośrodki lub jednostki o bogatszym kontekście w korpusie treningowym modelu.
   - W przypadku zapytań leksykalnie jednoznacznych użytkownik oczekuje deterministycznego awansu dokładnego dopasowania na pierwszą pozycję.
2. **Ograniczenia czystego wyszukiwania trigramowego (`pg_trgm` + `immutable_unaccent`):**
   - Indeksy GIN trigramowe (wdrożone w migracji [`V202611291400__Add_trgm_unaccent_and_spatial_indexes.sql`](../../src/main/resources/db/migration/V202611291400__Add_trgm_unaccent_and_spatial_indexes.sql)) doskonale dopasowują fragmenty nazw i brak diakrytyków, ale zawodzą przy zapytaniach opisowych (np. *„stolica Polski”*, *„gmina górska w dolnośląskim”*), złożonych frazach zawierających typ jednostki i województwo oraz przy cięższych literówkach przekraczających próg podobieństwa trigramowego (`%`).
3. **Wymóg zachowania modelu temporalnego TERC (SCD Type 2):**
   - Tabela `terc` przechowuje historię zmian administracyjnych (np. powiat `0206` przemianowany z *„jeleniogórski”* z `year_to = 2020` na aktywny *„karkonoski”* z `year_to IS NULL`). Ścieżka leksykalna nie może zwracać historycznych, nieaktywnych jednostek.

Celem było znaczące podniesienie trafności (`recall` i `precision`) bez wprowadzania zewnętrznego silnika wyszukiwania pełnotekstowego (np. Elasticsearch / OpenSearch).

---

## Decision (Decyzja)

Wdrożyliśmy **Hybrid Search z fuzją rankingów Reciprocal Rank Fusion (RRF)** wykonywany w całości w **jednym natywnym zapytaniu SQL** w PostgreSQL 16, łączącym istniejące indeksy **HNSW (`pgvector`)** oraz **GIN (`pg_trgm` + `immutable_unaccent`)**:

1. **Nowa metoda repozytorium [`TercEmbeddingRepository.findTopKHybrid`](../../src/main/java/pl/apiraszewski/app/teryt/terc/domain/model/repository/TercEmbeddingRepository.java) i rekord [`TercHybridMatch`](../../src/main/java/pl/apiraszewski/app/teryt/terc/domain/model/TercHybridMatch.java):**
   - Zapytanie `FIND_TOP_K_HYBRID_SQL` składa się z czterech spójnych CTE:
     - **`latest_year`** — wyznacza najnowszy zaimportowany rocznik z tabeli `terc_year` (`COALESCE(MAX(year), EXTRACT(YEAR FROM CURRENT_DATE)::smallint)`).
     - **`semantic_search`** — pobiera `TOP 20` (`DEFAULT_HYBRID_CANDIDATE_LIMIT = 20`) kandydatów z `terc_embeddings` posortowanych rosnąco po odległości kosinusowej (`te.embedding <=> CAST(:embedding AS vector) ASC`, z użyciem indeksu HNSW `vector_cosine_ops`) i nadaje im pozycję `rank` (`ROW_NUMBER()`). Zapytanie działa z `hnsw.ef_search = 200` *(zmienione po 1.5.0)*, bo przy domyślnych 40 indeks gubił najlepsze trafienie w 3–6,5% zapytań na wektorach `bge-m3`.
     - **`lexical_search`** — pobiera `TOP 20` aktywnych jednostek z `terc` (z filtrem temporalnym `t.year_from <= ly.year AND (t.year_to IS NULL OR t.year_to >= ly.year)`), spełniających warunek trigramowy `immutable_unaccent(lower(t.name)) % immutable_unaccent(lower(:query))` (indeks GIN `idx_terc_name_unaccent_trgm`), sortując po `similarity(...) DESC`, `exact_match DESC`, `TRIM(t.code) ASC` i nadając im pozycję `rank`.
     - **`rrf_combined`** — łączy oba zbiory operacją `FULL OUTER JOIN` po `terc_code` i oblicza wynik **Reciprocal Rank Fusion** ze standardową stałą wygładzającą **`k = 60`** (`DEFAULT_RRF_K = 60`):
       $$\text{RRF}(d) = \frac{1}{60 + r_{\text{semantic}}(d)} + \frac{1}{60 + r_{\text{lexical}}(d)}$$
       (z wartością `0.0`, jeśli kandydat nie pojawił się w danej gałęzi).
   - Następnie zapytanie dociąga brakujące metadane (nazwę, typ i nazwę województwa przez `LEFT JOIN LATERAL` z poszanowaniem `latest_year`), sortuje malejąco po `rrf_score` (z deterministycznymi kryteriami rozstrzygania remisów: `GREATEST(semantic_similarity, lexical_similarity)`, `lexical_similarity`, `semantic_similarity`, `terc_code ASC`) i zwraca domyślnie **`TOP 5`** (`DEFAULT_HYBRID_LIMIT = 5`).

2. **Przezroczysta integracja w [`TercSpatialTools.searchTercSemantic`](../../src/main/java/pl/apiraszewski/app/teryt/ai/tool/TercSpatialTools.java):**
   - Narzędzie `@Tool` wywołuje `tercEmbeddingRepository.findTopKHybrid(trimmedQuery, queryEmbedding, SEMANTIC_TOP_K)` i mapuje wynik na dotychczasowy lekki kontrakt `TercSemanticCandidate(tercCode, name, type, voivodeship, score)` (gdzie `score` to zaokrąglony do 6 miejsc `rrfScore`).
   - Zaktualizowano opis adnotacji `@Tool`, aby zarówno wewnętrzny LLM, jak i zewnętrzni agenci MCP wiedzieli, że narzędzie korzysta z wyszukiwania hybrydowego RRF.
   - Metoda `findTopKSimilar` pozostała w repozytorium do celów diagnostycznych i testów porównawczych.

---

## Consequences (Konsekwencje)

### Pozytywne
- **Wyższa trafność dla obu klas zapytań:** Rzadkie nazwy i zapytania bez polskich znaków (np. *„Zolynia”* → `1810072`, *„Żołynia”*) trafiają na szczyt rankingu dzięki ścieżce `pg_trgm`, natomiast zapytania opisowe i z literówkami nadal są znajdowane przez `pgvector`. Jednostki dopasowane jednocześnie semantycznie i leksykalnie naturalnie otrzymują najwyższy wynik RRF.
- **Brak nowej infrastruktury i niskie TCO:** Cały mechanizm wykorzystuje wyłącznie istniejące rozszerzenia i indeksy w jednym kontenerze PostgreSQL 16 (`HNSW` + `GIN`), bez Elasticsearch/OpenSearch i bez dodatkowych migracji schematu.
- **Niezależność od skali miar podobieństwa:** Ponieważ RRF łączy wyłącznie pozycje rankingowe (`rank`), nie wymaga ręcznego strojenia wag ani kalibracji między podobieństwem kosinusowym (`[-1, 1]`) a podobieństwem trigramowym (`[0, 1]`).
- **Pełna poprawność temporalna (SCD Type 2):** Filtr `latest_year` w CTE `lexical_search` i `LEFT JOIN LATERAL` gwarantuje, że nieaktywne historyczne nazwy jednostek nie przedostają się do wyników (weryfikowane w [`TercEmbeddingRepositoryTestIT`](../../src/test/java/pl/apiraszewski/app/teryt/terc/domain/model/repository/TercEmbeddingRepositoryTestIT.java)).
- **Wsteczna kompatybilność API narzędzi:** Zarówno `SpatialAiOrchestrator`, jak i klienci MCP korzystają z niezmienionego schematu wyjściowego `TercSemanticCandidate`.

### Negatywne i kompromisy (Trade-offs)
- **Złożoność natywnego zapytania SQL:** Wielowarstwowe CTE z `FULL OUTER JOIN` i `LEFT JOIN LATERAL` jest trudniejsze w utrzymaniu niż proste zapytanie jednokryterialne — wymaga utrzymania precyzyjnych testów integracyjnych w `TercEmbeddingRepositoryTestIT` i `TercSpatialToolsTestIT`.
- **Zmiana interpretacji liczbowej pola `score`:** Wartość `rrfScore` mieści się w wąskim przedziale (dla `k = 60` maksymalnie ok. `2 / 61 ≈ 0.032787`) i nie jest już wprost podobieństwem kosinusowym w skali `0..1`. Wymaga to traktowania `score` wyłącznie jako rankingu relatywnego („im wyższy, tym lepsze dopasowanie”).
- **Koszt embeddingu przy każdym zapytaniu:** Nawet dla dokładnych nazw gałąź semantyczna wywołuje `EmbeddingModel.embed(...)`, co narzuca niewielki stały koszt wygenerowania wektora zapytania (częściowo niwelowany przez FinOps Query Cache dla powtarzalnych pytań w `/api/ai/query`).
- **Zależność od progu `pg_trgm` (`%`):** Operator `%` korzysta z domyślnego progu `pg_trgm.similarity_threshold` PostgreSQL (`0.3`). Dla bardzo krótkich lub mocno zniekształconych fraz gałąź leksykalna może zwrócić 0 kandydatów — w takim przypadku zapytanie płynnie degraduje się do czystego rankingu wektorowego `pgvector`.
