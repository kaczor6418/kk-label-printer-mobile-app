---
name: label-canvas-renderer
description: >-
  Implements deterministic label geometry, [Text + Icon] group vertical and horizontal
  centering, curved bottom-arc date rendering on round labels, Floyd-Steinberg 1-bit
  dithering for gallery images, and shape-masked Negative inversion in :label-engine
  and :app. Use for CP-04, CP-05, CP-08, and CP-10.
---

# Label Canvas & 1-Bit Thermal Renderer Skill

Używaj tego skilla podczas implementacji silnika geometrii etykiet w `:label-engine` oraz rasteryzacji 1-bitowej bitmapy na `android.graphics.Canvas` w `:app`.

Katalog wymaganych 5 czcionek OFL oraz >= 48 monochromatycznych ikon wektorowych żywności znajduje się w pliku referencyjnym:
- [fonts-and-icons-catalog.md](./references/fonts-and-icons-catalog.md) — **przeczytaj przed realizacją `CP-08`**.

## 1. Układ Współrzędnych i Niezależność od DPI (`203` vs `300 DPI`)

- `pxPerMm(dpi) = dpi / 25.4f` (`7.992126f` dla B1 `203 DPI`; `11.811024f` dla B1 Pro `300 DPI`).
- Wymiary kanwy etykiety w pikselach:
  - `W = round(labelSpec.widthMm * pxPerMm)`
  - `H = round(labelSpec.heightMm * pxPerMm)`
- Rozmiar czcionki `fontSizePt` (domyślnie `20`) przeliczaj fizycznie na piksele drukarki:
  - `fontSizePx = fontSizePt * (dpi / 72.0f)`
  Dzięki temu rozmiar `20` ma **identyczną wielkość fizyczną w milimetrach** zarówno na B1 (203 DPI), jak i na B1 Pro (300 DPI)!
- Margines bezpieczny: `M = round(1.5f * pxPerMm)`.

## 2. Kolejność Warstw Renderowania (Z-Order od dołu do góry)

1. **Warstwa 0 — Tło:** Białe (`#FFFFFF`).
2. **Warstwa 1 — Obraz użytkownika (tylko gdy `imageAttachment != null`):**
   - Wczytaj z `localImagePath`, przeskaluj zgodnie ze `scale` i przesuń względem środka kanwy o `(offsetX, offsetY)`.
   - Konwertuj piksele do luminancji `L = 0.299*R + 0.587*G + 0.114*B` i zastosuj **1-bitowy dithering Floyd-Steinberg** (próg `128`, propagacja błędu: prawo `7/16`, lewo-dół `3/16`, dół `5/16`, prawo-dół `1/16`).
   - Przytnij (`clipPath`) do maski kształtu etykiety.
3. **Warstwa 2 — Grupa `[Tekst + Ikona]`:**
   - Włącz `Paint.isAntiAlias = false` (lub progowanie luminancji `< 160` -> czarny bit `1`), aby krawędzie liter były maksymalnie ostre na głowicy termicznej bez rozmycia!
   - **Tylko tekst (`iconId == null`):**
     - `StaticLayout` z `Layout.Alignment.ALIGN_CENTER`, szerokość maksymalna `W - 2*M`.
     - Środek bloku w `(W / 2f + offsetX_text, H / 2f + offsetY_text)`, gdzie `offset = (0, 0)` gdy `!isTextManuallyMoved`.
   - **Tekst + Ikona (`iconId != null`):**
     - `S_icon = min(round(H * 0.28f), round(12.0f * pxPerMm))`
     - `G = round(1.5f * pxPerMm)` (gdy `text.isNotBlank()`, w przeciwnym razie `G = 0`, `H_text = 0`)
     - `H_group = H_text + G + S_icon`
     - Gdy `!isTextManuallyMoved`: `Y_top = (H - H_group) / 2f`; blok tekstu na `(X_center = W/2f, Y_top)`, ikona wycentrowana poziomo na `(X_center = W/2f, Y_top + H_text + G)`.
     - **Reguła ponownego centrowania (Wymaganie 2f):** Zakończenie edycji tekstu przy obecnej ikonie (`iconId != null`) zawsze resetuje `isTextManuallyMoved = false` i ponownie centruje całą grupę `[Tekst + Ikona]` w pionie i poziomie!
   - **Auto-shrink w Trybie Prostym (`!advancedMode`):** Jeśli `H_group > H - 2*M`, zmniejszaj iteracyjnie `effectiveFontSizePt` o `1 pt` aż do `8 pt`, aby całość zmieściła się w polu bezpiecznym.
