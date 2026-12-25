# ADR-004: Ochrona OWASP LLM10 — Rate Limiting per IP (`Bucket4j`) i FinOps Query Cache (`Caffeine`)

- **Status:** Zaakceptowano
- **Data:** 2026-12-08
- **Zakres:** Bezpieczeństwo i FinOps warstwy Spatial AI (`AiRateLimitInterceptor`, `AiRateLimitConfig`, `AiRateLimitProperties`, `RateLimitExceededException`, `AppExceptionHandler`, `CacheConfig`, `SpatialAiOrchestrator`, `TercImportService`)

---

## Context (Kontekst)

Publiczny endpoint zapytań w języku naturalnym **`POST /api/ai/query`** jest udostępniany bez uwierzytelniania (`WebSecurityConfig`), aby umożliwić łatwą integrację aplikacji klienckich oraz działanie interaktywnego demo mapowego (`ai-map.html`). Taka ekspozycja wprowadza dwa istotne wyzwania operacyjne i finansowe:

1. **Ryzyko ataku Denial of Wallet / Unbounded Consumption (OWASP LLM10):**
   - Każde zapytanie przechodzące przez orkiestrator AI może wywołać generowanie embeddingów (`bge-m3`), wieloetapowe wywołania modelu czatu (`qwen3.5:9b` w profilu `local` lub płatne API w profilu `cloud`) oraz zapytania przestrzenne PostGIS.
   - Zautomatyzowany ruch lub złośliwy klient bez ograniczeń częstotliwości mógłby wysycić zasoby CPU/GPU lokalnego serwera Ollama lub wygenerować niekontrolowane koszty tokenów u dostawcy chmurowego.
   - Jednocześnie naiwna implementacja rate limitera w pamięci (np. nieograniczona mapa `ConcurrentHashMap<String, Bucket>`) byłaby podatna na wyczerpanie pamięci JVM (`OutOfMemoryError`) przy ataku z tysiącami losowych lub sfałszowanych adresów IP.
2. **Koszt i opóźnienie powtarzalnych zapytań:**
   - W rzeczywistym ruchu (np. popularne zapytania o duże miasta, testy demonstracyjne, powtórzenia różniące się jedynie wielkością liter lub liczbą spacji) ponowne uruchamianie pełnego potoku LLM + narzędzia `@Tool` marnuje tokeny i zwiększa latencję z pojedynczych milisekund do kilku sekund.
   - Z drugiej strony bezkrytyczne buforowanie wszystkich odpowiedzi groziłoby tzw. *cache poisoning* — utrwaleniem w pamięci podręcznej odpowiedzi zablokowanych przez `TercOutputGuardrail` (halucynacje), pustych odpowiedzi modelu lub błędów walidacji.

---

## Decision (Decyzja)

Wdrożyliśmy dwuwarstwową ochronę **OWASP LLM10 + FinOps** działającą przed właściwym wywołaniem modelu LLM:

### 1. Rate Limiting per IP (`Bucket4j` + ograniczony `Caffeine` cache z TTL)
- Dodano bibliotekę `com.bucket4j:bucket4j_jdk17-core` (`8.23.0`).
- Zaimplementowano interceptor [`AiRateLimitInterceptor`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/ratelimit/AiRateLimitInterceptor.java) rejestrowany przez [`AiRateLimitConfig`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/AiRateLimitConfig.java) **wyłącznie dla ścieżki `/api/ai/query`** (i filtrujący wyłącznie żądania `HTTP POST`, bez wpływu na klasyczne endpointy REST `/v1/**`, `/v2/**`).
- **Wyznaczanie IP klienta:** `HttpServletRequest.getRemoteAddr()`. Nagłówek `X-Forwarded-For` uwzględnia sam Tomcat (`server.forward-headers-strategy: native`) i tylko dla połączeń z adresów w `TRUSTED_PROXIES` (lista CIDR, domyślnie pusta). Czyta go od prawej, więc wpisy dopisane przez klienta nie mają znaczenia. *(Zmienione po 1.5.0: wcześniej limiter ufał pierwszemu wpisowi nagłówka, co pozwalało ominąć limit.)*
- **Ochrona pamięci JVM:** buckety algorytmu *Token Bucket* (`Bandwidth.builder().capacity(burst).refillGreedy(requestsPerMinute, Duration.ofMinutes(1))`) przechowywane są w ograniczonym cache **Caffeine** (`maximumSize` + `expireAfterAccess`).
- **Zewnętrzna konfiguracja** w [`AiRateLimitProperties`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/AiRateLimitProperties.java) (`ai.rate-limit.*` w [`application.yaml`](../../src/main/resources/application.yaml)):
  - `ai.rate-limit.enabled=true`
  - `ai.rate-limit.requests-per-minute=10`
  - `ai.rate-limit.burst=15`
  - `ai.rate-limit.bucket-ttl=15m`
  - `ai.rate-limit.max-buckets=10000`
- **Kontrakt HTTP i centralna obsługa błędów:**
  - Zaakceptowane żądania otrzymują nagłówek `X-Rate-Limit-Remaining`.
  - Przekroczenie limitu rzuca [`RateLimitExceededException`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/exception/RateLimitExceededException.java), który [`AppExceptionHandler`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/exception/AppExceptionHandler.java) mapuje centralnie na **`HTTP 429 Too Many Requests`** z nagłówkiem **`Retry-After`** (ujawnionym również w konfiguracji CORS w `WebSecurityConfig`) oraz standardowym `ErrorResponse(code, message, uuid)`.

