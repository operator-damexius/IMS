# DAMEX POS | MANUFACTURING TERMINAL - OPERATOR GUIDEBOOK
**Version 1.7.0 | Analytics Full-Scale | 2026-09-05**
**Industrial HMI | Consolas | Light Blue | Navy | ASCII | No Currency | Portable**

---

## 1. OVERVIEW
DAMEX POS is a portable Point of Sale + Mini-ERP manufacturing terminal. Zero-install (bundled JRE 17), SQLite WAL, double-entry ledger, ESC/POS direct, PDF receipts, and OEE dashboard. Runs from `DAMEX_POS_Portable\` on any Windows PC via USB.

**Key Features:**
- Product catalog + stock ledger (append-only) + reorder alerts
- Sales with journal (1200 Inventory, 1010 Cash, 4010 Revenue, 5010 COGS, 5090 Shrinkage)
- Production BOM + Work Orders (WO)
- Dashboard: 8 KPIs + 2 charts + OEE
- Hardware: barcode scanner, scale (KG), ESC/POS printer + cash drawer (CASH only)
- Audit: AppLogger + KeyLogger + shift_log

---

## 2. INSTALLATION - PORTABLE (NO INSTALL)
```
E:\DAMEX_POS_Portable\
  DAMEXPOS\DAMEXPOS.exe   - Main app (bundled runtime)
  DAMEXPOS.bat            - One-click launcher
  data\pos_erp.db         - Database (WAL)
  data\receipts\*.pdf     - Receipts
  data\reports\*.pdf/.csv - Z-Reports + exports
  data\backups\*.db       - Backups
  data\logs\*.log         - app.log, error.log, warning.log, keylog-YYYY-MM-DD.log
  docs\                   - This guide + credentials + architecture
