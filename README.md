# Etykier

**A modern, 100% offline Android app for designing and printing labels on Niimbot B1 (203 DPI) and Niimbot B1 Pro (300 DPI) thermal printers.**

Designed primarily for **labeling homemade preserves and freezer food**. It combines a clean, modern **Google Material Design 3** aesthetic (Light / Dark / System themes) with a straightforward screen flow and high **WCAG AAA** contrast — comfortable for both younger users and older adults, with no accounts, no cloud, and no ads.

---

## Table of Contents

- [Features](#features)
- [Architecture & Project Structure](#architecture--project-structure)
- [Tech Stack](#tech-stack)
- [Requirements & Environment Setup](#requirements--environment-setup)
- [Building, Testing & Installation](#building-testing--installation)
- [Virtual Printer Mode (Debug Demo)](#virtual-printer-mode-debug-demo)
- [Google Play Store CI/CD Pipeline](#google-play-store-cicd-pipeline)
- [Available Scripts](#available-scripts)
- [Credits & Open Source Acknowledgments](#credits--open-source-acknowledgments)

---

## Features

### Simple Mode (Default)
- **Zero-config Bluetooth connectivity:** **BLE GATT** with automatic fallback to **Classic Bluetooth SPP (RFCOMM)** for dual-mode Niimbot B1 / B1 Pro printers, plus active disconnect monitoring that safely returns the user to the Start screen.
- **Automatic RFID label detection + manual picker:** reads the installed label roll size from its RFID chip (locking accidental size changes) or lets the user pick from a catalog of **11 supported label sizes** (rectangular, square, and round) with shape icons.
- **Smart WYSIWYG Editor:**
  - Automatic text centering and **71 built-in monochrome food icons** across 6 categories (*Fruits, Vegetables, Meat & fish, Soups & meals, Dairy & bakery, Herbs & honey*) with grouped `[Text + Icon]` centering.
  - Floating bottom toolbar that stays above the on-screen keyboard (IME).
  - One-tap current date toggle — placed in the bottom-left corner on rectangular/square labels, and **curved along the bottom arc** on round labels.
  - Highly legible default font **Atkinson Hyperlegible** (full Polish diacritics support `ąćęłńóśźżĄĆĘŁŃÓŚŹŻ`).
- **1:1 Print Preview Screen:**
  - Accurate print preview clipped to the physical printhead width (`384 px` / `567 px`).
  - Copy counter (`- / text input / +`, range `1–99`), **Negative** toggle (inverts strictly inside the label shape mask), empty-label print guard, and a cancellable progress modal.
- **Seamless Personalization:**
  - In-place **Polish / English** language switching (zero screen flash).
  - **Light / Dark / System** theme support (Edge-to-Edge Material Design 3).
  - Instant persistence in Settings (Jetpack DataStore) without losing the active label draft.

### Advanced Mode (Enabled in Settings)
- **USB-C (OTG) Printing:** wired USB serial adapter support for Niimbot printers.
- **Gallery Photo Import:** Android Photo Picker import converted to grayscale with **1-bit Floyd-Steinberg dithering**, scaling, centering, fit-to-label, and 4-direction nudging by a configurable step (`px`).
- **Full Text Formatting:** free drag positioning of text on the label canvas, choice of **5 bundled fonts**, font size (`8–72 pt`), and **`B` / `I` / `U`** styles.
- **Saved Template Gallery (Room):**
  - Freeze ready-to-print labels as templates (changes to default settings never alter previously saved templates).
  - Automatically refreshes the date to today when loading a template with a date for editing or printing.
  - Clearly splits matching templates from the dimmed *"Items not matching this label"* section at the bottom.
- **Extra Date & Print Controls:** configurable date order (`DD-MM-YYYY`, `YYYY-MM-DD`, `MM-DD-YYYY`), separator (`-`, `.`, `/`, space), and print density (`1–5`).

---

## Architecture & Project Structure

The project uses a clean multi-module architecture separating printer protocol, rendering engine, and Android UI:

```text
kk-label-printer-mobile-app/
├── niimbot-protocol/             # Pure Kotlin/JVM module: Niimbot B1 (203 DPI) & B1 Pro (300 DPI) protocol port
├── label-engine/                 # Pure Kotlin/JVM module: label geometry, centering, arc date, 1-bit dithering
├── app/                          # Android module: Jetpack Compose (M3), BLE/SPP/USB, Room, DataStore, PL/EN i18n
│   ├── src/main/                 # Production application code (Etykier)
│   ├── src/debug/                # Debug-only virtual printer (--ez demo_printer true)
│   ├── src/release/              # No-op stub for release builds (zero demo code in release APKs)
│   └── src/test/                 # Unit, Robolectric Compose UI, WCAG AAA, and End-to-End tests (188 tests)
├── scripts/
│   ├── verify-checkpoint.sh      # Quality gate: tests + ktlint + detekt + Android Lint + APK
│   └── build_app_workflow.py     # AI agent orchestrator (Implementer + Code Reviewer)
├── .agents/skills/               # Specialized agent skills (including ux-material3-auditor)
├── APPLICATION_DESCRIPTION.md    # Functional and architectural specification
├── UX_AUDIT.md                   # Visual UX / Material Design 3 audit report
├── AGENTS.md                     # Engineering rules for AI agents (TDD, Clean Code, master)
└── PROGRESS.md                   # Project checkpoint log (CP-01..CP-20)
```

---

## Tech Stack

| Layer | Technology / Library |
| :--- | :--- |
| **Language** | Kotlin `2.0.21` (JVM 17 / JDK 21) |
| **UI & Design System** | Jetpack Compose (BOM `2024.10.01`), **Material Design 3**, Edge-to-Edge |
| **Navigation & State** | Navigation Compose `2.8.5`, Lifecycle ViewModel + `StateFlow`, Kotlin Coroutines `1.9.0` |
| **Persistence** | Room `2.6.1` (KSP) for Gallery templates, Jetpack DataStore Preferences `1.1.1` for Settings |
| **Hardware Transport** | Android BLE GATT, Classic Bluetooth RFCOMM (SPP), [`usb-serial-for-android`](https://github.com/mik3y/usb-serial-for-android) `3.8.0` |
| **Printer Protocol** | Pure Kotlin/JVM port (`:niimbot-protocol`) based on `MultiMote/niimbluelib` |
| **Rendering Engine** | Custom `:label-engine` module + Android Canvas / StaticLayout / 1-bit Floyd-Steinberg dithering |
| **Build System** | Gradle `8.11.1`, Android Gradle Plugin `8.7.3`, Version Catalog (`gradle/libs.versions.toml`) |
| **Code Quality** | `ktlint` (`12.1.2`), `Detekt` (`1.23.7`), Android Lint |
| **Testing** | JUnit 4, Robolectric `4.14.1` (GraphicsMode NATIVE), Compose UI Test, MockK `1.13.13`, Turbine `1.2.0` |
| **Target Platform** | Android `8.0+` (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`) |

---

## Requirements & Environment Setup

### 1. Required Tools
1. **Java JDK 21 (or JDK 17 LTS)** — Gradle 8.x and AGP 8.7 require an LTS JDK (17 or 21).
2. **Android SDK** (`ANDROID_HOME=~/Android/Sdk`) with:
   - `platforms;android-35`
   - `build-tools;35.0.0`
   - `platform-tools` (`adb`)
3. **Git** and **Python 3.10+** (for `scripts/build_app_workflow.py`).
4. *(Optional)* **`scrcpy`** — mirror a physical Android device screen while testing BT/USB printing.

### 2. Quick Setup on Arch Linux

```bash
# Java 21 LTS, adb, udev rules for Android/USB devices, and scrcpy
sudo pacman -S jdk21-openjdk android-tools android-udev scrcpy
sudo archlinux-java set java-21-openjdk

# Install Android CLI and download Android SDK into ~/Android/Sdk
curl -fsSL https://dl.google.com/android/cli/latest/linux_x86_64/install.sh | bash
~/.local/bin/android sdk install "platforms;android-35" "build-tools;35.0.0" "platform-tools"
```

Environment variables (`~/.bashrc` or `~/.zshrc`):
```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$PATH:$HOME/.local/bin:$ANDROID_HOME/platform-tools"
```

---

## Building, Testing & Installation

### 1. Tests & Static Analysis
```bash
# Full verification across all 3 modules (tests + ktlint + detekt + Android Lint + APK):
./scripts/verify-checkpoint.sh

# Run tests and quality checks manually for :app:
./gradlew :app:ktlintCheck :app:detekt :app:testDebugUnitTest :app:lintDebug

# Auto-format code (ktlint):
./gradlew ktlintFormat
```

### 2. Building Installable APKs
```bash
# Debug build:
./gradlew :app:assembleDebug

# Signed release build:
./gradlew :app:assembleRelease
```

Output APKs:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

> **Release Signing Note:** `signingConfigs.release` in [app/build.gradle.kts](./app/build.gradle.kts) reads credentials from environment variables (`KK_RELEASE_STORE_FILE`, `KK_RELEASE_STORE_PASSWORD`, `KK_RELEASE_KEY_ALIAS`, `KK_RELEASE_KEY_PASSWORD`), falling back to a local `keystore.properties` file (gitignored), and finally to a local keystore or the debug key so `app-release.apk` stays installable. **Before distributing outside personal use, generate your own private keystore and never use default passwords.**

### 3. Installing on a Device via USB (`adb`)
```bash
adb devices
./gradlew :app:installDebug
# or for the release build:
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## Virtual Printer Mode (Debug Demo)

To explore the complete 5-screen flow (Start, Editor, Print, Gallery, Settings) **without a physical Niimbot printer**, the `debug` build includes a virtual `Niimbot B1 (Demo)` printer enabled strictly via an `adb` launch intent extra:

```bash
adb shell am start -n com.kk.labelprinter/.MainActivity --ez demo_printer true
```

*(The virtual printer lives exclusively in `app/src/debug/` and is never bundled into `release` APKs.)*

---

## Google Play Store CI/CD Pipeline

The repository includes two GitHub Actions workflows:
- [`.github/workflows/ci.yml`](./.github/workflows/ci.yml) — runs `ktlintCheck`, `detekt`, unit/UI tests, `lintDebug`, and `assembleDebug` on every push and pull request to `master`.
- [`.github/workflows/release-play-store.yml`](./.github/workflows/release-play-store.yml) — runs the full quality gate, builds a signed **Android App Bundle (`.aab`)**, uploads it to **Google Play Console** (`internal` / `alpha` / `beta` / `production`), and creates a GitHub Release on `v*.*.*` tags (or manual `workflow_dispatch`).

### One-Time Setup Before First Automated Release

1. **Generate a private Upload Keystore** (keep it safe and never commit it to Git):
   ```bash
   keytool -genkeypair -v -keystore etykier-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias etykier-upload
   base64 -w 0 etykier-upload.jks > etykier-upload.jks.b64
   ```
2. **Create the app in Google Play Console** (`com.kk.labelprinter`), enable **Play App Signing**, link [PRIVACY_POLICY.md](./PRIVACY_POLICY.md), and **manually upload your first signed `.aab`** once (`./gradlew :app:bundleRelease`) — Google Play API requires the first bundle to be uploaded manually before CI can publish subsequent releases.
3. **Create a Google Cloud Service Account** with Play Console access (*Release to testing tracks* / *Manage production releases*) and download its JSON key.
4. **Add GitHub Repository Secrets** (*Settings → Secrets and variables → Actions*):

| Secret Name | Value |
| :--- | :--- |
| `PLAY_UPLOAD_KEYSTORE_BASE64` | Single-line base64 string from `etykier-upload.jks.b64` |
| `PLAY_UPLOAD_STORE_PASSWORD` | Keystore password |
| `PLAY_UPLOAD_KEY_ALIAS` | Key alias (e.g. `etykier-upload`) |
| `PLAY_UPLOAD_KEY_PASSWORD` | Key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | Full JSON content of the Google Play Service Account key |

5. **Trigger a release:** push a tag (e.g. `git tag v1.0.0 && git push origin v1.0.0`) or run **Release to Google Play Store** manually from the GitHub **Actions** tab.

---

## Available Scripts

| Script | Description & Usage |
| :--- | :--- |
| [`scripts/verify-checkpoint.sh`](./scripts/verify-checkpoint.sh) | Local CI quality gate: runs unit/UI tests, `ktlintCheck`, `detekt`, `lintDebug`, and `assembleDebug`. Supports fast single-module mode: `./scripts/verify-checkpoint.sh --fast :niimbot-protocol` or `./scripts/verify-checkpoint.sh --fast :label-engine`. |
| [`scripts/build_app_workflow.py`](./scripts/build_app_workflow.py) | Python orchestrator for autonomous AI checkpoint execution (fresh context per checkpoint, `flash` / `pro` model routing, independent Code Review on `git diff --cached`, automatic escalation on failures, and lossless resume from `PROGRESS.md`). |

Example invocations in Antigravity:
- `Run workflow scripts/build_app_workflow.py with stop_after="CP-01"`
- `Run workflow scripts/build_app_workflow.py with only=["CP-02", "CP-03"]`
- `Run the full workflow scripts/build_app_workflow.py`

---

## Credits & Open Source Acknowledgments

**Etykier** is built on top of great Open Source work — special thanks to the authors of the following projects:

- **[MultiMote — `niimbluelib`](https://github.com/MultiMote/niimbluelib)**  
  Huge thanks to **MultiMote** for reverse-engineering the Niimbot protocol and publishing the reference TypeScript library `niimbluelib`. The `:niimbot-protocol` module in this project is a pure Kotlin/JVM port based on the packet framing (`0x55 0x55 .. 0xAA 0xAA`, XOR checksum), bitmap row encoding, RFID parsing, and print sequences documented in `niimbluelib` for Niimbot B1 and B1 Pro printers.
- **[mik3y — `usb-serial-for-android`](https://github.com/mik3y/usb-serial-for-android)**  
  USB Serial driver library (MIT) used for wired USB OTG printing.
- **Open Source Vector Icon Sets (71 food icons):**
  - [Fluent Emoji High Contrast](https://github.com/microsoft/fluentui-emoji) (Microsoft, MIT)
  - [Game-Icons.net](https://game-icons.net/) (CC BY 3.0)
  - [IconPark Outline](https://github.com/bytedance/IconPark) (ByteDance, Apache 2.0)
  - [Tabler Icons](https://tabler.io/icons) (MIT)
  - [Material Design Icons (`@mdi/svg`)](https://pictogrammers.com/library/mdi/) (Apache 2.0)
- **Fonts (SIL Open Font License / OFL):**
  - **Atkinson Hyperlegible** (Braille Institute)
  - **Roboto**, **Nunito**, **Merriweather**, **Patrick Hand** (Google Fonts)
- **Google Android Jetpack & Material Design 3** ([m3.material.io](https://m3.material.io/)) — design guidelines, Compose UI components, and developer tooling.
