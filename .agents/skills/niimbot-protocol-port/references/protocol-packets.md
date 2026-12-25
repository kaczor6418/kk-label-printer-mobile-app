# Niimbot B1 & B1 Pro — Referencja Pakietów Binarnych (`niimbluelib`)

## 1. Format Ramki Standardowej

```text
Offset:  0      1      2      3       4 .. 4+LEN-1    4+LEN    5+LEN  6+LEN
Bajty:  0x55   0x55   CMD    LEN     DATA[0..LEN-1]   XOR_CHK  0xAA   0xAA
```

- `XOR_CHK = CMD ^ LEN ^ DATA[0] ^ ... ^ DATA[LEN - 1]` (dla `LEN == 0`: `XOR_CHK = CMD ^ 0x00 = CMD`).
- **Prefiks pierwszego pakietu `Connect (0xC1)`:** przed `0x55 0x55 0xC1 0x01 0x01 0xC1 0xAA 0xAA` wyślij pojedynczy bajt `0x03` (budzi parser UART/BLE drukarki).

## 2. Tabela Komend (`Request` -> `Response`)

| Nazwa | Request `CMD` | Payload Requestu | Response `CMD` | Uwagi |
| :--- | :--- | :--- | :--- | :--- |
| `Connect` | `0xC1` | `[0x01]` | `0xC2` | `0x01` = połączono |
| `GetPrinterInfo` | `0x40` | `[infoType]` (`0x08`=DeviceType, `0x09`=SoftVer, `0x0B`=Serial, `0x0A`=Battery) | `0x40 + infoType` | Identyfikacja `B1` vs `B1 Pro` |
| `RfidInfo` | `0x1A` | `[0x01]` | `0x1B` | `data[0] == 0` -> brak tagu RFID; inaczej parsuj pola długościowe: UUID (8 B), `barCode` (len + ASCII), `serial` (len + ASCII), `totalLen` (2 B), `usedLen` (2 B), `paperType` (1 B) |
| `Heartbeat` | `0xDC` | `[0x01]` | `0xDD` | Sprawdzenie stanu klapki (`closingState`), braku papieru (`paperState`), poziomu baterii |
| `SetDensity` | `0x21` | `[density]` (`1..5`) | `0x31` | `data[0] != 0` = OK |
| `SetLabelType` | `0x23` | `[type]` (`1`=Gap, `2`=BlackMark, `3`=Continuous, `5`=Transparent) | `0x33` | Domyślnie `1` (Gap) lub z `RfidInfo.paperType` |
| `PrintStart` | `0x01` | B1 (7 B): `[totalPages_hi, totalPages_lo, 0x00, 0x00, 0x00, 0x00, 0x00]`<br>B1 Pro (9 B v5): `[totalPages_hi, totalPages_lo, 0x00, 0x00, 0x00, 0x00, pageColor(0x00), quality(0x00), flag(0x00)]` *(z fallbackiem do 7 B jeśli brak ACK)* | `0x02` | `totalPages = copies` |
| `PageStart` | `0x03` | `[0x01]` | `0x04` | Początek pojedynczej strony |
| `SetPageSize` | `0x13` | 6 B: `[rows_hi, rows_lo, cols_hi, cols_lo, copies_hi, copies_lo]` | `0x14` | `rows` = wysokość w px, `cols` = szerokość w px (wyrównana do wielokrotności 8, max `384` dla B1, `567`/`568` dla B1 Pro) |
| `PrintEmptyRow` | `0x84` | 3 B: `[row_hi, row_lo, repeatCount]` | *(brak ACK — stream)* | Gdy cały wiersz zawiera same zera (`0x00`); można grupować do `255` identycznych pustych wierszy |
| `PrintBitmapRowIndexed` | `0x83` | `[row_hi, row_lo, countL, countM, countR, repeatCount, x0_hi, x0_lo, ...]` | *(brak ACK — stream)* | Używaj, gdy liczba czarnych pikseli w wierszu jest `1..6` |
| `PrintBitmapRow` | `0x85` | `[row_hi, row_lo, countL, countM, countR, repeatCount, ...rowBytes]` | *(brak ACK — stream)* | Standardowy wiersz rastra (`rowBytes.size = cols / 8`). Identyczne kolejne wiersze można skompresować przez `repeatCount` (`1..255`) |
| `PageEnd` | `0xE3` | `[0x01]` | `0xE4` | Koniec wysyłania wierszy strony |
| `PrintStatus` | `0xDB` | `[0x01]` | `0xAA` / `0xDB` | Payload: `[page_hi, page_lo, pagePrintProgress, pageFeedProgress]`. Odpytuj co `200 ms`, aż `printedPages == totalPages` |
| `PrintEnd` | `0xF3` | `[0x01]` | `0xF4` | Zamknięcie sesji druku |
| `PrintClear` | `0xDA` | `[0x01]` | `0xD0` | Anulowanie druku na żądanie użytkownika |

