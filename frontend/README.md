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
- Placeholder screens for Pattern Staging, Production Bay, Assembly & Fitment, Job Costing, Settings — wired in later increments

## API surface used
`GET /api/health`, `GET/POST /api/products`, `DELETE /api/products/{id}`, `GET /api/ledger`, `POST /api/auth/login`, `POST /api/sales/checkout`, `POST /api/stock/in`, `POST /api/stock/adjust`, `GET /api/journal`, `GET /api/reports/z`, `POST /api/backup`
