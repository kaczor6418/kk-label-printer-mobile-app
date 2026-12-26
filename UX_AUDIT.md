# Audyt UX / UI i Material Design 3 — Aplikacja **Etykier**

**Data audytu:** 2026-12-26  
**Urządzenie referencyjne:** Google Pixel 11 Pro (20 zrzutów ekranu: Light / Dark, Tryb Prosty / Zaawansowany, stany z IME i panelami)  
**Standard oceny:** Google Material Design 3 (`m3.material.io`) + ergonomia seniorów bez efektu „apki dla dziadków”

---

## Ocena ogólna

### Co już działa dobrze
- **Przejrzysty przepływ 5 ekranów i brak zbędnego szumu informacyjnego:** architektura Start → Edytor → Druk (+ Galeria i Ustawienia) jest logiczna, spokojna i łatwa do zrozumienia w 2 sekundy.
- **Świetne zachowanie pływającego paska Edytora nad klawiaturą IME (`05_editor_ime_open.png`):** dolny pasek narzędzi płynnie unosi się nad klawiaturą, a podgląd etykiety i pole edycji tekstu pozostają w pełni widoczne.
- **Czytelna, spójna paleta bazowa (granat + szałwiowa zieleń) i dobre ikony żywności (`06_editor_icons_panel.png`):** wektorowe ikony owoców/produktów są minimalistyczne, kontrastowe i dobrze skalują się na podglądzie.
- **Poprawny kontener podglądu w Galerii w trybie Ciemnym (`19_gallery_dark.png`):** biała etykieta spoczywa na ciemnoszarej powierzchni `surfaceContainerHigh`, bez efektu oślepiania.
- **Czytelna walidacja pustej etykiety (`21_print_dark.png`):** komunikat błędu na ekranie druku jest zrozumiały i jednoznacznie blokuje przycisk `Wydrukuj`.

### Gdzie aplikacja wciąż wygląda topornie / niezgodnie z Material Design 3
1. **Systemowy pasek statusu jest zepsuty w Light Mode (`P0`):** białe ikony na białym tle są całkowicie nieczytelne, a `.safeDrawingPadding()` na każdym `Scaffold` odcina pasek statusu od `TopAppBar`.
2. **Ekran Druku psuje Dark Mode (`P0`):** hardcoded jasnoszara karta `EditorPalette.WorkspaceBackground` oślepia w nocy i sprawia, że napis z rozmiarem etykiety ma niemal zerowy kontrast.
3. **Ucinany tekst w Edytorze (`P0`):** etykieta `Dodaj obr...` jest ucinana już przy domyślnym `fontScale = 1.0f`.
4. **Efekt „apki dla dziadków” (`P1`):** przyciski o wysokości `64–72 dp` z agresywnymi cieniami (`defaultElevation = 4–6 dp`), rozdmuchana typografia (`labelLarge = 18.sp Bold`, `bodyLarge = 18.sp`) oraz ciężkie ramki `1–2 dp` wokół każdego elementu nadają aplikacji ociężały, przestarzały wygląd zamiast lekkości Google Keep / Google Home.
5. **Niespójności między ekranami (`P1`):** każdy `TopAppBar` ma inne wyrównanie (w `StartScreen` logo jest wrzucone do `actions` po prawej!), przyciski na `StartScreen` mają zaokrąglenie `20 dp`, a na `PrintScreen` są wielkimi pigułami `CircleShape`, a w `SettingsScreen` użyto `Checkbox` zamiast M3 `Switch`.

---

## Podsumowanie liczby problemów

| Priorytet | Liczba | Zakres |
| :--- | :---: | :--- |
| **P0 — Krytyczne (UX / dostępność)** | **3** | Niewidoczny status bar, zepsuty kontrast Dark Mode w `PrintScreen`, ucinane `"Dodaj obr..."` |
| **P1 — Ważne (estetyka i M3)** | **10** | Proporcje/cienie, niespójne TopAppBary, odwrócone powierzchnie Dark Mode, kształty przycisków, kontrolki M3 |
| **P2 — Szlify „wow”** | **5** | Karta drukarki, grupowanie Ustawień, obwódka negatywu, metadane w Galerii, ikony w dropdownie |

