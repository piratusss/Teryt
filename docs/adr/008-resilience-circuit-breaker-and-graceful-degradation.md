# ADR-008: Odporność warstwy AI — Resilience4j Circuit Breaker, Timeout i Graceful Degradation

- **Status:** Zaakceptowano
- **Data:** 2026-12-08
- **Zakres:** Ochrona wywołań LLM w `SpatialAiOrchestrator`, konfiguracja `AiResilienceConfig` / `AiResilienceProperties`, obsługa `AiServiceUnavailableException` (`HTTP 503`) w `AppExceptionHandler`

---

## Context (Kontekst)

Warstwa Spatial AI (`POST /api/ai/query`) komunikuje się z zewnętrznym dostawcą LLM w profilu `cloud` (domyślnie Google AI Studio / API kompatybilne z OpenAI) lub z lokalnym serwerem Ollama w profilu `local`. Usługi generatywne cechują się znacznie wyższą zawodnością i zmiennością latencji niż lokalna baza PostgreSQL/PostGIS:

1. **Ryzyko wyczerpania wątków i kaskadowych błędów:** Podczas awarii API dostawcy chmurowego, limitów 429/5xx po stronie upstreamu lub zawieszenia połączenia sieciowego powtarzające się wywołania `ChatClient` mogą blokować wątki serwera HTTP na dziesiątki sekund, degradując pozostałe endpointy TERYT (`/v1/terc/**`, `/v1/border/**`, `/v1/verify-address/**`).
2. **Brak kontrolowanej degradacji i nieczytelne błędy HTTP 500:** Bez dedykowanego mechanizmu bezpiecznika i wyjątku domenowego awaria dostawcy AI kończyła się ogólnym błędem `500 Internal Server Error` z ryzykiem przepełnienia logów oraz bez jasnej informacji dla użytkownika, że może skorzystać z deterministycznego wyszukiwania po 7-cyfrowym kodzie TERC.
3. **Niezależność ścieżek deterministycznych od dostępności LLM:** Zarówno FinOps Query Cache (`aiQuery` w Caffeine), jak i FinOps Fast-Path (bezpośrednie zapytanie `getUnitDetails` w PostGIS dla samodzielnego 7-cyfrowego kodu TERC) w ogóle nie wymagają działania modelu LLM — awaria dostawcy AI nie powinna blokować tych dwóch ścieżek.
4. **Potrzeba opcjonalnego fallbacku hybrydowego:** W środowiskach chmurowych z dostępnym lokalnym węzłem Ollama warto umożliwić automatyczne przełączenie na model lokalny przy otwartym bezpieczniku lub błędzie chmury, bez naruszania reguł bezpieczeństwa Zero-Hallucination.

---

## Decision (Decyzja)

Wdrożyliśmy wielowarstwowy mechanizm odporności oparty o **Resilience4j `2.3.0`** (`resilience4j-circuitbreaker`, `resilience4j-timelimiter`, `resilience4j-micrometer`) skonfigurowany w [`AiResilienceConfig`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/AiResilienceConfig.java) i [`AiResilienceProperties`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/AiResilienceProperties.java) oraz zintegrowany ze [`SpatialAiOrchestrator`](../../src/main/java/pl/apiraszewski/app/teryt/ai/domain/service/SpatialAiOrchestrator.java):

1. **Circuit Breaker (`spatialAiLlm`) i TimeLimiter na Virtual Threads (Java 25):**
   - Bezpiecznik typu `COUNT_BASED` (`ai.resilience.circuit-breaker.*`): okno przesuwne `10` wywołań (`sliding-window-size`), próg aktywacji po minimum `5` wywołaniach (`minimum-number-of-calls`), próg awarii `50%` (`failure-rate-threshold`), stan `OPEN` przez `30s` (`wait-duration-in-open-state`), `3` wywołania próbne w `HALF_OPEN` oraz automatyczne przejście `OPEN -> HALF_OPEN`.
   - Twardy limit czasu `TimeLimiter` (`ai.resilience.timeout.duration=45s`, `cancel-running-future=true`) wykonywany na dedykowanym egzekutorze **Virtual Threads** (`Executors.newVirtualThreadPerTaskExecutor()`, bean `spatialAiLlmExecutor`), dzięki czemu zablokowane żądania I/O nie zajmują wątków platformowych puli Tomcat.
   - Metryki stanu bezpiecznika i limitera czasu są automatycznie rejestrowane w Micrometer/Prometheus (`TaggedCircuitBreakerMetrics`, `TaggedTimeLimiterMetrics`).

2. **Pełna dostępność FinOps Query Cache i Fast-Path przy otwartym bezpieczniku (`OPEN`):**
   - W `SpatialAiOrchestrator.query(...)` kolejność potoku pozostaje ściśle zachowana:
     1. `PromptInputGuardrail` (walidacja wejścia),
     2. **FinOps Query Cache (`aiQuery`)** — trafienie zwraca natychmiast HTTP `200 OK` (`cached = true`), nawet gdy `spatialAiLlm` jest w stanie `OPEN`,
     3. **FinOps Fast-Path (`^\d{7}$`)** — bezpośrednie wywołanie `TercSpatialTools.getUnitDetails` na PostGIS zwraca HTTP `200 OK` (`fastPath = true`), niezależnie od stanu bezpiecznika LLM,
     4. dopiero zapytania wymagające generacji LLM przechodzą przez `circuitBreaker` + `timeLimiter`.

