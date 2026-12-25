---
name: senior-friendly-compose-ui
description: >-
  Guides Jetpack Compose + Material 3 implementation for the 5 screens (Start, Editor,
  Print, Gallery, Settings), senior accessibility rules, preserving LabelDraft state
  across Settings navigation, floating IME toolbars, DataStore real-time persistence,
  frozen Room templates, PL/EN per-app i18n, and Compose Previews. Use for CP-06 and
  CP-09 through CP-12.
---

# Senior-Friendly Jetpack Compose UI & State Skill

Używaj tego skilla podczas implementacji warstwy prezentacji, nawigacji, trwałości danych (Room + DataStore) oraz internacjonalizacji (PL/EN) w module `:app`.

## 1. Twarde Reguły Dostępności dla Seniorów (Material 3)

1. **Rozmiary celów dotykowych:**
   - Każdy klikalny przycisk ikony (`Wstecz`, `Ustawienia`, `Zamknij X`, `Usuń`, `Edytuj`, `Drukuj`, `+`, `-`, kierunki przesuwania obrazu) MUSI mieć `Modifier.sizeIn(minWidth = 56.dp, minHeight = 56.dp)`.
   - Główne przyciski akcji (`Włącz Bluetooth`, `Sparuj z drukarką`, `START`, `Wydrukuj`) MUSZĄ mieć `Modifier.fillMaxWidth().heightIn(min = 64.dp)` oraz czcionkę `>= 18.sp` (`FontWeight.Bold`).
2. **Kontrast i czytelność:**
   - Kontrast tekstu głównego do tła `>= 7.0:1` (WCAG AAA). Nie polegaj wyłącznie na kolorze — zawsze łącz ikonę z podpisem tekstowym (np. ikona kosza + tekst `Usuń`, czerwone tło `#D32F2F` + tekst `Usuń datę`).
   - Każda ikona posiada `contentDescription` pobierany z `stringResource(...)` oraz stały `Modifier.testTag(...)` zgodny z `APPLICATION_DESCRIPTION.md`.

## 2. Zarządzanie Stanem i Zachowanie Projektu przy Wejściu w Ustawienia (Wymaganie 2b)

- Roboczy projekt `LabelDraft` jest przechowywany w **`LabelSessionViewModel`** powiązanym z głównym grafem nawigacji (lub `AppCompatActivity`), a nie z pojedynczym ekranem `EditorScreen`!
- **Krytyczny inwariant:** Nawigacja `EditorScreen -> SettingsScreen -> Zamknij (X)` po prostu wykonuje `navController.navigate(Route.Settings)` oraz `navController.popBackStack()`. Ponieważ `EditorScreen` pozostaje na stosie nawigacji (backstack), `LabelDraft` pozostaje w 100% nienaruszony!
- Zmiana *domyślnej czcionki* lub *domyślnego rozmiaru czcionki* w `SettingsScreen` aktualizuje wyłącznie `AppSettings` (używane podczas tworzenia **nowego** pustego projektu po kliknięciu `START` na ekranie startowym). **Nigdy** nie nadpisuje pól aktualnie otwartego `LabelDraft` ani zapisanych w Room szablonów `SavedTemplateEntity`!

## 3. Kluczowe Szczegóły Implementacyjne 5 Ekranów

1. **`StartScreen`:**
   - Jeśli `rfidDetectionResult is Detected`: ukryj całkowicie `Select`, wyświetl wykryty rozmiar jako tekst tylko do odczytu (`txt_detected_label`) i włącz przycisk `START`.
   - Jeśli `rfidDetectionResult is NotDetected`: pokaż `Select` z 11 rozmiarami. Dopóki `selectedLabelSpec == null`, przycisk `START` (oraz `Galeria` w trybie zaawansowanym) ma `enabled = false`.
   - Przyciski `Połącz kablem USB` oraz `Galeria` renderuj w `if (settings.advancedMode) { ... }`.
2. **`EditorScreen`:**
   - W `AndroidManifest.xml` ustaw `android:windowSoftInputMode="adjustResize"` i zastosuj `Modifier.imePadding()` na dolnym pasku narzędzi, aby przyciski `Ikony`, `Dodaj/Usuń datę` (oraz w zaawansowanym `Dodaj obraz`, `Tekst`) zawsze unosiły się bezpośrednio nad otwartą klawiaturą!
   - Do ładowania obrazu używaj wyłącznie `rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia())` z `PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)`. Skopiuj wczytany strumień do wewnętrznego katalogu `context.filesDir/draft_images/` (nie polegaj na tymczasowym URI).
3. **`PrintScreen`:**
   - Selektor kopii: `[ - ] [ OutlinedTextField (KeyboardType.Number) ] [ + ]` (`1..99`).
   - Checkbox `Negatyw` przełącza `draft.isNegative` i natychmiast przerenderowuje 1-bitową bitmapę podglądu.
   - Przycisk `Zapisz` (tylko gdy `settings.advancedMode == true`) kopiuje bieżący stan `LabelDraft` (wraz z oddzielną kopią pliku obrazu do `context.filesDir/template_images/<uuid>.png`) do nowego rekordu `SavedTemplateEntity` w Room.
4. **`GalleryScreen`:**
   - Zapytanie / transformacja listy szablonów:
     ```kotlin
     val matching = templates.filter { it.labelSpecId == activeLabelSpecId }.sortedByDescending { it.createdAt }
     val mismatched = templates.filter { it.labelSpecId != activeLabelSpecId }.sortedByDescending { it.createdAt }
     val displayItems = matching.map { GalleryItemUi(it, isMatching = true) } +
                        mismatched.map { GalleryItemUi(it, isMatching = false) }
     ```
   - Dla `isMatching == false`: cały kafelek ma `Modifier.alpha(0.45f)`, szare obramowanie, badge z rozmiarem szablonu, `Edytuj` i `Drukuj` mają `enabled = false`, natomiast **`Usuń` ma `enabled = true`** (otwiera dialog potwierdzenia trwałego usunięcia).
5. **`SettingsScreen`:**
   - Przycisk `✕` w lewym górnym rogu (`navController.popBackStack()`). Brak przycisku „Zapisz” — każde wywołanie `onValueChange` od razu zapisuje do `AppSettingsRepository` (DataStore).
   - Przełączanie języka PL/EN:
     - Aktywność główna dziedziczy po `AppCompatActivity`.
     - Dodaj `res/xml/locales_config.xml` z `pl` i `en` oraz `android:localeConfig="@xml/locales_config"` w manifeście + serwis `AppLocalesMetadataHolderService` (`autoStoreLocales = true`).
     - Zmiana języka wywołuje `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang.tag))`.

## 4. Podgląd UI z `@Preview` i Sidecarem `compose-preview`

- Dla każdego z 5 ekranów twórz bezstanowe kompozycje `*ScreenContent(uiState = ..., onAction = ...)` oraz funkcje `@Preview(showBackground = true, locale = "pl")` dla głównych stanów (tryb prosty vs tryb zaawansowany).
- Jeśli użytkownik poprosi o wizualny podgląd UI w Antigravity, wczytaj wbudowany skill `compose-preview` (z pluginu `android-cli`) i wyrenderuj funkcje `@Preview` w panelu Compose Preview.

## 5. Kroki Walidacji

1. Napisz i uruchom testy Compose UI w `app/src/test/` (przez `createComposeRule()` na Robolectric) dla wszystkich 5 ekranów przed zatwierdzeniem `CP-09`, `CP-10` i `CP-11`.
