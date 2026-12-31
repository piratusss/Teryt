# ADR-012: Literówki i niezgodne kody pocztowe w adresach

- **Status:** Zaakceptowano
- **Data:** 2026-12-29, uzupełniono 2026-12-30
- **Zakres:** `AddressTypoCorrector`, `AddressVerificationService`, `POST /v1/verify-address/parse` i funkcje, które z niego korzystają (geokodowanie, pliki CSV, narzędzie AI `verifyAddress`)

## Context (Kontekst)

Parser porównywał nazwy dokładnie, więc jedna zła litera („Mickewicza”) kończyła się brakiem ulicy lub miejscowości. Poprawianie na siłę jest groźniejsze: „Wolska” i „Polska” różnią się jedną literą, a potwierdzenie złego adresu jest gorsze niż brak odpowiedzi.

## Decision (Decyzja)

1. **Tylko gdy zwykłe rozpoznanie jest niepełne.** Poprawny adres nigdy nie jest zmieniany.
2. **Mały zbiór porównań:** ulice rozpoznanej miejscowości i miejscowości z podanego kodu pocztowego, nigdy cały rejestr.
3. **Jedna pomyłka w jednym słowie** (litera brakująca, dodana, zmieniona lub zamieniona z następną), nie w pierwszej literze, w nazwie co najmniej pięcioliterowej.
4. **Ulica, która istnieje gdziekolwiek w Polsce, nie jest literówką.** Najpewniej po prostu nie ma jej w tej miejscowości.
5. **Wymagany dowód:** poprawka jest przyjmowana, gdy prowadzi do dokładnie jednego budynku istniejącego w PRG. Inaczej wynik jest taki jak bez poprawki.
6. **Status `PARTIAL`, nigdy `SUCCESS`, i pole `corrected: true`.** `cityName` i `streetName` mają nazwy z rejestru, a `rawAddress` tekst wpisany. Plik CSV z wynikami ma na końcu kolumnę `teryt_poprawiono_literowke`.
7. **Niezgodny kod pocztowy też daje `PARTIAL`.** Gdy budynek istnieje i ma kod w PRG, podany kod musi być jednym z jego kodów, także gdy to kod innej gminy. Samo porównanie z gminą nie wystarczało: `Marszałkowska 3/5, 00-001 Warszawa` było potwierdzane, choć ten budynek ma kod 00-624. Bez kodu budynku porównywana jest gmina: `Borsk 7A, 22-315 Borsk` wskazuje inne miejsce, a kodu spoza rejestru nie da się wtedy sprawdzić, więc nie zmienia statusu. `buildingExists` pozostaje `true`.
8. **Asystent AI dostaje gotową uwagę w polu `note`** narzędzia `verifyAddress`. Z samego statusu `qwen3.5:9b` nie wyciągał wniosków i dopisywał własne wyjaśnienia. `postalCode` w tym narzędziu to kod z rejestru, a kod wpisany przez użytkownika jest osobno, w `givenPostalCode`.

## Rozważone alternatywy

- **`pg_trgm` na całym rejestrze:** podobieństwo krótkich nazw jest mylące („Polna” i „Rolna”), a wynik nie ma dowodu.
- **Model językowy:** wolny i niedeterministyczny.

## Consequences (Konsekwencje)

- Bez zaimportowanych adresów województwa literówki nie są poprawiane.
- Kod skrytki pocztowej (np. 00-950) przy adresie budynku daje `PARTIAL`.
- Dwie literówki w jednym adresie nie są poprawiane.
- Nierozpoznany adres sprawdza się dłużej: w Warszawie ok. 170–240 ms zamiast 50 ms. Liczba prób jest ograniczona do 10.
