# Decyzje do podjęcia

Tematy znalezione podczas pracy, których nie rozstrzygam sam. Przy każdym jest moja propozycja. Po decyzji punkt można usunąć.

## 1. Miejscowości bez wpisu w kodach pocztowych 2026

Rocznik 2026 powstał z adresów PRG, więc nie ma w nim 8034 miejscowości z danych 2021 (głównie części wsi i miast bez własnych adresów). Kod, który istnieje w 2026, zwraca domyślnie tylko wpisy z 2026, bez tych miejscowości. Są nadal dostępne z `?year=2021`.

**Decyzja (2026-12-26):** zostawić. Miejscowości z 2021 nie są dołączane do kodów z 2026.

## 2. Wydanie i wypchnięcie zmian

Zmiany są tylko w lokalnym `master`. Zmieniają API: `exists` może mieć wartość `null`, zniknął `GET /v1/border/import`, wyszukiwarki mają limit wyników, a starsze roczniki są odrzucane.

- **Propozycja:** jedno wydanie 1.6.0 zamiast osobnych 1.5.1 i 1.6.0. Wdrożenie za reverse proxy wymaga ustawienia `TRUSTED_PROXIES`.

## 3. Nagranie `docs/assets/ai-map-demo.gif` (P3-10)

**Zrobione (2026-12-26):** nagranie jest w README, jako GIF i MP4 w Full HD.

## 4. Ludność w asystencie AI (P4-5)

Dane i endpoint są gotowe, ale asystent ich nie zna. `TercOutputGuardrail` blokuje każdą siedmiocyfrową liczbę, której nie zwróciło narzędzie jako kod TERC. Ludność Warszawy (`1866729`) i województw ma 7 cyfr, więc poprawna odpowiedź byłaby zablokowana.

- **A (propozycja):** dodać ludność do `getUnitDetails` i dopuścić w odpowiedzi także dokładnie te liczby ludności, które narzędzie zwróciło w tym samym zapytaniu. Nie trafiałyby do `referencedTercCodes`. Osłabienie strażnika jest małe, ale wymaga zmiany ADR-003 i testów na żywym modelu.
- B: podawać asystentowi ludność w tysiącach (`1866,7 tys.`). Strażnik zostaje bez zmian, liczba jest mniej dokładna.
- C: zostawić ludność tylko w REST.

## 5. Warunki użycia danych GUS

[Strona GUS](https://stat.gov.pl/copyright) pozwala kopiować dane, także do własnych opracowań, pod warunkiem podania źródła. Nie mówi nic o użyciu komercyjnym ani o udostępnianiu przez API. Dane GUGiK (adresy, granice, nazwy, powierzchnia) nie mają takiego ograniczenia.

**Decyzja (2026-12-26):** aplikacja jest open source. Dane zostają, a źródła są podane w README.

## 6. Limit 45 s i lokalne modele

Przy nagrywaniu demo pytania trwały 32–56 s, a z domyślnym `AI_LLM_TIMEOUT=45s` pierwsze trzy skończyły się błędem 503. Pomiar pokazał przyczynę: Ollama na tym komputerze trzyma w pamięci karty tylko jeden model. Wyszukiwanie wczytuje `bge-m3` (10 s), a potem trzeba ponownie wczytać `qwen3.5:9b` (19 s).

- **A (propozycja):** w profilu `local` uruchamiać `bge-m3` na procesorze, żeby `qwen3.5:9b` zostawał na karcie. Do sprawdzenia: czas reindeksacji 4360 jednostek i czas zapytań.
- B: podnieść limit lokalnie, np. `AI_LLM_TIMEOUT=120s`. Działa od razu, ale odpowiedzi dalej są wolne.