---

## P0 — Krytyczne problemy UX i dostępności

### UX-01 · [P0] · Wszystkie ekrany (`MainActivity.kt`, `Theme.kt`, `StartScreen.kt`, `EditorScreen.kt`, `PrintScreen.kt`, `GalleryScreen.kt`, `SettingsScreen.kt`)
- **Co widać na ekranie:** Na wszystkich zrzutach w trybie Jasnym (`01_start_connected.png`, `03_start_ready.png`, `04_editor_empty.png`, `08_print_normal.png`, `10_settings_top.png`, `16_gallery.png`) ikony systemowego paska statusu (godzina `12:42`, Wi-Fi, zasięg) są **białe na białym tle** — praktycznie niewidoczne. Ponadto nad `TopAppBar` na każdym ekranie (zarówno w Light, jak i Dark — `18_start_dark.png`) znajduje się odcięty pasek w kolorze tła zamiast płynnego przejścia koloru `TopAppBar` pod pasek statusu.
- **Dlaczego to psuje UX / estetykę:** Całkowita utrata czytelności paska statusu łamie podstawowe wytyczne Android Edge-to-Edge i WCAG. Przyczyną jest jednorazowe wywołanie `enableEdgeToEdge()` w `MainActivity.kt:33` bez aktualizacji `isAppearanceLightStatusBars` przy zmianie `ThemeMode` oraz stosowanie `.safeDrawingPadding()` na całym `Scaffold` (np. `StartScreen.kt:148`, `EditorScreen.kt:115`, `PrintScreen.kt:83`).
- **Jednoznaczna rekomendacja zmiany:**
  1. W `KKLabelPrinterTheme` (`Theme.kt`) dodać `SideEffect` pobierający `LocalView.current` i ustawiający `WindowInsetsControllerCompat(window, view).isAppearanceLightStatusBars = !useDarkTheme` oraz `isAppearanceLightNavigationBars = !useDarkTheme` (z bezpiecznym sprawdzeniem `!view.isInEditMode` i rzutowaniem `view.context as? Activity`).
  2. Usunąć `.safeDrawingPadding()` z `Scaffold` we wszystkich 5 ekranach. Pozwolić `TopAppBar` / `CenterAlignedTopAppBar` na natywne użycie `windowInsets = TopAppBarDefaults.windowInsets` (dzięki temu tło `surfaceContainer` płynnie wypełni obszar pod paskiem statusu), a dolny inset systemowy obsłużyć przez `innerPadding` (lub `navigationBarsPadding()` na dolnym pasku / treści przewijanej).

---

### UX-02 · [P0] · Ekran Druku (`PrintComponents.kt`, `Theme.kt`)
- **Co widać na ekranie:** Na zrzucie `21_print_dark.png` (tryb Ciemny) cały kontener sekcji podglądu etykiety ma **oślepiająco jasnoszare tło** (`#DCE1E7`), a etykieta z wymiarami `50 × 30 mm (Prostokątna) • 203 DPI` jest wypisana jasnoszarym tekstem (`onSurfaceVariant` z palety Dark = `#C4C7D0`) na tym jasnoszarym tle — napis jest niemal niewidoczny.
- **Dlaczego to psuje UX / estetykę:** Kontrast napisu spada do ~1.3:1 (krytyczne naruszenie WCAG AA/AAA), a wielki jasny prostokąt psuje cały tryb Ciemny. Źródłem błędu jest hardcoded kolor `EditorPalette.WorkspaceBackground = Color(0xFFDCE1E7)` w `PrintComponents.kt:67` (zdefiniowany w `Theme.kt:185`), podczas gdy w `GalleryCard.kt:127` ten sam kontener poprawnie używa roli M3.
- **Jednoznaczna rekomendacja zmiany:**
  1. W `PrintComponents.kt` (`PrintLabelPreviewSection`, linia 67) zmienić `color = EditorPalette.WorkspaceBackground` na `color = MaterialTheme.colorScheme.surfaceContainerHigh`.
  2. Pozostawić `Color.White` wyłącznie na wewnętrznej powierzchni fizycznej etykiety (`PrintPreviewFrame`, linia 114).
  3. Usunąć hardcoded `WorkspaceBackground` z `EditorPalette` w `Theme.kt:185`, aby zapobiec jego ponownemu użyciu.

