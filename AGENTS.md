---
description: Nadrzędne reguły pracy agentów AI w projekcie KK Label Printer (TDD, checkpointy na masterze, oszczędność tokenów).
---

# AGENTS.md — Reguły Pracy Agenta AI (`KK Label Printer`)

## 1. Źródło Prawdy i Oszczędność Tokenów (PRZECZYTAJ NAJPIERW)

1. **Jedynym źródłem wymagań** jest plik [APPLICATION_DESCRIPTION.md](./APPLICATION_DESCRIPTION.md). Nie wymyślaj funkcji spoza specyfikacji i nie interpretuj wymagań swobodnie.
2. **Protokół startu / wznowienia sesji (Ochrona tokenów):**
   - Na początku każdej sesji przeczytaj **wyłącznie**: `PROGRESS.md` oraz uruchom `git status -s && git log -n 5 --oneline`.
   - **ZAKAZ pełnego skanowania repozytorium:** NIE czytaj plików z modułów i checkpointów oznaczonych w `PROGRESS.md` jako `[x] DONE`, chyba że potrzebujesz sprawdzić publiczny interfejs bezpośredniej zależności.
   - Przeczytaj tylko właściwy `SKILL.md` z tabeli routingu poniżej dla aktualnie aktywnego checkpointu (`IN_PROGRESS` lub pierwszego `PENDING`).

## 2. Obowiązkowe Zasady Inżynieryjne

1. **Gałąź `master`:** Cała praca odbywa się bezpośrednio na gałęzi `master`. Nie twórz feature-branchy.
2. **Ścisłe TDD (Test-Driven Development):**
   - **Krok 1 (RED):** Napisz test jednostkowy lub test Compose UI definiujący wymagane zachowanie. Uruchom test i potwierdź, że **nie przechodzi**.
   - **Krok 2 (GREEN):** Napisz minimalny kod produkcyjny sprawiający, że test przechodzi.
   - **Krok 3 (REFACTOR + Clean Code):** Uporządkuj kod zgodnie ze skillem `clean-code-and-review` (zakaz `!!` w `src/main/`, brak alokacji w pętlach/Canvas, downsampling bitmap, `Dispatchers.IO`/`Default`, małe czytelne funkcje z jednostkami w nazwach), zachowując zielone testy i czystą analizę statyczną (`ktlint`, `detekt`).
   - **Krok 4 (CODE REVIEW):** Każdy checkpoint przed commitem na `master` przechodzi niezależne Code Review (`git diff HEAD`) pod kątem czytelności, optymalizacji i zgodności ze specyfikacją.
3. **Commit co Checkpoint i Odzyskiwanie po Wyczerpaniu Tokenów:**
   - Po zrealizowaniu kryteriów akceptacji bieżącego checkpointu uruchom `./scripts/verify-checkpoint.sh`.
   - Dopiero gdy skrypt zakończy się kodem `0`, zaktualizuj `PROGRESS.md` (oznacz checkpoint jako `[x] DONE`, wpisz skrót zmian i wskaż kolejny checkpoint) i wykonaj commit na `master`:
     `git add -A && git commit -m "checkpoint(CP-XX): <zwięzły opis>"`
   - Jeśli zbliżasz się do limitu kontekstu/tokenów w trakcie dużego checkpointu, zapisz dokładny stan podzadań w sekcji `Active Session Handoff` w `PROGRESS.md` i wykonaj WIP commit `wip(CP-XX): <stan podzadania>`, aby kolejny agent kontynuował bez utraty pracy.

## 3. Tabela Routingu SKILL-i (wczytuj na żądanie)

| Zakres prac / Checkpointy | Wymagany Skill (`.agents/skills/...`) |
| :--- | :--- |
| Cykl TDD, aktualizacja `PROGRESS.md`, commity na `master`, wznawianie sesji (`CP-01..CP-12`) | `tdd-checkpoint-workflow` |
| Czysty kod, brak błędów optymalizacyjnych (RAM/CPU/Compose/BLE) i niezależne Code Review (`CP-01..CP-12`) | `clean-code-and-review` |
| Inicjalizacja Gradle, Detekt, ktlint, Lint, budowanie APK (`CP-01`, `CP-08`, `CP-12`) | `android-build-and-qa` |
| Port `MultiMote/niimbluelib` dla B1 (203 DPI) i B1 Pro (300 DPI), BLE/SPP/USB (`CP-02`, `CP-03`, `CP-07`) | `niimbot-protocol-port` |
| Geometria etykiet, centrowanie `[Tekst + Ikona]`, data po łuku, negatyw, dithering (`CP-04`, `CP-05`) | `label-canvas-renderer` |
| Ekrany Jetpack Compose + Material 3 dla seniorów, DataStore, Room, i18n PL/EN (`CP-06`, `CP-09..CP-11`) | `senior-friendly-compose-ui` |
| Audyt wizualny UX/UI, estetyka Material Design 3 (`m3.material.io`), ocena zrzutów ekranu i raport `UX_AUDIT.md` | `ux-material3-auditor` |
