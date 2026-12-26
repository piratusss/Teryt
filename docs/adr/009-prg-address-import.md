# ADR-009: Import adresów PRG strumieniem w aplikacji

- **Status:** Zaakceptowano
- **Data:** 2026-12-26
- **Zakres:** `BuildingImportService`, `BuildingImportJobService`, `PrgAddressReader`, tabele `buildings` i `building_import`, `AddressVerificationService`

## Context (Kontekst)

Weryfikacja adresów korzystała z pustej tabeli `buildings`, więc zawsze odpowiadała `false`. Urzędowe adresy publikuje PRG (GUGiK): archiwum 807 MB, po rozpakowaniu 10,8 GB GML, 8 645 850 adresów, osobny plik na województwo. Kody PRG różnią się od rejestrów GUS: części gmin miejsko-wiejskich mają końcówkę `3` zamiast `4`/`5`, a adresy pięciu miast z dzielnicami są przypisane do miasta, choć ULIC przypisuje ulice do dzielnic.

## Decision (Decyzja)

1. **Import w aplikacji, w tle.** Administrator kopiuje archiwum do `prg.import.directory` i wywołuje `POST /api/admin/buildings/import`. Plik jest za duży na upload (limit 150 MB).
2. **Strumieniowo.** StAX czyta plik wprost z archiwum, `COPY` zapisuje do tabeli tymczasowej, a jeden `INSERT ... SELECT` do `buildings`.
3. **Transakcja na województwo.** Błąd, uszkodzony plik, brak załadowanych adresów lub ponad 1% odrzuconych albo z ulicą nieznaną w ULIC cofa zmiany i zostawia poprzednie dane.
4. **Kody z rejestrów GUS.** Gmina pochodzi z SIMC. Dzielnica z zapytania jest zamieniana na miasto dopiero przy weryfikacji.
5. **`null` zamiast `false`, gdy nic nie sprawdzono**, czyli gdy adresy województwa nie zostały zaimportowane, PRG nie ma adresów pod kodem części miejscowości albo tekst zawiera nierozpoznane słowa (np. ulicę bez „ul.”).

## Rozważone alternatywy

- **Skrypt poza aplikacją:** mniej kodu, ale bez statusu, raportu i testów w projekcie.
- **Migracja Flyway:** ponad 1 GB danych w repozytorium i bardzo wolny pierwszy start.
- **Zapis przez JPA:** zbyt wolny przy milionach wierszy.

## Consequences (Konsekwencje)

- Klienci `POST /v1/verify-address` muszą obsłużyć `exists: null`.
- Zła dzielnica właściwego miasta nie jest wykrywana, bo w bazie nie ma granic dzielnic.
- Blokada równoległego importu działa w obrębie jednej instancji aplikacji.
- Baza rośnie o ok. 2,3 GB; pomiary są w `docs/ROADMAP.md`.