3. **Opcjonalny hybrydowy fallback do lokalnej instancji Ollama (`fallbackChatModel`):**
   - Domyślnie wyłączony (`ai.resilience.ollama-fallback-enabled=false`); po włączeniu (`AI_RESILIENCE_OLLAMA_FALLBACK_ENABLED=true`, `ai.resilience.fallback-enabled=true`) `AiResilienceConfig` rejestruje dodatkowy bean `ChatModel` o nazwie `fallbackChatModel` z flagą **`defaultCandidate = false`** (aby nie zakłócać jednoznacznego wstrzykiwania głównego `ChatModel` przez autokonfigurację Spring AI).
   - Przy błędzie głównego dostawcy lub odrzuceniu wywołania przez otwarty bezpiecznik (`CallNotPermittedException`), orkiestrator kieruje zapytanie do `fallbackChatClient` (z tym samym `SYSTEM_PROMPT`, świeżym `AuditingToolCallback`, `TimeLimiter` oraz pełną weryfikacją `TercOutputGuardrail`).
   - Odpowiedź z fallbacku otrzymuje flagę **`degraded = true`** w `SpatialAiQueryResult` / `SpatialAiQueryResponse` i **nie jest zapisywana w cache `aiQuery`**, aby nie utrwalać odpowiedzi z modelu zapasowego po powrocie głównego dostawcy.

4. **Kontrolowany błąd HTTP `503 Service Unavailable` (`AiServiceUnavailableException`):**
   - Gdy brak aktywnego fallbacku lub fallback również zawiedzie, orkiestrator zapisuje metrykę błędu (`teryt_ai_requests_total{outcome="error", path="llm"}`) i rzuca [`AiServiceUnavailableException`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/exception/AiServiceUnavailableException.java).
   - [`AppExceptionHandler`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/exception/AppExceptionHandler.java) mapuje wyjątek centralnie na **HTTP `503 Service Unavailable`** ze standardowym `ErrorResponse` i bezpiecznym komunikatem dla użytkownika (bez stack trace'ów, URL-i czy kluczy API), informującym również o możliwości podania 7-cyfrowego kodu TERC bezpośrednio. Kontrakt OpenAPI w `SpatialAiController` został uzupełniony o status `503`.

---

## Consequences (Konsekwencje)

### Pozytywne
- **Izolacja awarii (Fault Isolation) i ochrona rdzenia TERYT:** Otwarty bezpiecznik natychmiast odrzuca kolejne żądania LLM (`fail-fast`), chroniąc aplikację przed wyczerpaniem puli połączeń i utrzymując pełną sprawność rejestrów TERC/SIMC/ULIC/Border.
- **Ciągłość działania kluczowych ścieżek AI podczas awarii LLM:** Użytkownicy zadający powtarzalne pytania (obsłużone przez `aiQuery`) oraz zapytania o konkretne 7-cyfrowe kody TERC (Fast-Path) nadal otrzymują natychmiastowe, zweryfikowane odpowiedzi z PostGIS.
- **Bezpieczny kontrakt API (`503`) i pełna transparentność degradacji (`degraded`):** Klienci REST (w tym aplikacje front-endowe i proxy) mogą jednoznacznie rozróżnić przejściową niedostępność dostawcy AI (`503`) od błędów walidacji (`400`), przekroczenia limitu (`429`) i błędów serwera (`500`), a przy aktywnym fallbacku widzą flagę `degraded: true`.
- **Zachowanie gwarancji Zero-Hallucination również w trybie awaryjnym:** Ścieżka `fallbackChatModel` przechodzi dokładnie przez te same narzędzia `@Tool`, audyt wywołań i `TercOutputGuardrail` co ścieżka główna.
- **Natywna obserwowalność stanu bezpiecznika:** Metryki `resilience4j_circuitbreaker_*` oraz `resilience4j_timelimiter_*` są widoczne w `/actuator/prometheus` obok metryk z [ADR-007](007-llmops-observability-prometheus-grafana.md).

### Negatywne i kompromisy (Trade-offs)
- **Stan bezpiecznika lokalny w pamięci instancji:** W przypadku wdrożenia wieloinstancyjnego każda replika aplikacji utrzymuje własny stan `CircuitBreaker` (brak rozproszonej synchronizacji stanu przez Redis), co jest akceptowalnym uproszczeniem operacyjnym dla bezstanowego serwisu.
- **Dodatkowa złożoność testowa i konfiguracyjna:** Konieczność utrzymywania spójnych właściwości `ai.resilience.*`, beanów `CircuitBreaker`/`TimeLimiter` i testów przejść stanów (`CLOSED -> OPEN -> HALF_OPEN -> CLOSED`, timeout, fallback) w `AiResilienceConfigTest`, `SpatialAiOrchestratorTest` i `SpatialAiControllerTestIT`.
- **Wyższa latencja w najgorszym scenariuszu z włączonym fallbackiem:** Jeśli główne wywołanie LLM przekroczy `45s` timeoutu przed otwarciem bezpiecznika, a następnie zostanie uruchomiony lokalny fallback Ollama, łączny czas pojedynczego żądania przed przejściem bezpiecznika w stan `OPEN` może wynieść do `2 × timeout`. Po otwarciu bezpiecznika przełączenie na fallback jest już natychmiastowe.
- **Brak cache'owania odpowiedzi zdegradowanych:** Świadomie rezygnujemy z buforowania odpowiedzi z `fallbackChatModel` w `aiQuery`, co może zwiększyć obciążenie lokalnej Ollamy w trakcie długotrwałej awarii chmury, ale gwarantuje szybki powrót do jakości głównego modelu natychmiast po zamknięciu bezpiecznika.
