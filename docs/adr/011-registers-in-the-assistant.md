# ADR-011: SIMC, ULIC, kody pocztowe i pozostałe rejestry w asystencie

- **Status:** Zaakceptowany
- **Data:** 2026-12-27
- **Zakres:** `RegisterTools`, `RegisterLookupService`, `ToolFacts`, `TercOutputGuardrail`, serwer MCP

---

## Context (Kontekst)

Asystent znał tylko jednostki TERC i sprawdzanie adresu. Nie umiał odpowiedzieć na pytania o miejscowości, ulice i kody pocztowe, choć te dane są w bazie.

Symbol SIMC ma 7 cyfr, tak jak kod gminy. Guardrail z [ADR-003](003-zero-hallucination-guardrails.md) blokował więc każdą odpowiedź z takim symbolem.

---

## Decision (Decyzja)

1. **Osiem nowych narzędzi `@Tool`** zamiast jednego ogólnego: `searchLocalities`, `searchStreets`, `findPostalCodes`, `searchCountries`, `getRegisterHistory`, `findRegisterChanges`, `findAddressesNear`, `getDatasets`. Mały model łatwiej wybiera narzędzie po nazwie niż po parametrze. Te same narzędzia są w MCP (razem 15).
2. **Krótkie listy z pełną liczbą.** Wynik ma najwyżej 20 rekordów, pole `total` i uwagę `note`, że to tylko część. Kontekst lokalnego modelu to 8192 tokeny, a sama „Nowa Wieś” ma 313 wpisów.
3. **Guardrail rozróżnia rodzaje kodów.** `ToolFacts` zbiera z wyników narzędzi osobno kody TERC, symbole SIMC i ULIC, kody pocztowe i liczby.
   - Siedmiocyfrowy symbol SIMC przechodzi tylko wtedy, gdy zwróciło go narzędzie i stoi przy nim słowo „SIMC”. Dzięki temu model nie poda go jako kodu gminy.
   - Kod po słowie „ULIC” i każdy kod pocztowy musi pochodzić z narzędzia. Kod pocztowy może też pochodzić z pytania.
4. **Fast-path** dla siedmiu cyfr szuka najpierw jednostki TERC, a potem miejscowości SIMC.
5. **Cache `aiQuery`** jest czyszczony także po imporcie SIMC, ULIC i adresów PRG.

---

## Consequences (Konsekwencje)

- Asystent odpowiada na pytania o wszystkie rejestry aplikacji, bez Text-to-SQL.
- Model częściej się myli, bo ma więcej narzędzi do wyboru. Zmyślone kody nadal są blokowane, ale opis słowny (np. nazwa województwa przy kodzie) nie jest sprawdzany.
- Poprawna odpowiedź może zostać zablokowana, gdy model poda symbol SIMC bez podpisu.
