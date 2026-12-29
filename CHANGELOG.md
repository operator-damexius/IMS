## [1.0.0] - 2026-09-11 - I.M.S - Industrial Manufacturing Suite (Rebrand)
### Changed
- Rebranded I.M.S -> I.M.S (Industrial Manufacturing Suite)
- pom.xml portable-pos-erp:1.8.0 -> ims-erp:1.0.0`n- Folder I.M.S_Portable -> I.M.S. - Industrial Manufacturing Suite`n- New clean build

## [1.8.0] - 2026-09-05 - Final ERP Edition
### Added
- 5 new tabs: P&L (full statement period filter), EXPENSES (CRUD + journal), DAILY REPORT (date + ZReport), CLIENTS (CRUD + balance), INVOICES (tracker status/due/client)
- DB tables clients, expenses, invoices (IF NOT EXISTS) + work_orders/users/shift_log/bom explicit
- 1.8.0 full-scale ERP finalized

## [1.7.0] - 2026-09-05 - Analytics Full-Scale Edition
### Added
- New AnalyticsPanel.java full-scale tab (KPI row 8 boxes, 2 charts sales/profit, top products table) JTabbedPane ANALYTICS`n- Header ANALYTICS now switches to tab (was dialog) + mainTabs field
- Important scales: Revenue, COGS, Profit, Margin, Inventory Val, Orders, Low Stock, Open WO

## [1.6.0] - 2026-09-05 - All Recommendations Edition
### Added
- Password strength (8+ chars, letter+digit, not common) AuthService.validatePasswordStrength`n- Session timeout 15min configurable session_timeout_min (AWT idle)
- Backup retention enforcement BackupService.enforceRetention() + AppLogger
- Hardware wiring: printer_baud/scale_baud/cash_drawer_enabled from Settings
- Marquee live speed MarqueePanel.setSpeed() + FontMetrics width
- Centralized 	ax_rate/default_discount defaults
- Tests: AppLoggerTest (password skip) + MarqueePanelTest (dynamic width)
- Scripts: scripts\build.bat/un.bat, file organization, version 1.6.0

# CHANGELOG - I.M.S

All notable changes to I.M.S Manufacturing Terminal.

## [1.5.1] - 2026-09-05 - All Fixes Edition
### Fixed
- Fixed all hardcoded `E:\portable-pos` -> portable `DatabaseManager.resolveDataDir()` (CredentialsPdf, PosDashboard title, Marquee)
- Fixed `AppLogger.logKey` password leak (skip JPasswordField + sanitize)
- Fixed `pom.xml` `source/target 8 -> release 17`
- Improved `MarqueePanel` dynamic width (fills monitor via FontMetrics)
- Expanded `Settings` 3 -> 5 tabs (General/Receipt/Operations/Hardware/System) with 16 new keys (oee_target, tax_rate, etc.)
- Organized files: `portable-pos\docs|releases|data` + `IMS_Releases` + `.gitignore`
- Bumped `version.properties` + `pom.xml` `1.5.0 -> 1.5.1`

## [1.5.0] - 2026-09-04 - Manufacturing HMI + Audit Edition
### Added
- Structured Error/Warning logger (`AppLogger.java`) -> `data/logs/app.log`, `error.log`, `warning.log` with timestamp, tag, stacktrace
- Audit KeyLogger (`AppLogger.logKey`) -> `data/logs/keylog-YYYY-MM-DD.log` per user, ADMIN-only viewer via header LOGS
- Manufacturing audit: every sales, stock, production, user action now logged with AppLogger + shift_log
- Version badge in footer reading `VERSION.md` / `version.properties` / DB `app_version`
- HMI status panel RUN/STOP/FAULT lamps integrated with logger
- LoadingDialog progress for all blocking ops

### Changed
- Login credentials hidden (no prefill, no hints)
- Industrial Consolas font, ASCII-only, raw numbers (no $)
- Marquee ticker with live DB stats

### Fixed
- `DatabaseManager.resolveDataDir()` jpackage `app -> portable-pos` 3-level walk (fixes duplicate DB null error)
- `PrinterService` cash drawer only on CASH, dimensional PDF via `PdfReceiptService`

## [1.4.1] - 2026-09-04
- Fixed UI spacing (no transparency), solid `LineBorder(...,false)` industrial
- Fixed `PrinterService` duplicate backup DB cleanup

## [1.4.0] - 2026-09-04
- Branding I.M.S, industrial Consolas, light blue | navy, no currency formatting
- `MarqueePanel` scrolling header, `DashboardChartPanel` JFreeChart

## [1.3.0] - 2026-09-04
- Full manufacturing: `ProductionService` BOM + Work Orders, `HmiStatusPanel`, `AuthService` shift_log, `ZReportService`, `BackupService`, `CleanupService` (authorized)
- Operator login, role gate, `USERS`/`CLEANUP` ADMIN-only, `MY PASSWORD`

## [1.2.0] - 2026-09-04
- PDF receipts (OpenPDF navy), system print, `PortablePOS` jpackage exe with bundled JRE 17

## [1.1.0] - 2026-09-04
- Portable SQLite WAL, double-entry ledger, ESC/POS direct, `DatabaseManager` relative `data/pos_erp.db`

## [1.0.0] - 2026-09-04
- Initial spec from `POS_System_Architecture_Design.pdf`

---

## Upgrade Notes
- Keep `data/` when updating version
- Regenerate credentials PDF after user changes
- Check `data/logs/` for audit trails



