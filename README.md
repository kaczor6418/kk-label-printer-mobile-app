# KK Label Printer

Prosta, działająca w 100% lokalnie (bez chmury i kont) aplikacja na **Androida** do projektowania i drukowania etykiet na drukarkach termicznych **Niimbot B1 (203 DPI)** oraz **Niimbot B1 Pro (300 DPI)**.

Zaprojektowana przede wszystkim z myślą o **etykietowaniu domowych przetworów oraz żywności do mrożenia**, z dużym, czytelnym i przyjaznym interfejsem **dostosowanym dla osób starszych (seniorów)**.

---

## Najważniejsze funkcje aplikacji

- **Tryb Prosty (domyślny — idealny dla seniorów):**
  - Łączenie z drukarką przez **Bluetooth** (BLE GATT z fallbackiem Classic SPP).
  - Automatyczne wykrywanie rozmiaru etykiety przez **RFID** (z blokadą pomyłkowej zmiany rozmiaru) lub prosty wybór z listy, jeśli rolka nie ma RFID.
  - Automatyczne wyśrodkowanie tekstu i jednej z **>= 48 wbudowanych czarno-białych ikon żywności** (owoce, warzywa, grzyby, mięso, ryby, zupy, słoiki, mrożenie).
  - Dodawanie/usuwanie dzisiejszej daty jednym kliknięciem (w lewym dolnym rogu na prostokątach/kwadratach oraz **wygiętej po dolnym łuku** na etykietach okrągłych).
  - Domyślna czcionka **Atkinson Hyperlegible** (stworzona dla seniorów i słabowidzących, pełne polskie znaki `ąćęłńóśźż`).
  - Wybór liczby kopii (`- / input / +`), tryb **Negatyw** oraz przełączanie języka **Polski / English**.
- **Tryb Zaawansowany (włączany w Ustawieniach):**
  - Dodatkowo połączenie po **kablu USB-C (OTG)**.
  - Dodawanie zdjęcia z **galerii telefonu** (konwersja do skali szarości + dithering Floyd-Steinberg, skalowanie, 4 kierunki przesuwania o konfigurowalny skok w `px`).
  - Swobodne przesuwanie tekstu, wybór czcionki (5 krojów), rozmiaru, pogrubienia, kursywy i podkreślenia.
  - Konfiguracja kolejności i separatora daty oraz gęstości druku (`1–5`).
  - **Galeria zapisanych szablonów** (sztywnych i odpornych na zmiany Ustawień), gdzie szablony niepasujące do bieżącej etykiety są wyszarzone na samym końcu listy.

---

## Struktura projektu

```text
kk-label-printer-mobile-app/
├── README.md                       # Ten plik (instrukcja uruchomienia i obsługi)
├── APPLICATION_DESCRIPTION.md      # Jednoznaczna specyfikacja funkcjonalna i architektoniczna
├── AGENTS.md                       # Nadrzędne zasady dla agentów AI (TDD, Clean Code, master)
├── PROGRESS.md                     # Rejestr 12 checkpointów (CP-01..CP-12) i stan wznawiania
├── scripts/
│   ├── verify-checkpoint.sh        # Bramka jakości: testy + ktlint + detekt + lint + APK
│   └── build_app_workflow.py       # Skrypt Python orkiestrujący agenty AI (Implementer + Reviewer)
├── .agents/skills/                 # Modułowe instrukcje (SKILL-e) ładowane przez agenty na żądanie
├── niimbot-protocol/               # Moduł JVM Kotlin: port MultiMote/niimbluelib (B1 i B1 Pro)
├── label-engine/                   # Moduł JVM Kotlin: geometria etykiet, centrowanie, dithering
└── app/                            # Moduł Android: Jetpack Compose (Material 3), BLE/USB, Room, DataStore
```

---

## Czego potrzebujesz, aby zbudować i uruchomić projekt

### 1. Wymagane narzędzia na komputerze

1. **Java JDK 21 (lub JDK 17)** — Gradle 8.x oraz Android Gradle Plugin wymagają wersji LTS (JDK 17 lub 21; wersje 22+ jak JDK 27 nie są wspierane przez Gradle 8).
2. **Android SDK** w katalogu `~/Android/Sdk` z zainstalowanymi komponentami:
   - `platforms;android-35`
   - `build-tools;35.0.0`
   - `platform-tools` (`adb`)
3. **Git** oraz **Python 3.10+** (do skryptu orkiestracji agentów AI).
4. *(Opcjonalnie, bardzo polecane)* **`scrcpy`** — podgląd ekranu fizycznego telefonu Android na monitorze komputera podczas testów druku Bluetooth/USB (emulator nie obsługuje fizycznego Bluetootha ani USB OTG).

### 2. Szybka instalacja na Arch Linux

```bash
# 1. Java 21 (LTS), narzędzia adb i reguły USB oraz scrcpy
sudo pacman -S jdk21-openjdk android-tools android-udev scrcpy
sudo archlinux-java set java-21-openjdk

# 2. Oficjalny Android CLI i pobranie Android SDK do ~/Android/Sdk (na partycji /home)
curl -fsSL https://dl.google.com/android/cli/latest/linux_x86_64/install.sh | bash
~/.local/bin/android sdk install "platforms;android-35" "build-tools;35.0.0" "platform-tools"
```

Dodaj zmienne środowiskowe do `~/.bashrc` lub `~/.zshrc`:
```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$PATH:$HOME/.local/bin:$ANDROID_HOME/platform-tools"
```

*(Alternatywnie zamiast kroku 2 możesz uruchomić **Android Studio** i przejść początkowy kreator „Standard Setup”, który również pobierze SDK do `~/Android/Sdk`.)*

---

## Jak zbudować, przetestować i zainstalować aplikację na telefonie

