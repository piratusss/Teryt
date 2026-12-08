# ADR-002: Wykorzystanie `pgvector` obok PostGIS w istniejącym PostgreSQL zamiast osobnej bazy wektorowej

- **Status:** Zaakceptowano
- **Data:** 2026-12-08
- **Zakres:** Przechowywanie i indeksowanie wektorów semantycznych TERC (`V202612071420__Create_terc_embeddings.sql`, `TercEmbeddingIndexer`, `TercEmbeddingRepository`)

---

## Context (Kontekst)

Aby obsłużyć zapytania użytkowników zawierające literówki, odmianę przez przypadki, brak polskich znaków diakrytycznych lub nazwy potoczne (np. *„Wraszawa”*, *„Zakopnae”*, *„Sopt w Trójmieście”*), system wymaga warstwy wyszukiwania semantycznego opartej o gęste wektory (embeddings) generowane przez wielojęzyczny model **`bge-m3`** (1024 wymiary).

Projekt już wykorzystuje **PostgreSQL 16** z rozszerzeniem **PostGIS** jako główne źródło prawdy dla tabel `terc`, `simc`, `ulic` i `border`, zarządzane przez migracje **Flyway** i konteneryzowane w `db/Dockerfile` oraz Testcontainers.

Rozważano dwa główne warianty architektoniczne:
1. **Dedykowana baza wektorowa** (np. Qdrant, Milvus, Weaviate, Pinecone) jako osobna usługa obok PostgreSQL.
2. **Rozszerzenie `pgvector` kolokowane w istniejącym PostgreSQL 16** obok PostGIS.

Kluczowy kontekst skali: rejestr TERC zawiera ok. **4 000** aktywnych jednostek terytorialnych (województwa, powiaty, gminy, dzielnice). Przy wektorach `float32[1024]` cały indeks zajmuje pojedyncze dziesiątki megabajtów pamięci RAM.

---

## Decision (Decyzja)

Zdecydowaliśmy się uruchomić rozszerzenie **`pgvector`** bezpośrednio w istniejącym klastrze **PostgreSQL 16 (Debian)** obok **PostGIS** (`db/Dockerfile`: obraz bazowy `postgis/postgis:16-3.7` + pakiet `postgresql-16-pgvector`).

Kluczowe elementy implementacji:
- **Migracja Flyway** [`V202612071420__Create_terc_embeddings.sql`](../../src/main/resources/db/migration/V202612071420__Create_terc_embeddings.sql):
  - aktywuje rozszerzenie `CREATE EXTENSION IF NOT EXISTS vector`,
  - tworzy tabelę `terc_embeddings` z kolumną `embedding vector(1024)`, unikalnym kluczem logicznym `terc_code CHAR(7)` (`uq_terc_embeddings_terc_code`) oraz kluczem obcym `terc_id UUID REFERENCES terc(id) ON DELETE CASCADE`,
  - zakłada indeks przybliżonego wyszukiwania sąsiadów **HNSW** dla podobieństwa kosinusowego: `USING hnsw (embedding vector_cosine_ops)`.
- **Idempotentne indeksowanie wsadowe** w [`TercEmbeddingIndexer`](../../src/main/java/pl/apiraszewski/app/teryt/terc/domain/service/TercEmbeddingIndexer.java): generuje bogaty opis tekstowy jednostki (typ, nazwa, powiat, województwo, kod TERC), wektoryzuje paczkami po 200 rekordów i zapisuje operacją `INSERT ... ON CONFLICT (terc_code) DO UPDATE`.
- **Natywne złączenia relacyjno-wektorowe** w [`TercEmbeddingRepository`](../../src/main/java/pl/apiraszewski/app/teryt/terc/domain/model/repository/TercEmbeddingRepository.java): `findTopKSimilar(float[] embedding, int limit)` wylicza cosine similarity (`1 - (embedding <=> ?::vector)`) i w tym samym zapytaniu SQL dociąga aktualne metadane jednostki (nazwa, typ, województwo) z tabeli `terc`.

---

## Consequences (Konsekwencje)

### Pozytywne
- **Brak narzutu infrastrukturalnego i dual-write:** Eliminuje konieczność utrzymywania, monitorowania, backupowania i zabezpieczania kolejnego systemu bazodanowego oraz budowania potoków synchronizacji (CDC / outbox) między PostgreSQL a bazą wektorową.
- **Spójność referencyjna i transakcyjna:** Klucz obcy `terc_id -> terc(id) ON DELETE CASCADE` oraz wspólna transakcja dla zapytań SQL gwarantują, że wyszukiwanie wektorowe zawsze zwraca spójne, aktualne metadane z rejestru TERC.
- **Optymalizacja kosztów (FinOps) i wydajność przy bieżącej skali:** Indeks HNSW dla ~4 tys. wektorów mieści się w całości w `shared_buffers` PostgreSQL, zapewniając czasy odpowiedzi na poziomie pojedynczych milisekund bez dodatkowych skoków sieciowych.
- **Uproszczony cykl CI/CD i testy integracyjne:** Wszystkie testy integracyjne (`TercEmbeddingRepositoryTestIT`, `TercSpatialToolsTestIT`, `SpatialAiControllerTestIT`) uruchamiają się na jednym kontenerze Testcontainers budowanym z `db/Dockerfile`.

### Negatywne i kompromisy (Trade-offs)
- **Współdzielenie zasobów z ruchem OLTP/GIS:** Indeks HNSW i obliczenia wektorowe konkurują o pamięć RAM i CPU z operacjami relacyjnymi oraz PostGIS. Dla skali TERC wpływ jest pomijalny, ale przy przyszłym rozszerzeniu wektoryzacji na pełne katalogi SIMC/ULIC/budynków (setki tysięcy lub miliony rekordów) wymagane może być skalowanie pionowe, dedykowana replika tylko do odczytu lub migracja do osobnej bazy wektorowej.
- **Konieczność utrzymania własnego obrazu bazy:** Standardowy obraz `postgis/postgis` nie zawiera `pgvector`, stąd utrzymujemy lekki, kontrolowany [`db/Dockerfile`](../../db/Dockerfile) łączący oba rozszerzenia.
