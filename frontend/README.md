# I.M.S. Frontend (v1)

Modern web UI built on the existing Java backend — no backend/DB/printer changes.

## Run
1. Start the backend API: `IMS.bat --api` (Javalin on `http://localhost:8080`)
2. Serve this folder statically, e.g.: `python -m http.server 5500` (or any static server)
3. Open `http://localhost:5500`

When the frontend is served from port **5500** (or opened as a file), `app.js` calls the API at
`http://localhost:8080` (CORS is enabled in `ApiServer`). Otherwise it uses same-origin paths.

## What's here (increment 1)
- Shell per `BOOKLET.md` §3: 220px sidebar, 52px topbar, locked light theme tokens (`styles.css`)
- **Home**: KPI cards (products, low-stock, retail stock value, ledger count), canvas chart, recent ledger movements
- **Inventory**: live `GET /api/products`, search + status filter, low-stock pills, delete (`DELETE /api/products/{id}`), new product (`POST /api/products`)
- **Sign-in**: operator badge → `POST /api/auth/login`
- **POS / Checkout**: clickable catalog, cart with quantities, discount/tax, payment method
  (`CASH`/`CARD`/`GCASH`/`ON_ACCOUNT`) → `POST /api/sales/checkout`, shows the receipt number.
  Payload per item: `{product_id, qty, unit_price, cost}` — `cost` = product `avg_cost` (required;
  omitting it zeroes the COGS journal line and the DB CHECK constraint rejects the sale).
  Verified end-to-end against a sandbox copy of the app+DB (receipt issued, stock deducted, journals posted).
- **Inventory actions**: per-row *Stock in* (`POST /api/stock/in` `{product_id, qty, unit_cost, ref?}`)
  and *Adjust* (`POST /api/stock/adjust` `{product_id, qty, notes?}` — qty is a **positive loss amount**;
  negative values are rejected by the loss-journal CHECK constraint). Both verified in sandbox.
- **Reports**: *Generate Z-Report* (`GET /api/reports/z` → PDF in `data/reports/`),
  *Back up now* (`POST /api/backup` → DB copy in `data/backups/`), and the accounting journal
  (`GET /api/journal`).
- **Payroll**: employees (`GET/POST /api/payroll/employees`), run payroll (`POST /api/payroll/run`
  `{employee_id, period, gross, deductions, notes?}` — deductions must be > 0, backend journal rejects 0),
  run history (`GET /api/payroll/runs`).
- **Settings**: store name/header, receipt footer, currency symbol/position, UI font size
  (`GET/POST /api/settings`).
- **Job Costing**: per-product margin table derived from live catalog avg-cost vs retail + stock on hand.
- **Shop-floor boards** (Pattern Staging / Production Bay / Assembly & Fitment): the API has no
  work-order/BOM endpoints, so these run on live stock/ledger data — staging = below-reorder materials
  with Stock-in shortcuts; production = issue/adjust from stock; assembly = QC checklist over recent
  stock-out movements (browser-local sign-off, labeled as such in the UI).

## API surface used
`GET /api/health`, `GET/POST /api/products`, `DELETE /api/products/{id}`, `GET /api/ledger`, `POST /api/auth/login`, `POST /api/sales/checkout`, `POST /api/stock/in`, `POST /api/stock/adjust`, `GET /api/journal`, `GET /api/reports/z`, `POST /api/backup`, `GET/POST /api/payroll/employees`, `GET /api/payroll/runs`, `POST /api/payroll/run`, `GET/POST /api/settings`

## Project structure
```
frontend/
  index.html            app shell (sidebar, topbar, views, dialogs)
  css/styles.css        design tokens (BOOKLET §3) + components
  js/
    api.js              API client, formatting, shared state, toast
    app.js              shell: hash routing, health/offline, login & product dialogs, boot
    catalog.js          inventory (products)
    dashboard.js        KPIs + ledger table
    charts.js           amCharts: value-on-hand bars + throughput trend
    pos.js              POS / checkout cart
    stock.js            stock-in / adjust dialogs
    reports.js          Z-report, backup, journal
    boards.js           staging / production / QC boards + job costing
    payroll.js          employees & payroll runs
    settings.js         store settings + legal viewer
  assets/
    logo.png / logo.ico official I.M.S. logo (sidebar, favicon, shortcut)
    legal/              eula.txt, privacy.txt (served to the in-app Legal viewer)
  vendor/               amCharts 5 (vendored, offline)
```
Views are deep-linkable: `#/dashboard`, `#/inventory`, `#/pos`, `#/payroll`, `#/settings`, …

## Charts
Dashboard chart uses **amCharts 5**, vendored locally in `vendor/` (`amcharts5-index.js` + `amcharts5-xy.js`,
v5.26.0, works offline). Note: unlicensed amCharts shows a small "Created using amCharts 5" watermark;
a license key (`root.setThemes` + `am5core.addLicense("AM5...")`) removes it — commercial use needs a license from amcharts.com.

## QA
`python tests/playwright_audit.py` (from repo root, both servers up) — screenshots to `tests/qa-screenshots/` (git-ignored).
