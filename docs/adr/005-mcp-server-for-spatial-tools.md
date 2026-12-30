# ADR-005: Udostępnienie narzędzi przestrzennych PostGIS przez serwer MCP (Model Context Protocol)

- **Status:** Zaakceptowano
- **Data:** 2026-12-08
- **Zakres:** Integracja zewnętrznych agentów AI (`McpServerConfig`, `McpSecurityProperties`, `McpApiKeyAuthenticationFilter`, `WebSecurityConfig`, `TercSpatialTools`, `application.yaml`)

---

## Context (Kontekst)

Projekt **Teryt** posiada deterministyczny, przetestowany zestaw 4 narzędzi przestrzennych i wyszukiwania hybrydowego w komponencie `TercSpatialTools` (`searchTercSemantic`, `getUnitDetails`, `findUnitsInRadius`, `findAdjacentUnits`), opisany w [ADR-001](001-tool-calling-vs-text-to-sql.md). Dotychczas narzędzia te były dostępne wyłącznie wewnętrznie dla orkiestratora `SpatialAiOrchestrator` za endpointem `POST /api/ai/query`.

W ekosystemie narzędzi AI coraz powszechniejszym standardem integracji staje się **Model Context Protocol (MCP)**, umożliwiający zewnętrznym agentom i środowiskom developerskim (**Claude Desktop**, **Cursor**, **Roo Code** i innym klientom MCP) bezpośrednie odkrywanie i wywoływanie narzędzi domenowych.

Pojawiły się trzy konkretne wymagania architektoniczne:
1. **Brak dedykowanych integracji i duplikacji kodu:** Zewnętrzni agenci powinni korzystać z istniejącej logiki PostGIS, `pgvector`/`pg_trgm` i modelu temporalnego TERC bez budowania osobnych wtyczek REST ani kopiowania walidacji.
2. **Zachowanie wszystkich ograniczeń bezpieczeństwa narzędzi:** Nawet przy wywołaniu spoza `SpatialAiOrchestrator`, żadne narzędzie nie może zwracać surowych geometrii WKB/GeoJSON, pozwalać na promień > `100.0 km`, znosić `LIMIT 50` ani przyjmować nieograniczonych zapytań tekstowych.
3. **Separacja modelu bezpieczeństwa:** Endpoint MCP daje bezpośredni dostęp do wywołań narzędzi (w tym generowania embeddingów i zapytań przestrzennych) bez pośrednictwa naszego `PromptInputGuardrail` i per-IP rate limitera dla `/api/ai/query` — nie powinien więc być otwarty publicznie.

---

## Decision (Decyzja)

Uruchomiliśmy natywny **Spring AI MCP Server** bezpośrednio w aplikacji Spring Boot WebMVC z wykorzystaniem startera `org.springframework.ai:spring-ai-starter-mcp-server-webmvc`:

1. **Reużycie istniejących metod `@Tool` poprzez `ToolCallbackProvider`:**
   - W klasie [`McpServerConfig`](../../src/main/java/pl/apiraszewski/app/teryt/ai/mcp/McpServerConfig.java) zarejestrowano bean `terytSpatialToolCallbackProvider(TercSpatialTools)` oparty o `MethodToolCallbackProvider.builder().toolObjects(tercSpatialTools).build()`. Od 2026-12-30 narzędzia tworzy `SafeToolCallback.from(...)`, który ukrywa w błędach szczegóły techniczne, np. SQL.
   - Wszystkie 4 narzędzia z [`TercSpatialTools`](../../src/main/java/pl/apiraszewski/app/teryt/ai/tool/TercSpatialTools.java) (`searchTercSemantic`, `getUnitDetails`, `findUnitsInRadius`, `findAdjacentUnits`) są automatycznie eksponowane przez protokół MCP (`tools/list`, `tools/call`) wraz z ich polskimi opisami `@Tool`/`@ToolParam` i kontraktami DTO.

2. **Transport Streamable HTTP (`STREAMABLE`):**
   - W [`application.yaml`](../../src/main/resources/application.yaml) skonfigurowano synchroniczny serwer MCP z nowoczesnym transportem **Streamable HTTP** (zamiast starszego, dwuendpointowego SSE):
     - `spring.ai.mcp.server.enabled: ${MCP_SERVER_ENABLED:true}`
     - `spring.ai.mcp.server.name: teryt-spatial-mcp`
     - `spring.ai.mcp.server.version: 1.4.2`
     - `spring.ai.mcp.server.type: SYNC`
     - `spring.ai.mcp.server.protocol: STREAMABLE`
     - `spring.ai.mcp.server.streamable-http.mcp-endpoint: /mcp`
     - `spring.ai.mcp.server.capabilities`: włączone wyłącznie `tool: true` (`resource: false`, `prompt: false`, `completion: false`), `annotation-scanner.enabled: false`.
   - W konfiguracji CORS w [`WebSecurityConfig`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/WebSecurityConfig.java) ujawniono nagłówek `Mcp-Session-Id` wymagany do utrzymania sesji Streamable HTTP w klientach przeglądarek i proxy.

