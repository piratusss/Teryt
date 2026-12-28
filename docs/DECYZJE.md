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

## 7. Gałąź `feature/1.7-data-and-ai`

Nowe API, synchronizacja, narzędzia AI, dane i strona demo są na osobnej gałęzi, bez wypchnięcia. `master` się nie zmienił.

- **Do decyzji:** przegląd, scalenie i wydanie 1.7.0. Numer wersji w plikach to nadal 1.6.0.
- **Propozycja:** najpierw wydać 1.6.0 (punkt 2), potem scalić tę gałąź jako 1.7.0.

## 8. Konto w usłudze TERYT ws1 (opcjonalne)

Synchronizacja pobiera rejestry bez konta, przez formularz na stronie eTERYT. Działa, ale zmiana tej strony może ją przerwać. Oficjalna usługa jest stabilniejsza, tylko wymaga konta.

- **Co zrobić:** wysłać zgłoszenie e-mailem według instrukcji na [api.stat.gov.pl/Home/TerytApi](https://api.stat.gov.pl/Home/TerytApi). Login i hasło podać aplikacji przez zmienne środowiskowe, nie w repozytorium.
- **Propozycja:** założyć konto, jeśli synchronizacja ma działać na serwerze bez nadzoru.

## 9. Klucz do Banku Danych Lokalnych (opcjonalny)

Ludność 1995–2025 pobrano bez klucza. Darmowy klucz z [api.stat.gov.pl/Home/BdlApi](https://api.stat.gov.pl/Home/BdlApi) podnosi limity zapytań i przyda się dopiero przy pobieraniu kolejnych wskaźników.

## 10. Automatyczne sprawdzanie źródeł

Harmonogram jest wyłączony. Włącza go np. `SYNC_CRON="0 0 5 * * MON"` (poniedziałek, 5:00). Import zawsze wymaga zgody administratora.

- **Do zrobienia w Twojej bazie:** GUS ma 662 zmiany w ULIC względem pliku z 2026-11-25 (652 nowe ulice, 10 usuniętych). Import wypróbowano tylko na kopii bazy.
- Na tym komputerze Java nie ufa certyfikatowi antywirusa Norton. Aplikację trzeba uruchomić z `-Djavax.net.ssl.trustStoreType=Windows-ROOT`, inaczej sprawdzenie kończy się błędem `SSLHandshakeException`.

## 11. Granice historyczne

Archiwum PRG ma roczniki 2005–2025 (bez 2008), dzisiejszy plik ma 377 MB. Obecne granice zajmują w repozytorium 6,6 MB, więc każdy rocznik powiększyłby je na stałe o podobną wartość.

- **Propozycja:** nie dodawać wszystkich lat. Jeśli granice historyczne są potrzebne, zacząć od jednego rocznika i trzymać je poza repozytorium, jak adresy PRG.

## 12. Publikacja strony demo

Strona działa lokalnie i w trybie nagranym. Nie została nigdzie opublikowana. Wdrożenie z projektu demo (serwer, HTTPS, GitHub Pages) czeka na decyzję, gdzie ma działać.

## 10. Gałąź `feature/ai-registers-sonar-security`

Poprawki SonarQube, rejestry w asystencie, demo i zabezpieczenia są na lokalnej gałęzi, bez wypchnięcia.

Skany z 2026-12-27, na lokalnej kopii aplikacji i bazy:

| Skan | Wynik |
|---|---|
| SonarQube (domyślne reguły) | z 25 zgłoszeń zostały 2, oba opisane w punkcie 11 |
| Trivy (biblioteki) | 0 znanych podatności w 234 pakietach |
| ZAP (API, bez logowania) | 116 reguł bez uwag, żadnych luk typu wstrzyknięcie; znalezione błędy 500 poprawione |
| Nuclei | 0 podatności, 8 uwag informacyjnych, głównie o nagłówkach |

Skany ZAP i Nuclei nie obejmowały endpointów administratora po zalogowaniu. Po poprawkach nie były powtarzane.

- **Uwaga przy scaleniu:** przy starcie wykonają się dwie migracje danych: usunięcie nagłówka CSV z listy krajów i zamknięcie 1025 nakładających się wpisów SIMC z lat 2024–2025.
- **Do decyzji:** przegląd i scalenie.

## 11. Limit 32 MB na plik w profilu `local` (SonarQube `java:S5693`)

SonarQube zaleca najwyżej 8 MB. Plik ULIC z GUS ma 17 MB, więc niższy limit zablokowałby import. Pliki może wysyłać tylko administrator.

- **Propozycja:** oznaczyć oba zgłoszenia w SonarQube jako zaakceptowane.

## 12. Zgadywanie hasła administratora

Logowanie HTTP Basic nie ma limitu nieudanych prób. Profil `local` ma znane hasło `admin/admin` i nasłuchuje na wszystkich interfejsach, więc aplikację widać w sieci domowej. Profil `demo` nie ma domyślnych haseł.

- **Propozycja:** w profilu `local` nasłuchiwać tylko na `127.0.0.1`, a limit prób ustawić w reverse proxy. Nie zmieniłem tego sam, bo mogłoby to odciąć inne urządzenia, z których korzystasz.

## 13. Skrypty w treści stron demo

`Content-Security-Policy` musi dopuszczać `'unsafe-inline'`, bo skrypty stron `index.html` i `ai-map.html` są w ich treści. Dane z API trafiają na strony jako tekst, więc to tylko dodatkowa warstwa ochrony.

- **Propozycja:** przenieść skrypty do osobnych plików przy następnej zmianie tych stron.

## 14. Klienci MCP na tym komputerze

Odpowiedzi `/mcp` pobrane z tego samego Windows przychodzą uszkodzone: mają nagłówek `transfer-encoding: chunked`, a treść nie jest podzielona na części. `curl` kończy się wtedy błędem 56. Ta sama odpowiedź pobrana z kontenera jest poprawna, więc zmienia ją coś w systemie, prawdopodobnie ochrona sieci w Norton 360. Nie sprawdzałem tego przez wyłączenie Nortona.

- **Propozycja:** jeśli klient MCP nie łączy się z `localhost`, dodać w Nortonie wyjątek dla tego adresu.
