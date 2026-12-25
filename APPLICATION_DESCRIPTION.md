# APPLICATION_DESCRIPTION.md — Specyfikacja Funkcjonalna i Architektoniczna (`KK Label Printer`)

> **Przeznaczenie dokumentu:** Niniejszy dokument stanowi **jedyną, kompletną i nadrzędną specyfikację wykonawczą (Single Source of Truth)** dla autonomicznych agentów AI implementujących aplikację mobilną na system Android do drukowania etykiet na drukarkach termicznych **Niimbot B1** oraz **Niimbot B1 Pro**. Wszystkie wymagania, maszyny stanów, wzory geometryczne, kontrakty danych oraz sekwencje protokołu są zdefiniowane deterministycznie i **nie dopuszczają swobodnej interpretacji**.

---

## 1. Cel Biznesowy i Grupa Docelowa

1. **Cel główny:** Prosta, niezawodna, działająca w 100% lokalnie (offline, bez kont chmurowych) aplikacja Android do projektowania i drukowania etykiet na **domowe przetwory** (słoiki, dżemy, kiszonki, nalewki) oraz **żywność do mrożenia** (mięso, owoce, warzywa, zupy, gotowe porcje).
2. **Grupa docelowa:** Wszyscy domownicy, ze szczególnym uwzględnieniem **osób starszych (seniorów)**.
3. **Nadrzędne zasady UX wynikające z grupy docelowej:**
   - Domyślny widok (**Tryb Prosty**, `advancedMode = false`) ukrywa wszystkie funkcje zaawansowane (USB, obrazy, ręczne przesuwanie tekstu, formatowanie czcionki, galerię szablonów).
   - Wszystkie interaktywne przyciski mają minimalny obszar dotyku **`56 dp × 56 dp`**, a główne przyciski akcji (`Włącz Bluetooth`, `Połącz z drukarką`, `START`, `Wydrukuj`) mają wysokość minimum **`64 dp`** i wyraźny tekst (minimum `18 sp`).
   - Kontrast tekstu i ikon spełnia normę **WCAG AAA** (współczynnik kontrastu `>= 7.0:1`).
   - Brak ukrytych gestów w trybie prostym — każda akcja ma widoczny, opisany przycisk z ikoną oraz etykietą tekstową.

---

## 2. Stos Technologiczny i Architektura Modułowa

### 2.1. Wybór technologii (obowiązkowy)

| Obszar | Technologia / Biblioteka | Wersja / Szczegóły |
| :--- | :--- | :--- |
| **Język** | Kotlin | `2.0.21` (JVM Target `17`, Coroutines + `StateFlow`) |
| **System budowania** | Gradle (Kotlin DSL) | Gradle `8.10+`, AGP `8.7+`, katalog wersji `gradle/libs.versions.toml` |
| **Wersje Android SDK** | `minSdk = 26` (Android 8.0), `targetSdk = 35`, `compileSdk = 35` | Pokrywa starsze telefony seniorów oraz nowoczesne API uprawnień BT Android 12+ |
| **UI i Design System** | Jetpack Compose + Material Design 3 | `androidx.compose.material3`, Compose BOM `2024.10.00+` |
| **Nawigacja** | Navigation Compose (Type-Safe Routes) | `androidx.navigation:navigation-compose:2.8+` z serializacją Kotlinx |
| **Internacjonalizacja (i18n)** | Zasoby Android XML + AndroidX AppCompat Per-App Language | `res/values/strings.xml` (EN), `res/values-pl/strings.xml` (PL), `AppCompatDelegate.setApplicationLocales(...)`, `AppCompatActivity` jako host |
| **Baza danych (Szablony)** | Jetpack Room + KSP | `androidx.room:room-ktx:2.6+` (przechowuje zamrożone szablony `SavedTemplateEntity`) |
| **Ustawienia trwałe** | Jetpack DataStore (Preferences) | `androidx.datastore:datastore-preferences:1.1+` (zapis natychmiastowy bez przycisku „Zatwierdź”) |
| **Komunikacja z drukarką** | Własny port `MultiMote/niimbluelib` w Kotlinie | Moduł `:niimbot-protocol` + transport Android BLE GATT, Classic BT SPP RFCOMM fallback oraz USB OTG (`com.github.mik3y:usb-serial-for-android:3.8.0`) |
| **Paczka ikon żywności** | Pictogrammers Material Design Icons (`@mdi/svg`, licencja Apache-2.0) / Lucide (`ISC`) | Skonwertowane do monochromatycznych `VectorDrawable` (`#000000`, `24dp × 24dp`) w zasobach projektu |
| **Czcionki do druku** | Wbudowane pliki TTF (SIL OFL) w `res/font/` | Domyślna: **Atkinson Hyperlegible** (stworzona dla seniorów i słabowidzących, pełne polskie znaki `ąćęłńóśźżĄĆĘŁŃÓŚŹŻ`, doskonała czytelność na 203/300 DPI) |
| **Statyczna analiza kodu** | Detekt + ktlint + Android Lint | `io.gitlab.arturbosch.detekt`, `org.jlleitschuh.gradle.ktlint`, `lint` (`warningsAsErrors = true` dla reguł krytycznych) |
| **Testy (TDD)** | JUnit 5 / JUnit 4, Turbine, MockK / Fakes, Robolectric, Compose UI Test | Najpierw test (RED), potem kod (GREEN), potem refaktoryzacja (REFACTOR) |

### 2.2. Podział na moduły Gradle (optymalizacja tokenów i czasu kompilacji)

Projekt MUSI być podzielony na 3 moduły Gradle, aby agenty AI mogły testować logikę protokołu i geometrii etykiet w czystym JVM w 2–3 sekundy (bez uruchamiania emulatora) i wczytywać do kontekstu wyłącznie pliki z jednego modułu:

```text
kk-label-printer-mobile-app/
├── APPLICATION_DESCRIPTION.md
├── AGENTS.md
├── PROGRESS.md
├── scripts/
│   └── verify-checkpoint.sh
├── .agents/
│   └── skills/
│       ├── tdd-checkpoint-workflow/SKILL.md
│       ├── clean-code-and-review/SKILL.md
│       ├── niimbot-protocol-port/SKILL.md
│       ├── label-canvas-renderer/SKILL.md
│       ├── senior-friendly-compose-ui/SKILL.md
│       └── android-build-and-qa/SKILL.md
├── gradle/
│   └── libs.versions.toml
├── niimbot-protocol/        # Czysty moduł Kotlin JVM (ZERO zależności od Android SDK!)
│   └── src/{main,test}/kotlin/com/kk/labelprinter/protocol/...
├── label-engine/            # Czysty moduł Kotlin JVM (modele domeny, układ geometrii, dithering 1-bit)
│   └── src/{main,test}/kotlin/com/kk/labelprinter/engine/...
└── app/                     # Moduł Android (Jetpack Compose UI, Android Canvas/Bitmap, BLE/SPP/USB, Room, DataStore)
    └── src/{main,test,androidTest}/...
```