3. **Dedykowany model bezpieczeństwa MCP w `WebSecurityConfig`:**
   - Ścieżki `/mcp` i `/mcp/**` są odseparowane od publicznego `POST /api/ai/query` i zabezpieczone regułą `.requestMatchers("/mcp", "/mcp/**").hasAnyRole("ADMIN", "MCP_CLIENT")`.
   - **Tryb domyślny (`mcp.security.api-key` puste):** dostęp wymaga uwierzytelniania **HTTP Basic** z rolą `ROLE_ADMIN`.
   - **Tryb klucza API (zasada najmniejszych uprawnień):** po ustawieniu `mcp.security.api-key` (zmienna środowiskowa `MCP_API_KEY`, właściwości w [`McpSecurityProperties`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/config/McpSecurityProperties.java)) aktywuje się filtr [`McpApiKeyAuthenticationFilter`](../../src/main/java/pl/apiraszewski/app/teryt/infrastructure/security/McpApiKeyAuthenticationFilter.java) rejestrowany przed `BasicAuthenticationFilter`.
     - Filtr działa **wyłącznie** dla ścieżek `/mcp` i `/mcp/**` (`shouldNotFilter`), akceptuje klucz w nagłówku `X-API-Key` (konfigurowalnym przez `mcp.security.api-key-header`) lub `Authorization: Bearer <key>` i weryfikuje go stałoczasowym porównaniem `MessageDigest.isEqual`.
     - Poprawny klucz nadaje rolę **`ROLE_MCP_CLIENT`**, która uprawnia wyłącznie do wywołań `/mcp/**` i **nie daje dostępu** do endpointów administracyjnych (`/api/admin/**`, importów CSV, `/actuator/**`).

4. **Pełne zachowanie limitów bezpieczeństwa narzędzi:**
   - Każde wywołanie `tools/call` przez MCP trafia bezpośrednio do metod `TercSpatialTools`, dzięki czemu niezmiennie egzekwowane są: brak surowych geometrii WKB/GeoJSON, `radiusKm ∈ (0, 100.0]`, `LIMIT 50`, `TOP 5` oraz limit `500` znaków dla `query` (weryfikowane w testach integracyjnych [`SpatialMcpServerTestIT`](../../src/test/java/pl/apiraszewski/app/teryt/ai/mcp/SpatialMcpServerTestIT.java) i [`SpatialMcpApiKeySecurityTestIT`](../../src/test/java/pl/apiraszewski/app/teryt/ai/mcp/SpatialMcpApiKeySecurityTestIT.java)).

---

## Consequences (Konsekwencje)

### Pozytywne
- **Pełna reużywalność logiki domenowej (Single Source of Truth):** `SpatialAiOrchestrator` i serwer MCP korzystają z dokładnie tej samej implementacji `TercSpatialTools`, tych samych zapytań PostGIS/RRF i tych samych twardych limitów bezpieczeństwa.
- **Standaryzowana interoperacyjność:** Aplikacja działa natywnie z klientami MCP (Claude Desktop, Cursor, Roo Code, agenci w Spring AI / LangGraph) bez utrzymywania dedykowanych wtyczek per narzędzie.
- **Ścisła separacja bezpieczeństwa:** Publiczny endpoint `/api/ai/query` pozostaje otwarty (chroniony rate limiterem i guardrailsami), natomiast bezpośredni dostęp do narzędzi na `/mcp` wymaga uwierzytelnienia, a klucz API `ROLE_MCP_CLIENT` realizuje zasadę najmniejszych uprawnień (nie eskaluje do `ROLE_ADMIN`).
- **Brak dodatkowej infrastruktury:** Serwer MCP działa w tym samym kontenerze Spring Boot WebMVC i na tym samym porcie HTTP (`8080`), co ułatwia deployment, logowanie i monitoring.

### Negatywne i kompromisy (Trade-offs)
- **Brak `TercOutputGuardrail` dla finalnej odpowiedzi zewnętrznego klienta:** Ponieważ w architekturze MCP model językowy działa po stronie klienta (np. Claude Desktop / Cursor), serwer Teryt gwarantuje deterministyczną poprawność danych zwracanych przez narzędzia, ale nie może przechwycić ani zablokować ewentualnej halucynacji w końcowym tekście wygenerowanym przez zewnętrzny LLM.
- **Brak dedykowanego per-IP rate limitera na `/mcp`:** Ochrona przed nadużyciami opiera się na uwierzytelnianiu (`ROLE_ADMIN` / `MCP_API_KEY`). W scenariuszu udostępnienia MCP wielu zewnętrznym konsumentom warto dodać osobny limit per klucz API oraz przejść ze statycznego `MCP_API_KEY` na wielokluczowe uwierzytelnianie lub OAuth 2.1.
- **Kompatybilność transportu u starszych klientów:** Wybór nowoczesnego **Streamable HTTP** (`protocol: STREAMABLE`, endpoint `/mcp`) upraszcza konfigurację i przechodzenie przez proxy/load balancery, jednak klienci wspierający wyłącznie lokalny transport `stdio` wymagają lekkiego mostka (np. `npx mcp-remote`).
- **Tryb synchroniczny (`SYNC`):** Wywołania MCP korzystają ze standardowej puli wątków Servlet WebMVC (spójnej z resztą aplikacji i blokującym JDBC/JPA), co przy bardzo dużej liczbie równoległych połączeń wymaga odpowiedniego doboru parametrów puli Tomcat/HikariCP.
