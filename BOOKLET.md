# I.M.S. (Industrial Manufacturing Suite)

**TL;DR:** I.M.S. is a standalone Java desktop app that tracks raw material stock, work-order progress, and job costing on a single screen for fabrication, upholstery, and trim shops. It runs locally on Windows using SQLite and a locked FlatLaf Light theme (white, slate, industrial blue), packaged as an `.exe` with Launch4j.

Maintainer: Daimler Sarmiento San Pedro (`operator-damexius`)

## 1. What the app does

* **Material inventory:** Tracks rolls, sheets, fabric, trim, and consumables in meters, kilograms, and units, deducting stock directly against open work orders.
* **Pattern staging:** Links job specifications, cut layouts, and material allocations to each order before cutting starts.
* **Production bay:** Updates active build status by order and operator, logging scrap and rework on the spot.
* **Assembly and fitment:** Records final assembly, quality checks, and customer handover sign-off.
* **Job costing:** Compares estimated material use against actual consumption and labor stages to show real cost per finished order.

## 2. Skills and role matrix

| Area | Skills needed | Primary role |
| :--- | :--- | :--- |
| Material inventory | Unit tracking (m, kg, pcs), material identification, stock-in/out reconciliation, low-stock checks | Inventory manager |
| Pattern staging | Reading job layouts and specs, matching work orders to cut lists | Floor lead or cutter |
| Production bay | Status updates, waste and rework logging, shortage flags | Bay operator |
| Assembly and fitment | Final sign-off, defect logging, release confirmation | Installer or QC lead |
| Job costing | Reconciling actual vs. estimated material use, exporting reports, auditing discrepancies | Admin or manager |
| System maintenance | Java Swing/NetBeans builds, SQLite backups, Launch4j `.exe` packaging, GitHub updates | System admin or developer |

## 3. UI design system (single light theme)

### Color system (60-30-10 and complementary theory)

| Role | Name | Hex | FlatLaf / UI usage |
| :--- | :--- | :--- | :--- |
| Primary surface (60%) | Pure white / Slate 50 | `#FFFFFF` / `#F8FAFC` | Cards, sidebar, table rows, main canvas |
| Hairline border | Slate 200 | `#E2E8F0` | Dividers, table gridlines, input outlines |
| Primary text (30%) | Slate 900 | `#0F172A` | Page titles, KPI numbers, primary cell data |
| Secondary text | Slate 600 | `#475569` | Nav links, table headers, subtitles |
| Muted text | Slate 400 | `#94A3B8` | Breadcrumbs, placeholders, disabled icons |
| Brand primary (10%) | Industrial blue | `#2563EB` | Primary buttons, active nav bar, main chart line |
| Brand hover / tint | Deep blue / Blue 50 | `#1D4ED8` / `#EFF6FF` | Button hover, selected row, active menu fill |
| Complementary accent | Warm amber | `#D97706` / `#FFFBEB` | Low stock, pending staging, rework warnings |
| Semantic OK / error | Emerald / Crimson | `#059669` / `#DC2626` | Completed status, stock shortages, defects |

### Layout architecture (1440x900)

* **Left sidebar (`220px` fixed, `#FFFFFF`):** Top brand block (`I.M.S.` + version), grouped navigation (*Home, Inventory, Pattern Staging, Production Bay, Assembly & Fitment, Job Costing*), bottom utility links (*Reports, Settings*), and active operator badge.
* **Top header bar (`52px`, `#FFFFFF`):** Breadcrumb path on the left; global search (`Ctrl+F`), `+ New Work Order` button, and low-stock bell on the right. No theme toggle.
* **Analytics card (top main area):** White card (`8px` radius) plotting primary metric over time in `#2563EB` (material issued vs. completed orders in meters/units) and scrap/rework in `#D97706`.
* **Data table card (bottom main area):** Status filter dropdown on the left, search and column filters on the right, `38px` rows with `#FFFFFF` / `#F8FAFC` striping, left-aligned text, right-aligned metric numbers (`m`, `kg`, `pcs`), and pagination.

## 4. Shop and repository rules

### Shop-floor rules
* **No silent deductions:** Every meter or unit pulled from stock goes on a work order or waste log.
* **Sequential statuses:** Orders move in one direction: `Allocated -> Staged -> Production -> Assembly/Fitment -> Completed`. No stage skipping.
* **Optional location tags:** Multi-bay or multi-site shops can tag each transaction with a bay or site ID.
* **End-of-shift backup:** Copy the local `.db` or `.sqlite` file at closing time. Never overwrite live shop data with a test build.

### Repository and build rules
* **Keep data out of Git:** Local databases (`*.db`, `*.sqlite`), build outputs (`build/`, `dist/`, `target/`, `out/`), and executables (`*.exe`) stay in `.gitignore`.
* **Respect third-party licenses:** FlatLaf and `sqlite-jdbc` use Apache 2.0. Keep their attribution notices intact under your chosen repo license.
* **UI baseline:** Lock the app to `FlatLightLaf.setup()` using the single white-and-blue token table in Section 3. No hardcoded hex values inside forms; centralize them in `ThemeConfig.java`.
* **Release packaging:** Ship Windows releases as standalone `.exe` files via Launch4j instead of raw `.jar` files.

## 5. Roadmap and UI build plan

* **Phase 1 (Repository and foundation):** Push source code to `github.com/operator-damexius/IMS` with `.gitignore` and `LICENSE`, add build and Launch4j steps to `README.md`, and lock down the SQLite schema across all five modules.
* **Phase 2 (Theme and shell UI):** Set up `FlatLightLaf.setup()` and `ThemeConfig.java`, build the `1440x900` centered `MainFrame` (`BorderLayout` sidebar + top bar + `CardLayout` center), and create reusable styled `JTable` and chart components.
* **Phase 3 (Module wiring and tightening):** Connect views in workflow order (*Inventory -> Pattern Staging -> Production Bay -> Assembly & Fitment -> Job Costing*), finalize waste-percentage math, add optional location filtering, and build one-click database backup.
* **Phase 4 (Deployment and handoff):** Package `IMS.exe` via Launch4j, verify layouts on 1440x900 displays, onboard each role using the skills matrix above, and keep a `CHANGELOG.md` for every release.

## Quick reference

| Item | Detail |
| :--- | :--- |
| Stack | Java Swing, NetBeans, SQLite, FlatLaf Light |
| Color split | 60% white/slate, 30% slate text, 10% blue `#2563EB`, amber `#D97706` alerts |
| Packaging | Standalone Windows `.exe` via Launch4j |
| Display target | 1440x900 (centered, compact layout) |
| Units | Metric (`m`, `kg`, `pcs`) |
| Repository | `github.com/operator-damexius/IMS` |