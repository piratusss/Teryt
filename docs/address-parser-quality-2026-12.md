# Jakość parsera adresów (2026-12-29)

Sprawdzono `POST /v1/verify-address/parse` na prawdziwych adresach PRG z całej Polski, po 500 z każdego województwa. Każdy adres zapisano w jednym z 22 wariantów, tak jak piszą ludzie. Wcześniejsze testy obejmowały tylko dolnośląskie.

## Wynik

Próbka kontrolna 8000 adresów, wylosowana po zakończeniu poprawek:

| | Przed | Po |
|---|---|---|
| Dobrze | 77,0% | **98,5%** |
| Bez pewnej odpowiedzi | 21,7% | 1,4% |
| **Zła odpowiedź podana jako pewna** | 98 (1,23%) | **7 (0,09%)** |
| Mediana czasu, 8 zapytań naraz | 36 ms | 45 ms |

„Zła odpowiedź podana jako pewna” to status `SUCCESS` albo `buildingExists: true` przy innym adresie niż prawdziwy. Od 2026-12-30 kod pocztowy z innej gminy daje `PARTIAL`, więc z tych 7 odpowiedzi status `SUCCESS` mają już tylko 2.

Warianty mają zbliżoną liczność, więc procenty opisują odporność na różne zapisy, a nie częstość błędów u prawdziwych użytkowników.

| Wariant | Przykład | Przed | Po |
|---|---|---|---|
| Pełny adres | `ul. Polna 7, 59-700 Bolesławiec` | 99,3% | 99,5% |
| Kod bez kreski | `59700` | 54,2% | 99,8% |
| Kraj na końcu | `..., Polska` | 58,8% | 100% |
| Mieszkanie | `12 lokal 4`, `12 m. 4`, `12/4` | 72,9% | 99,8% |
| Nazwisko przed imieniem | `Mickiewicza Adama` | 0% | 99,6% |
| Skrót tytułu | `rtm.`, `bp.`, `św.` | 88,4% | 98,6% |
| Skrót miejscowości | `Ostrów Wlkp.` | 0% | 100% |
| Literówka w ulicy | `Mickewicza` | 0% | 98,3% |
| Literówka w miejscowości | `Bolesławeic` | 0% | 99,0% |
| Bez kodu pocztowego | `Zawada 5` | 77,7% | 77,7% |
| Ulica, której tam nie ma | | 100% | 100% |

Bez kodu pocztowego wiele wsi ma tę samą nazwę, więc `AMBIGUOUS` jest właściwą odpowiedzią.

## Najważniejsze naprawione błędy

- Kod `22672` był zwracany jako **numer domu**.
- `23-107 Bystrzyca Nowa 33` dawało ulicę Nową w innej Bystrzycy, mimo zgodnego kodu pocztowego.
- `ul. Klonowa 6, 24-100 Góra Pułaska` (literówka) potwierdzało budynek we wsi Góra, w innej części kraju.
- `lokal` i `mieszkania` gubiły numer mieszkania.
- Numery `8Ł`, `10/A`, `10BL1`, `5-oficyna` i `A8` nie były rozpoznawane.
- Z dwóch ulic o tej samej nazwie wybierana jest ta, przy której istnieje podany numer.

## Co zostało

- Wieś z literówką, która jest nazwą innej istniejącej wsi (`Borsk 7A, 22-315 Borsk`), ma `buildingExists: true`, choć kod pocztowy do niej nie pasuje: 4 z 7 pozostałych pomyłek. Ostrzega o tym status `PARTIAL`.
- Bez kodu pocztowego literówka w ulicy nie jest poprawiana, gdy kilka miejscowości ma tę samą nazwę (`Aleje Jerozolimskei 65/79, Warszawa`).
- Dwie literówki w jednym adresie i numery z odstępem (`60-oficyna prawa`).
