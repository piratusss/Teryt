# Asystent AI: wszystkie rejestry

Data: 2026-12-27. Zakres wybrany przez użytkownika przed nocną pracą; szczegóły rozstrzygnięte bez niego i do sprawdzenia rano.

## Cel

Asystent i serwer MCP odpowiadają nie tylko o TERC, ale też o miejscowościach (SIMC), ulicach (ULIC), kodach pocztowych, krajach, historii SIMC/ULIC, adresach PRG wokół punktu i o samych zbiorach danych.

**Poza zakresem:** nowe publiczne endpointy REST, embeddingi dla SIMC i ULIC, text-to-SQL.

## Rozważone podejścia

| | Zalety | Wady |
|---|---|---|
| **A. Nowa klasa narzędzi nad jednym repozytorium wyszukiwania (wybrane)** | jeden wynik na pytanie, łączna liczba trafień, filtr po jednostce | nowe zapytania SQL |
| B. Narzędzia nad istniejącymi serwisami | mało kodu | serwisy nie zwracają nazw gmin, liczby trafień ani filtra, więc model musiałby wołać je wiele razy |
| C. Jedno ogólne narzędzie `search(register, …)` | mniej tokenów | małe modele gorzej wybierają parametry, trudniejsze limity |

## Narzędzia (`RegisterTools`)

| Narzędzie | Dane | Limit |
|---|---|---|
| `searchLocalities` | SIMC: nazwa → symbol, rodzaj, gmina, położenie | 10 + łączna liczba |
| `searchStreets` | ULIC: nazwa i/lub miejscowość → ulice | 20 + łączna liczba |
| `findPostalCodes` | kod → miejscowości i ulice; miejscowość lub ulica → kody | 20 + łączna liczba |
| `searchCountries` | słownik krajów | 10 |
| `getRegisterHistory` | wersje miejscowości lub ulicy | wszystkie wersje |
| `findRegisterChanges` | różnice SIMC/ULIC/TERC między latami | 20 |
| `findAddressesNear` | adresy PRG wokół punktu, do 1000 m | 10 |
| `getDatasets` | źródła i daty danych | 10 zbiorów |

`verifyAddress` podaje dodatkowo symbole SIMC i ULIC oraz to, na co wskazują współrzędne (budynek, ulica, miejscowość).

## Zasady bezpieczeństwa

- Symbol SIMC ma 7 cyfr, jak kod TERC. Odpowiedź może go podać tylko z etykietą „SIMC” i tylko wtedy, gdy zwróciło go narzędzie.
- Kod po etykiecie „ULIC” i każdy kod pocztowy też muszą pochodzić z narzędzia; kod pocztowy może też pochodzić z pytania.
- Samo 7 cyfr w pytaniu nadal omija model: najpierw TERC, potem SIMC.
- Import SIMC, ULIC i adresów czyści `aiQuery`, bo odpowiedzi zależą teraz także od nich.