## 3. Obliczanie `[countL, countM, countR]` w `0x85` i `0x83`

Zgodnie z `MultiMote/niimbluelib` (`ImageEncoder`):
- Podziel wiersz pikseli na 3 równe strefy (`chunkSize = (cols / 8) / 3` bajtów na strefę).
- Policz liczbę ustawionych bitów (`1` = czarny piksel, `Integer.bitCount(byte.toInt() and 0xFF)`) w lewej, środkowej i prawej części wiersza:
  - Dla drukarek o dużym buforze lub gdy suma bitów w strefie `> 255` (np. pełny czarny wiersz w Negatywie na 300 DPI B1 Pro, gdzie `568 / 3 = ~189` bitów na strefę, więc każda strefa ma zawsze `<= 192` bitów, czyli mieści się w 1 bajcie `u8`!):
  - Dla B1 (`384 px` -> `128 px` na strefę -> max `128` czarnych pikseli na strefę) oraz B1 Pro (`568 px` -> `~189 px` na strefę -> max `192` czarnych pikseli na strefę) każda wartość `countL`, `countM`, `countR` zawsze mieści się w `0..255` (`UByte`). (Alternatywnie `0x00, 0x00, 0x00` jest również akceptowane przez nowsze firmware, ale poprawne `popcount` w 3 strefach gwarantuje 100% kompatybilności ze starszym firmware B1).

## 4. Sekwencja Wykonania Zadania Druku (`B1PrintTask` / `B1ProPrintTask`)

1. `SetDensity(density)` (`0x21`) -> czekaj na ACK `0x31`
2. `SetLabelType(labelType)` (`0x23`) -> czekaj na ACK `0x33`
3. `PrintStart(totalPages = copies)` (`0x01`) -> czekaj na ACK `0x02`
4. `PageStart()` (`0x03`) -> czekaj na ACK `0x04`
5. `SetPageSize(rows, cols, copies)` (`0x13`) -> czekaj na ACK `0x14`
6. Wyślij wszystkie wiersze od `y = 0` do `rows - 1` (łącząc identyczne sąsiednie wiersze za pomocą `repeatCount`! Użyj `0x84` dla pustych, `0x83` dla `<= 6` pikseli, `0x85` dla pozostałych).
7. `PageEnd()` (`0xE3`) -> czekaj na ACK `0xE4`
8. Pętla `PrintStatus()` (`0xDB`) co `200 ms` (z aktualizacją `Flow<PrintProgress>` w UI: `Drukowanie X z Y...`), aż `printedPages >= copies` (timeout na pojedynczą stronę: `15 s`).
9. `PrintEnd()` (`0xF3`) -> czekaj na ACK `0xF4`.

## 5. Rozpoznawanie Rozmiaru z RFID (`barCode` / SKU Niimbot)

W `RfidLabelCatalog` zaimplementuj parser wyciągający wymiary z pola `barCode` / opisu SKU (wiele oryginalnych rolek Niimbot zawiera wzorzec wymiarów lub znane prefiksy SKU dla `50*30`, `40*30`, `50*80`, `50*20`, `40*20`, `50*50`, `40*40`, `30*30`, `R50`/`50*50R`, `R41`/`40*40R`, `R31`/`30*30R`) oraz tabelę mapowań SKU. Jeżeli kod RFID nie odpowiada jednoznacznie żadnemu z 11 obsługiwanych `LabelSpec`, zwróć `RfidDetectionResult.NotDetected` (bez zgadywania!).
