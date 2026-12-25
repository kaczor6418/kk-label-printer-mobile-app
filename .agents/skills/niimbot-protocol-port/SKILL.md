---
name: niimbot-protocol-port
description: >-
  Guides the pure-Kotlin port of MultiMote/niimbluelib in :niimbot-protocol and
  Android hardware transports in :app for Niimbot B1 (203 DPI) and Niimbot B1 Pro
  (300 DPI) over BLE GATT, Classic Bluetooth SPP, and USB OTG Serial. Use for
  CP-02, CP-03, and CP-07.
---

# Niimbot Protocol Port Skill (`MultiMote/niimbluelib` -> Kotlin)

Używaj tego skilla podczas implementacji komunikacji z drukarkami **Niimbot B1** oraz **Niimbot B1 Pro** w modułach `:niimbot-protocol` (czysty JVM Kotlin) oraz `:app` (transporty sprzętowe Android).

Szczegółowe tablice bajtowe pakietów, kody komend, formaty nagłówków wierszy i mapowanie RFID znajdują się w pliku referencyjnym:
- [protocol-packets.md](./references/protocol-packets.md) — **przeczytaj przed pisaniem kodera pakietów i zadań druku**.

## 1. Architektura Modułu `:niimbot-protocol` (Zero Android SDK!)

Moduł `:niimbot-protocol` używa wyłącznie pluginu `org.jetbrains.kotlin.jvm` + `kotlinx.coroutines.core`. Nigdy nie importuj w nim `android.bluetooth.*` ani `android.graphics.Bitmap`!

Wymagane komponenty publicznego API:
1. **`NiimbotPacket`**:
   - Kodowanie `toBytes(): ByteArray` (`0x55 0x55`, `cmd`, `len`, `data`, `xorChecksum`, `0xAA 0xAA`).
   - Strumieniowy dekoder `PacketStreamParser` (składa pofragmentowane notyfikacje BLE MTU/USB w kompletne pakiety i odrzuca uszkodzone ramki ze złym XOR).
2. **`PrinterTransport` (interfejs dla TDD i sprzętu):**
   ```kotlin
   interface PrinterTransport {
       val incomingBytes: Flow<ByteArray>
       val connectionState: StateFlow<TransportState>
       suspend fun write(bytes: ByteArray, withResponse: Boolean = false)
       suspend fun disconnect()
   }
   ```
3. **`FakePrinterTransport` (w `testFixtures` lub pakiecie testowym):**
   - Symuluje odpowiedzi drukarki (`Connect 0xC2`, `RfidInfo 0x1B`, `PrinterInfo 0x48`, `PrintStatus 0xDB` inkrementujący licznik wydrukowanych kopii) oraz przechwytuje wszystkie wysłane pakiety wierszy bitmapy do asercji w testach TDD.
4. **`PrinterModelProfile`:**
   - `NIIMBOT_B1`: `dpi = 203`, `printheadPixels = 384` (`48 bajtów / wiersz`), zadanie `B1PrintTask`.
   - `NIIMBOT_B1_PRO`: `dpi = 300`, `printheadPixels = 567` (wyrównanie bitowe / obcięcie do szerokości głowicy), zadanie `B1ProPrintTask`.
5. **`PrintBitmap1Bit`:**
   - Niezależna od Androida reprezentacja monochromatycznej bitmapy (`widthPx: Int`, `heightPx: Int`, `packedRows: Array<ByteArray>`, gdzie bit `1 = czarny piksel (grzanie głowicy)`, bit `0 = biały piksel`, MSB-first).
   - **Orientacja wydruku B1 / B1 Pro:** Rolka wysuwa się wzdłuż wysokości wydruku (`rows`), a głowica ma szerokość `384 px` (B1) lub `567 px` (B1 Pro). Jeśli etykieta w edytorze jest pozioma (np. `50 mm` szerokości × `30 mm` wysokości), szerokość `50 mm` odpowiada szerokości głowicy (wyśrodkowane w `384 px` lub `567 px`, po `~1 mm` nieaktywnego marginesu rolki po bokach), a wysokość `30 mm` odpowiada liczbie wysyłanych wierszy (`~240` wierszy na B1, `~354` wiersze na B1 Pro). Dla `50 × 80 mm` szerokość rolki to `50 mm`, a długość wysuwu to `80 mm`.

## 2. Transporty Sprzętowe w `:app` (`CP-07`)

1. **`BleGattPrinterTransport` (główny kanał BT):**
   - Service UUID: `e7810a71-73ae-499d-8c15-faa9aef0c3f2`
   - Characteristic UUID: `bef8d6c9-9c21-4c9e-b632-bd58c1009f9f`
   - Po `onServicesDiscovered`: wywołaj `requestMtu(512)` -> włącz `setCharacteristicNotification(..., true)` + zapisz deskryptor CCCD `0x2902` (`ENABLE_NOTIFICATION_VALUE`).
   - Dziel zapisywane dane na fragmenty `chunkSize = negotiatedMtu - 3` z krótkim odstępem lub oczekiwaniem na callback `onCharacteristicWrite`, aby nie przepełnić bufora BLE drukarki podczas strumieniowania wierszy `0x85`.
2. **`ClassicSppPrinterTransport` (fallback BT):**
   - Jeśli urządzenie sparowane o nazwie zaczynającej się od `B1` nie udostępnia powyższego serwisu BLE, połącz przez `createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"))`.
3. **`UsbSerialPrinterTransport` (tylko gdy `settings.advancedMode == true`):**
   - Użyj `usb-serial-for-android`, VID `0x3513` (Niimbot) lub dowolnego portu CDC-ACM zgłaszającego nazwę produktu `B1` / `Niimbot`.
   - Parametry portu: `115200, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE`.

## 3. Odczyt RFID (`0x1A`) i Reguła Blokady Rozmiaru

- Po połączeniu wyślij `Connect (0xC1)` (poprzedzony jednym bajtem `0x03`), odczytaj model, a następnie wyślij `RfidInfo (0x1A)` z timeoutem `2500 ms` (z 1 automatycznym retry po `400 ms`, ponieważ B1 Pro czasem potrzebuje więcej czasu na wzbudzenie anteny RFID).
- Jeśli odpowiedź wskazuje brak tagu (`data[0] == 0x00`) lub nie udaje się zmapować rozmiaru na żaden z 11 predefiniowanych `LabelSpec` -> zwróć `RfidDetectionResult.NotDetected` (ekran startowy pokazuje `Select`).
- Jeśli rozmiar zostanie rozpoznany -> zwróć `RfidDetectionResult.Detected(labelSpec)` (ekran startowy blokuje zmianę rozmiaru!).

## 4. Kroki Walidacji

1. Uruchom `./scripts/verify-checkpoint.sh --fast :niimbot-protocol` — wszystkie testy kodowania ramek, sum kontrolnych XOR, parsowania RFID i pełnej sekwencji `B1PrintTask` / `B1ProPrintTask` muszą przechodzić w < 5 sekund.
