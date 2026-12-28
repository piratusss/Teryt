# ADR-010: Synchronizacja z urzędowymi źródłami po zatwierdzeniu przez administratora

- **Status:** Zaakceptowano
- **Data:** 2026-12-27
- **Zakres:** pakiety `sync`, `dataset` i `history`, tabele `dataset_version` i `source_check`

## Context (Kontekst)

Dane były aktualizowane ręcznie: ktoś musiał zauważyć nowy plik, pobrać go i wgrać. Nikt nie widział, jak stare są dane, a niepełny plik CSV zamknąłby ważność tysięcy rekordów. Pliki GUGiK mają stałe adresy i datę w nagłówku HTTP. Pliki TERYT stałych adresów nie mają: strona eTERYT zwraca je po wysłaniu formularza, bez konta. Oficjalna usługa TERYT ws1 wymaga konta zakładanego e-mailem.

## Decision (Decyzja)

1. **Wykrywanie automatyczne, import po decyzji człowieka.** Harmonogram (`SYNC_CRON`, domyślnie wyłączony) lub `POST /api/admin/sync/check` sprawdza źródła i zapisuje wynik. Niczego nie importuje.
2. **Rejestry porównywane rekord po rekordzie.** `STAN_NA` nie wystarcza, bo w TERC i SIMC zmienia się raz w roku. Porównanie pokazuje dodane, zmienione i usunięte rekordy z przykładami.
3. **Import wymaga wersji, którą administrator widział** (skrót SHA-256 pliku). Jeśli GUS opublikował w międzyczasie inny plik, import jest odrzucany z kodem `409`.
4. **Blokada podejrzanie dużych zmian.** Ponad 5% rekordów (`SYNC_MAX_CHANGE_PERCENT`) wymaga `force=true`. Normalna roczna zmiana to do ok. 3%, a po trzech latach przerwy do ok. 7%.
5. **Data źródła jest zapisywana w tej samej transakcji co dane** i widoczna w `GET /v1/datasets`.
6. **Historia zamiast nadpisywania.** `GET /v1/history/**` łączy usunięty kod z następcą. Powiązania znalezione tylko po nazwie mają `certain: false`.

## Rozważone alternatywy

- **Import w pełni automatyczny:** błąd w pliku źródłowym trafiłby od razu do użytkowników.
- **Usługa TERYT ws1:** stabilniejsza niż strona z formularzem, ale wymaga konta. Można ją dodać w `SourceClient` bez zmiany reszty.
- **Automatyczne pobieranie PRG:** archiwum ma 807 MB, a import kraju trwa ok. 9 minut, więc aplikacja tylko informuje o nowszej wersji.

## Consequences (Konsekwencje)

- Zmiana strony eTERYT może przerwać pobieranie. Wynik sprawdzenia zawiera wtedy błąd, a dane zostają bez zmian. Plik można nadal porównać i wgrać ręcznie.
- Import w tym samym roku zastępuje stan tego roku, więc zmiany w ciągu roku nie są widoczne w historii.
- Po imporcie TERC embeddingi przeliczają się same w tle (`TERC_REINDEX_AFTER_IMPORT`, domyślnie włączone). Błąd przeliczania, np. wyłączona Ollama, trafia tylko do logu i nie cofa importu. Nowe jednostki nie mają granicy, powierzchni ani ludności do czasu dodania tych danych.
- Blokada równoległych sprawdzeń i importów działa w obrębie jednej instancji aplikacji.