---

### UX-03 · [P0] · Ekran Edytora (`EditorBottomToolbar.kt`, `values-pl/strings.xml`, `values/strings.xml`)
- **Co widać na ekranie:** Na wszystkich 6 zrzutach Edytora (`04_editor_empty.png`, `05_editor_ime_open.png`, `06_editor_icons_panel.png`, `12_editor_advanced.png`, `13_editor_text_panel.png`, `20_editor_dark.png`) trzeci przycisk w dolnym pasku narzędzi ucina napis do **`Dodaj obr...`** już przy standardowej skali czcionki `1.0f` na dużym ekranie Pixel 11 Pro.
- **Dlaczego to psuje UX / estetykę:** Ucinane etykiety w głównym pasku narzędzi wyglądają nieprofesjonalnie i obniżają czytelność dla seniorów. Przy `fontScale = 1.3f` ucinaniu ulegnie również sąsiedni przycisk `Dodaj datę`.
- **Jednoznaczna rekomendacja zmiany:**
  1. Skrócić etykiety w dolnym pasku narzędzi do zwięzłych, równych optycznie jednowyrazowych nazw zgodnych z konwencją M3 NavigationBar:
     - PL: `Ikony`, `Data` (lub po dodaniu daty: `Usuń datę` z mniejszym fontem / `Bez daty`), `Obraz`, `Tekst`
     - EN: `Icons`, `Date` (`No date`), `Image`, `Text`
  2. W `EditorBottomToolbar.kt` użyć `style = MaterialTheme.typography.labelMedium` (`12.sp`, `lineHeight = 16.sp`, `maxLines = 1`, `softWrap = false`) zamiast `fontSize = 13.sp` w ciężkim kafelku z dużym paddingiem.

---

## P1 — Ważne poprawki estetyki i Material Design 3

### UX-04 · [P1] · Cała aplikacja (`Theme.kt`, `SeniorUiMetrics.kt`, `StartScreenComponents.kt`, `PrintScreen.kt`, `GalleryCard.kt`)
- **Co widać na ekranie:** Na `01_start_connected.png`, `03_start_ready.png`, `08_print_normal.png` i `16_gallery.png` przyciski `START` (`72 dp`), `Galeria` (`64 dp`), `Zapisz` (`64 dp`) i `Wydrukuj` (`64 dp`) są przesadnie grube i wyglądają jak ciężkie „gumowe klocki”. Dodatkowo `Button`, `FilledTonalButton` i `ElevatedCard` mają nadmiarowe rozmyte cienie (`defaultElevation = 4.dp–6.dp`), a skala typografii (`labelLarge = 18.sp Bold`, `bodyLarge = 18.sp`, `titleMedium = 20.sp`) jest sztucznie napompowana.
- **Dlaczego to psuje UX / estetykę:** To główna przyczyna wrażenia „apki dla dziadków”. W Material Design 3 (`m3.material.io/components/buttons`) przyciski `Filled` i `FilledTonal` w stanie spoczynku mają `0.dp` cienia, ich wygodna wysokość to `48–56 dp`, a hierarchię buduje się kolorem, proporcją i oddechem — nie ciężkimi cieniami i 20-punktowym boldem.
- **Jednoznaczna rekomendacja zmiany:**
  1. W `SeniorUiMetrics.kt` znormalizować metryki:
     - `MinIconTouchTarget = 48.dp`
     - `MinActionButtonHeight = 52.dp`
     - `PrimaryHeroButtonHeight = 56.dp`
     - `ScreenHorizontalPadding = 20.dp`
     - `SectionSpacing = 16.dp`
  2. W `Theme.kt` (`SeniorTypography`) zbalansować skalę M3:
     - `headlineSmall = 24.sp` (SemiBold), `titleLarge = 20.sp` (SemiBold), `titleMedium = 16.sp` (SemiBold), `bodyLarge = 16.sp` (Normal, `lineHeight = 24.sp`), `bodyMedium = 14.sp` (Normal, `lineHeight = 20.sp`), `labelLarge = 15.sp` (SemiBold), `labelMedium = 12.sp` (Medium).
  3. Usunąć nadpisane `elevation = ButtonDefaults.buttonElevation(defaultElevation = 4–5.dp)` z `PrimaryHeroButton`, `SecondaryActionButton`, `GalleryPrintIconButton` i `GalleryTonalIconAction` (zostawić domyślne M3 `0.dp`). W `ElevatedCard` (`ConnectedPrinterCard`, `GalleryTemplateCard`) zmniejszyć `defaultElevation` z `6.dp` do `1.dp` (lub użyć `Card` z `surfaceContainerLow` i subtelnym `BorderStroke(1.dp, outlineVariant)`).

