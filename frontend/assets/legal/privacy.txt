# I.M.S. — Industrial Manufacturing Suite
## Privacy Policy

**Version 1.0 — effective December 29, 2026**

> I.M.S. is a **local-first** application. Your business data lives on your
> own computer, in a local SQLite database. This policy explains exactly
> what stays on your machine, what (if anything) leaves it, and your
> responsibilities as the data controller for your own records.

**Controller of this policy:** Daimler Sarmiento San Pedro
("operator-damexius"), maintainer of I.M.S.

---

### 1. The short version
- **No cloud. No accounts. No analytics. No trackers. No ads.**
- I.M.S. does not transmit your data to the Licensor or to any third party.
- Everything — products, sales, clients, payroll, receipts — is stored in a
  local SQLite database file (`data/pos_erp.db`) on your own machine.
- The web front-end is served locally (`http://localhost:5500`) by your own
  machine and talks only to the application running beside it
  (`http://localhost:8080`). No internet connection is required or used.

### 2. Data I.M.S. stores locally
Inside the application's `data/` folder on your machine:
- **Database** (`pos_erp.db`): products, stock movements, sales orders,
  clients, invoices, expenses, journal entries, employees, payroll runs,
  users and settings.
- **User accounts**: usernames with **BCrypt-hashed** passwords (passwords
  are never stored in recoverable plaintext by the application).
- **Reports & receipts**: locally generated PDFs/CSVs (`data/reports/`,
  `data/receipts/`).
- **Backups**: timestamped database copies you create (`data/backups/`).
- **Logs**: operational logs (`data/logs/`), retained locally for
  troubleshooting.
- **Browser-local items (web front-end only)**: QC checklist ticks are kept
  in your browser's `localStorage` on this device only; they are not sent
  anywhere.

### 3. Data that leaves your machine
**None by default.** I.M.S. makes no network connections to the Licensor or
to analytics/advertising services. Charting (amCharts 5) and all other
libraries are bundled **locally** in the application — no CDN calls, no
font/trackers requests, no telemetry.

Data leaves your machine only when *you* initiate it, for example:
- printing or exporting receipts/reports you choose to share;
- backing up or copying the database to storage you control;
- emailing/messaging files yourself.

### 4. Printers and devices
When you configure an ESC/POS receipt printer, I.M.S. communicates with that
printer over your local serial/USB connection only. No printer data is sent
to the Licensor.

### 5. Security
- Passwords are hashed with BCrypt before storage.
- The web interface binds to `localhost` on your machine; devices on your
  network cannot reach it unless you deliberately change the configuration.
- **Your responsibilities:** keep your PC and user accounts secure, use
  strong passwords, restrict who can access the machine running I.M.S., and
  **back up `data/pos_erp.db` regularly** (the app's end-of-shift Backup
  button in Reports creates timestamped copies in `data/backups/`).
- The `data/` folder is excluded from the public source repository — your
  business data is never uploaded to GitHub by the application.

### 6. Your rights & responsibilities
You are the controller of the business/personal data you record in I.M.S.
(e.g., client names, employee payroll records). I.M.S. stores it only where
you run it. You are responsible for:
- lawful collection and retention of that data;
- honoring data-subject rights (access, correction, deletion) using the
  application's own records — deleting records or the database file deletes
  the data;
- secure disposal (deleting backups and exports) when data is no longer
  needed.

### 7. Children
I.M.S. is a business tool and is not directed at children.

### 8. Changes to this policy
Material changes will be announced in the repository
(https://github.com/operator-damexius/IMS) with a new version date. Continued
use after a change constitutes acceptance of the updated policy.

### 9. Contact
Questions about privacy or this policy: via the GitHub repository —
https://github.com/operator-damexius/IMS

---

**I.M.S. — Industrial Manufacturing Suite** · Local-first by design: your
data stays on your machine.