### 2. Znormalizowany FinOps Query Cache (`Caffeine` — `aiQuery`)
- W [`CacheConfig`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/CacheConfig.java) zarejestrowano dedykowany cache **`aiQuery`** (`CacheConfig.CACHE_AI_QUERY`):
  - `maximumSize = 1_000` (`AI_QUERY_CACHE_MAX_SIZE`),
  - `expireAfterWrite = 15 min` (`AI_QUERY_CACHE_TTL`),
  - włączone metryki `recordStats()`.
- W [`SpatialAiOrchestrator`](../../src/main/java/pl/apiraszewski/app/teryt/ai/domain/service/SpatialAiOrchestrator.java) po przejściu przez `PromptInputGuardrail` zapytanie jest normalizowane metodą `normalizeCacheKey(...)` (`trim`, redukcja wielokrotnych białych znaków `\s+` do pojedynczej spacji, `toLowerCase(Locale.ROOT)`).
- **Zasada *cache-only-verified*:** do `aiQuery` zapisywane są **wyłącznie** pomyślne i zweryfikowane wyniki (zarówno ze ścieżki LLM, dla których `TercOutputGuardrail.verifyWithOutcome(...)` zwrócił `verified = true`, jak i z pomyślnego fast-path) wraz z `usedTools`, `fastPath` i `referencedTercCodes`. Odpowiedzi odrzucone przez `PromptInputGuardrail`, zablokowane przez `TercOutputGuardrail`, puste odpowiedzi LLM oraz nieznalezione kody w fast-path **nigdy nie trafiają do cache**.
- Trafienie w cache pomija wywołanie LLM i narzędzi `@Tool`, zwracając flagę **`cached = true`** w [`SpatialAiQueryResult`](../../src/main/java/pl/apiraszewski/app/teryt/ai/domain/model/SpatialAiQueryResult.java) i [`SpatialAiQueryResponse`](../../src/main/java/pl/apiraszewski/app/teryt/ai/endpoint/model/SpatialAiQueryResponse.java).
- **Spójność danych:** każdy import lub reimport danych TERC w [`TercImportService`](../../src/main/java/pl/apiraszewski/app/teryt/terc/domain/service/TercImportService.java) automatycznie czyści cache `aiQuery` (`@CacheEvict(value = CacheConfig.CACHE_AI_QUERY, allEntries = true)`).

---

## Consequences (Konsekwencje)

### Pozytywne
- **Skuteczna ochrona FinOps (OWASP LLM10):** Pojedynczy klient nie może przeciążyć lokalnego modelu Ollama ani wygenerować niekontrolowanego rachunku za tokeny w trybie `cloud`.
- **Odporność na wyciek pamięci (Memory Safety):** Połączenie `maximumSize` i `expireAfterAccess` w Caffeine gwarantuje stały, ograniczony narzut pamięciowy nawet przy ataku z losowymi adresami IP.
- **Drastyczna redukcja kosztów i opóźnień:** Powtarzalne zapytania (w tym warianty wielkości liter i białych znaków) obsługiwane są w czasie < 1 ms bez zużycia tokenów LLM i zapytań SQL.
- **Brak ryzyka *cache poisoning*:** Polityka zapisu wyłącznie zweryfikowanych odpowiedzi (`verified = true`) chroni przed serwowaniem zbuforowanych halucynacji lub chwilowych błędów modelu.
- **Przewidywalny kontrakt dla klientów i UI:** Nagłówki `Retry-After` i `X-Rate-Limit-Remaining` oraz pole `cached` pozwalają klientom (w tym `ai-map.html`) na precyzyjną obsługę limitów i diagnostykę FinOps.
- **Niskie TCO:** Brak dodatkowych komponentów infrastrukturalnych dla wdrożenia jednowęzłowego (wszystko działa na istniejącym Caffeine + Bucket4j).

### Negatywne i kompromisy (Trade-offs)
- **Lokalny stan *in-memory* przy skalowaniu horyzontalnym:** Zarówno buckety `AiRateLimitInterceptor`, jak i cache `aiQuery` żyją w pamięci pojedynczej instancji JVM. W środowisku wielowęzłowym (wiele replik za load balancerem) efektywny limit ruchu rośnie proporcjonalnie do liczby instancji, a współczynnik trafień cache spada. **Ścieżka migracji:** przełączenie Bucket4j na rozproszony backend `bucket4j-redis` (`ProxyManager` w Redis) oraz zamiana `CaffeineCacheManager` na `RedisCacheManager` (lub delegacja rate limitingu do bramy API / Ingress).
- **Dopasowanie dokładne po znormalizowanym tekście (brak *semantic cache*):** Parafrazy tego samego pytania (np. *„sąsiedzi Warszawy”* vs *„z czym graniczy Warszawa”*) tworzą osobne wpisy cache. Jest to świadomy kompromis eliminujący ryzyko zwrócenia odpowiedzi na inne, jedynie zbliżone semantycznie pytanie.
- **Zaufanie do nagłówka `X-Forwarded-For`:** Za reverse proxy / load balancerem trzeba ustawić `TRUSTED_PROXIES` na jego adresy. Bez tego wszyscy klienci mają wspólny limit (adres proxy), a `X-Forwarded-Proto` i `X-Forwarded-Host` są pomijane. Zbyt szeroka lista przywraca możliwość ominięcia limitu. Strategia `native` nie obsługuje nagłówków `Forwarded` i `X-Forwarded-Prefix`.