---

### UX-05 · [P1] · Górne paski aplikacji (`StartScreen.kt`, `PrintScreen.kt`, `GalleryScreen.kt`, `SettingsScreen.kt`, `EditorScreen.kt`)
- **Co widać na ekranie:**
  - Na `01_start_connected.png` i `18_start_dark.png` logo i nazwa `Etykier` są dziwnie przyklejone do prawej strony ekranu tuż obok ikony zębatki.
  - Na `08_print_normal.png` tytuł `Drukuj` jest wyrównany do lewej (`TopAppBar`), podczas gdy na `16_gallery.png` (`Galeria`) i `10_settings_top.png` (`Ustawienia`) tytuły są wyśrodkowane (`CenterAlignedTopAppBar`).
  - Wszystkie 5 ekranów owija `TopAppBar` w dodatkowy `Surface(shadowElevation = 6.dp)`, rzucający ciężki, staromodny cień pod paskiem.
- **Dlaczego to psuje UX / estetykę:** Brak spójności nawigacji między ekranami i nienaturalne umieszczenie `EtykierBrandBadge()` w slocie `actions` (`StartScreen.kt:218–219`) zamiast w `title`.
- **Jednoznaczna rekomendacja zmiany:**
  1. W `StartScreen.kt` zamienić `TopAppBar` na `CenterAlignedTopAppBar` i przenieść `EtykierBrandBadge()` do slotu `title = { EtykierBrandBadge() }` (w `actions` zostawić wyłącznie `IconButton` Ustawień).
  2. W `PrintScreen.kt` zamienić `TopAppBar` na `CenterAlignedTopAppBar`, aby wszystkie ekrany z tytułem miały identyczne wyrównanie.
  3. We wszystkich 5 ekranach usunąć zewnętrzny wrapper `Surface(shadowElevation = 6.dp)` wokół `TopAppBar` — zastosować płaski `containerColor = MaterialTheme.colorScheme.surface` (lub `surfaceContainer`) z opcjonalnym cienkim `HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))`.

---

### UX-06 · [P1] · Dolny pasek narzędzi Edytora (`EditorBottomToolbar.kt`)
- **Co widać na ekranie:** Na `04_editor_empty.png` pasek składa się z 4 oddzielnych białych kwadratów z ciężkimi cieniami (`height = 72.dp`, `defaultElevation = 4.dp`). W trybie Ciemnym (`06_editor_icons_panel.png`, `20_editor_dark.png`) nieaktywne przyciski mają kolor `surfaceContainerLowest` (`#0C0E13`), przez co są **ciemniejsze** niż powierzchnia paska pod nimi (`surfaceContainerHigh`, `#282B32`) — wyglądają jak czarne dziury wycięte w pasku.
- **Dlaczego to psuje UX / estetykę:** Odwraca zasady elewacji M3 Dark Mode (elementy leżące wyżej powinny być jaśniejsze, nigdy ciemniejsze od tła) i nadaje dolnemu paskowi toporny, ciężki wygląd.
- **Jednoznaczna rekomendacja zmiany:**
  1. Zastąpić ciężkie `FilledTonalButton` z cieniami lekkim układem w stylu M3 `NavigationBar` wewnątrz `Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp, shadowElevation = 0.dp)` z górnym `HorizontalDivider(color = outlineVariant)`.
  2. Każdy z 4 elementów (`Modifier.weight(1f).height(60.dp)`) renderować jako przezroczysty klikalny kontener z pastylką aktywnego stanu (`RoundedCornerShape(16.dp)`, `height = 32.dp`, `width = 56.dp`, tło `secondaryContainer` / `primaryContainer`) wokół samej ikony `22.dp` (lub delikatnym tonalnym tłem całego elementu wyłącznie gdy jest aktywny).
  3. Dla aktywnego przycisku daty zamiast hardcoded `EditorPalette.DestructiveRed` użyć `MaterialTheme.colorScheme.errorContainer` + `onErrorContainer`, co zachowa estetykę w Light i Dark Mode.

