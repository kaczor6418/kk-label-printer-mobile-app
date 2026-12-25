---
name: clean-code-and-review
description: >-
  Defines mandatory Clean Code, readability, memory/CPU optimization, Jetpack Compose
  stability, and coroutine/resource-safety rules for KK Label Printer, plus the
  independent Code Review checklist executed on git diff before every checkpoint commit.
  Use during the REFACTOR phase and for all Code Review runs across CP-01..CP-12.
---

# Clean Code, Performance & Code Review Skill

Ten skill określa **twarde standardy jakości, czytelności i optymalizacji kodu**, które musi spełniać każdy checkpoint przed commitem na `master`. Obowiązuje zarówno agenta piszącego kod (w fazie `REFACTOR`), jak i niezależnego agenta wykonującego **Code Review**.

---

## 1. Zakazane Błędy Optymalizacyjne (Wydajność i Pamięć na Starszych Telefonach)

Aplikacja wspiera starsze telefony seniorów (`minSdk = 26`). Poniższe błędy są **blokujące (`BLOCKING`)**:

1. **Pamięć i Bitmapy (`OutOfMemoryError` & GC Thrashing):**
   - **Obowiązkowy downsampling przed dekodowaniem zdjęcia z Galerii:** Nigdy nie wywołuj `BitmapFactory.decodeStream` / `decodeFile` w pełnej rozdzielczości aparatu (12–50 MP!). Zawsze najpierw odczytaj wymiary (`inJustDecodeBounds = true`) i wylicz `inSampleSize`, aby zdekodowana bitmapa miała maksymalnie `~2×` docelowy wymiar etykiety w pikselach (np. max `1200 px` dłuższego boku dla głowicy `567 px`).
   - **Płaskie tablice prymitywne w algorytmach pikselowych:** W ditheringu Floyd-Steinberg, konwersji grayscale, masce Negatywu i pakowaniu wierszy `0x85` używaj wyłącznie `IntArray`, `ByteArray` lub `FloatArray`. **Zakaz** tworzenia obiektów `data class Pixel(...)` lub `List<List<Int>>` w pętlach po pikselach (boxing setek tysięcy obiektów zamraża GC).
   - **Zero alokacji w `onDraw` / `Canvas`:** Obiekty `Paint`, `Path`, `RectF` tworzy się poza pętlami rysowania / `DrawScope` (lub zapamiętuje przez `remember`), nigdy w każdej klatce renderowania.

2. **Jetpack Compose (Płynność 60 FPS, Zero Zbędnych Rekompozycji):**
   - **Niemutowalny `UiState`:** Wszystkie stany przekazywane do `@Composable` muszą być niemutowalnymi `data class` / `sealed interface` (zakaz `var`, `MutableList` i surowych mutowanych buforów w `UiState`).
   - **Stabilne klucze na listach:** Każde `items(...)` w `LazyColumn` / `LazyVerticalGrid` (Galeria szablonów, siatka Ikon, skaner drukarek BT) MUSI definiować `key = { it.id }`.
   - **Ciężkie obliczenia poza `@Composable`:** Renderowanie podglądu 1-bitowej bitmapy, dithering i sortowanie listy szablonów muszą odbywać się w `ViewModel` / repozytorium na `Dispatchers.Default` (z `debounce` ~100–150 ms przy szybkim pisaniu z klawiatury), a nie synchronicznie w ciele funkcji `@Composable`.
   - **`collectAsStateWithLifecycle()`:** Zawsze używaj `collectAsStateWithLifecycle()` zamiast `collectAsState()`, aby nie obciążać CPU/BLE, gdy aplikacja jest w tle.

3. **Współbieżność, I/O i Zarządzanie Zasobami Sprzętowymi (`Main-Safety`):**
   - **Zero blokowania wątku `Main`:** Operacje dyskowe, Room, DataStore, gniazda Bluetooth/USB muszą działać na `Dispatchers.IO`, a operacje CPU (dithering, kompresja wierszy) na `Dispatchers.Default`. Zakaz `runBlocking` w kodzie produkcyjnym (`src/main/`).
   - **Brak wycieków sprzętu i strumieni:** Każdy `InputStream` / `OutputStream` musi być zamykany przez `.use { ... }`. Połączenia `BluetoothGatt` (`gatt.close()`), `BluetoothSocket`, `UsbSerialPort` oraz odbiorniki `BroadcastReceiver` muszą być deterministycznie zwalniane przy rozłączeniu, błędzie (`finally`) oraz w `onCleared()`.

---

## 2. Zasady Czystego i Czytelnego Kodu (Clean Code & Readability)

1. **Małe, jednozadaniowe funkcje i klasy (SRP):**
   - Pojedyncza funkcja logiki biznesowej nie powinna przekraczać **~40 linii** (i złożoności cyklomatycznej `<= 10`).
   - Ekrany Compose dziel na małe, czytelne pod-komponenty o mówiących nazwach (np. `RfidLockedLabelCard`, `ManualLabelDropdown`, `FloatingEditorToolbar`, `ImageNudgeControls`, `GalleryTemplateCard`), zamiast jednej funkcji na 400 linii.
   - Pojedynczy plik `.kt` nie powinien przekraczać **~300 linii**.
