# Katalog Czcionek i Ikon Żywności (Druk Termiczny 1-Bit)

## 1. Wbudowane Czcionki (`app/src/main/res/font/`)

Wszystkie 5 czcionek jest objętych otwartą licencją **SIL Open Font License 1.1** (Google Fonts) i posiada pełne pokrycie znaków polskich (`ąćęłńóśźżĄĆĘŁŃÓŚŹŻ`):

| `FontFamilyId` | Nazwa w UI | Pliki TTF w `res/font/` | Rola i charakterystyka na 203/300 DPI |
| :--- | :--- | :--- | :--- |
| `ATKINSON_HYPERLEGIBLE` | **Atkinson Hyperlegible** *(Domyślna)* | `atkinson_regular.ttf`, `atkinson_bold.ttf`, `atkinson_italic.ttf`, `atkinson_bold_italic.ttf` | Zaprojektowana przez Braille Institute dla seniorów i słabowidzących; maksymalnie otwarte oczka liter, zero zlewania się znaków `1/I/l` oraz `0/O` na papierze termicznym |
| `ROBOTO` | **Roboto** | `roboto_regular.ttf`, `roboto_bold.ttf`, `roboto_italic.ttf`, `roboto_bold_italic.ttf` | Klasyczny, neutralny krój bezszeryfowy Androida |
| `NUNITO` | **Nunito** | `nunito_regular.ttf`, `nunito_bold.ttf`, `nunito_italic.ttf`, `nunito_bold_italic.ttf` | Przyjazny, zaokrąglony krój świetnie pasujący na domowe przetwory i dżemy |
| `MERRIWEATHER` | **Merriweather** | `merriweather_regular.ttf`, `merriweather_bold.ttf`, `merriweather_italic.ttf`, `merriweather_bold_italic.ttf` | Szeryfowy krój o grubych szeryfach i dużym x-height (cienkie szeryfy typu Times giną na 203 DPI — Merriweather drukuje się wyraźnie) |
| `PATRICK_HAND` | **Patrick Hand** | `patrick_hand_regular.ttf` *(pogrubienie/kursywa syntetyzowane przez `Paint.isFakeBoldText` / `textSkewX = -0.25f`)* | Czytelne pismo odręczne o stałej grubości kreski (monoline), idealne na słoiki babci/dziadka |

**Obowiązkowy string testowy dla testów jednostkowych fontów:**
`"Zażółć gęślą jaźń ZAŻÓŁĆ GĘŚLĄ JAŹŃ 0123456789 -./"`

---

## 2. Katalog Monochromatycznych Ikon Żywności i Przetworów (`>= 48 ikon`)

Źródło: otwarte paczki **Pictogrammers Material Design Icons (`@mdi/svg`, Apache-2.0)** oraz **Lucide Icons (`ISC`)**.
Wszystkie ikony zapisuj jako czyste `VectorDrawable` (`24dp × 24dp`, `viewportWidth="24"`, `viewportHeight="24"`, `fillColor="#FF000000"`, bez półprzezroczystości i bez gradientów!).

### Wymagane 8 Kategorii (po min. 6 ikon w każdej = 48 ikon):

1. **Owoce (`cat_fruits`):**
   - Jabłko (`food-apple`), Truskawka (`fruit-strawberry` / Lucide `cherry`), Wiśnia/Czereśnia (`fruit-cherries`), Gruszka (`fruit-pear`), Śliwka/Cytrus (`fruit-citrus`), Winogrona/Jagody (`fruit-grapes`), Malina/Jeżyna (`fruit-berries`).
2. **Warzywa (`cat_vegetables`):**
   - Marchewka (`carrot`), Pomidor (`food-tomato` / `circle-slice`), Ogórek/Cukinia (`food-cucumber`), Papryka (`chili-mild`), Dynia (`pumpkin`), Cebula/Czosnek (`garlic`), Burak/Rzepa (`sprout`).
3. **Grzyby i Las (`cat_mushrooms`):**
   - Borowik/Grzyb (`mushroom`), Kurka/Grzyby (`mushroom-outline`), Liść laurowy (`leaf`), Żołądź/Orzech (`peanut`), Szyszka/Las (`pine-tree`), Jagoda leśna (`grain`).
4. **Mięso, Drób i Ryby — do mrożenia (`cat_meat_fish`):**
   - Kurczak/Drób (`food-drumstick`), Wołowina/Wieprzowina/Stek (`food-steak`), Kiełbasa/Wędliny (`sausage`), Ryba (`fish`), Świnka (`pig-variant`), Krówka (`cow`), Królik/Zwierzątko (`rabbit`).
5. **Zupy i Gotowe Dania (`cat_meals`):**
   - Zupa/Bulion (`bowl-mix`), Garnek/Bigos/Leczo (`pot-steam`), Pierogi/Kluski (`food-croissant` / `dumpling`), Sos/Przecier (`bottle-tonic`), Pizza/Zapiekanka (`pizza`), Danie obiadowe (`silverware-fork-knife`).
6. **Nabiał i Wypieki (`cat_dairy_bakery`):**
   - Chleb (`bread-slice`), Ciasto/Sernik (`cake-variant`), Ciastko (`cookie`), Ser (`cheese`), Jajko (`egg`), Mleko/Masło (`cup-water` / `milk`).
7. **Zioła, Miód i Dodatki (`cat_herbs_sweet`):**
   - Miód/Pszczoła (`bee` / `beehive-outline`), Zioła/Koperek/Pietruszka (`grass` / `herb`), Ostra papryczka (`chili-hot`), Kwiat/Syrop z bzu (`flower`), Kawa/Herbata (`tea`), Cukier/Słodkie (`candy`).
8. **Słoiki i Mrożenie (`cat_jars_freezing`):**
   - Słoik na przetwory (`jar` / `bottle-soda-classic`), Płatek śniegu / Mrożonka (`snowflake`), Kostka lodu (`cube-outline`), Butelka na sok/nalewkę (`bottle-wine`), Pudełko/Pojemnik (`package-variant-closed`), Serce („Zrobione z sercem”, `heart`).