---

### UX-07 · [P1] · Górny pasek Edytora (`EditorScreen.kt`)
- **Co widać na ekranie:** Na `04_editor_empty.png` i `20_editor_dark.png` niebieska pigułka z ikoną drukarki na środku górnego paska prawie dotyka jego górnej i dolnej krawędzi (`height = 56.dp` w pasku `64.dp` daje zaledwie `4 dp` luzu). Dodatkowo brak etykiety tekstowej sprawia, że główna akcja ekranu jest mniej czytelna niż mogłaby być.
- **Dlaczego to psuje UX / estetykę:** Zbyt mały margines pionowy sprawia wrażenie błędu układu („przycisk nie mieści się w pasku”).
- **Jednoznaczna rekomendacja zmiany:**
  - W `EditorScreen.kt` (`PrintTopBarButton`, linie 214–232) ustawić wysokość przycisku na `40.dp` (z zachowaniem `48.dp` touch targetu), usunąć `elevation` (`0.dp`), zmienić ikonę na `20.dp` i dodać krótki tekst `stringResource(R.string.action_print)` (`Drukuj`) z `contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)`. Pigułka zyska eleganckie `12 dp` oddechu od góry i dołu paska.

---

### UX-08 · [P1] · Ekran Druku (`PrintScreen.kt`)
- **Co widać na ekranie:** Na `08_print_normal.png` i `21_print_dark.png` przyciski `Zapisz` i `Wydrukuj` mają kształt pełnych piguł (`CircleShape`) przy wysokości `64 dp` oraz hardcoded `fontSize = 18.sp / 20.sp`. Tymczasem na `StartScreen` (`03_start_ready.png`) przyciski `START` i `Galeria` mają kształt `RoundedCornerShape(20.dp)`.
- **Dlaczego to psuje UX / estetykę:** Brak spójnego systemu kształtów (`MaterialTheme.shapes`) między ekranami oraz przesadnie wielkie, ciężkie owale na dole `PrintScreen`.
- **Jednoznaczna rekomendacja zmiany:**
  - W `PrintScreen.kt` (`PrintActionButtons`, linie 166–201) nadać obu przyciskom spójny kształt `MaterialTheme.shapes.medium` (`RoundedCornerShape(16.dp)` — identyczny z `StartScreen`), wysokość `SeniorUiMetrics.MinActionButtonHeight` (`52.dp` dla `Zapisz` i `56.dp` dla `Wydrukuj`) oraz styl tekstu `MaterialTheme.typography.labelLarge` zamiast hardcoded `fontSize = 18.sp / 20.sp`.

---

