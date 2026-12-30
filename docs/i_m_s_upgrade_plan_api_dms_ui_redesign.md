# I.M.S. (Industrial Manufacturing Suite) — Upgrade & Architecture Plan

This document serves as a technical handoff specification for upgrading **I.M.S.** across three separate targets backed by one shared API:

1. **Shared API (`127.0.0.1:8080`)** — Java/Javalin backend + SQLite + DMS file storage.

2. **Web App (`localhost:5500`)** — Existing lightweight browser client with minimal DMS integration.

3. **Desktop App (`.exe`)** — Standalone native/packaged desktop client with the full redesigned dark-rail UI.

## Phase 1: Shared API & System Updates (Do This First)

### 1. API Layer Selection

* **Framework:** Use an embedded JVM HTTP server such as **Javalin** (runs on Jetty, lightweight, simple JSON routing) to keep existing Java services (`DatabaseManager`, `SalesService`, `StockService`, `ProductionService`, `PdfReceiptService`, `AuthService`) intact.

* **Decoupling:** Keep all SQLite and filesystem access strictly inside the Java API service layer. Both the Web App and the Desktop App must only communicate via HTTP/JSON.

* **Port Standardization:** Align the API port across `IMS.bat --api`, `api.js`, and all UI hints to **`8080`**.

### 2. SQLite Concurrency & Reliability

Enable these pragmas on startup inside `DatabaseManager`:

```
PRAGMA journal_mode = WAL;
PRAGMA foreign_keys = ON;
PRAGMA busy_timeout = 5000;

```

### 3. Codebase Cleanup & Security Hardening

* **Encoding:** Fix UTF-8 / mojibake characters (`â‚±`, `â€”` -> `₱`, `—`) across frontend JS/HTML files.

* **Paths:** Replace hardcoded paths (`E:\portable-pos`, `D:\I.M.S_Portable`) with configurable data-directory properties or environment variables (e.g., `IMS_DATA_DIR`).

* **Secrets:** Strip default credentials, keys, and hardcoded secrets from `CredentialsPdf` and `LicenseService` prior to any public repository push.

### 4. Payroll System Removal (Scope Reduction)

Remove the **Payroll** module completely to keep I.M.S. focused on manufacturing, inventory, sales, and document management:

* **Backend / Java:** Remove `PayrollService` (and any Swing payroll UI panels) along with all `/api/payroll/*` endpoints and related route registrations.

* **Database:** Archive or export any legacy payroll tables before dropping them in a clean migration script. Remove payroll-specific foreign keys or triggers if present.

* **Web App (`localhost:5500`):** Remove the **Payroll** link from the `MONEY` sidebar section, delete `payroll.js` and its route handler from `app.js`, and remove any payroll references from `reports.js` or `dashboard.js`.

* **Desktop App (`.exe`):** Exclude Payroll & HR from the redesigned dark-rail navigation and KPI dashboards.

### 5. API Contract Standardization

* Return a consistent JSON envelope for all endpoints:

```
{
  "data": {},
  "error": null
}

```

* Expose missing fields (e.g., `barcode` on `GET /api/products`).

* Review and relax overly strict SQLite `CHECK` constraints where valid records contain zero values (e.g., zero COGS or zero deductions).

* Add `GET /api/health` for status checks.

* Wire bearer/session token authentication middleware directly to `AuthService`.

## Phase 2: DMS (Document Management System)

### 1. Storage Strategy

* Store raw uploaded binaries on disk under:
  `<dataDir>/dms/YYYY/MM/<uuid>.<ext>`

* **Security rule:** Never trust client-supplied filenames for filesystem paths. Store the original filename only as metadata in SQLite.

### 2. SQLite Schema

