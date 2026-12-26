# Decyzje do podjęcia

Tematy znalezione podczas pracy, których nie rozstrzygam sam. Przy każdym jest moja propozycja. Po decyzji punkt można usunąć.

## 1. Miejscowości bez wpisu w kodach pocztowych 2026

Rocznik 2026 powstał z adresów PRG, więc nie ma w nim 8034 miejscowości z danych 2021 (głównie części wsi i miast bez własnych adresów). Kod, który istnieje w 2026, zwraca domyślnie tylko wpisy z 2026, bez tych miejscowości. Są nadal dostępne z `?year=2021`.

**Decyzja (2026-12-26):** zostawić. Miejscowości z 2021 nie są dołączane do kodów z 2026.

## 2. Wydanie i wypchnięcie zmian

Zmiany są tylko w lokalnym `master`. Zmieniają API: `exists` może mieć wartość `null`, zniknął `GET /v1/border/import`, wyszukiwarki mają limit wyników, a starsze roczniki są odrzucane.

**Stan (2026-12-26):** wersja 1.6.0 jest przygotowana w lokalnym commicie. Do decyzji zostają wypchnięcie `master`, tag `v1.6.0` i publikacja wydania.

- **Propozycja:** wypchnąć `master`, poczekać na CI i dopiero wtedy dodać tag. Wdrożenie za reverse proxy wymaga ustawienia `TRUSTED_PROXIES`.

## 3. Nagranie `docs/assets/ai-map-demo.gif` (P3-10)

**Zrobione (2026-12-26):** nagranie jest w README, jako GIF i MP4 w Full HD.

## 4. Ludność w asystencie AI (P4-5)

Dane i endpoint są gotowe, ale asystent ich nie zna. `TercOutputGuardrail` blokuje każdą siedmiocyfrową liczbę, której nie zwróciło narzędzie jako kod TERC. Ludność Warszawy (`1866729`) i województw ma 7 cyfr, więc poprawna odpowiedź byłaby zablokowana.

**Decyzja (2026-12-26):** dodać ludność do `getUnitDetails` i dopuścić w odpowiedzi dokładnie te liczby ludności, które zwróciło narzędzie. Zrobione, opisane w ADR-003.

## 5. Warunki użycia danych GUS

[Strona GUS](https://stat.gov.pl/copyright) pozwala kopiować dane, także do własnych opracowań, pod warunkiem podania źródła. Nie mówi nic o użyciu komercyjnym ani o udostępnianiu przez API. Dane GUGiK (adresy, granice, nazwy, powierzchnia) nie mają takiego ograniczenia.

**Decyzja (2026-12-26):** aplikacja jest open source. Dane zostają, a źródła są podane w README.

## 6. Limit 45 s i lokalne modele

Przy nagrywaniu demo pytania trwały 32–56 s, a z domyślnym `AI_LLM_TIMEOUT=45s` pierwsze trzy skończyły się błędem 503. Pomiar pokazał przyczynę: Ollama na tym komputerze trzyma w pamięci karty tylko jeden model. Wyszukiwanie wczytuje `bge-m3` (10 s), a potem trzeba ponownie wczytać `qwen3.5:9b` (19 s).

**Decyzja (2026-12-26):** `bge-m3` na procesorze. Zrobione (`OLLAMA_EMBEDDING_NUM_GPU`, domyślnie `0` w profilu `local`).

Samo to nie wystarczyło, bo w ustawieniach Windows było `OLLAMA_MAX_LOADED_MODELS=1`. Za zgodą zmienione na `2`. Powrót: ustawić zmienną użytkownika na `1` i uruchomić Ollamę ponownie.