### UX-09 · [P1] · Ekran Galerii (`GalleryCard.kt`)
- **Co widać na ekranie:** Na `16_gallery.png` i `19_gallery_dark.png` każda karta szablonu ma na dole 3 równe szerokością, ciężkie kolorowe bloki bez podpisów (Kosz, Ołówek, Drukarka). W trybie Ciemnym (`19_gallery_dark.png`) przycisk Usuń (`errorContainer = #8E0000`) jest **krwistoczerwony** i wizualnie dominuje nad główną akcją Drukuj!
- **Dlaczego to psuje UX / estetykę:** Destrukcyjna akcja nigdy nie powinna mieć największej wagi wizualnej na karcie listy, a seniorzy mogą przypadkowo kliknąć kosz lub nie rozpoznać od razu różnicy między samymi ikonami bez tekstu.
- **Jednoznaczna rekomendacja zmiany:**
  - W `GalleryCard.kt` (`GalleryCardActionsRow`) rozdzielić hierarchię wagi:
    1. Po lewej stronie umieścić dyskretny `IconButton` (`48.dp`) z ikoną `Icons.Default.Delete` w kolorze `MaterialTheme.colorScheme.onSurfaceVariant` (bez krzykliwego czerwonego tła).
    2. Wstawić `Spacer(Modifier.weight(1f))` lub układ `Arrangement.spacedBy(8.dp)`.
    3. Po prawej umieścić `FilledTonalButton` (`height = 44.dp`, `shape = RoundedCornerShape(12.dp)`) z ikoną `Edit` (`18.dp`) + tekstem `Edytuj`, oraz `Button` (`height = 44.dp`, `shape = RoundedCornerShape(12.dp)`) z ikoną drukarki (`18.dp`) + tekstem `Drukuj`.

---

### UX-10 · [P1] · Ekran Ustawień i Ekran Druku (`SettingsComponents.kt`, `PrintComponents.kt`)
- **Co widać na ekranie:**
  - Na `10_settings_top.png` wybór języka (`Polski` / `English`) to dwa osobne, toporne `OutlinedButton` z grubą ramką `1.5–2.dp`.
  - Na `10_settings_top.png` i `17_settings_dark.png` opcja `Widok zaawansowany` używa `Checkbox` po lewej stronie w szarej karcie `surfaceVariant` z twardą ramką `1.dp`. Analogicznie `Negatyw` na `PrintScreen` (`08_print_normal.png`) to `Checkbox` w ramce `outline`.
- **Dlaczego to psuje UX / estetykę:** W Material Design 3 dla Androida przełączniki trybu/stanu w ustawieniach i opcjach druku używają komponentu **`Switch` po prawej stronie** (natychmiast rozpoznawalny wzorzec Androida), a wybór jednej z 2–3 krótkich opcji (`Polski` / `English`) realizuje się przez **`SingleChoiceSegmentedButtonRow`**.
- **Jednoznaczna rekomendacja zmiany:**
  1. W `SettingsComponents.kt` (`LanguageSelectorSection`) zastąpić dwa `OutlinedButton` natywnym M3 `SingleChoiceSegmentedButtonRow` + `SegmentedButton` (`height = 48.dp`).
  2. W `SettingsComponents.kt` (`AdvancedModeCheckboxRow`) i `PrintComponents.kt` (`PrintNegativeRow`) zastąpić `Checkbox` po lewej komponentem M3 `Switch` po prawej stronie (zachowując `Modifier.toggleable(..., role = Role.Switch)` na całym wierszu i dotychczasowe `testTag`), umieszczonym na czystej powierzchni `Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp))` bez ciężkiej ciemnej ramki `outline`.

---

### UX-11 · [P1] · Ekran Ustawień (`SettingsScreen.kt`)
- **Co widać na ekranie:** Na `11_settings_bottom.png` i `17_settings_dark.png` po przewinięciu do końca listy ostatnie pole (`Intensywność wydruku`) niemal dotyka systemowego paska gestów (navigation pill) na samym dole ekranu.
- **Dlaczego to psuje UX / estetykę:** Brak bezpiecznego marginesu dolnego utrudnia dotknięcie ostatniego pola bez przypadkowego wywołania gestu systemowego Home/Back.
- **Jednoznaczna rekomendacja zmiany:**
  - W `SettingsScreen.kt` (linia 64) zastąpić `.padding(horizontal = ..., vertical = 16.dp)` przez `.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp).navigationBarsPadding()`.

---

### UX-12 · [P1] · Panel Tekstu w Edytorze i wybór kopii na Ekranie Druku (`EditorTextStylePanel.kt`, `PrintComponents.kt`)
- **Co widać na ekranie:**
  - Na `13_editor_text_panel.png` przyciski formatowania tekstu mają kolejność **`I | B | U`** (kursywa przed pogrubieniem!) i są trzema dużymi, oddzielnymi `FilterChip` (`56 dp`).
  - Zarówno przy `Rozmiar czcionki (pt)` (`13_editor_text_panel.png`), jak i przy `Liczba kopii` (`08_print_normal.png`, `21_print_dark.png`), przyciski `-` i `+` to gołe `IconButton` bez żadnego kontenera — wyglądają jak luźno wiszące znaki w pustej przestrzeni. Dodatkowo `supportingText` w `FontSizeInputField` przesuwa optycznie `-` i `+` poniżej środka pola tekstowego.