4. **Warstwa 3 — Data (`formattedDate != null`):**
   - Rozmiar czcionki daty: `9 pt` (`9 * dpi / 72.0f`), czcionka główna projektu.
   - **Prostokątna i Kwadratowa (`RECTANGULAR`, `SQUARE`):**
     - Lewy dolny róg: `x = M.toFloat()`, `y = (H - M).toFloat()`, `Paint.Align.LEFT`.
   - **Okrągła (`ROUND`) — Wygięta data przy dolnej krawędzi okręgu:**
     - Środek okręgu `(cx, cy) = (W / 2f, H / 2f)`, promień etykiety `R = W / 2f`.
     - Promień linii bazowej łuku: `R_arc = R - M - (abs(paint.fontMetrics.descent))`.
     - Aby napis na dole koła (godzina 6:00) biegł czytelnie **od lewej do prawej** z podstawami liter skierowanymi na zewnątrz koła, utwórz ścieżkę łuku biegnącą **przeciwnie do ruchu wskazówek zegara (kąt ujemny `sweepAngle`)**:
       ```kotlin
       val path = Path()
       val oval = RectF(cx - R_arc, cy - R_arc, cx + R_arc, cy + R_arc)
       // Start o godzinie 9:00 (180 stopni), obrót -180 stopni przez dół (90 stopni) do godziny 3:00 (0 stopni)
       path.addArc(oval, 180f, -180f)
       paint.textAlign = Paint.Align.CENTER
       canvas.drawTextOnPath(formattedDate, path, 0f, 0f, paint)
       ```
     - **Weryfikacja obowiązkowa w teście Robolectric:** Sprawdź, że czarne piksele daty znajdują się w dolnej półkuli (`y > H * 0.65`) symetrycznie po lewej i prawej stronie `x = W / 2`!
5. **Warstwa 4 — Inwersja `Negatyw` (`isNegative == true`) z Maską Kształtu:**
   - Dla każdego piksela `(x, y)`:
     - Jeśli piksel leży **wewnątrz maski etykiety** (dla `ROUND`: `(x - cx)^2 + (y - cy)^2 <= R^2`; dla `RECTANGULAR`/`SQUARE`: pełny prostokąt z zaokrągleniem `2 mm`): odwróć bit `bit = 1 - bit`.
     - Jeśli piksel leży **poza maską etykiety** (narożniki poza kołem): wymuś `bit = 0` (biały / brak grzania głowicy).

## 3. Dopasowanie do Głowicy Drukarki (`384 px` B1 / `567 px` B1 Pro)

- Jeśli `W` etykiety (np. dla rolki `30 mm` lub `40 mm`) jest mniejsze niż pełna szerokość głowicy `headWidthPx`, wyśrodkuj wiersze etykiety poziomo w buforze głowicy (`leftPadding = (headWidthPx - W) / 2`), uzupełniając boki zerami (`0` = biały). Jeśli rolka ma `50 mm`, obetnij symetrycznie nieaktywne `~1 mm` po obu brzegach do maksymalnej szerokości głowicy (`384 px` / `567 px`).

## 4. Kroki Walidacji

1. Uruchom `./scripts/verify-checkpoint.sh --fast :label-engine` oraz testy Robolectric bitmap w `:app`.
