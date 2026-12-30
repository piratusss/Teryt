# ADR-007: Obserwowalność LLMOps i FinOps oparta o dedykowane metryki Prometheus oraz dashboard Grafana

- **Status:** Zaakceptowano
- **Data:** 2026-12-08
- **Zakres:** Telemetria warstwy Spatial AI (`SpatialAiMetrics`, `SpatialAiOrchestrator`, `PromptInputGuardrail`, `TercOutputGuardrail`, `AiRateLimitInterceptor`, `docs/monitoring/grafana-spatial-ai-dashboard.json`)

---

## Context (Kontekst)

Warstwa Spatial AI w systemie **Teryt** (`POST /api/ai/query`) składa się z wieloetapowego potoku bezpieczeństwa i optymalizacji kosztowej (FinOps): limitowania żądań per IP (`AiRateLimitInterceptor`), walidacji wejścia (`PromptInputGuardrail`), pamięci podręcznej zapytań (`aiQuery`), szybkiej ścieżki dla 7-cyfrowych kodów TERC (`Fast-Path`), deterministycznych narzędzi PostGIS/RRF (`@Tool`) oraz weryfikacji wyjścia Zero-Hallucination (`TercOutputGuardrail`).

Standardowe metryki HTTP Spring Boot Actuator (`http_server_requests_seconds`) oraz generyczne metryki klienta AI okazały się niewystarczające z kilku kluczowych powodów:

1. **Brak widoczności ścieżek FinOps:** Na poziomie samego statusu HTTP `200 OK` nie można odróżnić zapytań obsłużonych w `< 1 ms` przez Query Cache (`cache`) lub bezpośrednio w PostGIS przez Fast-Path (`fast_path`) od kosztownych wywołań modelu LLM (`llm`). Bez tego nie da się wiarygodnie zmierzyć wskaźnika *FinOps LLM Bypass Ratio* ani opłacalności cache'owania.
2. **Brak granulacji incydentów bezpieczeństwa (Guardrails):** Odrzucenie przez `PromptInputGuardrail` (`400`), blokada halucynacji przez `TercOutputGuardrail` (`200` z komunikatem zastępczym `VERIFICATION_BLOCKED_MESSAGE`) oraz limit OWASP LLM10 (`429`) mają całkowicie odmienne znaczenie operacyjne — szczególnie wykrycie halucynacji na wyjściu powinno natychmiast wyzwalać alert bezpieczeństwa, mimo że warstwa HTTP zwraca odpowiedź `200 OK`.
3. **Brak wglądu w wykorzystanie narzędzi `@Tool` i zużycie tokenów:** Zespół potrzebuje wiedzieć, które z 4 narzędzi (`searchTercSemantic`, `getUnitDetails`, `findUnitsInRadius`, `findAdjacentUnits`) dominują w ruchu produkcyjnym, jak rozkładają się percentyle latencji (`p50`/`p95`/`p99`) osobno dla `cache`, `fast_path` i `llm` oraz ile tokenów `prompt` i `completion` zużywa dostawca chmurowy lub lokalny.
4. **Ryzyko eksplozji kardynalności i wycieku PII:** Rejestrowanie w tagach Prometheusa danych wysokiej kardynalności (np. adresu IP klienta, surowej treści zapytania lub kodów TERC) mogłoby przeciążyć TSDB i naruszyć prywatność użytkowników.

---

## Decision (Decyzja)

Wprowadziliśmy dedykowany komponent telemetrii [`SpatialAiMetrics`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/metrics/SpatialAiMetrics.java) oparty o **Micrometer** (eksponowany przez istniejący endpoint `/actuator/prometheus` chroniony rolą `ROLE_ADMIN`) oraz gotowy do importu dashboard Grafany [`docs/monitoring/grafana-spatial-ai-dashboard.json`](../monitoring/grafana-spatial-ai-dashboard.json):

1. **Pięć domenowych metryk Prometheusa o ściśle ograniczonej kardynalności tagów:**
   - `teryt_ai_requests_total{outcome, path}` *(Counter)* — liczba żądań w podziale na wynik (`success`, `input_blocked`, `output_blocked`, `no_register_data`, `rate_limited`, `error`) oraz ścieżkę wykonania (`llm`, `fast_path`, `cache`).
   - `teryt_ai_guardrail_blocks_total{layer}` *(Counter)* — liczba blokad bezpieczeństwa w rozbiciu na warstwę (`input`, `output`, `rate_limit`).
   - `teryt_ai_tool_calls_total{tool}` *(Counter)* — liczba wywołań deterministycznych narzędzi `@Tool` rejestrowana zarówno wewnątrz `AuditingToolCallback` (ścieżka LLM), jak i w `executeFastPath` (`getUnitDetails`).
   - `teryt_ai_query_duration_seconds{path}` *(Timer)* — czas wykonania zapytania dla każdej ścieżki z publikacją percentyli **`p50`, `p95`, `p99`** (`publishPercentiles(0.5, 0.95, 0.99)`).
   - `teryt_ai_tokens_total{type}` *(Counter)* — liczba tokenów `prompt` i `completion` odczytywana defensywnie z `ChatResponse.getMetadata().getUsage()` (bez rzucania błędów, gdy dostawca nie raportuje statystyk użycia).