- **Dlaczego to psuje UX / estetykę:** Kolejność `I | B | U` łamie wieloletnie przyzwyczajenie użytkowników (`B | I | U`). Gołe znaki `-` / `+` bez kontenera mają słabą afordancję przycisku (szczególnie dla seniorów).
- **Jednoznaczna rekomendacja zmiany:**
  1. W `EditorTextStylePanel.kt` (`TextStyleToggleRow`) zmienić kolejność na **`B | I | U`** i użyć M3 `MultiChoiceSegmentedButtonRow` (`height = 48.dp`).
  2. W `EditorTextStylePanel.kt` (`FontSizeStepperRow`) oraz `PrintComponents.kt` (`PrintCopiesStepperRow`) zamienić `IconButton` na `FilledTonalIconButton` (`Modifier.size(48.dp)`, `shape = RoundedCornerShape(12.dp)`). W `FontSizeStepperRow` przenieść etykietę zakresu `Zakres: 8–72 pt` pod cały `Row`, aby `-`, pole tekstowe i `+` były idealnie wycentrowane w jednej osi poziomej.

---

### UX-13 · [P1] · Panel Ikon w Edytorze (`EditorIconPanel.kt`)
- **Co widać na ekranie:** Na `06_editor_icons_panel.png` wszystkie 12 widocznych kafelków ikon ma wyraźną ramkę `OutlinedButton` (`1.dp`, kolor `outline`), co tworzy gęstą, męczącą wzrok kratownicę. Ponadto chipy kategorii (`Owoce`, `Warzywa`, `Mięso i ryby`) mają wymuszone `heightIn(min = 56.dp)`, przez co są nienaturalnie wysokie jak duże przyciski zamiast lekkich chipów M3.
- **Dlaczego to psuje UX / estetykę:** Nadmiar ramek zwiększa szum wizualny i utrudnia szybkie wyłowienie aktywnie wybranej ikony; przerośnięte chipy zabierają cenne miejsce w panelu nad podglądem.
- **Jednoznaczna rekomendacja zmiany:**
  1. W `EditorIconPanel.kt` (`IconTileButton`, linie 132–150) dla stanu `selected == false` usunąć ramkę (`border = null`) i użyć tła `MaterialTheme.colorScheme.surfaceContainerHigh`. Ramkę `BorderStroke(2.dp, MaterialTheme.colorScheme.primary)` i tło `primaryContainer` zachować wyłącznie dla wybranej ikony.
  2. W `FilterChip` kategorii (linia 72) usunąć wymuszone `heightIn(min = 56.dp)` — standardowa wysokość M3 `FilterChip` (`32–40 dp` wizualnie z automatycznym `48 dp` minimumInteractiveComponentSize) zapewni znacznie lżejszy wygląd.

---

## P2 — Szlify „wow” (mikro-polerka)

### UX-14 · [P2] · Ekran Startowy (`StartScreenComponents.kt`)
- **Co widać na ekranie:** Na `01_start_connected.png`, `03_start_ready.png` i `18_start_dark.png` tytuł karty drukarki `"Połączono: Niimbot B1 (Demo)"` łamie się na dwie linie (`(Demo)` spada niżej), a karta nie ma żadnego wizualnego wskaźnika stanu połączenia (ikony drukarki / zielonej kropki).
- **Dlaczego to psuje UX / estetykę:** Łamanie nazwy urządzenia i brak symbolu statusu sprawiają, że karta wygląda surowo.
- **Jednoznaczna rekomendacja zmiany:** W `ConnectedPrinterCard` pokazać u góry mały wiersz statusu z ikoną lub kropką `8.dp` w kolorze `secondary` + `Połączono • 203 DPI` (`labelMedium`), a pod spodem nazwę drukarki `Niimbot B1 (Demo)` w `titleMedium` (`maxLines = 1`, `TextOverflow.Ellipsis`), z przyciskiem `Rozłącz` (`TextButton`) wyrównanym po prawej.

