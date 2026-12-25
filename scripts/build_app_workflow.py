# Skrypt orkiestracji dla narzędzia `run_workflow` w Antigravity.
# Uruchamia checkpointy CP-01 .. CP-12 w osobnych, świeżych kontekstach (brak kuli śnieżnej tokenów!),
# dobiera tańszy model ("flash") do prostszych etapów i mocniejszy ("pro") do trudniejszych,
# automatycznie pomija ukończone już checkpointy z PROGRESS.md oraz eskaluje z "flash" do "pro" w razie błędu.

from pathlib import Path
import re

CHECKPOINTS = [
    {
        "id": "CP-01",
        "title": "Gradle multi-module scaffold + ktlint + detekt",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "android-build-and-qa"],
        "focus_sections": "Sekcja 2 (Stos Technologiczny i Architektura Modułowa) oraz Sekcja 6-7 (CP-01)",
    },
    {
        "id": "CP-02",
        "title": "Niimbot binary packet codec, XOR CRC & RFID 0x1A",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "niimbot-protocol-port"],
        "focus_sections": "Sekcja 3.1, 3.2, 3.3 (ramki 0x55..0xAA, Connect, Heartbeat, PrinterInfo, RfidInfo)",
    },
    {
        "id": "CP-03",
        "title": "Bitmap row encoders (0x84/0x83/0x85) & B1/B1ProPrintTask",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "niimbot-protocol-port"],
        "focus_sections": "Sekcja 3.1, 3.3 (kodowanie wierszy, B1PrintTask 384px 203DPI, B1ProPrintTask 567px 300DPI)",
    },
    {
        "id": "CP-04",
        "title": "Label geometry engine, [Text+Icon] centering & date formatting",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "label-canvas-renderer"],
        "focus_sections": "Sekcja 3.2, 4.1, 4.2 oraz 5.2 (algorytm pozycjonowania Tekstu, Ikony, Daty i Obrazu)",
    },
    {
        "id": "CP-05",
        "title": "1-bit Bitmap rendering, Floyd-Steinberg dithering, curved date & Negative mask",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "label-canvas-renderer"],
        "focus_sections": "Sekcja 5.2 (data po łuku okręgu, obraz grayscale+dithering) oraz Sekcja 5.3 (Negatyw z maską kształtu)",
    },
    {
        "id": "CP-06",
        "title": "DataStore AppSettings, Room SavedTemplate & PL/EN i18n",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "senior-friendly-compose-ui"],
        "focus_sections": "Sekcja 4.1, 4.2 (zamrażanie szablonów) oraz Sekcja 5.5 (auto-zapis ustawień i języki PL/EN)",
    },
    {
        "id": "CP-07",
        "title": "Android BLE GATT, Classic SPP fallback & USB OTG transports",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "niimbot-protocol-port"],
        "focus_sections": "Sekcja 3.4 (BleGattPrinterTransport, ClassicSppPrinterTransport, UsbSerialPrinterTransport)",
    },
    {
        "id": "CP-08",
        "title": "Bundled 5 OFL fonts (Atkinson Hyperlegible) & >=48 food vector icons",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "label-canvas-renderer"],
        "focus_sections": "Sekcja 2.1, 4.1 oraz plik referencyjny fonts-and-icons-catalog.md",
    },
    {
        "id": "CP-09",
        "title": "Compose UI: StartScreen state machine & SettingsScreen",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "senior-friendly-compose-ui"],
        "focus_sections": "Sekcja 1 (UX dla seniorów), Sekcja 5.1 (StartScreen) oraz Sekcja 5.5 (SettingsScreen)",
    },
    {
        "id": "CP-10",
        "title": "Compose UI: EditorScreen, floating IME bar, icons, date, image & text panels",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "senior-friendly-compose-ui", "label-canvas-renderer"],
        "focus_sections": "Sekcja 5.2 (pełny workflow Ekranu Edycji Etykiety i zachowanie stanu przy wejściu w Ustawienia)",
    },
    {
        "id": "CP-11",
        "title": "Compose UI: PrintScreen & GalleryScreen with greyed-out mismatched templates",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "senior-friendly-compose-ui"],
        "focus_sections": "Sekcja 5.3 (Widok Druku) oraz Sekcja 5.4 (Widok Galerii i wyszarzanie na końcu listy)",
    },
    {
        "id": "CP-12",
        "title": "End-to-end integration, senior a11y audit & signed installable APK",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "android-build-and-qa", "senior-friendly-compose-ui"],
        "focus_sections": "Sekcja 1, Sekcja 6 oraz Sekcja 7 (CP-12 — finalna weryfikacja i budowa APK)",
    },
]

