# PROGRESS.md — Rejestr Checkpointów i Wznawiania Sesji AI

> **Instrukcja dla Agenta AI:** Ten plik służy do bezstratnego wznawiania pracy po wyczerpaniu tokenów lub restarcie sesji. Zawsze aktualizuj pole `Current Checkpoint` oraz sekcję `Active Session Handoff` przed każdym commitem.

## Bieżący Stan Projektu

- **Branch:** `master`
- **Current Checkpoint:** `CP-01`
- **Status:** `PENDING` (gotowy do rozpoczęcia implementacji)
- **Last Completed Checkpoint:** `NONE` (faza specyfikacji i przygotowania SKILL-i zakończona)

## Active Session Handoff (Notatki dla kolejnej sesji agenta)

- **Co jest gotowe:** Kompletna specyfikacja w `APPLICATION_DESCRIPTION.md`, reguły w `AGENTS.md`, skrypt walidacyjny `scripts/verify-checkpoint.sh` oraz zestaw 5 wyspecjalizowanych SKILL-i w `.agents/skills/`.
- **Następny dokładny krok (`CP-01`):**
  1. Wczytaj skille `tdd-checkpoint-workflow` oraz `android-build-and-qa`.
  2. Utwórz Gradle Wrapper (Gradle 8.10+), `settings.gradle.kts` z modułami `:niimbot-protocol`, `:label-engine`, `:app` oraz `gradle/libs.versions.toml`.
  3. Skonfiguruj `ktlint` i `detekt` we wszystkich modułach oraz pierwszy test weryfikacyjny w każdym module.
  4. Uruchom `./scripts/verify-checkpoint.sh`, zaktualizuj ten plik (`CP-01` -> `[x] DONE`, `Current Checkpoint: CP-02`) i wykonaj commit `checkpoint(CP-01): initialize multi-module Android project with static analysis`.

---

## Lista Checkpointów (`CP-01` .. `CP-12`)

- [ ] **CP-01** — Inicjalizacja projektu wielomodułowego Gradle (`:niimbot-protocol`, `:label-engine`, `:app`), Version Catalog, Detekt, ktlint, Android Lint.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `android-build-and-qa`
- [ ] **CP-02** — Port `niimbluelib` cz. 1 (`:niimbot-protocol`): ramki `0x55 0x55 .. 0xAA 0xAA`, XOR checksum, koder/dekoder pakietów, `Connect (0xC1)`, `Heartbeat (0xDC)`, `PrinterInfo (0x40)`, `RfidInfo (0x1A)` + katalog SKU -> `LabelSpec`.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `niimbot-protocol-port`
- [ ] **CP-03** — Port `niimbluelib` cz. 2 (`:niimbot-protocol`): kodowanie wierszy `0x84` / `0x83` / `0x85`, `B1PrintTask` (203 DPI, 384 px) oraz `B1ProPrintTask` (300 DPI, 567 px), obsługa kopii, gęstości i anulowania + `FakePrinterTransport`.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `niimbot-protocol-port`
- [ ] **CP-04** — Silnik układu etykiety (`:label-engine`): katalog 11 rozmiarów `LabelSpec`, wyliczanie geometrii i grupowego centrowania `[Tekst + Ikona]`, auto-shrink w trybie prostym, formatowanie daty (`DateOrder` + `DateSeparator`), przesunięcia obrazu o `imageNudgeStepPx`.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `label-canvas-renderer`
- [ ] **CP-05** — Renderowanie bitmap 1-bit (`:label-engine` + `:app`): konwersja obrazu do grayscale + dithering Floyd-Steinberg, renderowanie tekstu, ikon wektorowych, wygiętej daty po dolnym łuku okręgu (`ROUND`) oraz inwersja `Negatyw` z maską kształtu etykiety.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `label-canvas-renderer`
- [ ] **CP-06** — Trwałość danych i i18n (`:app`): `AppSettingsRepository` (Jetpack DataStore — zapis natychmiastowy), baza Room `SavedTemplateDao` (zamrożone szablony odporne na zmiany ustawień), zasoby językowe PL/EN + `AppCompatDelegate.setApplicationLocales`.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `senior-friendly-compose-ui`
- [ ] **CP-07** — Transporty sprzętowe Android (`:app`): `BleGattPrinterTransport` (`e7810a71...` / `bef8d6c9...`), `ClassicSppPrinterTransport`, `UsbSerialPrinterTransport` (`0x3513`, aktywny tylko w trybie zaawansowanym) + `PrinterConnectionManager`.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `niimbot-protocol-port`
- [ ] **CP-08** — Zasoby wizualne druku (`:app`): 5 czcionek OFL w `res/font/` (`Atkinson Hyperlegible` jako domyślna, `Roboto`, `Nunito`, `Merriweather`, `Patrick Hand`) z polskimi znakami oraz >= 48 monochromatycznych ikon wektorowych w 8 kategoriach żywności/mrożenia.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `label-canvas-renderer`
- [ ] **CP-09** — UI Compose (`StartScreen` + `SettingsScreen`): maszyna stanów BT/USB/RFID (zablokowany rozmiar po odczycie RFID, wygaszony START przed wyborem z `Select` gdy brak RFID, USB i Galeria tylko w trybie zaawansowanym) oraz auto-zapis Ustawień z dynamiczną sekcją zaawansowaną.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `senior-friendly-compose-ui`
- [ ] **CP-10** — UI Compose (`EditorScreen` + `LabelSessionViewModel`): zachowanie projektu przy wejściu w Ustawienia, pasek dolny unoszący się nad klawiaturą (`imePadding`), panel ikon z re-centrowaniem, czerwony przycisk `Usuń datę`, Photo Picker + 4 kierunki przesuwania obrazu + panel `Tekst` w trybie zaawansowanym.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `senior-friendly-compose-ui`, `label-canvas-renderer`
- [ ] **CP-11** — UI Compose (`PrintScreen` + `GalleryScreen`): podgląd 1:1, kopie `-/input/+`, checkbox `Negatyw`, `Wydrukuj` z postępem i błędami, `Zapisz` w trybie zaawansowanym; Galeria z wyszarzonymi niepasującymi szablonami na samym końcu, dialog potwierdzenia `Usuń`, `Edytuj`, `Drukuj`.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `senior-friendly-compose-ui`
- [ ] **CP-12** — Integracja End-to-End, audyt dostępności (rozmiary przycisków >= 56/64 dp, kontrast WCAG AAA), testy nawigacji i budowa instalowalnego pliku APK (`assembleDebug` + podpisany `assembleRelease`).
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `android-build-and-qa`, `senior-friendly-compose-ui`
