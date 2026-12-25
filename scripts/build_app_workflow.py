# Skrypt orkiestracji dla narzędzia `run_workflow` w Antigravity.
# Dla każdego checkpointu CP-01 .. CP-12 realizuje pętlę wysokiej jakości:
#   1. Implementer (świeży kontekst; "flash" dla prostych, "pro" dla trudnych etapów) -> TDD + verify-checkpoint.sh + git add -A
#   2. Independent Code Reviewer (osobny agent z czystym kontekstem; domyślnie "pro", czyta tylko `git diff --cached`!)
#   3. Pętla poprawek (do 2 rund, z automatyczną eskalacją "flash" -> "pro" jeśli "flash" nie naprawi uwag z review)
#   4. Finalizacja -> aktualizacja PROGRESS.md + czysty commit `checkpoint(CP-XX): ...` na gałęzi `master`.

from pathlib import Path
import re

CHECKPOINTS = [
    {
        "id": "CP-01",
        "title": "Gradle multi-module scaffold + ktlint + detekt",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "android-build-and-qa", "clean-code-and-review"],
        "focus_sections": "Sekcja 2 (Stos Technologiczny i Architektura Modułowa) oraz Sekcja 6-7 (CP-01)",
    },
    {
        "id": "CP-02",
        "title": "Niimbot binary packet codec, XOR CRC & RFID 0x1A",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "niimbot-protocol-port", "clean-code-and-review"],
        "focus_sections": "Sekcja 3.1, 3.2, 3.3 (ramki 0x55..0xAA, Connect, Heartbeat, PrinterInfo, RfidInfo)",
    },
    {
        "id": "CP-03",
        "title": "Bitmap row encoders (0x84/0x83/0x85) & B1/B1ProPrintTask",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "niimbot-protocol-port", "clean-code-and-review"],
        "focus_sections": "Sekcja 3.1, 3.3 (kodowanie wierszy, B1PrintTask 384px 203DPI, B1ProPrintTask 567px 300DPI)",
    },
    {
        "id": "CP-04",
        "title": "Label geometry engine, [Text+Icon] centering & date formatting",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "label-canvas-renderer", "clean-code-and-review"],
        "focus_sections": "Sekcja 3.2, 4.1, 4.2 oraz 5.2 (algorytm pozycjonowania Tekstu, Ikony, Daty i Obrazu)",
    },
    {
        "id": "CP-05",
        "title": "1-bit Bitmap rendering, Floyd-Steinberg dithering, curved date & Negative mask",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "label-canvas-renderer", "clean-code-and-review"],
        "focus_sections": "Sekcja 5.2 (data po łuku okręgu, obraz grayscale+dithering) oraz Sekcja 5.3 (Negatyw z maską kształtu)",
    },
    {
        "id": "CP-06",
        "title": "DataStore AppSettings, Room SavedTemplate & PL/EN i18n",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "senior-friendly-compose-ui", "clean-code-and-review"],
        "focus_sections": "Sekcja 4.1, 4.2 (zamrażanie szablonów) oraz Sekcja 5.5 (auto-zapis ustawień i języki PL/EN)",
    },
    {
        "id": "CP-07",
        "title": "Android BLE GATT, Classic SPP fallback & USB OTG transports",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "niimbot-protocol-port", "clean-code-and-review"],
        "focus_sections": "Sekcja 3.4 (BleGattPrinterTransport, ClassicSppPrinterTransport, UsbSerialPrinterTransport)",
    },
    {
        "id": "CP-08",
        "title": "Bundled 5 OFL fonts (Atkinson Hyperlegible) & >=48 food vector icons",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "label-canvas-renderer", "clean-code-and-review"],
        "focus_sections": "Sekcja 2.1, 4.1 oraz plik referencyjny fonts-and-icons-catalog.md",
    },
    {
        "id": "CP-09",
        "title": "Compose UI: StartScreen state machine & SettingsScreen",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "senior-friendly-compose-ui", "clean-code-and-review"],
        "focus_sections": "Sekcja 1 (UX dla seniorów), Sekcja 5.1 (StartScreen) oraz Sekcja 5.5 (SettingsScreen)",
    },
    {
        "id": "CP-10",
        "title": "Compose UI: EditorScreen, floating IME bar, icons, date, image & text panels",
        "model": "pro",
        "skills": ["tdd-checkpoint-workflow", "senior-friendly-compose-ui", "label-canvas-renderer", "clean-code-and-review"],
        "focus_sections": "Sekcja 5.2 (pełny workflow Ekranu Edycji Etykiety i zachowanie stanu przy wejściu w Ustawienia)",
    },
    {
        "id": "CP-11",
        "title": "Compose UI: PrintScreen & GalleryScreen with greyed-out mismatched templates",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "senior-friendly-compose-ui", "clean-code-and-review"],
        "focus_sections": "Sekcja 5.3 (Widok Druku) oraz Sekcja 5.4 (Widok Galerii i wyszarzanie na końcu listy)",
    },
    {
        "id": "CP-12",
        "title": "End-to-end integration, senior a11y audit & signed installable APK",
        "model": "flash",
        "skills": ["tdd-checkpoint-workflow", "android-build-and-qa", "senior-friendly-compose-ui", "clean-code-and-review"],
        "focus_sections": "Sekcja 1, Sekcja 6 oraz Sekcja 7 (CP-12 — finalna weryfikacja i budowa APK)",
    },
]

