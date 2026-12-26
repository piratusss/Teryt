# Import adresów PRG do `buildings` (P4-2, domyka P2-5)

Data: 2026-12-26. Status: zaakceptowany.

## Cel

`POST /v1/verify-address` i `/v1/verify-address/parse` mają odpowiadać na podstawie urzędowych adresów PRG. Dziś tabela `buildings` jest pusta, a API odpowiada `false`, choć nic nie sprawdziło.

**Poza zakresem:** kody pocztowe z PRG w `/v1/postcode` (P4-3), wyszukiwanie po współrzędnych, historia adresów, granice dzielnic, automatyczne pobieranie pliku.

**Nie może się zdarzyć:** potwierdzenie adresu, którego nie ma w PRG; utrata poprzednich danych po nieudanym imporcie.

## Dane źródłowe

`data/PRG-punkty_adresowe.zip` (807 MB, stan na 2026-12-23): 16 plików GML `NN_nazwa_*.gml`, razem 10,8 GB i 8 645 850 adresów. Zmierzone na całym pliku:

- W każdym pliku najpierw są `AD_Miejscowosc`, potem `AD_UlicaPlac`, potem `AD_PunktAdresowy`. Wystarczy jeden przebieg.
- Adres wskazuje miejscowość (`miejscowosc`) i opcjonalnie ulicę (`ulica2`) przez `xlink:href` do `gml:id`. Wszystkie odwołania są poprawne.
- Współrzędne: EPSG:2180, w `gml:pos` najpierw północ, potem wschód. `274352 391551` to `17.475939 50.326332` (długość, szerokość).
- `lokalnyId` jest unikalny w całym kraju.
- SIMC każdego adresu leży w województwie z nazwy pliku.

## Rozważone podejścia

| | Zalety | Wady |
|---|---|---|
| **A. Import strumieniowy w aplikacji (wybrany)** | bez rozpakowywania, status zadania, testy w projekcie | najwięcej kodu |
| B. Skrypt poza aplikacją | mało kodu | brak statusu i testów, osobne narzędzie |
| C. Migracja Flyway | brak nowego mechanizmu | ponad 1 GB w repozytorium, wolny start |

## Import

- `POST /api/admin/buildings/import?file=PRG-punkty_adresowe.zip&voivodeships=16` (rola ADMIN) zwraca `202` z zadaniem. Bez `voivodeships` importuje wszystkie województwa z archiwum.
- `file` to nazwa pliku w katalogu `prg.import.directory` (`PRG_IMPORT_DIR`, domyślnie `./data`). Ścieżka wychodząca poza katalog, brak pliku lub brak województwa w archiwum daje `400`. Drugi import w trakcie pierwszego daje `409`.
- `GET /api/admin/buildings/import/status/{jobId}` zwraca postęp, `GET /api/admin/buildings/import/report` ostatni import każdego województwa z odrzuconymi wierszami.
- Każde województwo to osobna transakcja: usunięcie starych wierszy, `COPY` do tabeli tymczasowej, `INSERT ... SELECT`. Błąd cofa tylko bieżące województwo i kończy zadanie jako `FAILED`; wcześniejsze zostają.
- **Bezpiecznik:** import województwa jest cofany, gdy nie załadował żadnego adresu albo odrzucił ponad 1%. Chroni to dane np. przy pustej tabeli SIMC.

### Reguły zapisu

| Pole | Reguła |
|---|---|
| Gmina (`teryt`) | z aktualnego SIMC (`year_to IS NULL`) po kodzie miejscowości, nie z PRG |
| Dzielnice pięciu miast | adres zostaje przy mieście, jak w PRG |
| `ulic` | tylko gdy ma 5 cyfr i istnieje w aktualnym ULIC; inaczej `NULL`, a nazwa ulicy zostaje w `street` |
| `house_no` / `house_no_norm` | oryginał / wielkie litery bez białych znaków |
| `post_code` | `NN-NNN` różny od `00-000`, inaczej `NULL` |
| `geom` | punkt w EPSG:4326 |
| Powtórzone adresy | zostają wszystkie |

Adres bez ulicy to `ulic IS NULL AND street IS NULL`. Wiersz bez SIMC, z nieznanym SIMC, bez numeru lub bez współrzędnych jest odrzucany i trafia do raportu.

## Weryfikacja

1. Województwo bierze się z SIMC, a gdy kod jest nieznany, z podanego kodu TERYT. Jeśli nie było importowane, wynik to `null`.
2. Nieznany SIMC daje `false`.
3. Dzielnica (SIMC `rm` 95/98) jest zamieniana na miasto (`rm` 96) o tych samych 4 pierwszych cyfrach kodu.
4. Podany TERYT musi zgadzać się na 6 pierwszych cyfrach z podaną miejscowością lub z miastem, inaczej `false`.
5. Z ulicą szuka tylko na tej ulicy, bez ulicy tylko wśród adresów bez ulicy.
6. Numery są porównywane po ujednoliceniu, a odpowiedź zwraca je tak, jak podał klient.

Pole `exists` może więc mieć wartość `null`. To zmiana kontraktu API, do opisania w `CHANGELOG.md`.

W `/parse`:

- Miejscowość bez ulic (`Tomisław 5`): adres potwierdzony w PRG ma status `SUCCESS`, a nie `PARTIAL`, bo niczego w nim nie brakuje.
- Gdy w tekście jest typ ulicy (`ul.`), a ulicy nie rozpoznano, `buildingExists = null`. Bez tego nieznana ulica mogłaby potwierdzić adres bez ulicy.
- `Polna 7/3` najpierw jest szukane jako budynek `7/3`. Gdy go nie ma, a istnieje budynek `7`, wynik to `houseNumber = 7`, `apartmentNumber = 3`, `buildingExists = true`. W PRG są 44 132 numery z ukośnikiem, więc kolejność ma znaczenie.

## Znane ograniczenia

- Zła dzielnica właściwego miasta nie jest wykrywana. Ok. 31 tys. adresów leży przy ulicach z kilku dzielnic.
- Ok. 680 adresów z ulicą bez poprawnego kodu nie da się potwierdzić po kodzie ulicy.
- W 1687 grupach powtórzonych adresów punkty dzieli ponad 1 km.
- Ponowny import zostawia w tabeli wolne miejsce do ponownego użycia, więc przejściowo zajmuje ona więcej.

## Decyzje wykonawcze (moje)

- Bez indeksu przestrzennego i po kodzie pocztowym, bo nic ich jeszcze nie używa. Dojdą z P4-3 lub wyszukiwaniem po współrzędnych.
- Stare indeksy `buildings` zastępuje jeden: `(simc, ulic, house_no_norm)`.
- Blokada równoległego importu działa w jednej instancji aplikacji, jak przy reindeksacji.

## Kryteria odbioru

- Opolskie: 231 301 adresów w pliku = załadowane + odrzucone; potem to samo dla kraju, 8 645 850.
- Odrzuconych w kraju jest 175 (brak SIMC), o ile rejestry są z 2026.
- Czas i rozmiar tabeli są zmierzone i zapisane w `docs/ROADMAP.md`.
