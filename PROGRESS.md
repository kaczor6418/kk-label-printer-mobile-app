# PROGRESS.md — Rejestr Checkpointów i Wznawiania Sesji AI

> **Instrukcja dla Agenta AI:** Ten plik służy do bezstratnego wznawiania pracy po wyczerpaniu tokenów lub restarcie sesji. Zawsze aktualizuj pole `Current Checkpoint` oraz sekcję `Active Session Handoff` przed każdym commitem.

## Bieżący Stan Projektu

- **Branch:** `master`
- **Current Checkpoint:** `CP-02`
- **Status:** `PENDING` (gotowy do rozpoczęcia implementacji `CP-02`)
- **Last Completed Checkpoint:** `CP-01` (szkielet wielomodułowy Gradle + ktlint + detekt + Android Lint + smoke testy)

## Active Session Handoff (Notatki dla kolejnej sesji agenta)

- **Co jest gotowe:**
  - Szkielet wielomodułowy Gradle (`8.11.1`) z `settings.gradle.kts` (`:niimbot-protocol`, `:label-engine`, `:app`) i `gradle/libs.versions.toml` (Kotlin `2.0.21`, AGP `8.7.3`, KSP `2.0.21-1.0.28`, Compose BOM `2024.10.01`).
  - Statyczna analiza `ktlint` (`.editorconfig`), `detekt` (`config/detekt/detekt.yml`) oraz `Android Lint` skonfigurowane we wszystkich modułach, wraz z testami dymnymi w `:niimbot-protocol`, `:label-engine` oraz `:app` (Robolectric Compose) i przejściem `./scripts/verify-checkpoint.sh`.
- **Następny dokładny krok (`CP-02`):**
  1. Wczytaj skille `tdd-checkpoint-workflow`, `niimbot-protocol-port` oraz `clean-code-and-review`, a w `APPLICATION_DESCRIPTION.md` sekcję 3.1–3.3.
  2. Rozpocznij od testów **RED** w `:niimbot-protocol/src/test/`: ramkowanie `0x55 0x55 .. 0xAA 0xAA`, XOR checksum, koder/dekoder pakietów, `Connect (0xC1)`, `Heartbeat (0xDC)`, `PrinterInfo (0x40)`, `RfidInfo (0x1A)` i mapowanie SKU -> `LabelSpec`.
  3. Zaimplementuj minimalny kod (**GREEN**), zrefaktoryzuj i zweryfikuj przez `./scripts/verify-checkpoint.sh --fast :niimbot-protocol` oraz pełne `./scripts/verify-checkpoint.sh`.

---

## Lista Checkpointów (`CP-01` .. `CP-12`)

- [x] **CP-01** — Inicjalizacja projektu wielomodułowego Gradle (`:niimbot-protocol`, `:label-engine`, `:app`), Version Catalog, Detekt, ktlint, Android Lint.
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
