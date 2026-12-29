# I.M.S — Progress Notes

## UI Polish
- Font size setting `ui_font_size` (10-28) + slider in Settings>Display
- Header cleaned (no icon, no tagline, no title) + collapsible `▼ HEADER`
- DELETE red like REMOVE, all REFRESH 130x30 aligned
- Catalog bottom bar compact 110x28 wrap, right panel usable
- Login professional card 440x360, no version strings

## Architecture
- `UiTheme` + `UiFactory` single source
- Panels: `CatalogPanel`, `CartPanel`, `LedgerPanel`, `JournalPanel`, `ProductionPanel`
- `PosDashboard` orchestrator 1190 lines (from 1338)
- API `ApiServer` Javalin 8080, 13 endpoints

## ERP Core
- Stock IN/OUT/ADJUST with optional free notes → LEDGER.NOTES
- Stock OUT added `STOCK_OUT` movement
- Accounting double-entry verified (1200/1010/2010/4010/5010/5090 + 6010/2015 payroll)
- Payroll `employees` + `payroll_runs` + `PayrollService`
- Pricing `PriceCalculator` markup/margin/VAT

## PDF
- Typesetting `pdf_*` settings + PDF Layout tab + PREVIEW
- Optional note checkbox `pdf_include_note`
- Footer customizable

## Settings
- 7 tabs: General/Display/Currency/Inventory/Hardware/System/PDF Layout
- Collapsible `sectionPanel` ▼/►

## Fixes
- `reorderAlertLabel` null wired via `catalogPanel.getReorderAlertLabel()`
- Dashboard refresh keeps buttons
- Ledger VIEW PROFILE per REF + journal lines
