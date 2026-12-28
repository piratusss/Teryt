# Porównanie modeli AI (2026-12-28)

**Wniosek:** `qwen3.5:9b` zostaje modelem domyślnym. Jako jedyny zaliczył komplet pytań we wszystkich trzech przebiegach. Najciekawszą alternatywą jest `bonsai-2:9b`: zajmuje o połowę mniej pamięci i odpowiada szybciej, ale powtarzalnie myli się w dwóch pytaniach z 32.

## Modele lokalne

Każdy model dostał te same 32 pytania z `ai-eval`, z tymi samymi narzędziami, danymi i limitem 45 s. Embeddingi (`bge-m3`) działały na procesorze. Karta: AMD RX 7600S, 8 GB. Cztery najlepsze modele sprawdzono trzy razy, resztę raz.

| Model | Zaliczone | Średni czas | p95 | Kody zablokowane | Rozmiar pliku | Licencja |
|---|---|---:|---:|---:|---:|---|
| **`qwen3.5:9b`** (obecny) | **32, 32, 32** | 7,2 s | 17–19 s | 0 | 6,6 GB | Apache 2.0 |
| `gemma4:12b` | 32, 31, 31 | 10,3 s | 31–32 s | 0 | 8,0 GB | Apache 2.0 |
| `bonsai-2:9b` | 30, 30, 30 | 5,6 s | 13–15 s | 3 | 3,2 GB | Apache 2.0 |
| `mimo-v2.6:9b-q4_K_M` | 29, 29, 30 | 6,6 s | 17 s | 3 | 6,6 GB | MIT |
| `granite4.2:8b` | 29 | 7,8 s | 23 s | 2 | 5,3 GB | Apache 2.0 |
| `qwen3.5:4b` | 28 | 4,7 s | 11 s | 2 | 3,3 GB | Apache 2.0 |
| `lfm3:1.7b-q4_K_M` | 21 | 7,9 s | 24 s | 4 | 1,1 GB | LFM Open License |

„Kody zablokowane” to suma ze wszystkich przebiegów modelu: odpowiedzi z kodem, którego nie zwróciło żadne narzędzie, zatrzymane przez `TercOutputGuardrail`. **Żaden zmyślony kod nie dotarł do odpowiedzi.**

Słabe strony:

- **`gemma4:12b`** zajmuje 7,4 z 8 GB pamięci karty i jest najwolniejsza. W dwóch przebiegach nie zaliczyła `DATA-02` (ranking).
- **`bonsai-2:9b`** w każdym przebiegu podaje zmyślony kod w `REG-01` (symbol SIMC). `POP-01` (ludność) nie zaliczyła dwa razy, a `REG-06` raz.
- **`mimo-v2.6`** nigdy nie podał kodu Warszawy w `TYPO-01`, a w `REG-05` odpowiadał bez sprawdzenia w bazie.
- **`qwen3.5:4b`** odpowiedział na pytanie spoza dziedziny (`OOD-03`), zamiast odmówić.

Różnica jednego pytania między modelami mieści się w wahaniach. Zestaw powstawał przy pracy z `qwen3.5:9b`, a opisy narzędzi i instrukcje były sprawdzane na tym modelu, co może mu sprzyjać.

Inny model włącza zmienna `OLLAMA_CHAT_MODEL`, np. `OLLAMA_CHAT_MODEL=bonsai-2:9b`.

### Nowe, ale za duże na kartę 8 GB

`qwen3.8:27b` (18 GB), `inkling-2-mini` (19 GB), `flint-1.1` (24 GB), `qwen4:35b-a3b` (37 GB). Nie były testowane. Rozmiary pochodzą z [biblioteki Ollamy](https://ollama.com/search?c=tools&o=newest).

## Modele w chmurze

Nie były testowane, bo wymagają klucza i wysyłania pytań na zewnątrz. Ceny za milion tokenów w dniu porównania, z [cennika Google](https://ai.google.dev/gemini-api/docs/pricing) i [cennika Anthropic](https://platform.claude.com/docs/en/about-claude/pricing):

| Model | Wejście | Wyjście | Uwagi |
|---|---:|---:|---|
| `gemini-4-hydrogen` (obecny w profilu `cloud`) | 1,50 $ | 7,50 $ | Wydany 2026-11-12, bez daty wyłączenia |
| `gemini-helium` | 1,50 $ | 7,50 $ | Pozwala prawie wyłączyć rozumowanie, co może skrócić odpowiedzi |
| `gemini-3.8-flash` | 0,75 $ | 3,75 $ | Od 2027-01-01 cena 1,50 $ / 7,50 $ |
| `gemini-3.5-flash-lite` | 0,30 $ | 2,50 $ | Najtańszy z tych modeli Google |
| `claude-haiku-5-5` | 0,10 $ | 0,50 $ | Wymaga pominięcia `temperature`, a aplikacja wysyła `0.0`, więc potrzebna jest zmiana konfiguracji |

Modele Google z tabeli mają też bezpłatny próg. Do sprawdzenia w pierwszej kolejności: `gemini-3.5-flash-lite`, bo wystarczy ustawić `AI_CLOUD_CHAT_MODEL`.

`gemini-embedding-001` będzie działać do 2028-05-14, a następcą jest `gemini-embedding-2` ([lista wycofywanych modeli](https://ai.google.dev/gemini-api/docs/deprecations)). Zmiana wymaga ponownego przeliczenia embeddingów.

## Jak powtórzyć

```bash
OLLAMA_CHAT_MODEL=bonsai-2:9b ./mvnw test -Dgroups=ai-eval -Dsurefire.excludedGroups= -Dspring.profiles.active=local
```