2. **Bezpieczeństwo typów i obsługa błędów:**
   - **Całkowity zakaz operatora `!!`** w kodzie produkcyjnym (`src/main/`) — używaj bezpiecznego `?.`, `?:`, `requireNotNull(x) { "Jasny powód" }` lub modelowania stanów przez `sealed interface`.
   - **Zakaz połykania wyjątków:** Nigdy nie pisz pustego `catch (e: Exception) {}`. Wyjątek musi zostać zmapowany na jawny błąd domenowy (`PrinterError`, `Result.Failure`) lub zalogowany z kontekstem, a `CancellationException` w korutynach musi być zawsze przepuszczany (`throw e`)!
3. **Nazewnictwo z jednostkami i zero „Magic Numbers”:**
   - Każda zmienna wymiaru lub czasu musi mieć jednostkę w nazwie: `widthMm`, `headWidthPx`, `fontSizePt`, `nudgeStepPx`, `rfidTimeoutMs`.
   - Bajty protokołu, UUID i progi umieszczaj w nazwanych stałych (`const val`, `object RequestCode`, `enum class`).
4. **Higiena kodu i testów:**
   - Zero zakomentowanego starego kodu, zero nieużywanych parametrów i zero niedokończonych `TODO` w zamykanym checkpoincie.
   - Komentarze pisz wyłącznie tam, gdzie wyjaśniają *dlaczego* (np. matematyka ujemnego kąta łuku na okrągłej etykiecie lub specyfika firmware B1 Pro), a nie powtarzają nazwę funkcji.
   - **Zasada dokumentowania obejść (`WORKAROUND`):** Jeśli z powodu ograniczeń sprzętu (Niimbot B1/B1 Pro), specyfiki Android BLE/USB lub biblioteki zewnętrznej musisz zastosować obejście zamiast idealnie czystego rozwiązania, **obowiązkowo** dodaj nad nim krótki komentarz w formacie:
     ```kotlin
     // WORKAROUND(<kontekst>): <dlaczego czyste rozwiązanie nie działa i dlaczego to obejście jest potrzebne>
     ```
     Dzięki temu Code Reviewer rozróżni świadomy, uzasadniony kompromis techniczny od przypadkowego błędu.
   - Testy TDD muszą weryfikować realne zachowanie i wartości brzegowe (puste dane, polskie znaki, uszkodzona ramka XOR, maksymalna liczba kopii), a nie puste asercje.

---

## 3. Procedura dla Agenta Wykonującego Niezależne Code Review

Gdy uruchamiany jesteś w roli **Code Reviewer** dla checkpointu `CP-XX`:

1. **Oszczędzaj tokeny — sprawdzaj wyłącznie zmiany z bieżącego checkpointu:**
   Implementer przed oddaniem kodu do review wykonuje `git add -A` (bez commita). Uruchom w terminalu:
   ```bash
   git status -s && git diff --cached --stat && git diff --cached
   ```
   *(Jeśli w `git status -s` są też nieindeksowane zmiany robocze, sprawdź dodatkowo `git diff`. Czytaj pełne pliki tylko wtedy, gdy kontekst wokół zmienionych linii w diffie nie wystarcza do oceny wycieku zasobów lub architektury).*
2. **Zweryfikuj kod względem 4 kryteriów:**
   - **Zgodność ze specyfikacją:** Czy zrealizowano 100% wymagań `CP-XX` z `APPLICATION_DESCRIPTION.md` bez dodawania zmyślonych funkcji?
   - **Wydajność i brak błędów optymalizacyjnych:** Sprawdź wszystkie punkty z Sekcji 1 (bitmapy, tablice prymitywne, brak alokacji w pętlach/Canvas, `key` w `LazyColumn`, `Dispatchers`, brak wycieków GATT/USB/Stream, przepuszczanie `CancellationException`).
   - **Czytelność i Clean Code:** Sprawdź Sekcję 2 (brak `!!` w `src/main/`, brak połkniętych wyjątków, nazwy z jednostkami, małe funkcje i rozbite komponenty Compose, brak magic numbers).
   - **Pragmatyczna ocena obejść (`// WORKAROUND(...)`):** Nie odrzucaj automatycznie każdego obejścia — jeśli fragment ma komentarz `// WORKAROUND(...)`, oceń czy podany powód (sprzęt/firmware/API Androida) jest realny, a obejście bezpieczne i dobrze odizolowane. Odrzucaj jako `BLOCKING` tylko nieudokumentowane hacki lub obejścia, dla których istnieje oczywiste czyste rozwiązanie bez skutków ubocznych.
   - **Jakość testów TDD:** Czy istnieją rzetelne testy dla każdego nowego zachowania i warunków brzegowych?
3. **Zwróć zwięzły werdykt przez `finish`:**
   - `approved = true` wyłącznie wtedy, gdy lista `blocking_issues` jest pusta (`[]`).
   - Każdy wpis w `blocking_issues` musi wskazywać dokładny plik, linię/funkcję oraz konkretną poprawkę (np. `"app/.../ImageProcessor.kt:42 - decodeFile bez inSampleSize grozi OOM; dodaj dwuetapowe dekodowanie z inJustDecodeBounds"`).
   - Nie modyfikuj plików samodzielnie w roli Reviewera — zgłoś precyzyjną listę dla Implementera.
