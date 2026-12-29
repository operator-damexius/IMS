# I.M.S API

Run: `IMS.exe --api=8080` or `java -jar ims-erp-1.0.0.jar --api=8080`

- GET /api/health
- GET /api/products?q=
- POST /api/products
- DELETE /api/products/{id}
- GET /api/ledger
- GET /api/journal
- GET/POST /api/settings
- POST /api/stock/in
- POST /api/stock/adjust
- POST /api/sales/checkout
- POST /api/backup
- GET /api/reports/z
- GET /api/auth/users
- POST /api/auth/login

DB: `data/pos_erp.db` SQLite WAL. Settings table holds `ui_*`, `pdf_*`, `currency_*`.