Po zrealizowaniu checkpointów projektu (gdy istnieje już `./gradlew`):

### 1. Uruchomienie wszystkich testów i kontroli jakości
```bash
# Pełna weryfikacja (testy wszystkich modułów + ktlint + detekt + Android Lint + budowa APK):
./scripts/verify-checkpoint.sh

# Szybka weryfikacja tylko jednego modułu (ok. 2–3 sekundy):
./scripts/verify-checkpoint.sh --fast :niimbot-protocol
./scripts/verify-checkpoint.sh --fast :label-engine
```

### 2. Zbudowanie pliku instalacyjnego `.apk`
```bash
# Wariant deweloperski (debug):
./gradlew :app:assembleDebug

# Wariant dystrybucyjny (podpisany release dla telefonów domowników):
./gradlew :app:assembleRelease
```
Gotowe pliki pojawią się w:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

> **Podpis wariantu `release` (ostrzeżenie bezpieczeństwa):** Konfiguracja `signingConfigs.release` w [app/build.gradle.kts](./app/build.gradle.kts) odczytuje klucz kolejno ze zmiennych środowiskowych (`KK_RELEASE_STORE_FILE`, `KK_RELEASE_STORE_PASSWORD`, `KK_RELEASE_KEY_ALIAS`, `KK_RELEASE_KEY_PASSWORD`), z lokalnego pliku `keystore.properties` (ignorowanego przez Git), a w razie ich braku używa lokalnego klucza dystrybucyjnego lub klucza `debug` jako fallbacku, aby `app-release.apk` był zawsze instalowalny. **Przed ewentualną publikacją poza domem (np. Google Play) wygeneruj własny prywatny klucz i nie używaj domyślnych haseł ani klucza `debug`.**

### 3. Instalacja na telefonie z Androidem i podgląd na żywo
1. Na telefonie włącz **Opcje programisty -> Debugowanie USB** i podepnij go kablem USB do komputera.
2. Zainstaluj aplikację komendą:
   ```bash
   adb devices
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
3. *(Opcjonalnie)* Wyświetl ekran telefonu na monitorze komputera:
   ```bash
   scrcpy
   ```
*(Możesz też po prostu skopiować plik `.apk` na telefon i otworzyć go w menedżerze plików Androida.)*

---

## Jak korzystać ze skryptów uruchamiających agenty AI

Projekt jest podzielony na **12 atomowych checkpointów (`CP-01` .. `CP-12`)** opisanych w pliku [PROGRESS.md](./PROGRESS.md). Zamiast prowadzić jedną gigantyczną rozmowę (która zużywa ogromne ilości tokenów), uruchamiasz przygotowany skrypt orkiestracji [scripts/build_app_workflow.py](./scripts/build_app_workflow.py) przez narzędzie **`run_workflow`** w Antigravity.

### Jak działa `scripts/build_app_workflow.py`?
1. **Świeży kontekst na każdy checkpoint:** Każdy z `CP-01..CP-12` startuje w nowym, czystym agencie (brak „kuli śnieżnej” historii rozmowy — oszczędność ~70–85% tokenów).
2. **Podział zadań na tańszy (`flash`) i mocniejszy (`pro`) model:**
   - Prostsze/schematyczne checkpointy (`CP-01`, `CP-06`, `CP-08`, `CP-09`, `CP-11`, `CP-12`) realizuje szybki i tani model **`flash`**.
   - Trudne checkpointy algorytmiczne i sprzętowe (`CP-02`, `CP-03`, `CP-04`, `CP-05`, `CP-07`, `CP-10`) realizuje model **`pro`**.
3. **Automatyczne niezależne Code Review:** Po przejściu `./scripts/verify-checkpoint.sh` niezależny agent **Reviewer** (domyślnie `pro`) przegląda wyłącznie `git diff --cached` pod kątem czytelności, wydajności i zgodności ze specyfikacją. Zgłoszone błędy blokujące trafiają z powrotem do poprawy przed commitem. Świadome obejścia sprzętu/API są akceptowane, jeśli mają komentarz `// WORKAROUND(<kontekst>): <powód>`.
4. **Automatyczna eskalacja (`flash` -> `pro`):** Jeśli `flash` utknie na implementacji lub poprawkach po review, skrypt automatycznie przełącza ten jeden etap na `pro`.
5. **Bezstratne wznawianie:** Przed każdym krokiem skrypt sprawdza [PROGRESS.md](./PROGRESS.md) — wszystkie checkpointy oznaczone jako `[x]` pomija z kosztem **0 tokenów**.

### Przykłady uruchomienia (wpisz w czacie Antigravity)

- **Testowe uruchomienie tylko pierwszego checkpointu (`CP-01`):**
  > *„Uruchom workflow `scripts/build_app_workflow.py` z parametrem `stop_after="CP-01"`”*
- **Zbudowanie całej aplikacji (lub wznowienie od ostatniego przerwanego checkpointu):**
  > *„Uruchom cały workflow `scripts/build_app_workflow.py`”*
- **Uruchomienie tylko wybranych checkpointów:**
  > *„Uruchom workflow `scripts/build_app_workflow.py` z parametrem `only=["CP-02", "CP-03"]`”*
- **Tryb maksymalnej oszczędności tokenów (Code Reviewer również na modelu `flash`):**
  > *„Uruchom workflow `scripts/build_app_workflow.py` z parametrem `review_model="flash"`”*

### Jak śledzić postęp pracy agentów?
- Otwórz plik [PROGRESS.md](./PROGRESS.md) — zawiera aktualną checklistę `[x]` / `[ ]` oraz notatki `Active Session Handoff`.
- W terminalu sprawdź historię commitów na gałęzi `master`:
  ```bash
  git log --oneline
  ```