IMPL_SCHEMA = {
    "type": "object",
    "properties": {
        "checkpoint": {"type": "string"},
        "status": {"type": "string", "enum": ["READY_FOR_REVIEW", "COMMITTED", "BLOCKED"]},
        "commit": {"type": "string"},
        "summary": {"type": "string"},
    },
    "required": ["checkpoint", "status", "summary"],
}

REVIEW_SCHEMA = {
    "type": "object",
    "properties": {
        "approved": {"type": "boolean"},
        "blocking_issues": {"type": "array", "items": {"type": "string"}},
        "minor_notes": {"type": "array", "items": {"type": "string"}},
        "summary": {"type": "string"},
    },
    "required": ["approved", "blocking_issues", "summary"],
}


def is_checkpoint_done(cp_id: str) -> bool:
    progress_path = Path("PROGRESS.md")
    if not progress_path.exists():
        return False
    text = progress_path.read_text(encoding="utf-8")
    pattern = rf"^\s*-\s*\[x\]\s*\*\*{re.escape(cp_id)}\*\*"
    return re.search(pattern, text, flags=re.MULTILINE | re.IGNORECASE) is not None


def build_implement_prompt(cp: dict) -> str:
    skills_paths = ", ".join(f".agents/skills/{s}/SKILL.md" for s in cp["skills"])
    return (
        f"Zaimplementuj checkpoint {cp['id']} ({cp['title']}) i przygotuj go do niezależnego Code Review.\n\n"
        f"ZASADY OSZCZĘDZANIA TOKENÓW I JAKOŚCI:\n"
        f"1. Przeczytaj PROGRESS.md oraz uruchom `git status -s && (git log -n 3 --oneline 2>/dev/null || true)`.\n"
        f"2. Przeczytaj wymagane SKILL-e: {skills_paths}.\n"
        f"3. W APPLICATION_DESCRIPTION.md przeczytaj tylko: {cp['focus_sections']}.\n"
        f"4. NIE skanuj ukończonych modułów spoza zakresu {cp['id']}.\n"
        f"5. Pracuj ściśle w cyklu TDD (najpierw test RED -> implementacja GREEN -> REFACTOR wg clean-code-and-review). "
        f"Jeśli musisz zastosować obejście (workaround), obowiązkowo dodaj komentarz `// WORKAROUND(<kontekst>): <dlaczego czyste rozwiązanie nie działa>`.\n"
        f"6. Uruchom `./scripts/verify-checkpoint.sh` i napraw wszystkie błędy testów, ktlint, detekt i lint.\n"
        f"7. WAŻNE: NIE wykonuj jeszcze `git commit` ani nie oznaczaj [x] w PROGRESS.md! "
        f"Zaindeksuj zmiany komendą `git add -A` i zwróć status='READY_FOR_REVIEW' (lub 'BLOCKED' w razie braku SDK)."
    )


