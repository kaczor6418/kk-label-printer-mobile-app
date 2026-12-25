---
name: tdd-checkpoint-workflow
description: >-
  Enforces the project's strict Test-Driven Development (Red-Green-Refactor) loop,
  direct master branch checkpoint commits, token-efficient session resumption via
  PROGRESS.md, and mid-checkpoint recovery on context exhaustion. Activate at the
  start of every coding session and before every commit.
---

# TDD & Checkpoint Workflow Skill

Ten skill definiuje obowiązkowy proces pracy nad każdym checkpointem (`CP-01` .. `CP-12`) w projekcie **KK Label Printer**, minimalizując zużycie tokenów i gwarantując brak utraty postępu.

## 1. Wznowienie Sesji (Minimalizacja Zużycia Tokenów)

1. Przeczytaj [PROGRESS.md](../../../PROGRESS.md) i sprawdź pole `Current Checkpoint` oraz sekcję `Active Session Handoff`.
2. Uruchom w jednym wywołaniu:
   ```bash
   git status -s && git log -n 5 --oneline
   ```
3. **Zasada izolacji kontekstu:**
   - NIE skanuj drzewa plików ukończonych modułów (`[x] DONE`).
   - Przeczytaj w [APPLICATION_DESCRIPTION.md](../../../APPLICATION_DESCRIPTION.md) tylko sekcje dotyczące bieżącego checkpointu oraz wczytaj dedykowany skill techniczny przypisany do tego checkpointu w `PROGRESS.md`.

## 2. Ścisły Cykl TDD (Red -> Green -> Refactor)

Dla każdego wymagania w ramach aktywnego checkpointu wykonaj dokładnie trzy fazy:

1. **RED (Najpierw Test):**
   - Utwórz lub rozszerz klasę testową w `src/test/` (np. `PacketCodecTest.kt`, `LabelLayoutEngineTest.kt`, `StartScreenTest.kt`).
   - Nazwij testy jednoznacznie: `` `given rfid detected when start screen rendered then label size select is hidden` ``.
   - Uruchom szybki test jednego modułu:
     ```bash
     ./gradlew :<module>:test --tests "*NazwaTestu*" --console=plain --quiet
     ```
   - Potwierdź, że test **nie przechodzi** (lub nie kompiluje się z powodu braku klasy docelowej).
2. **GREEN (Minimalna Implementacja):**
   - Napisz minimalny kod produkcyjny w `src/main/` spełniający warunki testu.
   - Ponownie uruchom powyższą komendę testową i potwierdź wynik `BUILD SUCCESSFUL`.
3. **REFACTOR (Czystość Kodu i Statyczna Analiza):**
   - Usuń duplikacje, wydziel stałe i uruchom szybką weryfikację modułu:
     ```bash
     ./scripts/verify-checkpoint.sh --fast :<module>
     ```

## 3. Zamknięcie Checkpointu i Commit na `master`

Gdy wszystkie wymagania danego checkpointu `CP-XX` mają pokrycie w testach:

1. Uruchom pełną bramkę jakości:
   ```bash
   ./scripts/verify-checkpoint.sh
   ```
   *(Jeśli którykolwiek krok — testy, `ktlintCheck`, `detekt`, `lintDebug`, `assembleDebug` — zgłosi błąd, napraw go przed commitem).*
2. Zaktualizuj [PROGRESS.md](../../../PROGRESS.md):
   - Zmień `- [ ] **CP-XX**` na `- [x] **CP-XX**`.
   - Ustaw `Current Checkpoint: CP-(XX+1)` oraz `Last Completed Checkpoint: CP-XX`.
   - Zaktualizuj `Active Session Handoff` z dokładną instrukcją pierwszego kroku dla `CP-(XX+1)`.
3. Zatwierdź zmiany bezpośrednio na gałęzi `master`:
   ```bash
   git checkout master
   git add -A
   git commit -m "checkpoint(CP-XX): <krótki opis zrealizowanego zakresu>"
   ```

## 4. Procedura Awaryjna przy Wyczerpywaniu Tokenów / Kontekstu

Jeżeli w trakcie długiego checkpointu (np. rozbudowane UI lub zasoby) kontekst rozmowy zbliża się do limitu, a cały checkpoint nie jest jeszcze gotowy:

1. Doprowadź bieżący plik do stanu kompilowalnego.
2. Wpisz w sekcji `Active Session Handoff` w `PROGRESS.md`:
   - które podzadania i testy w `CP-XX` są już gotowe (`GREEN`),
   - który plik / test jest aktualnie w fazie `RED` lub następny w kolejce.
3. Wykonaj tymczasowy commit na `master`:
   ```bash
   git add -A
   git commit -m "wip(CP-XX): <dokładny stan podzadania do wznowienia>"
   ```
Dzięki temu następny agent wznowi pracę w mniej niż 30 sekund bez utraty dotychczasowych tokenów.
