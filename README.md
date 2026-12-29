# I.M.S. — Industrial Manufacturing Suite

POS / ERP desktop application (Java 17, Swing + FlatLaf, SQLite).

## Run
- **Web app (official):** double-click `IMS.bat` (or the Desktop shortcut **I.M.S. Web App**) —
  starts the API on `localhost:8080`, serves `frontend/` on `localhost:5500`, opens your browser.
  Requires Python 3 for the static server. Fully local/offline.
- `IMS.bat --desktop` — legacy Swing desktop UI (`IMS.bat` before the web frontend).
- `IMS.bat --api` — Javalin REST API only on `localhost:8080`.

## Layout
- `IMS/` — packaged app (`IMS.exe`, `app/ims-erp-1.0.0.jar` ~27 MB, bundled JRE runtime)
- `IMS-Keygen/` — license key generator utility
- `data/` — **live data, git-ignored**: SQLite DB (`pos_erp.db`), backups, reports, receipts, logs

## Legal
- `LICENSE` — Apache License 2.0 (repo/source components and bundled open-source libraries)
- `EULA.md` — End-User License Agreement for the I.M.S. desktop app **and** web front-end (license-key software)
- `PRIVACY.md` — Privacy Policy (local-first: data stays on your machine; no cloud, analytics, or trackers)
- In-app copies: Settings → Legal (web front-end), served from `frontend/assets/legal/`

## Source code
The full Java source (merged from the original `portable-pos` project) lives here:
- `src/main/java/com/pos/core/` — services (auth, sales, stock, payroll, accounting, license, printers, PDF)
- `src/main/java/com/pos/ui/` — Swing desktop UI (legacy; web front-end is official)
- `src/main/java/com/pos/api/ApiServer.java` — Javalin REST API (`--api=8080`)
- `IMS-Keygen/src/Keygen.java` — license key generator source
- Build: `mvn package` (JDK 17+, Maven) produces the shaded jar; package with `jpackage`
  using `frontend/assets/logo.ico` as the icon. (Verified: sources compile with `javac`
  against the shipped fat jar.)

## Notes
- Built jars in `IMS/app/` are the September 2026 build, kept for parity with the source.
- Original jar kept as `IMS/app/original-ims-erp-1.0.0.jar`.
- New web frontend in `frontend/` (see `frontend/README.md`), built on the existing REST API (`--api` mode); Java backend/DB/printers unchanged. Design spec: `BOOKLET.md`.

## Git
Every change is committed here so any state can be restored with `git checkout <commit>`.