```
CREATE TABLE IF NOT EXISTS documents (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    doc_code TEXT UNIQUE NOT NULL,
    title TEXT NOT NULL,
    doc_type TEXT NOT NULL CHECK (doc_type IN ('DRAWING', 'BOM', 'PO', 'RECEIPT', 'Z_REPORT', 'ISO', 'OTHER')),
    entity_type TEXT,           -- e.g., 'WORK_ORDER', 'PRODUCT', 'PURCHASE_ORDER', 'SALE'
    entity_id INTEGER,
    current_version INTEGER NOT NULL DEFAULT 1,
    status TEXT NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'VERIFIED', 'APPROVED', 'ARCHIVED')),
    created_by TEXT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS document_versions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    document_id INTEGER NOT NULL,
    version_num INTEGER NOT NULL,
    original_filename TEXT NOT NULL,
    storage_path TEXT NOT NULL,
    sha256 TEXT NOT NULL,
    mime_type TEXT NOT NULL,
    size_bytes INTEGER NOT NULL,
    uploaded_by TEXT NOT NULL,
    uploaded_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (document_id) REFERENCES documents(id) ON DELETE CASCADE,
    UNIQUE (document_id, version_num)
);

CREATE TABLE IF NOT EXISTS document_audit_log (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    document_id INTEGER NOT NULL,
    action TEXT NOT NULL CHECK (action IN ('UPLOAD', 'NEW_VERSION', 'STATUS_CHANGE', 'DOWNLOAD', 'DELETE')),
    actor TEXT NOT NULL,
    details_json TEXT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (document_id) REFERENCES documents(id) ON DELETE CASCADE
);

```

### 3. Required DMS Endpoints

| Method | Endpoint | Description | 
| ----- | ----- | ----- | 
| `POST` | `/api/dms/documents` | Multipart upload, compute SHA-256, save file, create `documents` + `v1` record | 
| `GET` | `/api/dms/documents` | List/filter by `doc_type`, `entity_type`, `entity_id`, `status`, or search query | 
| `GET` | `/api/dms/documents/{id}` | Retrieve document metadata and version history | 
| `POST` | `/api/dms/documents/{id}/versions` | Upload a new version without overwriting history | 
| `GET` | `/api/dms/documents/{id}/download?version=` | Stream file bytes with role check and log `DOWNLOAD` audit entry | 
| `PATCH` | `/api/dms/documents/{id}/status` | Update approval status and log `STATUS_CHANGE` audit entry | 

## Phase 3: Client UI Tracks (Separated)

### Track A: Web App (`localhost:5500` — Minimal DMS Patch)

Keep the existing light-rail white-and-blue browser layout intact and apply only targeted upgrades:

* **API Config:** Centralize requests in `api.js` pointing to `http://127.0.0.1:8080/api`.

* **Navigation:** Add **Documents (DMS)** under `SHOP FLOOR` right below `Inventory`, and remove **Payroll** from `MONEY`.

* **Inventory (`#/inventory`):** Add a linked document count/badge per SKU row and a compact upload strip for attaching files to products. Keep row actions tidy.

* **Home (`#/dashboard`):** Keep the existing KPI cards and charts; optionally add a compact **Documents / Pending Approval** KPI badge and place the two charts side-by-side on desktop.

* **Fixes:** Ensure UTF-8 encoding (`₱`, `—`) and port `8080` hints are consistent.

### Track B: Desktop App (`.exe` — Full Redesigned Mockup UI)

Build the standalone desktop client as its own UI track matching the redesigned mockup:

* **Visual Shell:** Dark left sidebar rail (excluding Payroll & HR), white-and-blue workspace cards, global `Ctrl+K` search bar, and system/peripheral status bar.

* **Dashboard & Work Orders:** Top KPI row (Active Work Orders, Plant Output/OEE, Inventory Status, DMS Pending Approvals) + Production & Work Order tracking table with inline DMS document badges and progress bars.

* **DMS Workbench:** Dedicated right-hand drag-and-drop **DMS Quick Access & Repository** panel, version history drawer, and approval workflow controls.

* **Local Hardware / Print Flow:** Direct integration with local printers, barcode scanners, and `PdfReceiptService` via the local Java API.

## Phase 4: GitHub Release & `.exe` Packaging

### 1. Repository Hygiene

* Add `.gitignore` entries for:

  * SQLite runtime files (`*.db`, `*.db-wal`, `*.db-shm`)

  * Uploaded DMS binaries (`dms/`, `uploads/`)

  * Local secrets/configs (`.env`, `*.key`, credentials PDFs)

  * Build artifacts (`target/`, `build/`, `dist/`)

* Document API endpoints, setup steps, and environment variables in `README.md`.

### 2. Windows `.exe` Packaging (Track B)

* Bundle the JRE + Java API JAR + Desktop App UI using **`jpackage`** (or Launch4j + Windows WebView2) so the `.exe` launches the local API server on port `8080` and opens the standalone desktop UI in a native window.