2. **Integracja w punktach decyzyjnych potoku AI oraz tryb `noop()` dla testów jednostkowych:**
   - Metryki są wstrzykiwane do `SpatialAiOrchestrator`, `PromptInputGuardrail`, `TercOutputGuardrail` oraz `AiRateLimitInterceptor` (przez `AiRateLimitConfig`).
   - Metoda fabryczna `SpatialAiMetrics.noop()` (oparta o pusty `CompositeMeterRegistry`) zapewnia bezkosztową kompatybilność wsteczną dla testów jednostkowych nieasertujących na rejestrze Micrometer.
   - Dodatkowo konfiguracja odporności ([ADR-008](008-resilience-circuit-breaker-and-graceful-degradation.md)) wiąże metryki Resilience4j (`TaggedCircuitBreakerMetrics`, `TaggedTimeLimiterMetrics`) z tym samym `MeterRegistry`.

3. **Wersjonowany w repozytorium dashboard Grafany (`Teryt — Spatial AI LLMOps & FinOps`):**
   - Plik [`docs/monitoring/grafana-spatial-ai-dashboard.json`](../monitoring/grafana-spatial-ai-dashboard.json) zawiera 10 prekonfigurowanych paneli z parametrami `$datasource` i `$instance`:
     - kafelki podsumowujące: *Total AI Requests*, *FinOps LLM Bypass Ratio*, *Guardrail & Rate-Limit Blocks*, *Total LLM Tokens*,
     - wykresy czasowe: *Request Rate & Outcomes*, *FinOps Cache / Fast-Path Hit Ratio* (osobno `cache`, `fast_path` i suma), *Guardrail & Rate-Limit Blocks* wg warstwy, *Latency p50 / p95 / p99* wg ścieżki, *Tool Calls Breakdown* oraz *Token Usage (tokens/s)*.

---

## Consequences (Konsekwencje)

### Pozytywne
- **Pełna obserwowalność LLMOps i FinOps bez zewnętrznych agentów SaaS:** Zespół widzi w czasie rzeczywistym oszczędności wynikające z Query Cache i Fast-Path, profil użycia narzędzi `@Tool` oraz zużycie tokenów bezpośrednio w istniejącym stosie Prometheus + Grafana.
- **Natychmiastowa wykrywalność incydentów halucynacji i nadużyć:** Wzrost `teryt_ai_guardrail_blocks_total{layer="output"}` powyżej `0` lub skoki `layer="input"` / `layer="rate_limit"` mogą bezpośrednio zasilać reguły Alertmanagera / Grafany.
- **Bezpieczna, niska kardynalność metryk:** Wszystkie tagi należą do małych, zamkniętych słowników (maksymalnie kilkanaście serii czasowych), co eliminuje ryzyko przeciążenia Prometheusa i gwarantuje brak wycieku danych wrażliwych (PII) do telemetrii.
- **Powtarzalne wdrożenie monitoringu (Monitoring-as-Code):** Dashboard JSON w repozytorium można zaimportować w Grafanie w kilka sekund lub wstrzyknąć przez provisioning Kubernetes/Docker bez ręcznego układania zapytań PromQL.

### Negatywne i kompromisy (Trade-offs)
- **Percentyle liczone po stronie klienta (`publishPercentiles`):** Lokalnie wyliczane kwantyle (`0.5`, `0.95`, `0.99`) nie są w pełni agregowalne między wieloma replikami usługi (dashboard używa `max by (path)`). Przy skalowaniu horyzontalnym do wielu instancji warto w przyszłości włączyć dodatkowo bucketowane histogramy Prometheusa (`publishPercentileHistogram(true)`) i `histogram_quantile(...)`.
- **Zależność metryki tokenów od raportowania dostawcy:** Niektóre konfiguracje modeli lokalnych lub proxy OpenAI mogą nie wypełniać obiektu `Usage` w odpowiedzi `ChatResponse` — w takiej sytuacji `teryt_ai_tokens_total` pozostaje na zerze mimo działającego ruchu LLM.
- **Dostępność `/actuator/prometheus` wymaga uwierzytelnienia:** Endpoint metryk pozostaje chroniony rolą `ROLE_ADMIN` w `WebSecurityConfig`, więc konfiguracja scrape Prometheusa wymaga przekazania poświadczeń Basic Auth (świadomy kompromis bezpieczeństwa).