```
**To Run:**
1. Copy entire `DAMEX_POS_Portable` folder to USB or `E:\`
2. Double-click `DAMEXPOS.bat` or `DAMEXPOS\DAMEXPOS.exe` (no Java install needed)
3. Alternative: `java -jar target\portable-pos-erp-1.7.0.jar` (requires JDK 17)

**Portable Rule:** Keep `data\` with `DAMEXPOS\`. `DatabaseManager.resolveDataDir()` auto-finds `data\` relative to exe for `target\` and `DAMEXPOS\app\`.

---

## 3. LOGIN - SECURE TERMINAL
- **Screen:** Username + Password (masked, no hints)
- **Credentials (default):**
  - `admin / admin123` [ADMIN] - Full access (Settings, Users, Cleanup, Logs)
  - `operator / op123` [OPERATOR] - POS ops only
- **Flow:** Enter username -> TAB -> password -> ENTER or OK. Fail shows "Invalid credentials" and retries. Success logs to `shift_log` + `app.log`.
- **Admin 2FA:** Removed (was 123456). Now direct. To re-enable, set `session_timeout_min` in Settings.
- **Change Password:** Header `MY PASSWORD` -> enter current -> new + confirm (min 4 chars, BCrypt hashed).

---

## 4. MAIN UI LAYOUT - MANUFACTURING HMI
```
[HEADER Navy #0A2647]
  LEFT: DAMEX POS | MANUFACTURING TERMINAL  MFG TERMINAL | F2 ADD F4 IN F12 OUT ESC CLR
  RIGHT: [USER: admin [ADMIN]]  pos_erp.db | WAL  [ANALYTICS] [Z-REPORT] [BACKUP] [EXPORT CSV] [SETTINGS] [USERS] [CLEANUP] [MY PASSWORD] [LOGS]
[HMI STATUS PANEL - Steel #0F192D]
  RUN [green]  STOP [red]  FAULT [amber]  MODE: IDLE  CYCLES: 0  |  [START] [STOP] [RESET] [FAULT TEST]
[MARQUEE - Scrolling Green on Dark]
  *** DAMEX POS | PRODUCTS: N | TODAY ORDERS: N | OPEN WO: N | LOW STOCK: ... | SHIFT READY | WAL MODE | F2 ADD ...
[SPLIT]
  LEFT:  PRODUCT CATALOG (680px)
  RIGHT: TABS: CART | LEDGER | JOURNAL | PRODUCTION | DASHBOARD | ANALYTICS
[FOOTER Navy]
  DAMEX POS | MANUFACTURING TERMINAL v1.7.0 | data/pos_erp.db | USER: admin  LOGS: data/logs/
```

---

## 5. PRODUCT CATALOG - LEFT PANEL
**Header:** `PRODUCT CATALOG | products | stock_ledger | reorder_level`
**Search:** `SEARCH:` field (Consolas 11, white, blue border) - live filter SKU/BARCODE/NAME/CATEGORY (case-insensitive). Scanner: scan barcode -> ENTER -> if single match auto-adds to cart.
**Hardware Row:** `BARCODE SCAN` (yellow) [14 chars] + `SCAN -> CART` button + `SCALE KG` [5 chars default 1.0] + `READ SCALE` + hint `USE WEIGHT FOR QTY`
**Table:** `SKU | NAME | PRICE | AVG COST | STOCK | CATEGORY` (ID + REORDER hidden). Row 24px, alternating white / #F8FBFF, low stock (STOCK <= REORDER) = `WARN_BG #FFE6E6` red text. Double-click row -> add 1 to cart.
**Buttons:**
- `+ ADD [F2]` - Dialog: NAME *, SKU *, BARCODE *, RETAIL PRICE *, AVG COST, CATEGORY, REORDER LEVEL (all Consolas, validation >=0)
- `STOCK IN [F4]` - Select product -> QTY * + UNIT COST * -> posts `STOCK_IN_PO` + weighted avg_cost + journal Debit 1200 / Credit 2010 (logged)
- `ADJUSTMENT` - QTY LOSS * + NOTES -> `ADJUSTMENT_LOSS` + journal 5090/1200
- `DELETE` - Keeps ledger history, fails if has sales
- `REFRESH` - Reloads, shows `[LOW] N` red badge if any stock <= reorder (also sets HMI FAULT if >3)
**Stock Label:** `STOCK: 12 (REORDER 10)` light-blue pill.

---

## 6. CART & CHECKOUT - RIGHT TAB CART
**Header:** `CART & CHECKOUT [F12] | sales_orders | journal | PDF + ESC/POS`
**Table:** `PRODUCT | QTY (editable) | UNIT PRICE | SUBTOTAL` (22px). Edit QTY inline -> validates stock, updates subtotal `%.2f` (no $).
**Top Actions:** `ADD SELECTED -> CART` (uses SCALE KG value), `QTY...` (prompt), `REMOVE`, `CLEAR [ESC]`
**Totals Bar (Light Blue):** `DISCOUNT` [6 chars 0.0] `TAX` [6 chars 0.0] + `TOTAL  0.00 | Sub 0.00` (white pill, navy border, Consolas Bold 14)
**Notes:** `NOTES -> PDF:` + template combo (Custom, Thank you..., Warranty..., No returns..., VAT Included) -> 2-line `JTextArea` (white, blue border)
**Profit:** `COGS 0.00 | Profit 0.00 | 0.0% margin` (navy light, 10pt)
**Bottom:** `PAYMENT` [CASH/CARD/TRANSFER] `PRINTER` [VIRTUAL_PRINTER_PORT or COMx] `RESCAN` `CHECKOUT [F12]` (green SUCCESS) `PDF PREVIEW`
**Checkout Flow:**
1. Set DISCOUNT/TAX (plain numbers, no $, discount capped to subtotal+tax)
2. Select PAYMENT (CASH kicks drawer `ESC p 0 0x19 0xFA`, others not)
3. Click `CHECKOUT [F12]` -> withProgress `CHECKOUT` -> `SalesService.checkout()` atomic: `sales_orders` + `sales_order_items` + `stock_ledger STOCK_OUT_SALE` + balanced journal `1010+5010 -> 4010+1200`
4. Prints ESC/POS detailed bytes `ESC @ / ESC a 1 / ESC ! 0x30` + cuts `GS V` via `PrinterService.printDetailedToPort()`
5. Generates PDF `data/receipts/{receiptNo}.pdf` navy header `DAMEX POS | MINI-ERP | OFFICIAL RECEIPT` (light-blue navy, Helvetica 18, totals light-blue box, notes card) -> dialog `Checkout OK | Receipt: REC-... | PAYMENT | ESC/POS -> PORT | PDF: path` -> `Open PDF?` -> `Also send PDF to system printer?` -> clears cart, reloads catalog/ledger/journal, HMI `RUN`, logs `shift_log` + `AppLogger`
**Preview:** `PDF PREVIEW` generates `PREVIEW-{millis}.pdf` without posting ledger.

---

## 7. LEDGER & JOURNAL TABS
**LEDGER (APPEND-ONLY):** `STOCK LEDGER | stock_ledger | movement_type | audit trail` Table `DATE | SKU | PRODUCT | CHANGE | UNIT COST | TYPE | REF | NOTES` (21px, Consolas 10). `REFRESH [F9]` / `EXPORT CSV`. Shows `STOCK_IN_PO`, `STOCK_OUT_SALE`, `ADJUSTMENT_LOSS`.
**JOURNAL (DOUBLE-ENTRY):** `JOURNAL | journal_entries | journal_lines | balanced` Table `DATE | REF | NARRATION | ACCOUNT | DEBIT | CREDIT` (300 rows). Bottom `JTextArea` shows `TODAY - Lines: N | Debit 0.00 | Credit 0.00 | Balanced: YES/NO | 1200<->1010/2010 ...`. `REFRESH`.

---

## 8. PRODUCTION BATCH - TAB PRODUCTION
**Header:** `PRODUCTION BATCH | bom | work_orders | MANUFACTURING` Split vertical: top `WO NO | PRODUCT | QTY | STATUS | DATE` (100 rows), bottom `BOM ID | PRODUCT | COMPONENT | QTY`.
**Buttons:**
- `CREATE WO` -> select catalog product -> QTY * -> `ProductionService.createWorkOrder()` `WO-{millis}` status `OPEN`, logged, HMI `RUN`
- `ADD BOM` -> select finished product -> prompt `Component SKU` (must exist) + `Qty per unit` -> `ProductionService.addBom()`
- `COMPLETE WO` -> select WO (must be OPEN) -> `ProductionService.completeWorkOrder()` consumes components (per BOM x qty) via `ADJUSTMENT_LOSS`, produces finished good via `STOCK_IN_PO`, updates `work_orders` to `COMPLETED`, logs `WO_COMPLETE`, HMI `RUN`
- `REFRESH` -> reloads both tables
**Flow:** Define BOM first (finished -> components), then CREATE WO, then COMPLETE WO to move stock.

---

## 9. DASHBOARD & ANALYTICS - TABS DASHBOARD + ANALYTICS
**DASHBOARD:** `DASHBOARD | OEE & CHARTS | OEE = Availability x Performance x Quality` Top `DashboardChartPanel` (Grid 1x2, 8px): `DAILY SALES (7d)` bar (DATE vs TOTAL) + `TOP STOCK` bar (PRODUCT vs QTY) (JFreeChart, white bg, light-blue plot `240,247,255`, grid `184,212,240`, Consolas 8-9). Bottom `OEE Panel` 3-4 boxes: `OEE 85.0%` (green if >= target else red), `CYCLES N`, `MODE RUN/STOP/FAULT`, `TARGET 85%` (from `settings oee_target`). `OEE = Availability (completed WO / total WO) * Performance (salesToday*5 capped 100) * Quality (non-ADJUSTMENT ledger / total) /10000`. `REFRESH CHARTS` rebuilds.
**ANALYTICS (1.7.0):** `ANALYTICS` tab (new) `JTabbedPane ANALYTICS` — KPI row 8 boxes (Revenue, COGS, Profit, Margin, Inventory Val, Orders, Low Stock, Open WO) + 2 charts sales/profit + top products table. Header `ANALYTICS` button now switches to tab (was dialog). Logged `Switched to ANALYTICS tab`.

---

## 10. HEADER ACTIONS - TOP RIGHT
- `ANALYTICS` -> switches to ANALYTICS tab + logs
- `Z-REPORT` -> `ZReportService.generateZReport()` PDF `data/reports/ZReport-YYYYMMDD-HHmmss.pdf` (navy header, sales totals via `SalesService.dailyProfit()`, payment breakdown, inventory valuation, journal balanced) -> dialog `Open now?`
- `BACKUP` -> `BackupService.backupDb()` WAL checkpoint + copy `pos_erp.db` (+ -wal/-shm) to `data/backups/pos_erp-*.db` + log
- `EXPORT CSV` -> `BackupService.exportProductsCsv()` + `exportLedgerCsv()` to `data/reports/products-*.csv` / `ledger-*.csv` -> `Open reports folder?`
- `SETTINGS` (ADMIN only) -> 5 tabs dialog (General/Receipt/Operations/Hardware/System) 16 keys: `store_name`, `store_header`, `receipt_footer`, `machine_name`, `oee_target`, `tax_rate`, `default_discount`, `printer_baud`, `scale_baud`, `cash_drawer_enabled`, `session_timeout_min` etc. Saves to `settings` table, updates `notesArea`.
- `USERS` (ADMIN red) -> `showUserManagement()` dialog 780x460 table `USERNAME | ROLE` (ID hidden) + `ADD USER` (username/password/role), `EDIT USERNAME/ROLE`, `RESET PASSWORD`, `DELETE USER` (cannot delete self), all `shift_log` + `AppLogger`
- `CLEANUP` (ADMIN dark red) -> `showCleanupDialog()` checkboxes Ledger/Journal/Sales/Production + `Keep Products` toggle, presets `FULL CLEANUP (KEEP PRODUCTS)` / `NEW STARTUP (DELETE PRODUCTS)`, requires ADMIN password + type `CONFIRM` + final YES/NO, `CleanupService.fullCleanup()` with `PRAGMA foreign_keys=OFF` + `VACUUM`, `avg_cost` reset, logged.
- `LOGS` (ADMIN green) -> `showLogsViewer()` tabbed `app.log`, `error.log`, `warning.log`, `keylog-YYYY-MM-DD.log` from `data/logs/` + `OPEN LOGS FOLDER`
- `MY PASSWORD` -> current + new + confirm, `verifyPassword()` then `updatePassword()` (BCrypt), `>=4` chars.

---

## 11. FOOTER & VERSION
- Left: `DAMEX POS | MANUFACTURING TERMINAL v1.7.0 | data/pos_erp.db | USER: admin`
- Right: `LOGS: data/logs/ | KEYS: data/logs/keylog-*.log`
- Version from `VERSION.md` (`1.7.0 | 2026-09-05`) or `version.properties` or `settings app_version`, shown in title `DAMEX POS - MANUFACTURING TERMINAL | E:\portable-pos | USER: ... [ROLE]`

---

## 12. KEYBOARD SHORTCUTS - MANUFACTURING HMI
| Key | Action |
|-----|--------|
| F2 | ADD PRODUCT dialog |
| F4 | STOCK IN PO dialog |
| F9 | Refresh LEDGER |
| F12 | CHECKOUT (with progress) |
| ESC | CLEAR CART |
| ENTER (in SEARCH) | If single product match -> add 1 to cart |
| Double-click (catalog) | Add 1 to cart |
| BARCODE SCAN field + ENTER | Exact `barcode=?` -> add `SCALE KG` qty |

---

## 13. HARDWARE WIRING - PORTABLE
- **Printer:** `jSerialComm 2.10.4` 9600 baud, `portComboBox` lists `COMx` or `VIRTUAL_PRINTER_PORT` (logs `[VIRTUAL PRINT]`). `PrinterService.printDetailedToPort()` only kicks drawer `ESC p` if `PAYMENT=CASH`.
- **Scale:** `SCALE KG` field `READ SCALE` tries serial 9600 `TIMEOUT_READ_BLOCKING 300` read 32 bytes, parse `[^0-9.]`, else simulated `0.5-5.0`. Weight used as QTY in `ADD SELECTED -> CART`.
- **Scanner:** Keyboard-wedge, yellow `BARCODE SCAN` field, `SCAN -> CART` button.

---

## 14. SECURITY & LOGS - AUDIT
- Passwords BCrypt `BCrypt.hashpw(..., gensalt(10))` + plain migration, `AuthService` enforces `>=4` (1.6.0: `validatePasswordStrength 8+ letter+digit`)
- Session timeout `session_timeout_min` (15m default) via `AWTEventListener` + `Timer` 60s -> auto-logout to login, logged `Auto-logout idle`
- Logs: `data/logs/app.log` (all INFO), `error.log` (ERROR+stack), `warning.log` (WARN), `keylog-YYYY-MM-DD.log` (`TS | USER | KEY | CODE`) — `KeyLogger` via `KeyboardFocusManager` dispatcher, skips `JPasswordField` chars, ADMIN-only viewer, `rotateIfNeeded()` zips `>7d` on startup (`Main.java:1`).

---

## 15. TROUBLESHOOTING
- **Header overlap:** Fixed 1.5.1: title 17->15, subtitle shortened, user label `username [ROLE]`, DB label filename only + tooltip, gaps 10->8, button pads 3,9.
- **Duplicate DB:** Fixed `resolveDataDir()` 3-level walk for `app` + `portable-pos` probe -> single `data\pos_erp.db`.
- **Null error:** Global `Thread.setDefaultUncaughtExceptionHandler` shows dialog with stacktrace, `Main.java` logs `Resolving data dir`.
- **Low stock fault:** `>3` low triggers `HMI FAULT` + `AppLogger.warn INVENTORY`.
- **Journal not balanced:** Check `journalLinesArea` `Balanced: NO` -> check `CleanupService` left orphan lines.

---

## 16. MAINTENANCE
- **Daily:** Z-Report, Backup, check `LOGS` for `WARN/ERROR`
- **Weekly:** `EXPORT CSV`, verify `keylog` daily rotation, `CLEANUP` if needed (keeps products)
- **Update:** Keep `data\` , replace `DAMEXPOS\app\portable-pos-erp-*.jar` + `jpackage` rebuild, keep `VERSION.md`

---

**END OF GUIDEBOOK** | Generated 2026-09-05 | DAMEX POS v1.7.0 | E:\DAMEX_POS_Portable\docs\DAMEX_POS_GUIDEBOOK.md