---

## 3. Specyfikacja Sprzętowa i Port Biblioteki `niimbluelib` (`:niimbot-protocol`)

### 3.1. Parametry obsługiwanych drukarek

| Model | Rozdzielczość (DPI) | Przelicznik `px/mm` | Fizyczna szerokość głowicy (px) | Maks. szerokość druku | Wariant zadania druku (`niimbluelib`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Niimbot B1** | `203 DPI` | `203.0 / 25.4 = 7.992126 px/mm` (`~8.0 px/mm`) | `384 px` | `48 mm` (rolki `20–50 mm`) | `B1PrintTask` |
| **Niimbot B1 Pro** | `300 DPI` | `300.0 / 25.4 = 11.811024 px/mm` (`~11.81 px/mm`) | `567 px` (`~576 px` bufor wyrównany do bajtu `72 B`) | `48 mm` (rolki `20–50 mm`) | `B1ProPrintTask` (protokół v4 / `D110M_V4` 300 DPI) |

**Identyfikacja modelu po połączeniu:**
1. Odczyt nazwy urządzenia Bluetooth / USB oraz zapytanie `GetPrinterInfo` (`0x40` z parametrem `0x08` — typ urządzenia / `0x09` — wersja firmware / `0x0B` — numer seryjny).
2. Jeśli nazwa zawiera `B1 Pro` / `B1_PRO` / `B1PRO` lub kod modelu odpowiada B1 Pro (`0x1000+` / 300 DPI zgodnie z tabelą modeli `niimbluelib`), aktywowany jest profil `PrinterModel.NIIMBOT_B1_PRO` (`300 DPI`, `B1ProPrintTask`).
3. W pozostałych przypadkach dla rodziny B1 aktywowany jest profil `PrinterModel.NIIMBOT_B1` (`203 DPI`, `B1PrintTask`).

### 3.2. Katalog predefiniowanych rozmiarów etykiet (Niimbot B1 / B1 Pro)

Wszystkie rozmiary definiuje enum/lista `LabelSpec` (wymiary podane jako `szerokość mm × wysokość mm` w orientacji poziomej widoku edytora, oraz kształt `LabelShape`):

| ID (`labelSpecId`) | Nazwa wyświetlana (PL / EN) | Kształt (`LabelShape`) | Szerokość (`widthMm`) | Wysokość (`heightMm`) |
| :--- | :--- | :--- | :--- | :--- |
| `RECT_50X30` | `50 × 30 mm (Prostokątna)` / `50 × 30 mm (Rectangular)` | `RECTANGULAR` | `50` | `30` |
| `RECT_40X30` | `40 × 30 mm (Prostokątna)` / `40 × 30 mm (Rectangular)` | `RECTANGULAR` | `40` | `30` |
| `RECT_50X80` | `50 × 80 mm (Prostokątna)` / `50 × 80 mm (Rectangular)` | `RECTANGULAR` | `50` | `80` |
| `RECT_50X20` | `50 × 20 mm (Prostokątna)` / `50 × 20 mm (Rectangular)` | `RECTANGULAR` | `50` | `20` |
| `RECT_40X20` | `40 × 20 mm (Prostokątna)` / `40 × 20 mm (Rectangular)` | `RECTANGULAR` | `40` | `20` |
| `SQUARE_50X50` | `50 × 50 mm (Kwadratowa)` / `50 × 50 mm (Square)` | `SQUARE` | `50` | `50` |
| `SQUARE_40X40` | `40 × 40 mm (Kwadratowa)` / `40 × 40 mm (Square)` | `SQUARE` | `40` | `40` |
| `SQUARE_30X30` | `30 × 30 mm (Kwadratowa)` / `30 × 30 mm (Square)` | `SQUARE` | `30` | `30` |
| `ROUND_50` | `⌀ 50 mm (Okrągła)` / `⌀ 50 mm (Round)` | `ROUND` | `50` | `50` |
| `ROUND_41` | `⌀ 41 mm (Okrągła)` / `⌀ 41 mm (Round)` | `ROUND` | `41` | `41` |
| `ROUND_31` | `⌀ 31 mm (Okrągła)` / `⌀ 31 mm (Round)` | `ROUND` | `31` | `31` |

### 3.3. Ramkowanie pakietów binarnych Niimbot (port `MultiMote/niimbluelib`)

Każdy pakiet wysyłany i odbierany ma strukturę:

```text
+------------+------------+------------+-------------------+--------------+------------+
| Nagłówek   | Komenda    | Długość    | Payload           | Checksum XOR | Stopka     |
| 0x55 0x55  | CMD (1 B)  | LEN (1 B)  | DATA (0..255 B)   | CHK (1 B)    | 0xAA 0xAA  |
+------------+------------+------------+-------------------+--------------+------------+
```

- `CHK = CMD xor LEN xor DATA[0] xor DATA[1] ... xor DATA[LEN - 1]` (8-bitowy XOR po wszystkich bajtach od `CMD` do końca `DATA`).
- Bajt ucieczki prefiksu połączenia (`Connect` `0xC1`): pierwszy pakiet inicjalizacyjny poprzedzony pojedynczym bajtem `0x03` zgodnie z `niimbluelib`.

**Kluczowe komendy protokołu do zaimplementowania i przetestowania jednostkowo:**
- `0xC1` (`RequestCode.CONNECT`) -> odpowiedź `0xC2`
- `0xDC` (`RequestCode.HEARTBEAT`) -> odpowiedź `0xDD` (stan pokrywy, obecność papieru, poziom baterii)
- `0x1A` (`RequestCode.RFID_INFO`) -> odpowiedź `0x1B` (odczyt tagu RFID rolki: obecność tagu, `barCode`, `serialNumber`, `paperType`, pozostała liczba etykiet; mapowanie znanych kodów SKU/barCode Niimbot na `LabelSpec`, a jeśli tag nieobecny, pusty lub kod nieznany -> wynik `RfidDetectionResult.NotDetected`, co aktywuje ręczny wybór z listy `Select`)
- `0x40` (`RequestCode.GET_INFO`) -> odpowiedź `0x41..0x4F`
- `0x21` (`RequestCode.SET_DENSITY`, payload `1 B`: `1..5`)
- `0x23` (`RequestCode.SET_LABEL_TYPE`, payload `1 B`: `1 = Gap`, `2 = BlackMark`, `3 = Continuous`, `5 = Transparent`)
- `0x01` (`RequestCode.PRINT_START` — `1 B`, `7 B` dla `B1PrintTask` lub `9 B` dla `B1ProPrintTask` zgodnie z wersją firmware w `niimbluelib`)
- `0x03` (`RequestCode.PAGE_START`)
- `0x13` (`RequestCode.SET_DIMENSION` / `SetPageSize` — `6 B`: `[rows_hi, rows_lo, cols_hi, cols_lo, copies_hi, copies_lo]` dla B1/B1 Pro)
- `0x15` (`RequestCode.SET_QUANTITY` — `2 B` big-endian)
- `0x84` (`RequestCode.PRINT_EMPTY_ROW` — `[row_hi, row_lo, repeatCount]`)
- `0x83` (`RequestCode.PRINT_BITMAP_ROW_INDEXED` — optymalizacja dla wierszy z małą liczbą czarnych pikseli `<= 6`)
- `0x85` (`RequestCode.PRINT_BITMAP_ROW` — `[row_hi, row_lo, countL, countM, countR, repeatCount, ...packedBitBytes]`)
- `0xE3` (`RequestCode.PAGE_END`)
- `0xDB` (`RequestCode.PRINT_STATUS` -> odpytywanie o postęp wydrukowanych stron aż do osiągnięcia zadanej liczby kopii)
- `0xF3` (`RequestCode.PRINT_END`)
- `0xDA` (`RequestCode.PRINT_CLEAR` / anulowanie zadania druku)

### 3.4. Warstwy transportowe na Androidzie (`PrinterTransport`)

Interfejs `PrinterTransport` w `:niimbot-protocol` abstrahuje wysyłanie/odbieranie bajtów, natomiast moduł `:app` dostarcza 3 implementacje:
1. **`BleGattPrinterTransport` (główny dla Bluetooth):**
   - Service UUID: `e7810a71-73ae-499d-8c15-faa9aef0c3f2`
   - Characteristic UUID: `bef8d6c9-9c21-4c9e-b632-bd58c1009f9f` (`WRITE_NO_RESPONSE` + `NOTIFY`)
   - Negocjacja MTU (`requestMtu(512)`), dzielenie dużych pakietów wierszy na chunki o rozmiarze `mtu - 3` z zachowaniem kolejkowania GATT.
2. **`ClassicSppPrinterTransport` (fallback dla Bluetooth):**
   - RFCOMM UUID: `00001101-0000-1000-8000-00805f9b34fb` (używany automatycznie, jeśli sparowane urządzenie B1 nie wystawia powyższego serwisu GATT BLE).
3. **`UsbSerialPrinterTransport` (przewodowy USB-C OTG — aktywny wyłącznie w trybie zaawansowanym):**
   - Wykorzystuje `UsbManager` + `usb-serial-for-android` (`115200 baud, 8 data bits, 1 stop bit, PARITY_NONE`), filtrując Vendor ID Niimbot (`0x3513`) oraz standardowe interfejsy CDC-ACM.
   - Obsługuje żądanie uprawnień `UsbManager.requestPermission(...)`.

---

## 4. Modele Danych i Zasady Niezmienności

### 4.1. Ustawienia globalne (`AppSettings` w Jetpack DataStore)

```kotlin
enum class AppLanguage(val tag: String) { POLISH("pl"), ENGLISH("en") }

enum class FontFamilyId(val displayName: String) {
    ATKINSON_HYPERLEGIBLE("Atkinson Hyperlegible"), // DOMYŚLNA (najlepsza czytelność pod druk termiczny i dla seniorów)
    ROBOTO("Roboto"),
    NUNITO("Nunito"),
    MERRIWEATHER("Merriweather"),
    PATRICK_HAND("Patrick Hand")
}

enum class DateOrder {
    DD_MM_YYYY, // DOMYŚLNA
    YYYY_MM_DD,
    MM_DD_YYYY
}

enum class DateSeparator(val symbol: String) {
    HYPHEN("-"), // DOMYŚLNY -> np. 25-12-2026
    DOT("."),
    SLASH("/"),
    SPACE(" ")
}

data class AppSettings(
    val language: AppLanguage = AppLanguage.POLISH,
    val defaultFontSizePt: Int = 20,              // Zakres: 8..72, domyślnie 20
    val defaultFontFamily: FontFamilyId = FontFamilyId.ATKINSON_HYPERLEGIBLE,
    val advancedMode: Boolean = false,            // Domyślnie WYŁĄCZONY
    // Poniższe ustawienia są widoczne w UI Ustawień TYLKO gdy advancedMode == true:
    val imageNudgeStepPx: Int = 10,               // Zakres: 1..100, domyślnie 10 px
    val dateOrder: DateOrder = DateOrder.DD_MM_YYYY,
    val dateSeparator: DateSeparator = DateSeparator.HYPHEN,
    val printDensity: Int = 3                     // Zakres: 1..5, domyślnie 3
)
```

### 4.2. Roboczy projekt etykiety (`LabelDraft`) oraz Zapisany Szablon (`SavedTemplate`)

```kotlin
data class LabelDraft(
    val labelSpecId: String,
    val text: String = "",
    val fontFamily: FontFamilyId,                 // Inicjalizowane z AppSettings.defaultFontFamily przy tworzeniu nowego projektu
    val fontSizePt: Int,                          // Inicjalizowane z AppSettings.defaultFontSizePt (domyślnie 20) przy nowym projekcie
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val textOffsetPx: OffsetPx = OffsetPx(0f, 0f), // (0, 0) = idealny środek; w trybie zaawansowanym przesunięcie względem środka
    val isTextManuallyMoved: Boolean = false,
    val iconId: String? = null,                   // Maksymalnie 1 ikona z wbudowanej paczki; null = brak
    val formattedDate: String? = null,            // null = brak daty; String = sformatowana w chwili kliknięcia "Dodaj datę" (np. "25-12-2026")
    val imageAttachment: ImageAttachment? = null, // Maksymalnie 1 obraz; null = brak
    val isNegative: Boolean = false               // Checkbox "Negatyw" z ekranu druku
)

data class ImageAttachment(
    val localImagePath: String,                   // Ścieżka do zapisanej kopii obrazu w filesDir/images/
    val scale: Float = 1.0f,                      // Zakres: 0.1f..5.0f
    val offsetX: Float = 0f,                      // Przesunięcie w px w przestrzeni kanwy etykiety (0 = wyśrodkowany poziomo)
    val offsetY: Float = 0f                       // Przesunięcie w px w przestrzeni kanwy etykiety (0 = wyśrodkowany pionowo)
)
```

**Zasada sztywności szablonów (Wymaganie 5f):**
- Zapis szablonu (`SavedTemplateEntity` w Room) kopiuje i zamraża **wszystkie konkretne wartości** z `LabelDraft` (w tym konkretną czcionkę, rozmiar czcionki, zamrożony napis daty `formattedDate`, własną kopię pliku obrazu w `filesDir/templates/<uuid>.png`, `isNegative` oraz `labelSpecId`).
- Późniejsza zmiana jakiegokolwiek parametru w Ekranie Ustawień (domyślna czcionka, domyślny rozmiar, format daty, tryb zaawansowany) **NIGDY nie modyfikuje** zapisanych szablonów w bazie danych ani sposobu ich renderowania po wczytaniu.

---

## 5. Precyzyjny Workflow Ekranów i Maszyny Stanów

Nawigacja składa się z dokładnie **5 ekranów**:
1. `StartScreen` (Ekran startowy)
2. `EditorScreen` (Ekran edycji etykiety)
3. `PrintScreen` (Widok druku)
4. `GalleryScreen` (Widok galerii)
5. `SettingsScreen` (Ekran ustawień)

---

### 5.1. Ekran 1: Ekran Startowy (`StartScreen`)

#### Górny pasek (`TopAppBar`):
- **Prawy górny róg:** Ikona ustawień (koło zębate, przycisk `56dp × 56dp`, `testTag = "btn_open_settings"`) -> przenosi do `SettingsScreen`.

#### Główna część ekranu — Deterministyczna Maszyna Stanów:

1. **Stan `BT_DISABLED` (Bluetooth w telefonie wyłączony ORAZ brak aktywnego połączenia USB):**
   - Na środku ekranu wielki przycisk (`wysokość >= 72dp`, pełna szerokość z marginesem `24dp`): **„Włącz Bluetooth”** (`testTag = "btn_enable_bt"`).
   - Kliknięcie prosi o wymagane uprawnienia Bluetooth (Android 12+: `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`; Android 8–11: `ACCESS_FINE_LOCATION`), a następnie wywołuje systemowy intent `BluetoothAdapter.ACTION_REQUEST_ENABLE`.
   - **Warunek USB:** Wyłącznie jeśli `settings.advancedMode == true`, pod głównym przyciskiem pojawia się drugi przycisk: **„Połącz kablem USB”** (`testTag = "btn_connect_usb"`). Jeśli `settings.advancedMode == false`, przycisk USB **nie istnieje** w drzewie UI.

2. **Stan `BT_READY_DISCONNECTED` (Bluetooth w telefonie włączony, ale drukarka nie jest połączona):**
   - Na środku ekranu wielki przycisk: **„Sparuj / Połącz z drukarką”** (`testTag = "btn_connect_bt"`).
   - Kliknięcie otwiera czytelny arkusz wyboru drukarki (`ModalBottomSheet`) skanujący i wyświetlający urządzenia Niimbot (`B1`, `B1 Pro` oraz już sparowane urządzenia Niimbot). Kliknięcie urządzenia nawiązuje połączenie, wysyła `Connect (0xC1)`, identyfikuje model (`B1` vs `B1 Pro`) i odpytuje RFID (`0x1A`, timeout `2500 ms` z 1 ponowieniem — wymagane dla B1 Pro).
   - **Warunek USB:** Wyłącznie jeśli `settings.advancedMode == true`, pod przyciskiem Bluetooth widnieje przycisk **„Połącz kablem USB”** (`testTag = "btn_connect_usb"`), który wyszukuje podłączoną drukarkę USB OTG, prosi o zgodę USB i wykonuje tę samą inicjalizację (`Connect` + identyfikacja + `RFID`).

3. **Stan `CONNECTED_RFID_LOCKED` (Drukarka połączona przez BT lub USB ORAZ automatycznie wykryto rozmiar etykiety z RFID):**
   - Wyświetlana jest karta statusu: nazwa połączonej drukarki (np. `Połączono: Niimbot B1 Pro`) oraz **zablokowana (tylko do odczytu)** informacja o wykrytej etykiecie, np. `Etykieta: 50 × 30 mm (Prostokątna)` (`testTag = "txt_detected_label"`).
   - **ZAKAZ ZMIANY ROZMIARU:** Lista rozwijana (`Select`) NIE jest wyświetlana i użytkownik **nie może zmienić** rozmiaru etykiety, dopóki w drukarce znajduje się rozpoznana przez RFID rolka.
   - Poniżej widnieje wielki, podświetlony (aktywny) przycisk **`START`** (`testTag = "btn_start"`). Kliknięcie inicjalizuje nowy pusty `LabelDraft` dla wykrytego rozmiaru (z domyślną czcionką i rozmiarem z `AppSettings`) i przenosi do `EditorScreen`.
   - **Warunek Galerii (1f):** Wyłącznie jeśli `settings.advancedMode == true`, bezpośrednio pod przyciskiem `START` widnieje aktywny przycisk **`Galeria`** (`testTag = "btn_open_gallery"`), który przenosi do `GalleryScreen`.

4. **Stan `CONNECTED_MANUAL_SELECT` (Drukarka połączona przez BT lub USB, ALE NIE udało się automatycznie wykryć rozmiaru etykiety z RFID):**
   - Wyświetlana jest karta połączonej drukarki oraz komponent **`Select` (ExposedDropdownMenuBox)** z listą 11 obsługiwanych rozmiarów etykiet dla Niimbot B1 / B1 Pro (tabela w sekcji 3.2), domyślnie bez wybranej wartości (`selectedLabelSpec = null`, placeholder `Wybierz rozmiar etykiety`).
   - Pod komponentem `Select` widnieje wielki przycisk **`START`** (`testTag = "btn_start"`):
     - Dopóki `selectedLabelSpec == null`: przycisk `START` jest **wygaszony (`enabled = false`)** i nie reaguje na kliknięcie.
     - Po wybraniu rozmiaru z listy (`selectedLabelSpec != null`): przycisk `START` **zapala się (`enabled = true`, pełny kolor główny)**; kliknięcie inicjalizuje nowy `LabelDraft` dla wybranego rozmiaru i przenosi do `EditorScreen`.
   - **Warunek Galerii (1f):** Wyłącznie jeśli `settings.advancedMode == true`, pod przyciskiem `START` pojawia się przycisk **`Galeria`** (`testTag = "btn_open_gallery"`). Jest on aktywny (`enabled = true`) wtedy i tylko wtedy, gdy `selectedLabelSpec != null` (aby Galeria zawsze znała aktywny rozmiar etykiety do wyszarzenia niepasujących szablonów).

---

### 5.2. Ekran 2: Ekran Edycji Etykiety (`EditorScreen`)

#### Zachowanie stanu projektu (`LabelSessionViewModel`):
- Wejście w `SettingsScreen` (prawy górny róg) i wyjście z niego **NIE MOŻE** skasować ani nadpisać bieżącego projektu `LabelDraft` użytkownika.

#### Górny pasek (`TopAppBar` — 3 elementy w jednej linii):
1. **Lewy górny róg:** Strzałka wstecz (`←`, `testTag = "btn_back"`) -> cofa do poprzedniego widoku (`StartScreen` lub `GalleryScreen`).
2. **Środek (pomiędzy strzałką wstecz a ikoną ustawień):** Przycisk **`Drukuj`** z ikoną drukarki (`testTag = "btn_go_to_print"`) -> przenosi użytkownika do `PrintScreen` z aktualnym `LabelDraft`.
3. **Prawy górny róg:** Ikona ustawień (koło zębate, `testTag = "btn_open_settings"`) -> przenosi do `SettingsScreen`.

#### Górna część ekranu — Podgląd i interaktywna kanwa etykiety:
- Wyświetla białą etykietę o dokładnych proporcjach (`widthMm : heightMm`) i kształcie (`RECTANGULAR`, `SQUARE` z zaokrągleniem rogów `2 mm`, lub `ROUND` jako idealne koło o średnicy `widthMm`) wybranym/wykrytym w poprzednim kroku, na kontrastowym jasnoszarym tle obszaru roboczego.
- **Wpisywanie tekstu (Wymaganie 2e):**
  - Kliknięcie w obszar etykiety (poza trybem manipulacji zaznaczonym obrazem) aktywuje pole edycji tekstu i otwiera klawiaturę ekranową.
  - Gdy tekst jest pusty i klawiatura nieaktywna, wyświetlany jest delikatny tekst pomocniczy w UI (nie trafia na wydruk!): *„Dotknij, aby wpisać tekst”*.
  - Tekst domyślnie ma wyrównanie poziome **do środka (`TextAlign.Center`)** i jest wycentrowany wertykalnie oraz horyzontalnie na etykiecie.

#### Algorytm pozycjonowania Tekstu i Ikony (`:label-engine` — Wymagania 4, 5, 2e, 2f, 2j):
Niech kanwa etykiety ma wymiary `(W, H)` w pikselach docelowego DPI drukarki oraz margines bezpieczny `M = round(1.5 mm * pxPerMm)`.
1. **Gdy brak ikony (`iconId == null`) i `isTextManuallyMoved == false`:**
   - Środek bloku tekstu znajduje się dokładnie w `(W / 2, H / 2)`.
2. **Gdy dodano ikonę (`iconId != null`):**
   - Rozmiar ikony `S_icon = min(round(H * 0.28), round(12.0 mm * pxPerMm))`, odstęp pionowy między dolną krawędzią tekstu a górną krawędzią ikony `G = round(1.5 mm * pxPerMm)`.
   - Jeśli tekst jest niepusty (`text.isNotBlank()`): łączna wysokość grupy `H_group = H_text + G + S_icon`.
     - Górna krawędź bloku tekstu: `Y_text_top = (H - H_group) / 2` (jeśli `isTextManuallyMoved == false`; przy włączonym trybie prostym zawsze).
     - Środek poziomy tekstu: `X_text_center = W / 2`.
     - Górna krawędź ikony: `Y_icon_top = Y_text_top + H_text + G`, środek poziomy ikony: `X_icon_center = W / 2`.
   - Jeśli tekst jest pusty (`text.isBlank()`): ikona jest wycentrowana w `(W / 2, H / 2)`.
   - **Ponowne centrowanie po edycji (Wymaganie 2f):** Jeżeli na etykiecie znajduje się ikona (`iconId != null`) i użytkownik edytuje istniejący tekst, to w momencie zakończenia edycji tekstu (utrata fokusu / zamknięcie klawiatury / przycisk Done) `isTextManuallyMoved` resetuje się do `false`, a grupa `[Tekst + Ikona]` zostaje ponownie automatycznie wycentrowana horyzontalnie i wertykalnie.
3. **Auto-dopasowanie w Trybie Prostym:** Jeśli w Trybie Prostym (`advancedMode == false`) wpisany tekst (lub grupa `[Tekst + Ikona]`) przekracza dostępny obszar `(W - 2*M, H - 2*M)`, silnik renderujący automatycznie zawija wiersze i w razie potrzeby zmniejsza efektywny rozmiar czcionki (minimalnie do `8 pt`), aby tekst nigdy nie został ucięty.
4. **Przesuwanie tekstu w Trybie Zaawansowanym (Wymaganie 2j):**
   - Gdy `settings.advancedMode == true`, użytkownik może przeciągać palcem (`pointerInput` drag) blok tekstu w obrębie granic etykiety `(M .. W - M, M .. H - M)`, co aktualizuje `textOffsetPx` i ustawia `isTextManuallyMoved = true`.

#### Dolny pasek narzędzi (`BottomActionBar` — unosi się nad klawiaturą przez `Modifier.imePadding()`):
Pasek jest zawsze przyklejony do dolnej krawędzi widocznego obszaru (gdy klawiatura systemowa jest otwarta, pasek unosi się bezpośrednio nad nią). Zawiera przyciski:

1. **Przycisk `Ikony` (`testTag = "btn_toggle_icons"`):**
   - Kliknięcie otwiera/zamyka dolny panel wyboru ikon (kategorie w zakładkach: *Owoce*, *Warzywa*, *Grzyby*, *Mięso i ryby*, *Zupy i dania*, *Nabiał i wypieki*, *Zioła*, *Słoiki i mrożenie* — łącznie minimum 48 monochromatycznych ikon wektorowych).
   - Kliknięcie ikony wstawia ją (lub podmienia istniejącą) na środek pod tekstem i uruchamia grupowe centrowanie `[Tekst + Ikona]`. Kliknięcie aktualnie wybranej ikony (lub kafelka „Brak ikony”) usuwa ikonę i ponownie centruje sam tekst.

2. **Przycisk `Dodaj datę` / `Usuń datę` (`testTag = "btn_toggle_date"`):**
   - **Stan 1 (`formattedDate == null`):** Przycisk w standardowym kolorze z napisem **`Dodaj datę`** (EN: `Add date`).
     - Kliknięcie pobiera dzisiejszą datę systemową (`LocalDate.now()`), formatuje ją zgodnie z aktualnymi ustawieniami `settings.dateOrder` i `settings.dateSeparator` (domyślnie `DD-MM-RRRR`, np. `25-12-2026`) i zapisuje w `LabelDraft.formattedDate`.
   - **Stan 2 (`formattedDate != null`):** Przycisk zmienia napis na **`Usuń datę`** (EN: `Remove date`) oraz zmienia kolor tła na **czerwony (`#D32F2F`, biały tekst/ikona)**.
     - Kliknięcie ustawia `formattedDate = null` (usuwa datę z etykiety) i przywraca przycisk `Dodaj datę`.
   - **Geometria renderowania daty (Wymaganie 2g):**
     - Czcionka daty: ta sama rodzina co etykieta (lub `Atkinson Hyperlegible` Bold), rozmiar stały `9 pt` (czytelny na 203 i 300 DPI).
     - **Etykiety prostokątne i kwadratowe (`RECTANGULAR`, `SQUARE`):** Data umieszczona w **lewym dolnym rogu** wewnątrz marginesu bezpiecznego: `x = M`, linia bazowa `y = H - M`, wyrównanie do lewej.
     - **Etykiety okrągłe (`ROUND`):** Data umieszczona w **wygiętej formie po łuku okręgu**, wyśrodkowana na **środku dolnej krawędzi okręgu** (godzina 6:00). Dokładny wzór: okrąg o środku `(W/2, H/2)` i promieniu linii bazowej tekstu `R_arc = (W / 2) - M - (fontAscent * 0.25f)`; ścieżka łuku biegnie przeciwnie do ruchu wskazówek zegara wokół kąta `90°` (dół koła) z `TextAlign.Center` na `Canvas.drawTextOnPath`, tak aby litery stały pionowo do środka koła i czytało się je naturalnie od lewej do prawej wzdłuż dolnej krawędzi.

3. **Przycisk `Dodaj obraz` (`testTag = "btn_add_image"` — WIDOCZNY WYŁĄCZNIE GDY `settings.advancedMode == true`):**
   - W trybie prostym przycisk nie istnieje.
   - Kliknięcie uruchamia systemowy **Android Photo Picker** (`PickVisualMedia(PickVisualMedia.ImageOnly)` — **wyłącznie z galerii telefonu**, brak dostępu do aparatu).
   - Na etykiecie może znajdować się **maksymalnie 1 obraz** (wybór nowego zastępuje poprzedni).
   - Wybrany obraz jest natychmiast konwertowany do skali szarości + 1-bitowego ditheringu **Floyd-Steinberg** i umieszczany na warstwie tła (pod tekstem, ikoną i datą).
   - Obraz można skalować gestem uszczypnięcia (pinch-to-zoom) i przesuwać palcem na etykiecie.
   - **Panel manipulacji obrazem (po kliknięciu w obraz na etykiecie — Wymaganie 2i + ustalenia):**
     W dolnej części ekranu pojawia się pasek narzędzi obrazu zawierający:
     - `Dopasuj do etykiety` (`btn_img_fit`) — skaluje obraz proporcjonalnie (`ContentScale.Fit`) do wymiarów etykiety i zeruje przesunięcie `(0, 0)`
     - `Wyśrodkuj pionowo` (`btn_img_center_v`) — ustawia `offsetY = 0`
     - `Wyśrodkuj poziomo` (`btn_img_center_h`) — ustawia `offsetX = 0`
     - **4 przyciski kierunkowe przesuwania:** `Przesuń w górę (↑)` (`offsetY -= step`), `Przesuń w dół (↓)` (`offsetY += step`), `Przesuń w lewo (←)` (`offsetX -= step`), `Przesuń w prawo (→)` (`offsetX += step`), gdzie `step = settings.imageNudgeStepPx` (domyślnie `10 px`, konfigurowalne w Ustawieniach zaawansowanych)
     - `Usuń obraz` (`btn_img_delete`, kolor czerwony) — usuwa obraz z etykiety.

4. **Przycisk `Tekst` (`testTag = "btn_text_style"` — WIDOCZNY WYŁĄCZNIE GDY `settings.advancedMode == true`):**
   - Kliknięcie otwiera dolny panel ustawień tekstu zawierający dokładnie 5 kontrolek:
     1. **Wybór czcionki** (`Select` z 5 wbudowanymi czcionkami)
     2. **Kursywa** (`FilterChip` / przycisk toggle *I*)
     3. **Pogrubienie / Wyboldowanie** (`FilterChip` / przycisk toggle **B**)
     4. **Rozmiar czcionki** (pole numeryczne + przyciski `-`/`+`, zakres `8..72`, domyślnie z ustawień: `20`)
     5. **Podkreślenie** (`FilterChip` / przycisk toggle <u>U</u>)

---

### 5.3. Ekran 3: Widok Druku (`PrintScreen`)

1. **Lewy górny róg:** Strzałka wstecz (`←`, `testTag = "btn_back"`) -> wraca do poprzedniego widoku (`EditorScreen` lub `GalleryScreen`).
2. **Górna część ekranu:** Finalny podgląd drukowanej etykiety **1:1 WYSIWYG** — wyświetla dokładnie tę monochromatyczną (1-bitową) bitmapę, która zostanie wysłana do głowicy drukarki Niimbot (z uwzględnieniem DPI podłączonego modelu `203` lub `300`, ditheringu obrazu, tekstu po łuku oraz opcji Negatyw).
3. **Pod podglądem etykiety — Ilość kopii do wydruku:**
   - Układ poziomy: po lewej przycisk **`-`** (`btn_copies_minus`), na środku klikalny **`Input` numeryczny** (`input_copies`, klawiatura cyfrowa), po prawej przycisk **`+`** (`btn_copies_plus`).
   - Wartość domyślna: `1`, dozwolony zakres: `1..99` (`-` wygaszony przy `1`, `+` wygaszony przy `99`).
4. **Pod ilością kopii — Checkbox `Negatyw` (`chk_negative`):**
   - Zaznaczenie zamienia wszystkie piksele czarne (`1`) na białe (`0`) oraz białe (`0`) na czarne (`1`) **wyłącznie wewnątrz maski kształtu etykiety** (dla etykiety okrągłej inwersja zachodzi tylko dla pikseli wewnątrz koła `(x - W/2)^2 + (y - H/2)^2 <= (W/2)^2`, narożniki poza kołem pozostają białe/niezadrukowane). Podgląd aktualizuje się natychmiast.
5. **Dolna część ekranu — Przyciski akcji:**
   - Główny wielki przycisk: **`Wydrukuj`** (`btn_print_execute`).
     - Kliknięcie wysyła zadanie druku (`B1PrintTask` lub `B1ProPrintTask`) dla zadanej liczby kopii i gęstości `settings.printDensity`.
     - W trakcie druku wyświetla się modal postępu (`Drukowanie kopii X z Y...`) z przyciskiem `Anuluj` (`0xDA`).
     - W razie błędu drukarki (brak papieru, otwarta pokrywa, niska bateria, rozłączenie BT/USB) wyświetlany jest czytelny komunikat błędu po polsku/angielsku z przyciskiem `Spróbuj ponownie`.
   - **Warunek trybu zaawansowanego (Wymaganie 3f):** Wyłącznie jeśli `settings.advancedMode == true`, obok/nad przyciskiem `Wydrukuj` dostępny jest przycisk **`Zapisz`** (`btn_save_template`), który zapisuje aktualną etykietę jako zamrożony szablon w bazie Room (widoczny od razu w Galerii) i wyświetla krótki komunikat potwierdzający (`Snackbar`: *„Zapisano w galerii”*).

---

### 5.4. Ekran 4: Widok Galerii (`GalleryScreen`)

1. **Lewy górny róg:** Przycisk wstecz (`←`, `testTag = "btn_back"`) -> cofa do **`StartScreen`**.
2. **Górna część ekranu (środek):** Nagłówek **`Galeria`** (EN: `Gallery`).
3. **Reszta ekranu:** Przewijalna lista (`LazyColumn` / `LazyVerticalGrid`) kafelków zapisanych szablonów.
4. **Kolejność sortowania i wyszarzanie niepasujących szablonów:**
   - **Grupa 1 (na górze galerii):** Szablony zgodne z aktualnie wybraną/wykrytą etykietą (`template.labelSpecId == activeLabelSpecId`), posortowane od najnowszego do najstarszego. Renderowane z pełnym kontrastem.
   - **Grupa 2 (na samym końcu galerii):** Szablony NIEPASUJĄCE do aktualnie wybranej/wykrytej etykiety (`template.labelSpecId != activeLabelSpecId`), posortowane od najnowszego do najstarszego. Cały kafelek jest **wyszarzony (`alpha = 0.45f`, szare tło)** i opatrzony etykietą wymaganego rozmiaru (np. `50 × 30 mm`).
5. **Każdy kafelek prezentuje wyrenderowany podgląd szablonu oraz pod spodem dokładnie 3 przyciski:**
   - **`Usuń`** (ikona kosza, zawsze aktywny — również na wyszarzonych szablonach): po kliknięciu otwiera się okno dialogowe z pytaniem potwierdzającym (*„Czy na pewno chcesz usunąć ten szablon? Tej operacji nie można cofnąć.”* + przyciski `Anuluj` / `Usuń`). Po potwierdzeniu szablon i jego pliki są trwale usuwane z bazy i pamięci aplikacji.
   - **`Edytuj`** (ikona długopisu; aktywny dla pasujących szablonów, **wygaszony `enabled = false`** dla wyszarzonych): ładuje głęboką kopię szablonu do edytora i przenosi do `EditorScreen`.
   - **`Drukuj`** (ikona drukarki; aktywny dla pasujących szablonów, **wygaszony `enabled = false`** dla wyszarzonych): ładuje szablon i przenosi bezpośrednio do `PrintScreen`.

---

### 5.5. Ekran 5: Ekran Ustawień (`SettingsScreen`)

1. **Lewy górny róg:** Ikona **`✕`** (`Icons.Default.Close`, `testTag = "btn_close_settings"`) -> zamyka ekran ustawień i wraca do poprzedniego ekranu (bez kasowania roboczego projektu w edytorze).
2. **Środek górnego paska:** Napis **`Ustawienia`** (EN: `Settings`).
3. **Zapis w czasie rzeczywistym (Wymaganie 5e):** Każda zmiana kontrolki natychmiast zapisuje nową wartość do DataStore. Na ekranie **nie ma** przycisku „Zapisz” ani „Zatwierdź”.
4. **Brak wpływu na szablony (Wymaganie 5f):** Żadna zmiana w tym ekranie nie modyfikuje istniejących szablonów w Galerii.
5. **Lista kontrolek (zawsze widoczne):**
   - **Język aplikacji:** wybór pomiędzy **`Polski`** a **`English`** (natychmiastowe przełączenie języka UI przez `AppCompatDelegate.setApplicationLocales`).
   - **Domyślna wielkość czcionki:** pole `Input` numeryczne (zakres `8..72`, wartość domyślna `20`).
   - **Domyślna czcionka:** lista wyboru `Select` (5 wbudowanych czcionek, wartość domyślna **`Atkinson Hyperlegible`**).
   - **Widok zaawansowany:** `Checkbox` (domyślnie odznaczony `false`).
6. **Lista kontrolek dodatkowych (pojawiają się dynamicznie POD checkboxem „Widok zaawansowany” WYŁĄCZNIE wtedy, gdy `Widok zaawansowany == true`):**
   - **Wielkość skoku przesunięcia obrazu (px):** pole `Input` numeryczne (zakres `1..100`, domyślnie `10`).
   - **Kolejność daty:** `Select` (`DD-MM-RRRR` [domyślna], `RRRR-MM-DD`, `MM-DD-RRRR`).
   - **Separator daty:** `Select` (`-` [domyślny], `.`, `/`, `spacja`).
   - **Intensywność (gęstość) wydruku:** `Select` (`1` .. `5`, domyślnie `3`).

---

## 6. Zasady Inżynieryjne dla Agentów AI (Git, TDD, Checkpointy, Jakość)

1. **Praca bezpośrednio na gałęzi `master`:** Agenci nie tworzą osobnych branchy ani PR-ów — każdy ukończony i zweryfikowany checkpoint jest commitowany bezpośrednio na `master`.
2. **Ścisłe Test-Driven Development (TDD):**
   - Przed napisaniem jakiejkolwiek klasy produkcyjnej lub ekranu Compose agent MUSI najpierw napisać testy jednostkowe / testy UI, uruchomić je, potwierdzić fazę **RED** (test nie przechodzi), następnie napisać minimalną implementację (**GREEN**) i zrefaktoryzować kod (**REFACTOR**).
3. **Commit co Checkpoint i Ochrona przed Wyczerpaniem Tokenów:**
   - Projekt jest podzielony w pliku `PROGRESS.md` na atomowe checkpointy (`CP-01` .. `CP-12`).
   - Po ukończeniu każdego checkpointu agent:
     1. Uruchamia `./scripts/verify-checkpoint.sh` (testy + `ktlintCheck` + `detekt` + `lintDebug`).
     2. Aktualizuje status checkpointu w `PROGRESS.md` (zapisując co zrobiono i co jest następnym krokiem).
     3. Wykonuje atomowy commit na `master` o formacie: `checkpoint(CP-XX): <krótki opis>`.
   - **Wznawianie sesji:** Nowy agent po resecie kontekstu lub wyczerpaniu tokenów czyta **wyłącznie** `AGENTS.md`, `PROGRESS.md` oraz `git status` / `git log -n 5`, a następnie od razu kontynuuje aktywny checkpoint bez ponownego skanowania ukończonych modułów.
4. **Czysty Kod, Optymalizacja i Niezależne Code Review (obowiązkowe co Checkpoint):**
   - Kod produkcyjny w `src/main/` podlega twardym regułom ze skilla `clean-code-and-review`: całkowity zakaz operatora `!!`, zakaz połykania wyjątków, obowiązkowy downsampling zdjęć z galerii (`inSampleSize`), operacje pikselowe wyłącznie na tablicach prymitywnych (`IntArray`/`ByteArray`), brak alokacji obiektów wewnątrz `Canvas`/`DrawScope`, stabilne `key` na listach Compose, `collectAsStateWithLifecycle()` oraz ścisła izolacja I/O i CPU poza wątkiem `Main`.
   - Przed każdym commitem checkpointu (`checkpoint(CP-XX): ...`) zmiany przechodzą niezależne **Code Review (`git diff`)** wykonywane przez osobnego agenta recenzującego; wszystkie błędy blokujące muszą zostać naprawione i zweryfikowane skryptem `./scripts/verify-checkpoint.sh` przed zapisaniem commita na `master`.
5. **Instalowalny pakiet APK:**
   - Projekt musi budować gotowy do instalacji na telefonie plik APK komendą `./gradlew :app:assembleDebug` (oraz skonfigurowany wariant `release` z lokalnym kluczem podpisującym do instalacji bezpośrednio na telefonach domowników przez `adb install` lub menedżer plików Androida).

---

## 7. Plan Checkpointów Implementacyjnych (Mapa Drogowa dla Agentów)

| ID | Nazwa Checkpointu | Moduł | Główne kryterium odbioru (TDD + Gate) |
| :--- | :--- | :--- | :--- |
| **CP-01** | Inicjalizacja projektu Gradle, Version Catalog, Detekt, ktlint | `root`, `:niimbot-protocol`, `:label-engine`, `:app` | `./scripts/verify-checkpoint.sh` przechodzi na pustym szkielecie 3 modułów |
| **CP-02** | Ramkowanie pakietów Niimbot, XOR CRC, parser odpowiedzi, RFID `0x1A` | `:niimbot-protocol` | 100% pokrycia testami pakietów `0x55 0x55 .. 0xAA 0xAA`, `Connect`, `Heartbeat`, `RfidInfo`, `PrinterInfo` |
| **CP-03** | Kodowanie wierszy bitmapy (`0x84`, `0x83`, `0x85`) oraz `B1PrintTask` i `B1ProPrintTask` | `:niimbot-protocol` | Testy z `FakePrinterTransport` weryfikujące kompletną sekwencję druku wielokopiowego 203 DPI (`384 px`) i 300 DPI (`567 px`) |
| **CP-04** | Silnik geometrii etykiet, centrowanie `[Tekst + Ikona]`, formatowanie daty i maski kształtów | `:label-engine` | Testy jednostkowe układu prostokątnego, kwadratowego i okrągłego, ponownego centrowania oraz kroków przesunięcia obrazu |
| **CP-05** | Konwersja obrazów Grayscale + Dithering Floyd-Steinberg + Renderowanie 1-bit Bitmap (w tym data po łuku i Negatyw) | `:label-engine`, `:app` | Testy Robolectric weryfikujące piksele wyrenderowanej bitmapy: tekst, ikona, łuk daty na kole, maska negatywu |
| **CP-06** | Warstwa danych Android: Jetpack DataStore (`AppSettings`) + Room (`SavedTemplate`) + i18n PL/EN | `:app` | Testy natychmiastowego zapisu ustawień, zamrażania szablonów (brak mutacji po zmianie ustawień) i przełączania języka |
| **CP-07** | Warstwa transportu sprzętowego Android: BLE GATT, Classic SPP fallback, USB OTG Serial | `:app` | Testy menedżera połączeń, skanowania, timeoutów RFID i obsługi błędów drukarki |
| **CP-08** | Zasoby wizualne: 5 czcionek OFL (`Atkinson Hyperlegible` jako domyślna) + katalog >= 48 ikon wektorowych żywności | `:app` | Testy ładowania wszystkich zasobów fontów z polskimi znakami i wszystkich ikon kategorii żywności |
| **CP-09** | UI (TDD Compose): `StartScreen` + `SettingsScreen` + maszyna stanów BT/USB/RFID | `:app` | Testy Compose UI wszystkich stanów (BT wył., parowanie, RFID wykryte = brak zmiany rozmiaru, brak RFID = select + wygaszony START, USB/Galeria tylko w zaawansowanym) |
| **CP-10** | UI (TDD Compose): `EditorScreen` (klawiatura + pływający dolny pasek, ikony, czerwony przycisk usuń datę, obraz i tekst w zaawansowanym) | `:app` | Testy Compose UI centrowania, zachowania projektu przy wejściu w Ustawienia, panelu obrazu z 4 kierunkami i panelu stylu tekstu |
| **CP-11** | UI (TDD Compose): `PrintScreen` (kopie `-/input/+`, Negatyw, Wydrukuj, Zapisz) + `GalleryScreen` (wyszarzone niepasujące na końcu, Usuń z potwierdzeniem, Edytuj, Drukuj) | `:app` | Testy Compose UI pełnego przepływu zapisu szablonu, sortowania i wyszarzania w Galerii oraz dialogu usuwania |
| **CP-12** | Integracja End-to-End, weryfikacja dostępności dla seniorów, podpisanie i budowa instalowalnego APK | `:app` | Pełny pakiet testów + `detekt` + `ktlintCheck` + `lintDebug` + wygenerowany instalowalny plik `.apk` |