def build_review_prompt(cp: dict) -> str:
    return (
        f"Jesteś niezależnym Senior Android/Kotlin Code Reviewerem dla checkpointu {cp['id']} ({cp['title']}).\n\n"
        f"INSTRUKCJA (MINIMALNE ZUŻYCIE TOKENÓW):\n"
        f"1. Przeczytaj `.agents/skills/clean-code-and-review/SKILL.md`.\n"
        f"2. W APPLICATION_DESCRIPTION.md przeczytaj tylko wymagania dla {cp['id']}: {cp['focus_sections']}.\n"
        f"3. Sprawdź wyłącznie diff bieżącego checkpointu: `git status -s && git diff --cached --stat && git diff --cached`.\n"
        f"4. Oceń: zgodność ze specyfikacją, brak błędów optymalizacyjnych (downsampling bitmap inSampleSize, "
        f"tablice prymitywne IntArray/ByteArray w pętlach pikselowych, zero alokacji w Canvas, stabilne key w LazyColumn, "
        f"Dispatchers.IO/Default, zamykanie zasobów BLE/USB/Stream), brak `!!` i połkniętych wyjątków w src/main/, "
        f"czytelność (krótkie funkcje, jednostki w nazwach) oraz jakość testów TDD. "
        f"Jeśli napotkasz komentarz `// WORKAROUND(...)`, oceń zasadność jego uzasadnienia (nie odrzucaj sensownych, dobrze uzasadnionych obejść sprzętowych/API; zgłaszaj jako BLOCKING tylko nieudokumentowane lub zbędne hacki).\n"
        f"5. NIE modyfikuj żadnych plików. Zwróć werdykt przez `finish` (approved=True tylko gdy blocking_issues jest puste)."
    )


def build_fix_prompt(cp: dict, blocking_issues: list, minor_notes: list) -> str:
    issues_txt = "\n".join(f"- [BLOCKING] {item}" for item in blocking_issues)
    notes_txt = "\n".join(f"- [SUGGESTION] {item}" for item in minor_notes)
    return (
        f"Code Reviewer zgłosił uwagi do checkpointu {cp['id']}:\n{issues_txt}\n{notes_txt}\n\n"
        f"Napraw WSZYSTKIE problemy [BLOCKING] (oraz sensowne drobne sugestie), dopisz brakujące testy jeśli dotyczy, "
        f"uruchom `./scripts/verify-checkpoint.sh`, wykonaj `git add -A` (nadal BEZ commita!) "
        f"i zwróć status='READY_FOR_REVIEW'."
    )


def build_commit_prompt(cp: dict, next_cp_id: str) -> str:
    return (
        f"Code Review dla {cp['id']} zakończyło się akceptacją (APPROVED)!\n"
        f"1. Zaktualizuj `PROGRESS.md`: oznacz `- [x] **{cp['id']}**`, ustaw `Last Completed Checkpoint: {cp['id']}`, "
        f"`Current Checkpoint: {next_cp_id}` oraz wpisz zwięzłą notatkę w `Active Session Handoff`.\n"
        f"2. Wykonaj `git add -A && git commit -m \"checkpoint({cp['id']}): {cp['title']}\"` bezpośrednio na gałęzi `master`.\n"
        f"3. Zwróć status='COMMITTED' oraz hash commita przez `finish`."
    )


