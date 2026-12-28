# I.M.S. — Industrial Manufacturing Suite

POS / ERP desktop application (Java 17, Swing + FlatLaf, SQLite).

## Run
- Double-click `IMS.bat` or `IMS.lnk` (or `IMS\IMS.exe`) for the desktop UI.
- `IMS.bat --api` starts the Javalin REST API on `localhost:8080` alongside the UI.

## Layout
- `IMS/` — packaged app (`IMS.exe`, `app/ims-erp-1.0.0.jar` ~27 MB, bundled JRE runtime)
- `IMS-Keygen/` — license key generator utility
- `data/` — **live data, git-ignored**: SQLite DB (`pos_erp.db`), backups, reports, receipts, logs

## Notes
- No source code in this repo yet — only the built jars (September 2026 build).
- Original jar kept as `IMS/app/original-ims-erp-1.0.0.jar`.
- New web frontend in `frontend/` (see `frontend/README.md`), built on the existing REST API (`--api` mode); Java backend/DB/printers unchanged. Design spec: `BOOKLET.md`.

## Git
Every change is committed here so any state can be restored with `git checkout <commit>`.
