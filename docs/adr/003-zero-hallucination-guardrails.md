# ADR-003: Architektura Zero-Hallucination i warstwa Guardrails dla kodów TERC

- **Status:** Zaakceptowano
- **Data:** 2026-12-08, zmiana 2026-12-26 (ludność)
- **Zakres:** Orkiestracja i bezpieczeństwo AI (`SpatialAiOrchestrator`, `PromptInputGuardrail`, `TercOutputGuardrail`, `SpatialAiController`)

---

## Context (Kontekst)

W systemach korzystających z urzędowego rejestru **TERYT/TERC** (administracja, logistyka, ubezpieczenia, walidacja adresów) **dokładność identyfikatorów jest krytyczna**. Halucynacja choćby jednej cyfry w 7-cyfrowym kodzie gminy (np. podanie `1465999` zamiast `1465011` dla Warszawy) oznacza podanie nieistniejącej lub błędnej jednostki administracyjnej i dyskwalifikuje odpowiedź w procesach biznesowych.

Jednocześnie integracja modeli językowych (w szczególności mniejszych modeli uruchamianych lokalnie, takich jak `qwen3.5:9b`) wiąże się z czterema konkretnymi zagrożeniami:
1. **Halucynacje z pamięci parametrycznej:** LLM potrafi zgadywać kody TERC na podstawie danych treningowych zamiast wywołać narzędzie lub gdy narzędzie nie zwróci wyniku.
2. **Prompt Injection i eksfiltracja promptu systemowego:** Próby przejęcia roli, zignorowania instrukcji systemowych lub wymuszenia wypisania fikcyjnego kodu TERC.
3. **Dryf domenowy (Off-Topic):** Wykorzystywanie firmowego endpointu AI jako ogólnego czatbota (np. pytania kulinarne, programistyczne, medyczne).
4. **Nieefektywność kosztowa (FinOps):** Przepuszczanie przez LLM trywialnych zapytań, w których użytkownik podał już gotowy 7-cyfrowy kod TERC.

---

## Decision (Decyzja)

Wprowadziliśmy ścisłą separację między **warstwą językową (LLM)** a **źródłem prawdy (PostgreSQL + PostGIS + pgvector)**, realizowaną przez czterowarstwowy potok bezpieczeństwa w [`SpatialAiOrchestrator`](../../src/main/java/pl/apiraszewski/app/teryt/ai/domain/service/SpatialAiOrchestrator.java):

1. **Warstwa 1 — Guardrail wejścia ([`PromptInputGuardrail`](../../src/main/java/pl/apiraszewski/app/teryt/ai/domain/guardrail/PromptInputGuardrail.java)):**
   - Uruchamiany deterministycznie przed jakimkolwiek wywołaniem narzędzi lub LLM.
   - Odrzuca puste zapytania, zapytania przekraczające twardy limit **500 znaków** oraz znane wzorce prompt injection, jailbreak, przejmowania roli i eksfiltracji promptu systemowego (w języku polskim i angielskim, z flagą `Pattern.UNICODE_CHARACTER_CLASS` obsługującą polskie znaki diakrytyczne).
   - Naruszenie przerywa przetwarzanie wyjątkiem `PromptGuardrailException` mapowanym przez `AppExceptionHandler` na HTTP `400 Bad Request`.

2. **Warstwa 2 — FinOps Fast-Path:**
   - Jeśli zwalidowane zapytanie jest samodzielnym 7-cyfrowym kodem TERC (`^\d{7}$`), orkiestrator **całkowicie omija LLM** i wywołuje bezpośrednio `TercSpatialTools.getUnitDetails(code)`, zwracając ustrukturyzowaną odpowiedź z metadanymi `fastPath = true` oraz `usedTools = ["getUnitDetails"]`.

3. **Warstwa 3 — Rygorystyczny `SYSTEM_PROMPT` i per-request audyt narzędzi (`AuditingToolCallback`):**
   - `SYSTEM_PROMPT` wprowadza bezwzględny zakaz podawania kodów TERC z pamięci, wymusza użycie narzędzi `@Tool` oraz nakazuje grzeczną odmowę odpowiedzi na pytania spoza domeny geograficzno-administracyjnej Polski.
   - Każde żądanie otrzymuje własną, izolowaną instancję `ToolExecutionAudit` i zestaw wrapperów `AuditingToolCallback` (bez globalnego stanu współdzielonego między wątkami). Wrapper rejestruje nazwy wywołanych narzędzi (`usedTools`) oraz ekstrahuje oficjalne kody wyłącznie z zaufanych pól JSON zwróconych przez narzędzia (`"tercCode"` i `"sourceTercCode"`).