---

### UX-15 · [P2] · Ekran Ustawień (`SettingsScreen.kt`)
- **Co widać na ekranie:** Na `10_settings_top.png` i `11_settings_bottom.png` wszystkie 8 ustawień jest wrzuconych jedno pod drugim bez nagłówków kategorii, oddzielonych jedynie pojedynczą linią pod `Widok zaawansowany`.
- **Dlaczego to psuje UX / estetykę:** Długa, jednolita lista formularzy bez grupowania jest mniej czytelna niż nowoczesne ekrany ustawień M3 (Google Home / Pixel Settings).
- **Jednoznaczna rekomendacja zmiany:** Dodać 3 lekkie nagłówki sekcji (`style = MaterialTheme.typography.labelLarge`, `color = MaterialTheme.colorScheme.primary`, `padding(top = 8.dp)`): **Ogólne** (Język, Motyw), **Domyślna etykieta** (Wielkość czcionki, Czcionka) oraz **Zaawansowane** (przełącznik + parametry zaawansowane).

---

### UX-16 · [P2] · Podgląd Negatywu (`PrintComponents.kt`)
- **Co widać na ekranie:** Na `09_print_negative.png` przy włączonym trybie Negatywu wzdłuż lewej i prawej krawędzi czarnej bitmapy prześwituje cieniutka biała linia wewnątrz zaokrąglonej ramki podglądu.
- **Dlaczego to psuje UX / estetykę:** Drobny artefakt renderowania zdradzający białe tło `Surface` pod obrazem.
- **Jednoznaczna rekomendacja zmiany:** W `PrintPreviewFrame` (`PrintComponents.kt:114–124`) dodać `.clip(shape)` bezpośrednio na `Image` oraz ustawić `color = if (preview != null) Color.Transparent else Color.White` na kontenerze `Surface`.

---

### UX-17 · [P2] · Karta i pusty stan Galerii (`GalleryCard.kt`, `GalleryScreen.kt`)
- **Co widać na ekranie:** Na `16_gallery.png` i `19_gallery_dark.png` karty pasujących szablonów wyświetlają wyłącznie tytuł (`Dzem truskawkowy`), bez informacji o rozmiarze etykiety (`50 × 30 mm`), co utrudnia szybką orientację. W `GalleryEmptyState` znajduje się sam tekst bez ilustracji/ikony.
- **Dlaczego to psuje UX / estetykę:** Dodanie dyskretnej metadanej rozmiaru na karcie i lekkiej ikony w pustym stanie podnosi wrażenie dopracowania produktu.
- **Jednoznaczna rekomendacja zmiany:** W `GalleryTemplateSummary` wyświetlić obok lub pod tytułem wymiar `spec.shortDimensionsLabel()` w `bodySmall` (`onSurfaceVariant`), a w `GalleryEmptyState` dodać ikonę `48.dp` w `onSurfaceVariant.copy(alpha = 0.55f)` nad tytułem.

---

### UX-18 · [P2] · Dropdown rozmiaru etykiety (`StartScreenComponents.kt`)
- **Co widać na ekranie:** Na `02_start_label_dropdown.png` rozwijana lista rozmiarów etykiet to jednolity tekst bez wizualnego oznaczenia kształtu (prostokąt / kwadrat / okrąg) i bez wskazania aktualnie wybranej opcji.
- **Dlaczego to psuje UX / estetykę:** Seniorzy i użytkownicy pracujący z wieloma rolkami znacznie szybciej rozpoznają kształt etykiety po prostej ikonie obok wymiaru.
- **Jednoznaczna rekomendacja zmiany:** W `ManualLabelSizeMenu` dodać do `DropdownMenuItem` parametr `leadingIcon` z prostą ikoną kształtu (`RECTANGLE` / `SQUARE` / `ROUND`) oraz `trailingIcon = { Icon(Icons.Default.Check, null) }` dla `spec == selectedSpec`.
