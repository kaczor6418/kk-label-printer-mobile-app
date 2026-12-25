# PROGRESS.md — Rejestr Checkpointów i Wznawiania Sesji AI

> **Instrukcja dla Agenta AI:** Ten plik służy do bezstratnego wznawiania pracy po wyczerpaniu tokenów lub restarcie sesji. Zawsze aktualizuj pole `Current Checkpoint` oraz sekcję `Active Session Handoff` przed każdym commitem.

## Bieżący Stan Projektu

- **Branch:** `master`
- **Current Checkpoint:** `CP-07`
- **Status:** `PENDING` (gotowy do rozpoczęcia implementacji `CP-07`)
- **Last Completed Checkpoint:** `CP-06` (Jetpack DataStore `AppSettingsRepository`, baza Room `SavedTemplateDao`/`RoomSavedTemplateRepository` z zamrażaniem szablonów i izolacją plików obrazów oraz i18n PL/EN przez `AppCompatDelegate.setApplicationLocales`)

## Active Session Handoff (Notatki dla kolejnej sesji agenta)

- **Co jest gotowe:**
  - `CP-01`: Szkielet wielomodułowy Gradle (`8.11.1`) z `:niimbot-protocol`, `:label-engine`, `:app`, `ktlint`, `detekt`, `Android Lint` i smoke testami.
  - `CP-02`: W `:niimbot-protocol` dodano stałe protokołu (`ProtocolConstants`, `RequestCode`, `ResponseCode`, `PrinterInfoType`, `LabelPaperType`), ramkowanie i sumę XOR (`NiimbotPacket`), strumieniowy dekoder (`PacketStreamParser`), profile modeli `NIIMBOT_B1`/`NIIMBOT_B1_PRO` + `PrinterModelDetector` (4096/4097), katalog 11 rozmiarów `LabelSpec` + `LabelShape`, buildery `ProtocolCommands` (`Connect 0xC1` z prefiksem `0x03`, `Heartbeat 0xDC`, `GetPrinterInfo 0x40`, `RfidInfo 0x1A`), parsery `ProtocolResponses` (`0xC2`, `0xDD` 10/13/19/20 B, `0x48..0x4B`, `0x1B`) oraz `RfidLabelCatalog` (`RfidDetectionResult`), z pokryciem w 4 klasach testów i zielonym `./scripts/verify-checkpoint.sh`.
  - `CP-03`: W `:niimbot-protocol` dodano `PrinterTransport`/`TransportState`, `PrintBitmap1Bit` (MSB-first), `ByteEncoding`, `BitmapRowEncoder` (`0x84`/`0x83`/`0x85`, `repeatCount` `1..255`, popcount `[countL, countM, countR]`, niemutujące maskowanie i walidacja przepełnienia stref `<= 93 B`), `PrintProtocolCommands`/`PrintControlCommands`/`PrintProtocolResponses`, `PrintTaskModels`, `PacketSession` (z `CoroutineStart.UNDISPATCHED` i `finally { channel.close() }`), oraz `B1PrintTask` (203 DPI, 384 px) i `B1ProPrintTask` (300 DPI, 567 px / `cols = 568`, fallback `9 B -> 7 B` `PrintStart` oznaczony `// WORKAROUND`), z kompresją na `computeDispatcher = Dispatchers.Default`, `withTimeoutOrNull(pageTimeoutMs)` per strona, `PrintClear 0xDA` przy anulowaniu i timeoutem cleanupu, `withResponse = true` dla `PrintStatus 0xDB` oraz `FakePrinterTransport` i 3 klasami testów TDD (zielone `./scripts/verify-checkpoint.sh`).
  - `CP-04`: W `:label-engine` dodano zależność `api(project(":niimbot-protocol"))` (bez duplikacji `LabelSpec`/`LabelShape`/`PrinterModel`), modele domenowe (`AppSettings`, `AppLanguage`, `FontFamilyId`, `DateOrder`, `DateSeparator`, `OffsetPx`, `ImageAttachment`, `LabelDraft.fromSettings`) z walidacją zakresów, fasadę `LabelSpecCatalog` (11 rozmiarów + `cornerRadiusMm`), `DateFormatter` (locale-independent `padStart`, wszystkie 12 kombinacji `DateOrder` x `DateSeparator`), `LabelGeometryModels` (`TextMeasureRequest`, `TextBlockMeasurer`, `LabelCanvasMetrics`, `PrintheadPlacement`, `DateLayout`), `LabelLayoutEngine` (DPI 203/300 -> px, dopasowanie do głowic 384/567 px, grupowe centrowanie `[Tekst + Ikona]`, auto-shrink w trybie prostym do `8 pt`, `applyTextDrag`, `recenterAfterTextEdit`, `CornerDateLayout` i `ArcDateLayout` `180 -> -180` deg z `abs(descent)`) oraz `ImageTransformEngine` (4 kierunki `imageNudgeStepPx`, `centerVertically`, `centerHorizontally`, `fitToLabel`, `computeFitSizePx`, `withScale`), z 38/38 zielonymi testami `:label-engine` i pełnym `./scripts/verify-checkpoint.sh`.
  - `CP-05`: W `:label-engine` dodano `FloydSteinbergDitherer` (BT.601 z kompozytowaniem alfa na białym tle, 1-bitowy dithering z progiem `128` na dwuwierszowym buforze kroczącym `O(width)` oraz progowanie `160`), `LabelShapeMask`/`LabelMaskSpec` (`ROUND`, `RECTANGULAR`/`SQUARE` `2 mm`, inwersja `Negatyw` wyłącznie wewnątrz maski) oraz `PrintBitmapPacker` (MSB-first `PrintBitmap1Bit` + `fitToPrinthead` dla `384 px`/`567 px` z dowolnym wyrównaniem bitowym). W `:app` dodano `DownsampledImageDecoder` (`inJustDecodeBounds = true` + potęga dwójki `inSampleSize` + `.use`), `LabelAssetResolvers` (`LabelTypefaceResolver`/`LabelIconResolver` z fallbackami pod `CP-08`) oraz `LabelBitmapRenderer` (Z-order: obraz z `ContentScale.Fit` + Floyd-Steinberg, ostry `StaticLayout` wycentrowany względem `textLayout.centerX`, ikona `PorterDuff.Mode.SRC_IN`, data `9 pt` Bold w rogu lub po dolnym łuku `180° -> -180°`, maska i `Negatyw`, zwalnianie bitmap w `finally`). Pokryte testami `:label-engine` i Robolectric (`@GraphicsMode(NATIVE)`) z zielonym `./scripts/verify-checkpoint.sh` i zaakceptowanym Code Review.
  - `CP-06`: W `:app` dodano trwałość ustawień i szablonów oraz obsługę i18n PL/EN: `AppSettingsRepository`/`DataStoreAppSettingsRepository` (Jetpack DataStore z natychmiastowym zapisem, walidacją zakresów i bezpiecznym odczytem uszkodzonych kluczy), `SavedTemplate`/`GalleryTemplateItem`, `SavedTemplateEntity`, `SavedTemplateDao`, `LabelPrinterDatabase` oraz `RoomSavedTemplateRepository` (zamrażanie wszystkich pól `LabelDraft`, izolowane kopiowanie obrazów do `filesDir/templates/<id>.png` oraz przywracanie głębokiej kopii do `filesDir/images/`, usuwanie rekordu wraz z plikiem, sortowanie dla Galerii: pasujące na górze, niepasujące na końcu), a także `AndroidAppLocaleController` (`AppCompatDelegate.setApplicationLocales`), `locales_config.xml`, `AppLocalesMetadataHolderService` i komplet zasobów `values/strings.xml` (EN) + `values-pl/strings.xml` (PL). Pokryte 3 nowymi klasami testów w `:app` i pełnym `./scripts/verify-checkpoint.sh`.