RESULT_SCHEMA = {
    "type": "object",
    "properties": {
        "checkpoint": {"type": "string"},
        "status": {"type": "string", "enum": ["DONE", "BLOCKED"]},
        "commit": {"type": "string"},
        "summary": {"type": "string"},
    },
    "required": ["checkpoint", "status", "summary"],
}


def is_checkpoint_done(cp_id: str) -> bool:
    progress_path = Path("PROGRESS.md")
    if not progress_path.exists():
        return False
    text = progress_path.read_text(encoding="utf-8")
    pattern = rf"^\s*-\s*\[x\]\s*\*\*{re.escape(cp_id)}\*\*"
    return re.search(pattern, text, flags=re.MULTILINE | re.IGNORECASE) is not None


def build_prompt(cp: dict) -> str:
    skills_paths = ", ".join(f".agents/skills/{s}/SKILL.md" for s in cp["skills"])
    return (
        f"Zrealizuj wyłącznie checkpoint {cp['id']} ({cp['title']}) w repozytorium KK Label Printer.\n\n"
        f"OBOWIĄZKOWY PROTOKÓŁ OSZCZĘDZANIA TOKENÓW:\n"
        f"1. Przeczytaj PROGRESS.md oraz uruchom `git status -s && git log -n 3 --oneline`.\n"
        f"2. Przeczytaj wymagane SKILL-e: {skills_paths}.\n"
        f"3. W APPLICATION_DESCRIPTION.md przeczytaj tylko: {cp['focus_sections']}.\n"
        f"4. NIE skanuj ukończonych modułów spoza zakresu {cp['id']}.\n"
        f"5. Pracuj ściśle w cyklu TDD (najpierw test RED -> implementacja GREEN -> REFACTOR).\n"
        f"6. Po zakończeniu uruchom `./scripts/verify-checkpoint.sh`, oznacz {cp['id']} jako `[x]` w PROGRESS.md "
        f"(ustawiając kolejny checkpoint jako Current Checkpoint) i wykonaj commit na gałęzi `master`: "
        f"`checkpoint({cp['id']}): ...`.\n"
        f"7. Jeśli brakuje zależności systemowej (np. Android SDK) i nie da się jej pobrać w sandboxie, "
        f"zapisz dokładny powód i zwróć status='BLOCKED' przez narzędzie `finish`."
    )


async def run_pipeline() -> None:
    raw_args = globals().get("args") or {}
    only_ids = set(raw_args.get("only", []))
    stop_after = raw_args.get("stop_after")

    for cp in CHECKPOINTS:
        cp_id = cp["id"]
        if only_ids and cp_id not in only_ids:
            continue

        if is_checkpoint_done(cp_id):
            log(f"[SKIP] {cp_id} jest już oznaczony jako [x] DONE w PROGRESS.md (0 tokenów).")
            if stop_after == cp_id:
                break
            continue

        tier = cp["model"]
        phase(f"{cp_id}: {cp['title']} [{tier}]")
        log(f"Uruchamiam {cp_id} na modelu '{tier}' w czystym kontekście...")

        result = await agent(
            prompt=build_prompt(cp),
            schema=RESULT_SCHEMA,
            role=f"{cp_id} ({tier})",
            workspace="inherit",
            model=tier,
        )
        log(f"Wynik {cp_id} ({tier}): {result}")

        # Automatyczna eskalacja: jeśli tańszy model 'flash' utknął, ponów raz na 'pro'
        if (result.get("status") != "DONE" or not is_checkpoint_done(cp_id)) and tier == "flash":
            log(f"[ESCALATE] {cp_id} nie został zamknięty przez 'flash'. Ponawiam na modelu 'pro'...")
            result = await agent(
                prompt=build_prompt(cp),
                schema=RESULT_SCHEMA,
                role=f"{cp_id} (pro-retry)",
                workspace="inherit",
                model="pro",
            )
            log(f"Wynik eskalacji {cp_id} (pro): {result}")

        if result.get("status") != "DONE" or not is_checkpoint_done(cp_id):
            log(f"[STOP] Zatrzymano pipeline na {cp_id}: {result.get('summary')}")
            break

        if stop_after == cp_id:
            log(f"[DONE] Zatrzymano planowo po checkpoincie {cp_id} (stop_after={stop_after}).")
            break


await run_pipeline()