4. **Warstwa 4 — Guardrail wyjścia Zero-Hallucination ([`TercOutputGuardrail`](../../src/main/java/pl/apiraszewski/app/teryt/ai/domain/guardrail/TercOutputGuardrail.java)):**
   - Przed oddaniem odpowiedzi użytkownikowi z tekstu modelu wyciągane są wyrażeniem regularnym `(?<!\d)(\d{7})(?!\d)` wszystkie samodzielne 7-cyfrowe kody.
   - Każdy wykryty kod jest porównywany ze zbiorem kodów zaobserwowanych w wynikach narzędzi w ramach **tego konkretnego żądania**.
   - Wyjątek od 2026-12-26: liczba może też być wartością pola `population` zwróconą przez narzędzie w tym samym żądaniu (np. `1866729`, ludność Warszawy). Nie trafia wtedy do `referencedTercCodes`, a przedstawiona jako kod („kod TERC to 1866729”) nadal jest blokowana.
   - Od 2026-12-27 tak samo sprawdzane są symbole SIMC i ULIC oraz kody pocztowe, patrz [ADR-011](011-registers-in-the-assistant.md).
   - Jeśli **którykolwiek** 7-cyfrowy kod nie pochodzi z narzędzi, odpowiedź modelu jest bezwarunkowo blokowana i zastępowana bezpiecznym komunikatem weryfikacji (`VERIFICATION_BLOCKED_MESSAGE`), a zdarzenie trafia do logów jako incydent bezpieczeństwa (`ERROR`) z listą zhalucynowanych kodów i użytych narzędzi.

### Zmiana 2026-12-30: ukryte ataki i wyciek instrukcji

- Wejście jest sprawdzane także po uproszczeniu zapisu (bez znaków diakrytycznych, niewidocznych znaków i podobnych liter). Określenie i rzeczownik („poprzednie instrukcje”) muszą stać obok siebie, żeby nie blokować zwykłych pytań ze słowami „pomiń” i „zasad”.
- Wyjście: sprawdzane są też kody zapisane z odstępami, słownie i cyframi spoza ASCII oraz kody powiatów i województw po etykiecie „TERC”. Wcześniej krótkie kody nie były sprawdzane. Lata (199x, 200x–202x) są pomijane, więc zmyślony kod powiatu podobny do roku, np. `2010`, przejdzie.
- `PromptLeakDetector` blokuje odpowiedź, która powtarza sześć kolejnych słów z instrukcji albo nazwy trzech narzędzi. Wstęp i opis zakresu są jawne. Parafrazy i tłumaczenia nie rozpozna.
- Odpowiedź modelu, który nie wywołał żadnego narzędzia, jest zastępowana stałym komunikatem i nie trafia do cache (`outcome="no_register_data"`). Fakty pochodzą tylko z narzędzi, więc taka odpowiedź to zgadywanie, odmowa albo wykonane polecenie spoza tematu. Koszt: znikają pytania doprecyzowujące. Polecenia dopisanego do prawdziwego pytania ta reguła nie zatrzyma.

---

## Consequences (Konsekwencje)

### Pozytywne
- **Twarda gwarancja Zero-Hallucination dla kodów 7-cyfrowych:** Nawet jeśli LLM zignoruje `SYSTEM_PROMPT` (np. pod wpływem wyrafinowanego ataku lub ograniczeń małego modelu), żaden zmyślony 7-cyfrowy kod TERC nie opuści systemu.
- **Pełna obserwowalność i audytowalność:** Każda odpowiedź `POST /api/ai/query` zawiera metadane `usedTools`, `fastPath` oraz `latencyMs`, a każda próba manipulacji lub halucynacji pozostawia ślad w logach.
- **Oszczędność kosztów i czasu (FinOps):** Zapytania o konkretny 7-cyfrowy kod nie zużywają ani jednego tokenu LLM i wykonują się w kilkanaście milisekund zamiast kilku sekund.
- **Mierzalna jakość w CI/Eval:** Skuteczność wszystkich warstw jest weryfikowana zarówno w szybkich testach jednostkowych (`PromptInputGuardrailTest`, `TercOutputGuardrailTest`, `SpatialAiOrchestratorTest`), jak i w automatycznej ewaluacji modeli (`SpatialAiEvalTestIT`).

### Negatywne i kompromisy (Trade-offs)
- **Możliwość sporadycznych fałszywych blokad (false positives):** Jeśli odpowiedź LLM zawiera inną 7-cyfrową liczbę niebędącą kodem TERC (np. zapisaną bez spacji sumę ludności kilku województw policzoną przez model), regex `(?<!\d)(\d{7})(?!\d)` potraktuje ją jako niezweryfikowany kod i zablokuje odpowiedź. Jest to świadoma decyzja na rzecz zasady *fail-closed* w domenie urzędowej.
- **Brak automatycznej samonaprawy (self-healing retry):** W bieżącej wersji wykrycie halucynacji blokuje odpowiedź natychmiast (minimalizując opóźnienie i koszt), zamiast podejmować drugą próbę wywołania LLM z informacją zwrotną o błędzie. Mechanizm retry można dodać w przyszłości jako opcjonalne rozszerzenie orkiestratora.
- **Deterministyczny filtr wejścia nie zastępuje pełnego modelu klasyfikacji:** Reguły regex w `PromptInputGuardrail` blokują typowe ataki bez narzutu latencji, natomiast za obronę przed nietypowymi lub ukrytymi manipulacjami odpowiadają wspólnie `SYSTEM_PROMPT` oraz `TercOutputGuardrail` (*Defense in Depth*).