- **Następny dokładny krok (`CP-07`):**
  1. Wczytaj skille `tdd-checkpoint-workflow`, `niimbot-protocol-port` oraz `clean-code-and-review` i przeczytaj w `APPLICATION_DESCRIPTION.md` sekcję 3.4 (warstwy transportowe na Androidzie) oraz fragmenty sekcji 5.1 dotyczące stanów BT/USB/RFID.
  2. Rozpocznij od testów **RED** dla transportów sprzętowych w `:app` (`BleGattPrinterTransport`, `ClassicSppPrinterTransport`, `UsbSerialPrinterTransport` z VID `0x3513` aktywny tylko w trybie zaawansowanym) oraz `PrinterConnectionManager` (skanowanie, timeouty RFID, błędy i zwalnianie zasobów).
  3. Zaimplementuj minimalny kod (**GREEN**), zrefaktoryzuj i zweryfikuj przez `./scripts/verify-checkpoint.sh`.

---

## Lista Checkpointów (`CP-01` .. `CP-12`)

- [x] **CP-01** — Inicjalizacja projektu wielomodułowego Gradle (`:niimbot-protocol`, `:label-engine`, `:app`), Version Catalog, Detekt, ktlint, Android Lint.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `android-build-and-qa`
- [x] **CP-02** — Port `niimbluelib` cz. 1 (`:niimbot-protocol`): ramki `0x55 0x55 .. 0xAA 0xAA`, XOR checksum, koder/dekoder pakietów, `Connect (0xC1)`, `Heartbeat (0xDC)`, `PrinterInfo (0x40)`, `RfidInfo (0x1A)` + katalog SKU -> `LabelSpec`.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `niimbot-protocol-port`
- [x] **CP-03** — Port `niimbluelib` cz. 2 (`:niimbot-protocol`): kodowanie wierszy `0x84` / `0x83` / `0x85`, `B1PrintTask` (203 DPI, 384 px) oraz `B1ProPrintTask` (300 DPI, 567 px), obsługa kopii, gęstości i anulowania + `FakePrinterTransport`.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `niimbot-protocol-port`
- [x] **CP-04** — Silnik układu etykiety (`:label-engine`): katalog 11 rozmiarów `LabelSpec`, wyliczanie geometrii i grupowego centrowania `[Tekst + Ikona]`, auto-shrink w trybie prostym, formatowanie daty (`DateOrder` + `DateSeparator`), przesunięcia obrazu o `imageNudgeStepPx`.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `label-canvas-renderer`
- [x] **CP-05** — Renderowanie bitmap 1-bit (`:label-engine` + `:app`): konwersja obrazu do grayscale + dithering Floyd-Steinberg, renderowanie tekstu, ikon wektorowych, wygiętej daty po dolnym łuku okręgu (`ROUND`) oraz inwersja `Negatyw` z maską kształtu etykiety.
  - *Wymagane skille:* `tdd-checkpoint-workflow`, `label-canvas-renderer`
- [x] **CP-06** — Trwałość danych i i18n (`:app`): `AppSettingsRepository` (Jetpack DataStore — zapis natychmiastowy), baza Room `SavedTemplateDao` (zamrożone szablony odporne na zmiany ustawień), zasoby językowe PL/EN + `AppCompatDelegate.setApplicationLocales`.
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
