"""Playwright audit for the I.M.S. web frontend.

Prereqs: API on :8080 (IMS.bat --api) and frontend on :5500, `pip install playwright`.
Run: python tests/playwright_audit.py   (screenshots -> tests/qa-screenshots/)
Read-only: never submits checkout/stock actions against live data.
"""
import json, urllib.request, os, pathlib
from playwright.sync_api import sync_playwright

OUT = str(pathlib.Path(__file__).parent / 'qa-screenshots')
os.makedirs(OUT, exist_ok=True)
errors = []

def api_products():
    req = urllib.request.Request('http://localhost:8080/api/auth/login',
        data=json.dumps({'username': 'operator', 'password': 'op123'}).encode(),
        headers={'Content-Type': 'application/json'}, method='POST')
    with urllib.request.urlopen(req, timeout=10) as r:
        tok = json.loads(r.read())['token']
    req = urllib.request.Request('http://localhost:8080/api/products', headers={'Authorization': 'Bearer ' + tok})
    with urllib.request.urlopen(req, timeout=10) as r:
        return json.loads(r.read())

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    page = browser.new_page(viewport={'width': 1440, 'height': 900})
    page.on('console', lambda m: errors.append(f'[{m.type}] {m.text}') if m.type in ('error', 'warning') else None)
    page.on('pageerror', lambda e: errors.append(f'[pageerror] {e}'))
    page.goto('http://localhost:5500/')
    page.wait_for_load_state('networkidle')
    page.wait_for_timeout(800)
    # API requires a token now: sign in through the UI first
    if page.locator('#operatorName').inner_text() == 'Not signed in':
        if not page.locator('#loginDialog').evaluate('d => d.open'):
            page.click('#operatorBadge')
            page.wait_for_timeout(500)
        page.fill('#loginForm [name="username"]', 'operator')
        page.fill('#loginForm [name="password"]', 'op123')
        page.click('#loginForm [type="submit"]')
        page.wait_for_timeout(1800)
    print('signed in as:', page.locator('#operatorName').inner_text())

    prods = api_products()
    print('API products:', len(prods), [x['name'] for x in prods])
    print('KPI products text:', page.locator('#kpiProducts').inner_text())
    print('KPI low stock text:', page.locator('#kpiLowStock').inner_text())
    print('KPI stock value text:', page.locator('#kpiStockValue').inner_text())
    print('Alert badge:', page.locator('#alertCount').inner_text() if page.locator('#alertCount').is_visible() else '(hidden)')
    print('API state:', page.locator('#apiState').inner_text())
    page.screenshot(path=f'{OUT}/01-dashboard-1440.png', full_page=True)

    # Inventory
    page.click('[data-view="inventory"]')
    page.wait_for_timeout(500)
    rows = page.locator('#productsTable tbody tr').count()
    print('Inventory rows:', rows)
    page.screenshot(path=f'{OUT}/02-inventory-1440.png', full_page=True)
    # search filter
    page.fill('#invSearch', 'zzz-no-match')
    page.wait_for_timeout(300)
    print('After bad search:', page.locator('#invCount').inner_text())
    page.fill('#invSearch', '')
    page.wait_for_timeout(300)
    # open stock-in dialog, then cancel
    page.locator('[data-stockin]').first.click()
    page.wait_for_timeout(400)
    print('Stock dialog open:', page.locator('#stockDialog').evaluate('d => d.open'))
    page.screenshot(path=f'{OUT}/03-stock-dialog.png')
    page.click('#stockCancel')
    page.wait_for_timeout(200)

    # POS: add item, qty inc, check totals (no checkout - live data)
    page.click('[data-view="pos"]')
    page.wait_for_timeout(500)
    page.locator('.product-tile:not([disabled])').first.click()
    page.wait_for_timeout(300)
    page.locator('[data-inc]').first.click()
    page.wait_for_timeout(300)
    print('POS cart subtotal:', page.locator('#cartSubtotal').inner_text(), '| total:', page.locator('#cartTotal').inner_text())
    page.screenshot(path=f'{OUT}/04-pos-1440.png', full_page=True)

    # Reports / journal
    page.click('[data-view="reports"]')
    page.wait_for_timeout(900)
    print('Journal rows:', page.locator('#journalTable tbody tr').count())
    page.screenshot(path=f'{OUT}/05-reports-1440.png', full_page=True)

    # Login dialog open/cancel (sign out first so the badge opens login, not the confirm)
    page.evaluate("() => { localStorage.removeItem('ims-user'); localStorage.removeItem('ims-token'); }")
    page.reload(); page.wait_for_load_state('networkidle'); page.wait_for_timeout(1200)
    page.click('#operatorBadge')
    page.wait_for_timeout(400)
    print('Login dialog open:', page.locator('#loginDialog').evaluate('d => d.open'))
    page.click('#loginCancel')
    page.wait_for_timeout(400)

    # All remaining screens render without errors
    for view, table in [('staging', '#stagingTable'), ('production', '#prodTable'),
                        ('assembly', '#qcTable'), ('jobcosting', '#costTable'),
                        ('payroll', '#employeesTable'), ('settings', '#settingsForm')]:
        page.click(f'[data-view="{view}"]')
        page.wait_for_timeout(700)
        n = page.locator(f'{table} tbody tr').count() if 'Table' in table else 1
        print(f'View {view}: rows={n}')
        page.screenshot(path=f'{OUT}/07-{view}.png', full_page=True)
    # Payroll dialogs open (no submit against live data)
    if page.locator('#btnAddEmployee').is_visible():
        page.click('#btnAddEmployee'); page.wait_for_timeout(300)
        print('Employee dialog open:', page.locator('#employeeDialog').evaluate('d => d.open'))
        page.click('#employeeCancel'); page.wait_for_timeout(200)

    # Mobile viewport
    page.set_viewport_size({'width': 390, 'height': 844})
    page.click('[data-view="dashboard"]')
    page.wait_for_timeout(600)
    page.screenshot(path=f'{OUT}/06-mobile-390.png', full_page=True)
    nav_visible = page.locator('.nav-item').first.is_visible()
    print('Mobile first nav-item visible:', nav_visible)

    browser.close()

print('---CONSOLE/PAGE ERRORS---')
print('\n'.join(errors) if errors else '(none)')
