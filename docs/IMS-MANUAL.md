# I.M.S Manual (Licensed)

## 1. Install
- Copy `I.M.S — Industrial Manufacturing Suite` to USB/PC, run `IMS.bat` or `IMS\IMS.exe`
- Data in `data/pos_erp.db` (portable, WAL mode)

## 2. License / Access Key (required)
- On first run app shows **HWID** (16 chars, one-way from PC MAC+user+host)
- Send HWID to seller → receive `IMS-XXXX-XXXX-XXXX` (HMAC-SHA256, one-way, cannot reverse)
- Enter key in activation dialog → stored `license_key` in settings
- App locks without valid key. Online check `license_server` (`https://license.ims.local/api/check?hwid=&key=`) returns `{"licensed":true}` if HWID licensed. Offline HMAC verify works without internet.

## 3. Login
- Default admin/admin (change in USERS). Roles ADMIN/STAFF.

## 4. Catalog / Stock
- STOCK IN [F4] + STOCK OUT + ADJUSTMENT all with optional Notes → LEDGER.NOTES
- LEDGER VIEW PROFILE per REF + journal lines

## 5. Cart / PDF
- CHECKOUT posts double-entry, PDF in `data/receipts/`
- NOTES optional checkbox `pdf_include_note`

## 6. Settings / API
- `IMS.exe --api=8080` enables REST. See IMS-API.md.

Seller tool: `LicenseService.generate(hwid)` to issue keys. Keep `SECRET` private.