async def run_checkpoint(cp: dict, next_cp_id: str, review_model: str, max_review_rounds: int = 2) -> bool:
    cp_id = cp["id"]
    tier = cp["model"]
    phase(f"{cp_id}: {cp['title']} [impl={tier}, review={review_model}]")

    impl = agent(
        schema=IMPL_SCHEMA,
        role=f"{cp_id} Implementer ({tier})",
        workspace="inherit",
        model=tier,
    )

    try:
        impl_res = await impl(build_implement_prompt(cp))
        log(f"[{cp_id}] Implementer ({tier}): {impl_res}")

        # Jeśli tańszy model 'flash' zablokował się już na implementacji -> eskaluj do 'pro'
        if impl_res.get("status") != "READY_FOR_REVIEW" and tier == "flash":
            log(f"[{cp_id}] Eskalacja implementacji z 'flash' do 'pro'...")
            del impl
            tier = "pro"
            impl = agent(
                schema=IMPL_SCHEMA,
                role=f"{cp_id} Implementer (pro-escalated)",
                workspace="inherit",
                model="pro",
            )
            impl_res = await impl(build_implement_prompt(cp))
            log(f"[{cp_id}] Implementer (pro): {impl_res}")

        if impl_res.get("status") != "READY_FOR_REVIEW":
            log(f"[STOP] {cp_id} zablokowany na implementacji: {impl_res.get('summary')}")
            return False

        approved = False
        last_issues = []
        for round_no in range(1, max_review_rounds + 1):
            rev_res = await agent(
                prompt=build_review_prompt(cp),
                schema=REVIEW_SCHEMA,
                role=f"{cp_id} Reviewer R{round_no} ({review_model})",
                workspace="inherit",
                model=review_model,
            )
            log(f"[{cp_id}] Code Review R{round_no}: approved={rev_res.get('approved')} | {rev_res.get('summary')}")

            if rev_res.get("approved") and not rev_res.get("blocking_issues"):
                approved = True
                break

            last_issues = rev_res.get("blocking_issues", [])
            minor_notes = rev_res.get("minor_notes", [])
            log(f"[{cp_id}] Uwagi blokujące ({len(last_issues)}): {last_issues}")

            # Jeśli to ostatnia runda i implementer był na 'flash', przekaż poprawki mocniejszemu modelowi 'pro'
            if round_no == max_review_rounds and tier == "flash":
                log(f"[{cp_id}] Eskalacja poprawek po review z 'flash' do 'pro'...")
                del impl
                tier = "pro"
                impl = agent(
                    schema=IMPL_SCHEMA,
                    role=f"{cp_id} Fixer (pro-escalated)",
                    workspace="inherit",
                    model="pro",
                )

            fix_res = await impl(build_fix_prompt(cp, last_issues, minor_notes))
            log(f"[{cp_id}] Poprawki R{round_no} ({tier}): {fix_res}")
            if fix_res.get("status") != "READY_FOR_REVIEW":
                log(f"[STOP] {cp_id} zablokowany podczas poprawek: {fix_res.get('summary')}")
                return False

        # Dodatkowa weryfikacja końcowa po ostatniej rundzie poprawek
        if not approved:
            final_rev = await agent(
                prompt=build_review_prompt(cp),
                schema=REVIEW_SCHEMA,
                role=f"{cp_id} Reviewer Final ({review_model})",
                workspace="inherit",
                model=review_model,
            )
            log(f"[{cp_id}] Code Review Final: approved={final_rev.get('approved')} | {final_rev.get('summary')}")
            approved = bool(final_rev.get("approved") and not final_rev.get("blocking_issues"))
            last_issues = final_rev.get("blocking_issues", [])

        if not approved:
            log(f"[STOP] {cp_id} nie przeszedł Code Review. Pozostałe problemy: {last_issues}")
            return False

        commit_res = await impl(build_commit_prompt(cp, next_cp_id))
        log(f"[{cp_id}] Sfinalizowano commit: {commit_res}")
        return commit_res.get("status") == "COMMITTED" and is_checkpoint_done(cp_id)
    finally:
        del impl


async def run_pipeline() -> None:
    raw_args = globals().get("args") or {}
    only_ids = set(raw_args.get("only", []))
    stop_after = raw_args.get("stop_after")
    # Domyślnie Reviewer działa na 'pro' (czyta tylko krótki git diff, więc zużywa śladowe ilości tokenów,
    # a pilnuje jakości architekta nawet nad kodem pisanym tanio przez 'flash').
    review_model = raw_args.get("review_model", "pro")

    for idx, cp in enumerate(CHECKPOINTS):
        cp_id = cp["id"]
        next_cp_id = CHECKPOINTS[idx + 1]["id"] if idx + 1 < len(CHECKPOINTS) else "COMPLETED"

        if only_ids and cp_id not in only_ids:
            continue

        if is_checkpoint_done(cp_id):
            log(f"[SKIP] {cp_id} jest już oznaczony jako [x] DONE w PROGRESS.md (0 tokenów).")
            if stop_after == cp_id:
                break
            continue

        ok = await run_checkpoint(cp, next_cp_id=next_cp_id, review_model=review_model)
        if not ok:
            break

        if stop_after == cp_id:
            log(f"[DONE] Zatrzymano planowo po checkpoincie {cp_id} (stop_after={stop_after}).")
            break


await run_pipeline()
