# ADR-012: Literówki w adresach poprawiane tylko z potwierdzeniem w PRG

- **Status:** Zaakceptowano
- **Data:** 2026-12-29
- **Zakres:** `AddressTypoCorrector`, `AddressVerificationService`, `POST /v1/verify-address/parse` i funkcje, które z niego korzystają (geokodowanie, pliki CSV, narzędzie AI `verifyAddress`)

## Context (Kontekst)

Parser porównywał nazwy dokładnie, więc jedna zła litera („Mickewicza”) kończyła się brakiem ulicy lub miejscowości. Poprawianie na siłę jest groźniejsze: „Wolska” i „Polska” różnią się jedną literą, a potwierdzenie złego adresu jest gorsze niż brak odpowiedzi.

## Decision (Decyzja)

1. **Tylko gdy zwykłe rozpoznanie jest niepełne.** Poprawny adres nigdy nie jest zmieniany.
2. **Mały zbiór porównań:** ulice rozpoznanej miejscowości i miejscowości z podanego kodu pocztowego, nigdy cały rejestr.
3. **Jedna pomyłka w jednym słowie** (litera brakująca, dodana, zmieniona lub zamieniona z następną), nie w pierwszej literze, w nazwie co najmniej pięcioliterowej.
4. **Ulica, która istnieje gdziekolwiek w Polsce, nie jest literówką.** Najpewniej po prostu nie ma jej w tej miejscowości.
5. **Wymagany dowód:** poprawka jest przyjmowana, gdy prowadzi do dokładnie jednego budynku istniejącego w PRG. Inaczej wynik jest taki jak bez poprawki.
6. **Status `PARTIAL`, nigdy `SUCCESS`.** `cityName` i `streetName` mają nazwy z rejestru, `rawAddress` tekst wpisany, więc klient widzi różnicę. Format odpowiedzi się nie zmienia.

## Rozważone alternatywy

- **`pg_trgm` na całym rejestrze:** podobieństwo krótkich nazw jest mylące („Polna” i „Rolna”), a wynik nie ma dowodu.
- **Model językowy:** wolny i niedeterministyczny.
- **Nowe pole `corrected`:** czytelniejsze, ale zmienia format odpowiedzi. Można je dodać później.

## Consequences (Konsekwencje)

- Bez zaimportowanych adresów województwa literówki nie są poprawiane.
- Dwie literówki w jednym adresie nie są poprawiane.
- Nierozpoznany adres sprawdza się dłużej: w Warszawie ok. 170–240 ms zamiast 50 ms. Liczba prób jest ograniczona do 10.
