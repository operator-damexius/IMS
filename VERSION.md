# I.M.S - Industrial Manufacturing Suite - VERSION

**Current Version:** `1.0.0` - I.M.S Initial Release
**Build Date:** 2026-09-11
**Target:** Java 17 | SQLite WAL | Portable (I.M.S. - Industrial Manufacturing Suite\data)

## Versioning Scheme
`MAJOR.MINOR.PATCH` - Industrial HMI

| Version | Date | Type |
|---------|------|------|
| 1.0.0 | 2026-09-11 | I.M.S - Industrial Manufacturing Suite (Rebrand from I.M.S 1.8.0) |
| 1.8.0 | 2026-09-05 | Final ERP (P&L+Expenses+Daily+Clients+Invoices) - IMS |
| 1.7.0 | 2026-09-05 | Analytics Full-Scale (KPI 8 + 2 Charts + Top Products) |
| 1.6.0 | 2026-09-05 | All Recommendations (Security+Hardware+Marquee+Tests) |
| 1.5.1 | 2026-09-05 | All Fixes + Organized |
| 1.5.0 | 2026-09-04 | Manufacturing + Audit |
| 1.4.0 | 2026-09-04 | I.M.S Branding |
| 1.3.0 | 2026-09-04 | Full Manufacturing Suite |
| 1.2.0 | 2026-09-04 | PDF + Charts + Production |
| 1.1.0 | 2026-09-04 | Portable + Ledger Integrity |
| 1.0.0 | 2026-09-04 | Initial POS (IMS) |

## How to Check Version
- Footer: `I.M.S v1.0.0`
- File: `VERSION.md` or `src/main/resources/version.properties`
- DB: `SELECT value FROM settings WHERE key='app_version'`
- Exe: `IMS.exe` properties -> 1.0.0

## Update Procedure
1. Backup via header `BACKUP`
2. Replace `target\ims-erp-1.0.0.jar` + rebuild `jpackage`
3. Keep `data\pos_erp.db` (portable)
4. Regenerate `I.M.S_ACCESS_AND_CREDENTIALS.pdf` via `CredentialsPdf`
