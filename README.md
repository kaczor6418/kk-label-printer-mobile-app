# Etykier

**Nowoczesna, w 100% lokalna aplikacja Android do projektowania i drukowania etykiet na drukarkach termicznych Niimbot B1 (203 DPI) oraz Niimbot B1 Pro (300 DPI).**

Zaprojektowana przede wszystkim do **etykietowania domowych przetworów oraz żywności do mrożenia**. Łączy nowoczesną, lekką estetykę **Google Material Design 3** (motyw Jasny / Ciemny / Systemowy) z prostym przepływem ekranów i wysokim kontrastem **WCAG AAA**, dzięki czemu jest wygodna zarówno dla młodszych użytkowników, jak i dla osób starszych — bez kont, bez chmury i bez reklam.

---

## Spis treści

- [Dostępne funkcje](#dostępne-funkcje)
- [Architektura i struktura projektu](#architektura-i-struktura-projektu)
- [Stack technologiczny](#stack-technologiczny)
- [Wymagania i konfiguracja środowiska](#wymagania-i-konfiguracja-środowiska)
- [Budowanie, testy i instalacja](#budowanie-testy-i-instalacja)
- [Tryb wirtualnej drukarki (Debug Demo)](#tryb-wirtualnej-drukarki-debug-demo)
- [Dostępne skrypty](#dostępne-skrypty)
- [Credits i podziękowania (Open Source)](#credits-i-podziękowania-open-source)

---

## Dostępne funkcje

### Tryb Prosty (domyślny)
- **Łączność Bluetooth bez konfiguracji:** obsługa **BLE GATT** z automatycznym fallbackiem na **Classic Bluetooth SPP (RFCOMM)** dla dwumodowych drukarek Niimbot B1 / B1 Pro oraz aktywny monitoring zerwania połączenia z bezpiecznym powrotem do ekranu startowego.
- **Automatyczne wykrywanie etykiety (RFID) + ręczny wybór:** odczyt rozmiaru rolki z chipu RFID (z blokadą przypadkowej zmiany) lub wybór z katalogu **11 obsługiwanych rozmiarów** (prostokątne, kwadratowe i okrągłe) z ikonami kształtu.
- **Inteligentny Edytor WYSIWYG:**
  - Automatyczne wyśrodkowanie tekstu oraz **71 wbudowanych czarno-białych ikon żywności** w 6 kategoriach (*Owoce, Warzywa, Mięso i ryby, Zupy i dania, Nabiał i wypieki, Zioła i miód*) z grupowym centrowaniem `[Tekst + Ikona]`.
  - Pływający pasek narzędzi unoszący się nad klawiaturą ekranową (IME).
  - Dodawanie i usuwanie bieżącej daty jednym kliknięciem — w lewym dolnym rogu na etykietach prostokątnych/kwadratowych oraz **wygiętej po dolnym łuku** na etykietach okrągłych.
  - Czytelna czcionka domyślna **Atkinson Hyperlegible** (zaprojektowana dla maksymalnej czytelności, pełny zestaw polskich znaków `ąćęłńóśźżĄĆĘŁŃÓŚŹŻ`).
- **Ekran Druku 1:1:**
  - Dokładny podgląd wydruku (z przycinaniem do fizycznej szerokości głowicy `384 px` / `567 px`).
  - Wybór liczby kopii (`- / pole tekstowe / +`, zakres `1–99`), przełącznik **Negatyw** (inwersja wyłącznie wewnątrz kształtu etykiety), blokada wydruku pustej etykiety oraz modal postępu z możliwością anulowania.
- **Personalizacja bez przeładowywania ekranu:**
  - Natychmiastowe przełączanie języka **Polski / English** w miejscu (bez mignięcia ekranu).
  - Wybór motywu **Jasny / Ciemny / Systemowy** (Edge-to-Edge Material Design 3).
  - Natychmiastowy zapis zmian w Ustawieniach (Jetpack DataStore) bez utraty aktualnie edytowanego projektu.

### Tryb Zaawansowany (włączany w Ustawieniach)
- **Drukowanie po kablu USB-C (OTG):** obsługa szeregowych adapterów USB dla drukarek Niimbot.
- **Zdjęcia z galerii telefonu:** import przez Android Photo Picker, konwersja do skali szarości z **ditheringiem Floyd-Steinberg (1-bit)**, skalowanie, wyśrodkowanie, dopasowanie do etykiety oraz precyzyjne przesuwanie w 4 kierunkach o konfigurowalny skok (`px`).
- **Pełne formatowanie tekstu:** swobodne przesuwanie tekstu palcem po etykiecie, wybór jednej z **5 wbudowanych czcionek**, zmiana rozmiaru (`8–72 pt`) oraz stylów **`B` / `I` / `U`**.
- **Galeria zapisanych szablonów (Room):**
  - Zapisywanie gotowych etykiet jako „zamrożonych” szablonów (zmiany domyślnych ustawień nie psują wcześniej zapisanych projektów).
  - Automatyczne odświeżanie daty do dzisiejszej przy wczytywaniu szablonu z datą do edycji lub druku.
  - Czytelny podział na szablony pasujące do obecnej rolki oraz wyszarzoną sekcję *„Elementy niepasujące do etykiety”* na dole listy.
- **Dodatkowe parametry druku i daty:** kolejność daty (`DD-MM-RRRR`, `RRRR-MM-DD`, `MM-DD-RRRR`), separator (`-`, `.`, `/`, spacja) oraz intensywność wydruku (`1–5`).

---

## Architektura i struktura projektu

Projekt ma architekturę wielomodułową z czystym rozdziałem warstwy protokołu, silnika renderowania i UI Androida:

```text
kk-label-printer-mobile-app/
├── niimbot-protocol/             # Czysty moduł Kotlin/JVM: port protokołu Niimbot B1 (203 DPI) i B1 Pro (300 DPI)
├── label-engine/                 # Czysty moduł Kotlin/JVM: geometria etykiet, centrowanie, data po łuku, dithering 1-bit
├── app/                          # Moduł Android: Jetpack Compose (M3), BLE/SPP/USB, Room, DataStore, i18n PL/EN
│   ├── src/main/                 # Kod produkcyjny aplikacji Etykier
│   ├── src/debug/                # Debug-only wirtualna drukarka (--ez demo_printer true)
│   ├── src/release/              # No-op dla buildów release (zero kodu demo w APK dystrybucyjnym)
│   └── src/test/                 # Testy jednostkowe, Robolectric Compose UI, WCAG AAA i End-to-End (188 testów)
├── scripts/
│   ├── verify-checkpoint.sh      # Bramka jakości: testy + ktlint + detekt + Android Lint + APK
│   └── build_app_workflow.py     # Orkiestrator agentów AI (Implementer + Code Reviewer)
├── .agents/skills/               # Specjalistyczne instrukcje (SKILL-e) dla agentów AI (w tym ux-material3-auditor)
├── APPLICATION_DESCRIPTION.md    # Kompletna specyfikacja funkcjonalna i architektoniczna
├── UX_AUDIT.md                   # Raport audytu wizualnego UX / Material Design 3
├── AGENTS.md                     # Zasady pracy agentów AI (TDD, Clean Code, master)
└── PROGRESS.md                   # Rejestr checkpointów projektu (CP-01..CP-20)
```

---

## Stack technologiczny

| Warstwa | Technologia / Biblioteka |
| :--- | :--- |
| **Język** | Kotlin `2.0.21` (JVM 17 / JDK 21) |
| **UI & Design System** | Jetpack Compose (BOM `2024.10.01`), **Material Design 3**, Edge-to-Edge |
| **Nawigacja i stan** | Navigation Compose `2.8.5`, Lifecycle ViewModel + `StateFlow`, Kotlin Coroutines `1.9.0` |
| **Trwałość danych** | Room `2.6.1` (KSP) dla szablonów Galerii, Jetpack DataStore Preferences `1.1.1` dla Ustawień |
| **Komunikacja sprzętowa** | Android BLE GATT, Classic Bluetooth RFCOMM (SPP), [`usb-serial-for-android`](https://github.com/mik3y/usb-serial-for-android) `3.8.0` |
| **Protokół drukarki** | Własny port Kotlin/JVM (`:niimbot-protocol`) na bazie `MultiMote/niimbluelib` |
| **Silnik graficzny** | Własny moduł `:label-engine` + Android Canvas / StaticLayout / 1-bit Floyd-Steinberg dithering |
| **Budowanie** | Gradle `8.11.1`, Android Gradle Plugin `8.7.3`, Version Catalog (`gradle/libs.versions.toml`) |
| **Jakość kodu** | `ktlint` (`12.1.2`), `Detekt` (`1.23.7`), Android Lint |
| **Testowanie** | JUnit 4, Robolectric `4.14.1` (GraphicsMode NATIVE), Compose UI Test, MockK `1.13.13`, Turbine `1.2.0` |
| **Platforma docelowa** | Android `8.0+` (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`) |

---

## Wymagania i konfiguracja środowiska

### 1. Wymagane narzędzia
1. **Java JDK 21 (lub JDK 17 LTS)** — Gradle 8.x oraz AGP 8.7 wymagają wersji LTS (JDK 17 lub 21).
2. **Android SDK** (`ANDROID_HOME=~/Android/Sdk`) z komponentami:
   - `platforms;android-35`
   - `build-tools;35.0.0`
   - `platform-tools` (`adb`)
3. **Git** oraz **Python 3.10+** (do skryptu orkiestracji `scripts/build_app_workflow.py`).
4. *(Opcjonalnie)* **`scrcpy`** — podgląd ekranu fizycznego telefonu na monitorze podczas testów druku BT/USB.

### 2. Szybka konfiguracja na Arch Linux

```bash
# Java 21 LTS, adb, reguły udev dla urządzeń Android/USB oraz scrcpy
sudo pacman -S jdk21-openjdk android-tools android-udev scrcpy
sudo archlinux-java set java-21-openjdk

# Instalacja Android CLI i pobranie Android SDK do ~/Android/Sdk
curl -fsSL https://dl.google.com/android/cli/latest/linux_x86_64/install.sh | bash
~/.local/bin/android sdk install "platforms;android-35" "build-tools;35.0.0" "platform-tools"
```

Zmienne środowiskowe (`~/.bashrc` lub `~/.zshrc`):
```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$PATH:$HOME/.local/bin:$ANDROID_HOME/platform-tools"
```

---

## Budowanie, testy i instalacja

### 1. Testy i analiza statyczna
```bash
# Pełna weryfikacja wszystkich 3 modułów (testy + ktlint + detekt + Android Lint + APK):
./scripts/verify-checkpoint.sh

# Ręczne uruchomienie testów i narzędzi jakości dla :app:
./gradlew :app:ktlintCheck :app:detekt :app:testDebugUnitTest :app:lintDebug

# Automatyczne formatowanie kodu (ktlint):
./gradlew ktlintFormat
```

### 2. Budowanie plików instalacyjnych `.apk`
```bash
# Wariant deweloperski (debug):
./gradlew :app:assembleDebug

# Wariant dystrybucyjny (podpisany release):
./gradlew :app:assembleRelease
```

Wygenerowane pliki APK znajdziesz w:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

> **Podpisywanie wariantu `release`:** `signingConfigs.release` w [app/build.gradle.kts](./app/build.gradle.kts) odczytuje dane klucza kolejno ze zmiennych środowiskowych (`KK_RELEASE_STORE_FILE`, `KK_RELEASE_STORE_PASSWORD`, `KK_RELEASE_KEY_ALIAS`, `KK_RELEASE_KEY_PASSWORD`), następnie z lokalnego pliku `keystore.properties` (ignorowanego przez Git), a w razie ich braku używa lokalnego keystore lub klucza `debug` jako fallbacku. **Przed publikacją poza własnym użytkiem wygeneruj własny prywatny keystore i nie używaj domyślnych haseł.**

### 3. Instalacja na telefonie przez USB (`adb`)
```bash
adb devices
./gradlew :app:installDebug
# lub dla wersji release:
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## Tryb wirtualnej drukarki (Debug Demo)

Aby przetestować pełny przepływ wszystkich 5 ekranów (Start, Edytor, Druk, Galeria, Ustawienia) **bez fizycznej drukarki Niimbot**, wariant `debug` udostępnia wirtualną drukarkę `Niimbot B1 (Demo)` aktywowaną wyłącznie przez flagę uruchomieniową `adb`:

```bash
adb shell am start -n com.kk.labelprinter/.MainActivity --ez demo_printer true
```

*(Kod wirtualnej drukarki znajduje się wyłącznie w `app/src/debug/` i nie jest kompilowany do pakietów `release`.)*

---

## Dostępne skrypty

| Skrypt | Opis i użycie |
| :--- | :--- |
| [`scripts/verify-checkpoint.sh`](./scripts/verify-checkpoint.sh) | Główna bramka jakości (CI lokalne): uruchamia testy jednostkowe/UI, `ktlintCheck`, `detekt`, `lintDebug` oraz buduje `assembleDebug`. Obsługuje tryb szybki dla pojedynczego modułu: `./scripts/verify-checkpoint.sh --fast :niimbot-protocol` lub `./scripts/verify-checkpoint.sh --fast :label-engine`. |
| [`scripts/build_app_workflow.py`](./scripts/build_app_workflow.py) | Skrypt Python orkiestrujący autonomiczny cykl budowania checkpointów przez agenty AI (świeży kontekst na checkpoint, podział modeli `flash` / `pro`, automatyczne niezależne Code Review na `git diff --cached`, eskalacja przy błędach oraz bezstratne wznawianie z `PROGRESS.md`). |

Przykłady wywołania orkiestratora w Antigravity:
- `Uruchom workflow scripts/build_app_workflow.py z parametrem stop_after="CP-01"`
- `Uruchom workflow scripts/build_app_workflow.py z parametrem only=["CP-02", "CP-03"]`
- `Uruchom cały workflow scripts/build_app_workflow.py`

---

## Credits i podziękowania (Open Source)

Aplikacja **Etykier** powstała dzięki pracy społeczności Open Source — szczególne podziękowania należą się autorom poniższych projektów:

- **[MultiMote — `niimbluelib`](https://github.com/MultiMote/niimbluelib)**  
  Ogromne podziękowania dla **MultiMote** za inżynierię wsteczną i udostępnienie referencyjnej biblioteki TypeScript `niimbluelib`. Moduł `:niimbot-protocol` w niniejszym projekcie jest czystym portem Kotlin/JVM opartym na protokole, strukturach pakietów (`0x55 0x55 .. 0xAA 0xAA`, XOR checksum), kodowaniu wierszy bitmap, obsłudze RFID oraz sekwencjach druku opracowanych w `niimbluelib` dla drukarek Niimbot B1 i B1 Pro.
- **[mik3y — `usb-serial-for-android`](https://github.com/mik3y/usb-serial-for-android)**  
  Biblioteka sterowników USB Serial (MIT) wykorzystana do obsługi połączeń kablowych USB OTG.
- **Zestawy otwartych ikon wektorowych (71 ikon żywności):**
  - [Fluent Emoji High Contrast](https://github.com/microsoft/fluentui-emoji) (Microsoft, MIT)
  - [Game-Icons.net](https://game-icons.net/) (CC BY 3.0)
  - [IconPark Outline](https://github.com/bytedance/IconPark) (ByteDance, Apache 2.0)
  - [Tabler Icons](https://tabler.io/icons) (MIT)
  - [Material Design Icons (`@mdi/svg`)](https://pictogrammers.com/library/mdi/) (Apache 2.0)
- **Czcionki na licencji SIL Open Font License (OFL):**
  - **Atkinson Hyperlegible** (Braille Institute)
  - **Roboto**, **Nunito**, **Merriweather**, **Patrick Hand** (Google Fonts)
- **Google Android Jetpack & Material Design 3** ([m3.material.io](https://m3.material.io/)) — wytyczne projektowe, komponenty Compose oraz narzędzia programistyczne.
