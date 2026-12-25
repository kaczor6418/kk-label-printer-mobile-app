---
name: android-build-and-qa
description: >-
  Configures and troubleshoots the multi-module Gradle build (:niimbot-protocol,
  :label-engine, :app), Version Catalog, JDK 17/21 environment, ktlint, Detekt,
  Android Lint, Robolectric Compose tests, android CLI / adb deployment, and
  installable APK generation. Use for CP-01, CP-12, or whenever build/lint issues arise.
---

# Android Multi-Module Build, Static Analysis & APK Skill

Używaj tego skilla podczas inicjalizacji projektu Gradle (`CP-01`), diagnozowania problemów ze środowiskiem JDK/SDK, konfiguracji analizy statycznej oraz finalnego budowania i instalowania pliku `.apk` (`CP-12`).

## 1. Weryfikacja Środowiska Hostującego (JDK 17/21 + Android SDK)

Przed pierwszym uruchomieniem `./gradlew` sprawdź wersję Javy i ścieżkę Android SDK:

```bash
java -version
echo "ANDROID_HOME=${ANDROID_HOME:-UNSET}"
```

- **UWAGA NA JDK 22+ (np. OpenJDK 27 na Arch Linux):** Gradle 8.x oraz Android Gradle Plugin 8.x wymagają **JDK 17 lub JDK 21**! Jeżeli domyślna systemowa Java to `27`, sprawdź `/usr/lib/jvm/` pod kątem `java-21-openjdk` lub `java-17-openjdk` i przekaż `JAVA_HOME=/usr/lib/jvm/java-21-openjdk` (lub wpisz `org.gradle.java.home=/usr/lib/jvm/java-17-openjdk` do lokalnego, niecommitowanego `~/.gradle/gradle.properties` bądź poproś użytkownika o doinstalowanie `jdk21-openjdk` / `jdk17-openjdk`).
- Jeśli zainstalowane jest narzędzie `android` CLI (z pluginu `android-cli`), możesz wczytać wbudowany skill `android-cli`, aby zarządzać pakietami SDK (`android sdk install "platforms;android-35" "build-tools;35.0.0"`), emulatorami (`android emulator`) oraz inspekcją ekranu (`android layout`, `android screen`).

## 2. Struktura Wielomodułowa Gradle (`CP-01`)

1. **`settings.gradle.kts`:**
   ```kotlin
   rootProject.name = "kk-label-printer"
   include(":niimbot-protocol")
   include(":label-engine")
   include(":app")
   ```
2. **Moduły czystego JVM (`:niimbot-protocol` oraz `:label-engine`):**
   - Używają `plugins { alias(libs.plugins.kotlin.jvm) }` z `kotlin { jvmToolchain(17) }`.
   - Zero zależności od Android Gradle Plugin -> kompilacja i testy jednostkowe trwają ~2 s!
3. **Moduł `:app`:**
   - Zależy od `implementation(project(":niimbot-protocol"))` oraz `implementation(project(":label-engine"))`.
   - `testOptions { unitTests.isIncludeAndroidResources = true }` (umożliwia uruchamianie testów Jetpack Compose UI i `android.graphics.Canvas` na JVM przez **Robolectric** bez konieczności uruchamiania ciężkiego emulatora przy każdym kroku TDD!).

## 3. Statyczna Analiza Kodu (Wymaganie Techniczne #10)

Wszystkie 3 moduły muszą mieć aktywne i bezbłędne:
1. **`ktlint`** (`org.jlleitschuh.gradle.ktlint`): wymusza oficjalny styl Kotlin + reguły nazewnictwa funkcji `@Composable` (konfiguracja w `.editorconfig`: `ktlint_function_naming_ignore_when_annotated_with = Composable`).
2. **`detekt`** (`io.gitlab.arturbosch.detekt` z `config/detekt/detekt.yml`):
   - `buildUponDefaultConfig = true`, `maxIssues = 0`.
   - Włącz rygorystyczne zestawy reguł jakości i wydajności:
     - `performance` (`ArrayPrimitive`, `ForEachOnRange`, `SpreadOperator`, `UnnecessaryTemporaryInstantiation`),
     - `complexity` (`LongMethod` max `45`, `CyclomaticComplexMethod` max `12`, `LargeClass` max `300`),
     - `coroutines` (`GlobalCoroutineUsage`, `RedundantSuspendModifier`, `SleepInsteadOfDelay`),
     - `exceptions` (`SwallowedException`, `TooGenericExceptionCaught` z wyjątkiem dla granic I/O BT/USB mapowanych na `PrinterError`),
     - `style` (`ForbiddenComment`, `UnusedPrivateMember`, `MagicNumber` z ignorowaniem definicji stałych i `@Composable` preview/kolorów; wyłącz `FunctionNaming` tylko dla funkcji adnotowanych `@Composable`).
3. **`Android Lint`** w `:app`: `abortOnError = true`, `checkReleaseBuilds = true`.

## 4. Generowanie i Instalacja APK na Telefonie (Wymaganie Techniczne #12)

1. **Budowa APK do testów i instalacji lokalnej:**
   ```bash
   ./gradlew :app:assembleDebug
   ```
   Wynikowy plik instalacyjny: `app/build/outputs/apk/debug/app-debug.apk`.
2. **Wariant `release` gotowy do bezpośredniej instalacji na telefonach domowników:**
   - Skonfiguruj w `:app/build.gradle.kts` podpis `signingConfigs` odczytujący keystore z zmiennych środowiskowych lub lokalnego `keystore.properties` (z fallbackiem do lokalnego klucza dystrybucyjnego projektu z ostrzeżeniem w `README`, aby plik `app-release.apk` był zawsze podpisany i instalowalny z menedżera plików Androida bez błędów `App not installed / package appears to be invalid`).
3. **Instalacja na podłączonym telefonie Android (z włączonym Debugowaniem USB):**
   ```bash
   adb devices
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
   *(Podgląd ekranu prawdziwego telefonu podczas testów druku Bluetooth/USB: uruchom na laptopie `scrcpy`).*
