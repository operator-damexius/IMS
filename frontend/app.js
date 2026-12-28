/* I.M.S. frontend — talks to the existing Javalin API (IMS.bat --api, port 8080).
   Backend, SQLite DB and printers are unchanged; this replaces only the screens. */
'use strict';
const API = (location.port === '5500' || location.protocol === 'file:')
  ? 'http://localhost:8080' : ''; // same-origin when served by the API/backend, else dev fallback

const $ = (s, r = document) => r.querySelector(s);
const titleCase = s => s ? s[0].toUpperCase() + s.slice(1) : s;
const fmtMoney = n => '₱' + Number(n || 0).toLocaleString('en-PH', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const fmtNum = n => Number(n || 0).toLocaleString('en-PH', { maximumFractionDigits: 2 });

let cachedProducts = [];
let cachedLedger = [];
let currentUser = null;

async function api(path, opts = {}) {
  const res = await fetch(API + path, { headers: { 'Content-Type': 'application/json' }, ...opts });
  if (!res.ok) throw new Error((await res.text().catch(() => '')) || res.statusText);
  const text = await res.text();
  return text ? JSON.parse(text) : {};
}

function toast(msg) {
  const el = $('#toast'); el.textContent = msg; el.classList.add('is-show');
  clearTimeout(toast._t); toast._t = setTimeout(() => el.classList.remove('is-show'), 3500);
}

/* ---------- View switching ---------- */
const VIEW_TITLES = {
  dashboard: 'Home', inventory: 'Inventory', staging: 'Pattern Staging',
  production: 'Production Bay', assembly: 'Assembly & Fitment',
  jobcosting: 'Job Costing', pos: 'POS / Checkout', payroll: 'Payroll', reports: 'Reports', settings: 'Settings',
};
function showView(name) {
  document.querySelectorAll('.view').forEach(v => v.classList.toggle('is-visible', v.id === 'view-' + name));
  document.querySelectorAll('.nav-item').forEach(b => {
    const active = b.dataset.view === name;
    b.classList.toggle('is-active', active);
    if (active) b.setAttribute('aria-current', 'page'); else b.removeAttribute('aria-current');
  });
  $('#crumbView').textContent = VIEW_TITLES[name] || name;
  const hint = $('#view-' + name);
  if (false && hint && !hint.dataset.filled) { // all views are real now; kept as a safety net
    hint.dataset.filled = '1';
    hint.innerHTML = `<article class="card"><header class="card-head"><div><h2>${VIEW_TITLES[name]}</h2>
      <p class="card-sub">Next increment — this screen is scaffolded and will be wired to the API next.</p></div></header></article>`;
  }
  if (name === 'inventory') renderProducts();
  if (name === 'dashboard') renderDashboard();
  if (name === 'pos') renderPos();
  if (name === 'reports') loadJournal();
  if (name === 'staging') renderStaging();
  if (name === 'production') renderProduction();
  if (name === 'assembly') renderQc();
  if (name === 'jobcosting') renderJobCosting();
  if (name === 'payroll') loadPayroll();
  if (name === 'settings') loadSettings();
}
$('#mainNav').addEventListener('click', e => {
  const btn = e.target.closest('[data-view]'); if (btn) showView(btn.dataset.view);
});
document.querySelectorAll('[data-goto]').forEach(b => b.addEventListener('click', () => showView(b.dataset.goto)));

/* ---------- Health / operator ---------- */
async function checkHealth() {
  const el = $('#apiState'), banner = $('#offlineBanner');
  try {
    const h = await api('/api/health');
    el.innerHTML = `<span class="dot dot-ok"></span> API: online · v${h.version || ''}`;
    $('#brandVersion').textContent = 'Industrial Manufacturing Suite';
    if (banner) banner.hidden = true;
    return true;
  } catch {
    el.innerHTML = '<span class="dot dot-err"></span> API: offline — run IMS.bat --api';
    if (banner) banner.hidden = false; // recovery path with Retry, not just a dead message
    return false;
  }
}
$('#btnRetryApi')?.addEventListener('click', async e => {
  const btn = e.currentTarget; btn.disabled = true; btn.textContent = 'Retrying…';
  try {
    if (await checkHealth()) {
      await loadProducts(); await loadLedger();
      renderProducts(); renderDashboard(); renderPos();
      toast('Reconnected to the backend.');
    }
  } finally { btn.disabled = false; btn.textContent = 'Retry connection'; }
});

/* Busy state helper: prevent double-submits, communicate waiting */
function setBusy(btn, busy, busyLabel = 'Saving…') {
  if (!btn) return;
  if (busy) { btn.dataset.origLabel = btn.textContent; btn.disabled = true; btn.textContent = busyLabel; }
  else { btn.disabled = false; if (btn.dataset.origLabel) btn.textContent = btn.dataset.origLabel; }
}

/* ---------- Products ---------- */
async function loadProducts() {
  try { cachedProducts = await api('/api/products'); }
  catch { cachedProducts = []; }
  return cachedProducts;
}
function isLow(p) { return Number(p.stock ?? 0) <= Number(p.reorder_level ?? 0); }

function renderProducts() {
  const q = ($('#invSearch').value || '').toLowerCase();
  const status = $('#statusFilter').value;
  const rows = cachedProducts.filter(p =>
    (!q || [p.name, p.sku, p.category].join(' ').toLowerCase().includes(q)) &&
    (!status || (status === 'low' ? isLow(p) : !isLow(p))));
  const tb = $('#productsTable tbody');
  tb.innerHTML = rows.length ? rows.map(p => `
    <tr>
      <td>${escapeHtml(p.sku || '—')}</td><td><strong>${escapeHtml(p.name)}</strong></td>
      <td>${escapeHtml(p.category || '—')}</td>
      <td class="num">${fmtNum(p.stock)}</td><td class="num">${fmtNum(p.reorder_level)}</td>
      <td class="num">${fmtMoney(p.avg_cost)}</td><td class="num">${fmtMoney(p.retail_price)}</td>
      <td><span class="pill ${isLow(p) ? 'pill-low' : 'pill-ok'}">${isLow(p) ? 'Low stock' : 'In stock'}</span></td>
      <td class="num">
        <button class="btn btn-ghost" data-stockin="${escapeHtml(p.id)}" type="button">Stock in</button>
        <button class="btn btn-ghost" data-adjust="${escapeHtml(p.id)}" type="button">Adjust</button>
        <button class="btn-danger-ghost" data-del="${escapeHtml(p.id)}" type="button">Delete</button>
      </td>
    </tr>`).join('')
    : cachedProducts.length
      ? '<tr><td colspan="9" class="empty-cell">No products match your filters.</td></tr>'
      : `<tr><td colspan="9" class="empty-cell">No products yet. <button class="btn btn-primary" type="button" id="emptyAddProduct">+ Add your first product</button></td></tr>`;
  $('#invCount').textContent = `${rows.length} of ${cachedProducts.length} products`;
  updateAlerts();
}
function escapeHtml(s) { return String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c])); }

function updateAlerts() {
  const n = cachedProducts.filter(isLow).length;
  const badge = $('#alertCount'); badge.hidden = n === 0; badge.textContent = n;
  $('#kpiLowStock').textContent = n;
}
$('#invSearch').addEventListener('input', renderProducts);
$('#statusFilter').addEventListener('change', renderProducts);
$('#btnRefreshInv').addEventListener('click', async () => { await loadProducts(); renderProducts(); toast('Inventory refreshed.'); });
$('#productsTable').addEventListener('click', async e => {
  const btn = e.target.closest('[data-del]'); if (!btn) return;
  if (!confirm('Delete this product? This cannot be undone.')) return;
  try { await api('/api/products/' + encodeURIComponent(btn.dataset.del), { method: 'DELETE' }); await loadProducts(); renderProducts(); toast('Product deleted.'); }
  catch (err) { toast('Delete failed: ' + err.message); }
});
$('#globalSearch').addEventListener('input', e => { $('#invSearch').value = e.target.value; if (e.target.value) showView('inventory'); else renderProducts(); });
document.addEventListener('keydown', e => {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); $('#globalSearch').focus(); }
});
$('#btnAlerts').addEventListener('click', () => { showView('inventory'); $('#statusFilter').value = 'low'; renderProducts(); });

/* ---------- Dashboard ---------- */
function renderDashboard() {
  $('#kpiProducts').textContent = cachedProducts.length;
  $('#kpiStockValue').textContent = fmtMoney(cachedProducts.reduce((s, p) => s + Number(p.stock || 0) * Number(p.retail_price || 0), 0));
  $('#kpiLedger').textContent = cachedLedger.length;
  updateAlerts();
  drawChart();
  drawTrendChart();
}

/* amCharts line: daily stock-movement cost throughput from the ledger */
let imsTrendRoot = null;
function drawTrendChart() {
  const el = $('#trendChart'); if (!el || !window.am5 || !window.am5xy) return;
  if (imsTrendRoot) { imsTrendRoot.dispose(); imsTrendRoot = null; }
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const byDay = new Map();
  for (const l of cachedLedger) {
    const raw = l.created_at || '';
    const day = String(raw).slice(0, 10);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(day)) continue;
    const change = Number(l.change ?? l.quantity_change ?? 0);
    const cost = Number(l.unit_cost || 0);
    byDay.set(day, (byDay.get(day) || 0) + Math.abs(change * cost));
  }
  const data = [...byDay.entries()].sort().map(([d, v]) => ({ date: new Date(d + 'T00:00:00').getTime(), value: Math.round(v * 100) / 100 }));

  const root = am5.Root.new(el);
  imsTrendRoot = root;
  const chart = root.container.children.push(am5xy.XYChart.new(root, {
    panX: false, panY: false, wheelX: 'none', wheelY: 'none', layout: root.verticalLayout,
  }));
  const xAxis = chart.xAxes.push(am5xy.DateAxis.new(root, {
    baseInterval: { timeUnit: 'day', count: 1 },
    renderer: am5xy.AxisRendererX.new(root, { minGridDistance: 60 }),
    tooltip: am5.Tooltip.new(root, {}),
  }));
  xAxis.get('renderer').labels.template.setAll({ fill: am5.color(0x64748B), fontSize: 11 });
  xAxis.get('renderer').grid.template.set('strokeOpacity', 0);
  xAxis.set('numberFormat', 'MMM d');

  const yAxis = chart.yAxes.push(am5xy.ValueAxis.new(root, {
    renderer: am5xy.AxisRendererY.new(root, {}),
    numberFormatter: am5.NumberFormatter.new(root, { numberFormat: "'₱'#,###", numericFields: ['value'] }),
  }));
  yAxis.set('min', 0);
  yAxis.get('renderer').grid.template.setAll({ stroke: am5.color(0xE2E8F0), strokeOpacity: 1 });
  yAxis.get('renderer').labels.template.setAll({ fill: am5.color(0x64748B), fontSize: 11 });

  // A line needs >= 2 days; with a single day of data, columns tell the story better.
  const useLine = data.length > 1;
  const tooltip = am5.Tooltip.new(root, { labelText: '[bold {dateX.formatDate("MMM d, yyyy")}]\n₱{valueY} throughput' });
  let series;
  if (useLine) {
    series = chart.series.push(am5xy.LineSeries.new(root, {
      name: 'Daily throughput', xAxis, yAxis, valueYField: 'value', valueXField: 'date', clustered: false,
      stroke: am5.color(0x2563EB), fill: am5.color(0x2563EB), strokeWidth: 2.5, tooltip,
    }));
    // Smooth curve through daily points (SmoothedXYSeries isn't in this build)
    series.setAll({ tensionX: 0.7, tensionY: 0.7 });
    series.strokes.template.setAll({ tooltipText: undefined });
    series.fills.template.setAll({ fillOpacity: 0.08, visible: true });
    series.bullets.push(r => am5.Circle.new(r, { radius: 4, fill: am5.color(0x2563EB), stroke: am5.color(0xFFFFFF), strokeWidth: 2 }));
  } else {
    series = chart.series.push(am5xy.ColumnSeries.new(root, {
      name: 'Daily throughput', xAxis, yAxis, valueYField: 'value', valueXField: 'date', clustered: false, tooltip,
    }));
    series.columns.template.setAll({ width: am5.percent(42), maxWidth: 90, strokeOpacity: 0, cornerRadiusTR: 6, cornerRadiusTL: 6, fill: am5.color(0x2563EB) });
  }

  if (!data.length) {
    chart.children.push(am5.Label.new(root, {
      text: 'No dated stock movements yet — throughput will chart here as you sell and adjust stock.',
      fill: am5.color(0x64748B), fontSize: 13, x: am5.percent(50), centerX: am5.percent(50), y: 20,
    }));
  }
  series.data.setAll(data);
  chart.set('cursor', am5xy.XYCursor.new(root, { behavior: 'none' }));
  if (!reducedMotion) series.appear(700, 80);
  chart.appear(300, 50);
}

/* amCharts 5 (vendored locally in vendor/, works offline — see
   https://live.amcharts.com/ ). Single honest series: retail value on hand
   per product. Amber when at/below reorder level, industrial blue otherwise. */
let imsChartRoot = null;
function drawChart() {
  const el = $('#mainChart'); if (!el || !window.am5 || !window.am5xy) return;
  if (imsChartRoot) { imsChartRoot.dispose(); imsChartRoot = null; }
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const root = am5.Root.new(el);
  imsChartRoot = root;
  root.setThemes([]); // booklet locks the light theme; no amCharts theme override

  const chart = root.container.children.push(am5xy.XYChart.new(root, {
    panX: false, panY: false, wheelX: 'none', wheelY: 'none', layout: root.verticalLayout,
  }));

  const xAxis = chart.xAxes.push(am5xy.CategoryAxis.new(root, {
    categoryField: 'category',
    renderer: am5xy.AxisRendererX.new(root, { minGridDistance: 24, cellStartLocation: 0.2, cellEndLocation: 0.8 }),
    tooltip: am5.Tooltip.new(root, {}),
  }));
  xAxis.get('renderer').labels.template.setAll({ fill: am5.color(0x475569), fontSize: 11 });
  xAxis.get('renderer').grid.template.set('strokeOpacity', 0);

  const yAxis = chart.yAxes.push(am5xy.ValueAxis.new(root, {
    renderer: am5xy.AxisRendererY.new(root, {}),
    numberFormatter: am5.NumberFormatter.new(root, { numberFormat: "'₱'#,###", numericFields: ['value'] }),
  }));
  yAxis.set('min', 0); // never zoom the axis: values must start at zero
  yAxis.get('renderer').grid.template.setAll({ stroke: am5.color(0xE2E8F0), strokeOpacity: 1 });
  yAxis.get('renderer').labels.template.setAll({ fill: am5.color(0x64748B), fontSize: 11 });

  const series = chart.series.push(am5xy.ColumnSeries.new(root, {
    name: 'Retail value on hand', xAxis, yAxis, valueYField: 'value', categoryXField: 'category', clustered: false,
    tooltip: am5.Tooltip.new(root, {
      labelText: '[bold {categoryX}]\nValue: ₱{valueY}\nStock: {stock} × ₱{price}\n{status}',
      paddingTop: 8, paddingBottom: 8, paddingLeft: 12, paddingRight: 12,
    }),
  }));
  series.columns.template.setAll({ width: am5.percent(58), maxWidth: 90, strokeOpacity: 0, cornerRadiusTR: 6, cornerRadiusTL: 6 });
  series.columns.template.adapters.add('fill', (fill, target) =>
    target.dataItem?.dataContext?.low ? am5.color(0xD97706) : am5.color(0x2563EB));
  series.columns.template.adapters.add('stroke', (stroke, target) =>
    target.dataItem?.dataContext?.low ? am5.color(0xD97706) : am5.color(0x2563EB));
  series.set('cursorOverStyle', 'pointer');

  const data = cachedProducts.map(p => ({
    category: p.name || p.sku || '—',
    value: Number(p.stock || 0) * Number(p.retail_price || 0),
    stock: fmtNum(p.stock), price: fmtNum(p.retail_price),
    status: isLow(p) ? `Low stock (reorder at ${fmtNum(p.reorder_level)})` : 'In stock',
    low: isLow(p),
  }));
  xAxis.data.setAll(data);
  series.data.setAll(data);

  if (!data.length) {
    chart.children.push(am5.Label.new(root, {
      text: 'No products yet — add one from Inventory to see value on hand.',
      fill: am5.color(0x64748B), fontSize: 13, x: am5.percent(50), centerX: am5.percent(50), y: 20,
    }));
  }
  chart.set('cursor', am5xy.XYCursor.new(root, {}));
  if (!reducedMotion) series.appear(700, 80);
  chart.appear(300, 50);
}

/* ---------- Ledger ---------- */
async function loadLedger() {
  try { cachedLedger = await api('/api/ledger?limit=20'); } catch { cachedLedger = []; }
  const tb = $('#ledgerTable tbody');
  // GET /api/ledger returns {created_at, sku, product, change, unit_cost, type, ref, notes}
  const nameOf = l => l.product || l.sku || (cachedProducts.find(p => p.id === l.product_id) || {}).name || '—';
  tb.innerHTML = cachedLedger.length ? cachedLedger.map(l => {
    const change = l.change ?? l.quantity_change ?? 0;
    return `
    <tr><td>${escapeHtml(nameOf(l))}</td>
    <td class="num ${Number(change) < 0 ? 'qty-neg' : 'qty-pos'}">${fmtNum(change)}</td>
    <td>${escapeHtml(titleCase(l.type || l.movement_type || '—'))}</td>
    <td>${escapeHtml(String(l.ref || l.reference_id || '—').slice(0, 12))}</td>
    <td>${escapeHtml(l.notes || '—')}</td></tr>`;
  }).join('')
    : '<tr><td colspan="5" class="empty-cell">No ledger movements yet.</td></tr>';
}

/* ---------- Dialogs: login + new product ---------- */
const loginDialog = $('#loginDialog'), productDialog = $('#productDialog');
$('#operatorBadge').addEventListener('click', () => { loginDialog.showModal(); $('#loginError').textContent = ''; });
$('#loginCancel').addEventListener('click', () => loginDialog.close());
$('#loginForm').addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  try {
    const r = await api('/api/auth/login', { method: 'POST', body: JSON.stringify({ username: f.get('username'), password: f.get('password') }) });
    currentUser = r.user || r;
    $('#operatorName').textContent = currentUser.username || 'Signed in';
    $('#operatorAvatar').textContent = (currentUser.username || '?')[0].toUpperCase();
    loginDialog.close(); toast(`Signed in as ${currentUser.username || 'user'}.`);
  } catch (err) { $('#loginError').textContent = 'Sign-in failed: ' + err.message; }
});
$('#btnNewProduct').addEventListener('click', () => { productDialog.showModal(); $('#productError').textContent = ''; });
$('#productCancel').addEventListener('click', () => productDialog.close());
$('#productForm').addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  const body = { name: f.get('name'), sku: f.get('sku') || undefined, category: f.get('category'),
    retail_price: Number(f.get('retail_price') || 0), reorder_level: Number(f.get('reorder_level') || 0) };
  const btn = e.submitter; setBusy(btn, true, 'Saving…');
  try {
    await api('/api/products', { method: 'POST', body: JSON.stringify(body) });
    productDialog.close(); e.target.reset(); await loadProducts(); renderProducts(); renderDashboard(); toast('Product saved.');
  } catch (err) { $('#productError').textContent = 'Could not save: ' + err.message + ' — your entries are kept; check the API is running, then try again.'; }
  finally { setBusy(btn, false); }
});

/* ---------- POS / checkout ----------
   Payload verified against the backend (sandbox): POST /api/sales/checkout
   { items:[{product_id, qty, unit_price, cost}], discount, tax, payment, user_id }
   `cost` must be the product's avg_cost — omitting it makes the COGS journal
   line 0 and the DB CHECK constraint rejects the sale (500). */
const cart = new Map(); // productId -> {product, qty}

function renderPos() {
  const q = ($('#posSearch').value || '').toLowerCase();
  const grid = $('#productGrid');
  const list = cachedProducts.filter(p => !q || [p.name, p.sku, p.category].join(' ').toLowerCase().includes(q));
  grid.innerHTML = list.length ? list.map(p => `
    <button class="product-tile" type="button" data-add="${escapeHtml(p.id)}" ${Number(p.stock || 0) <= 0 ? 'disabled' : ''}>
      <span class="p-name">${escapeHtml(p.name)}</span>
      <span class="p-sku">${escapeHtml(p.sku || '')} · ${escapeHtml(p.category || '')}</span>
      <span class="p-price">${fmtMoney(p.retail_price)}</span>
      <span class="p-stock ${isLow(p) ? 'low' : ''}">${fmtNum(p.stock)} in stock</span>
    </button>`).join('')
    : '<p class="empty-cell">No products available. Check the API is running (IMS.bat --api).</p>';
  renderCart();
}
function cartSubtotal() {
  let s = 0; cart.forEach(it => { s += it.qty * Number(it.product.retail_price || 0); }); return s;
}
function renderCart() {
  const tb = $('#cartTable tbody');
  if (!cart.size) {
    tb.innerHTML = '<tr><td colspan="5" class="empty-cell">Cart is empty — click a product to add it.</td></tr>';
  } else {
    tb.innerHTML = [...cart.values()].map(it => `
      <tr><td><strong>${escapeHtml(it.product.name)}</strong></td>
      <td class="num"><span class="qty-controls">
        <button class="qty-btn" type="button" data-dec="${escapeHtml(it.product.id)}" aria-label="Decrease quantity">−</button>
        ${fmtNum(it.qty)}
        <button class="qty-btn" type="button" data-inc="${escapeHtml(it.product.id)}" aria-label="Increase quantity">+</button>
      </span></td>
      <td class="num">${fmtMoney(it.product.retail_price)}</td>
      <td class="num">${fmtMoney(it.qty * Number(it.product.retail_price || 0))}</td>
      <td class="num"><button class="btn-danger-ghost" type="button" data-rm="${escapeHtml(it.product.id)}">Remove</button></td></tr>`).join('');
  }
  const sub = cartSubtotal();
  const total = Math.max(0, sub - Number($('#posDiscount').value || 0) + Number($('#posTax').value || 0));
  $('#cartSubtotal').textContent = fmtMoney(sub);
  $('#cartTotal').textContent = fmtMoney(total);
  $('#cartMeta').textContent = cart.size ? `${cart.size} line(s) · subtotal ${fmtMoney(sub)}` : 'No items yet';
}
$('#productGrid').addEventListener('click', e => {
  const btn = e.target.closest('[data-add]'); if (!btn) return;
  const product = cachedProducts.find(p => p.id === btn.dataset.add); if (!product) return;
  const line = cart.get(product.id) || { product, qty: 0 };
  line.qty += 1; cart.set(product.id, line); renderCart();
});
$('#cartTable').addEventListener('click', e => {
  const inc = e.target.closest('[data-inc]'), dec = e.target.closest('[data-dec]'), rm = e.target.closest('[data-rm]');
  if (inc) { cart.get(inc.dataset.inc).qty += 1; }
  else if (dec) { const l = cart.get(dec.dataset.dec); l.qty -= 1; if (l.qty <= 0) cart.delete(dec.dataset.dec); }
  else if (rm) { cart.delete(rm.dataset.rm); }
  else return;
  renderCart();
});
['posDiscount', 'posTax'].forEach(id => $('#' + id).addEventListener('input', renderCart));
$('#posSearch').addEventListener('input', renderPos);
$('#btnRefreshPos').addEventListener('click', async () => { await loadProducts(); renderPos(); toast('Catalog refreshed.'); });

$('#btnCheckout').addEventListener('click', async () => {
  $('#posError').textContent = ''; $('#lastReceipt').textContent = '';
  if (!cart.size) { $('#posError').textContent = 'Cart is empty — add a product first.'; return; }
  const body = {
    items: [...cart.values()].map(it => ({
      product_id: it.product.id, qty: it.qty,
      unit_price: Number(it.product.retail_price || 0), cost: Number(it.product.avg_cost || 0),
    })),
    discount: Number($('#posDiscount').value || 0),
    tax: Number($('#posTax').value || 0),
    payment: $('#posPayment').value,
    user_id: (currentUser && currentUser.id) || 'api',
  };
  const btn = $('#btnCheckout'); btn.disabled = true; btn.textContent = 'Processing…';
  try {
    const r = await api('/api/sales/checkout', { method: 'POST', body: JSON.stringify(body) });
    cart.clear(); renderCart();
    $('#lastReceipt').textContent = `✔ Sale complete — receipt ${r.receipt_no} · total ${fmtMoney(r.total)}`;
    toast(`Checkout complete: ${r.receipt_no}`);
    await loadProducts(); await loadLedger(); renderPos();
  } catch (err) {
    $('#posError').textContent = 'Checkout failed: ' + err.message;
  } finally { btn.disabled = false; btn.textContent = 'Checkout'; }
});

/* ---------- Stock in / adjust ----------
   Verified in sandbox:
   POST /api/stock/in     {product_id, qty, unit_cost, ref?}        -> {ok:true}
   POST /api/stock/adjust {product_id, qty (positive LOSS amount), notes?} -> {ok:true}
   (a negative adjust qty is rejected — the loss journal line would go negative) */
const stockDialog = $('#stockDialog');
function openStockDialog(product, mode) {
  $('#stockProductId').value = product.id;
  $('#stockMode').value = mode;
  $('#stockDialogTitle').textContent = mode === 'in' ? 'Stock in' : 'Stock adjustment (loss / shrinkage)';
  $('#stockDialogProduct').textContent = `${product.name} (${product.sku || ''}) — current stock ${fmtNum(product.stock)}`;
  $('#stockQtyLabel').firstChild.textContent = mode === 'in' ? 'Quantity received' : 'Quantity lost / damaged';
  $('#stockCostLabel').style.display = mode === 'in' ? '' : 'none';
  $('#stockRefLabel').firstChild.textContent = mode === 'in' ? 'Reference' : 'Notes';
  $('#stockHint').textContent = mode === 'in'
    ? 'Adds stock and records the purchase cost (defaults to the product’s average cost).'
    : 'Deducts stock as a shrinkage/adjustment loss and posts it to the Shrinkage account.';
  $('#stockError').textContent = '';
  $('#stockQtyError').textContent = '';
  $('#stockForm').querySelector('[name="qty"]').removeAttribute('aria-invalid');
  $('#stockForm').reset();
  $('#stockDialog').querySelector('[name="unit_cost"]').value = product.avg_cost ?? 0;
  stockDialog.showModal();
}
$('#productsTable').addEventListener('click', e => {
  const inBtn = e.target.closest('[data-stockin]'), adjBtn = e.target.closest('[data-adjust]');
  const id = (inBtn || adjBtn)?.dataset.stockin || (inBtn || adjBtn)?.dataset.adjust;
  if (!id) return;
  const product = cachedProducts.find(p => p.id === id);
  if (product) openStockDialog(product, inBtn ? 'in' : 'adjust');
});
$('#stockCancel').addEventListener('click', () => stockDialog.close());
function validateStockQty(showError = true) {
  const input = $('#stockForm').querySelector('[name="qty"]');
  const err = $('#stockQtyError');
  const qty = Number(input.value);
  const ok = Number.isFinite(qty) && qty > 0;
  input.setAttribute('aria-invalid', ok ? 'false' : 'true');
  err.textContent = (ok || !showError) ? '' :
    'Quantity must be greater than 0 — enter how many units were received' +
    ($('#stockMode').value === 'in' ? '.' : ' or lost/damaged.');
  return ok;
}
$('#stockForm').querySelector('[name="qty"]').addEventListener('blur', () => validateStockQty(true));
$('#stockForm').addEventListener('submit', async e => {
  e.preventDefault();
  if (!validateStockQty(true)) { $('#stockForm').querySelector('[name="qty"]').focus(); return; }
  const f = new FormData(e.target);
  const mode = f.get('mode'), pid = f.get('product_id');
  const body = mode === 'in'
    ? { product_id: pid, qty: Number(f.get('qty')), unit_cost: Number(f.get('unit_cost') || 0), ref: f.get('ref') || undefined }
    : { product_id: pid, qty: Number(f.get('qty')), notes: f.get('ref') || undefined };
  const btn = e.submitter; setBusy(btn, true);
  try {
    await api(mode === 'in' ? '/api/stock/in' : '/api/stock/adjust', { method: 'POST', body: JSON.stringify(body) });
    stockDialog.close(); toast(mode === 'in' ? 'Stock received.' : 'Adjustment recorded.');
    await loadProducts(); renderProducts(); await loadLedger(); renderPos();
  } catch (err) {
    $('#stockError').textContent = 'Could not save: ' + err.message + ' — check the API is running, then try again. Your entries are kept.';
  } finally { setBusy(btn, false); }
});

/* ---------- Reports: Z-report, backup, journal ---------- */
async function loadJournal() {
  const tb = $('#journalTable tbody');
  try {
    const rows = await api('/api/journal?limit=30');
    tb.innerHTML = rows.length ? rows.map(j => `
      <tr><td>${escapeHtml(j.posted_at || '—')}</td><td>${escapeHtml(j.ref || '—')}</td><td>${escapeHtml(j.account || '—')}</td>
      <td class="num">${Number(j.debit) ? fmtMoney(j.debit) : ''}</td><td class="num">${Number(j.credit) ? fmtMoney(j.credit) : ''}</td>
      <td>${escapeHtml(j.narration || '—')}</td></tr>`).join('')
      : '<tr><td colspan="6" class="empty-cell">No journal entries yet — they appear when sales, adjustments, or payroll are posted.</td></tr>';
  } catch { tb.innerHTML = '<tr><td colspan="6" class="empty-cell">Could not load journal (is the API running?).</td></tr>'; }
}
$('#btnRefreshJournal').addEventListener('click', loadJournal);
$('#btnZReport').addEventListener('click', async e => {
  const btn = e.currentTarget, out = $('#zReportResult');
  btn.disabled = true; out.textContent = 'Generating…';
  try { const r = await api('/api/reports/z'); out.textContent = '✔ Saved to ' + r.file; toast('Z-Report generated.'); }
  catch (err) { out.textContent = 'Failed: ' + err.message; }
  finally { btn.disabled = false; }
});
$('#btnBackup').addEventListener('click', async e => {
  const btn = e.currentTarget, out = $('#backupResult');
  btn.disabled = true; out.textContent = 'Backing up…';
  try { const r = await api('/api/backup', { method: 'POST', body: '{}' }); out.textContent = '✔ Saved to ' + r.file; toast('Backup complete.'); }
  catch (err) { out.textContent = 'Failed: ' + err.message; }
  finally { btn.disabled = false; }
});

/* ---------- Shop-floor boards (staging / production / QC) ----------
   The API has no work-order/BOM endpoints, so these boards run on live
   stock + ledger data. QC ticks are a browser-local session checklist. */
function renderStaging() {
  const tb = $('#stagingTable tbody');
  const low = cachedProducts.filter(isLow);
  tb.innerHTML = low.length ? low.map(p => `
    <tr><td>${escapeHtml(p.sku || '—')}</td><td><strong>${escapeHtml(p.name)}</strong></td>
    <td>${escapeHtml(p.category || '—')}</td><td class="num">${fmtNum(p.stock)}</td><td class="num">${fmtNum(p.reorder_level)}</td>
    <td><span class="pill pill-low">Needs staging</span></td>
    <td class="num"><button class="btn btn-ghost" type="button" data-stage-in="${escapeHtml(p.id)}">Stock in</button></td></tr>`).join('')
    : '<tr><td colspan="7" class="empty-cell">Nothing to stage — all materials are above reorder level. ✔</td></tr>';
}
$('#stagingTable').addEventListener('click', e => {
  const b = e.target.closest('[data-stage-in]'); if (!b) return;
  const p = cachedProducts.find(x => x.id === b.dataset.stageIn);
  if (p) openStockDialog(p, 'in');
});
$('#btnRefreshStaging').addEventListener('click', async () => { await loadProducts(); renderStaging(); toast('Staging board refreshed.'); });

function renderProduction() {
  const tb = $('#prodTable tbody');
  tb.innerHTML = cachedProducts.length ? cachedProducts.map(p => `
    <tr><td>${escapeHtml(p.sku || '—')}</td><td><strong>${escapeHtml(p.name)}</strong></td>
    <td class="num">${fmtNum(p.stock)}</td><td class="num">${fmtMoney(p.avg_cost)}</td>
    <td><span class="pill ${isLow(p) ? 'pill-low' : 'pill-ok'}">${isLow(p) ? 'Low stock' : 'Available'}</span></td>
    <td class="num"><button class="btn btn-ghost" type="button" data-prod-in="${escapeHtml(p.id)}">Stock in</button>
    <button class="btn btn-ghost" type="button" data-prod-adj="${escapeHtml(p.id)}">Issue / adjust</button></td></tr>`).join('')
    : '<tr><td colspan="6" class="empty-cell">No materials in catalog.</td></tr>';
  $('#prodCount').textContent = `${cachedProducts.length} material(s)`;
}
$('#prodTable').addEventListener('click', e => {
  const inBtn = e.target.closest('[data-prod-in]'), adjBtn = e.target.closest('[data-prod-adj]');
  const id = inBtn?.dataset.prodIn || adjBtn?.dataset.prodAdj; if (!id) return;
  const p = cachedProducts.find(x => x.id === id);
  if (p) openStockDialog(p, inBtn ? 'in' : 'adjust');
});
$('#btnRefreshProd').addEventListener('click', async () => { await loadProducts(); renderProduction(); toast('Production bay refreshed.'); });

function renderQc() {
  const tb = $('#qcTable tbody');
  const outs = cachedLedger.filter(l => String(l.type || l.movement_type || '').startsWith('STOCK_OUT'));
  let checks = {};
  try { checks = JSON.parse(localStorage.getItem('ims-qc') || '{}'); } catch {}
  tb.innerHTML = outs.length ? outs.map((l, i) => {
    const key = String(l.ref || l.reference_id || (l.product || '') + i);
    const change = l.change ?? l.quantity_change ?? 0;
    return `<tr><td><input class="qc-check" type="checkbox" data-qc="${escapeHtml(key)}" ${checks[key] ? 'checked' : ''} aria-label="QC checked for ${escapeHtml(l.product || 'item')}"></td>
    <td>${escapeHtml(l.product || l.sku || '—')}</td><td class="num qty-neg">${fmtNum(change)}</td>
    <td>${escapeHtml(titleCase(l.type || l.movement_type || ''))}</td><td>${escapeHtml(String(l.ref || l.reference_id || '—'))}</td></tr>`;
  }).join('')
    : '<tr><td colspan="5" class="empty-cell">No stock-out movements yet — sales and issues will appear here for QC sign-off.</td></tr>';
}
$('#qcTable').addEventListener('change', e => {
  const cb = e.target.closest('[data-qc]'); if (!cb) return;
  let checks = {};
  try { checks = JSON.parse(localStorage.getItem('ims-qc') || '{}'); } catch {}
  if (cb.checked) checks[cb.dataset.qc] = true; else delete checks[cb.dataset.qc];
  localStorage.setItem('ims-qc', JSON.stringify(checks));
  toast(cb.checked ? 'QC signed off (saved in this browser).' : 'QC sign-off removed.');
});
$('#btnRefreshQc').addEventListener('click', async () => { await loadLedger(); renderQc(); toast('QC board refreshed.'); });

/* ---------- Job costing (derived from catalog cost/price) ---------- */
function renderJobCosting() {
  const tb = $('#costTable tbody');
  let totCost = 0, totRetail = 0;
  tb.innerHTML = cachedProducts.length ? cachedProducts.map(p => {
    const cost = Number(p.avg_cost || 0), price = Number(p.retail_price || 0), onHand = Number(p.stock || 0);
    const margin = price - cost, pct = price > 0 ? (margin / price * 100) : 0;
    totCost += cost * onHand; totRetail += price * onHand;
    return `<tr><td>${escapeHtml(p.sku || '—')}</td><td><strong>${escapeHtml(p.name)}</strong></td>
    <td class="num">${fmtMoney(cost)}</td><td class="num">${fmtMoney(price)}</td>
    <td class="num ${margin < 0 ? 'qty-neg' : 'qty-pos'}">${fmtMoney(margin)}</td>
    <td class="num">${pct.toFixed(1)}%</td><td class="num">${fmtNum(onHand)}</td>
    <td class="num">${fmtMoney(margin * onHand)}</td></tr>`;
  }).join('')
    : '<tr><td colspan="8" class="empty-cell">No products in catalog.</td></tr>';
  $('#costTotals').textContent = cachedProducts.length
    ? `Stock at cost ${fmtMoney(totCost)} · at retail ${fmtMoney(totRetail)} · potential profit ${fmtMoney(totRetail - totCost)}`
    : '—';
}
$('#btnRefreshCost').addEventListener('click', async () => { await loadProducts(); renderJobCosting(); toast('Job costing refreshed.'); });

/* ---------- Payroll ----------
   Verified in sandbox:
   POST /api/payroll/employees {name, role?, base_salary} -> {id}
   GET  /api/payroll/employees -> [{id,name,role,base_salary}]
   POST /api/payroll/run {employee_id, period, gross, deductions, notes?} -> {id}
   GET  /api/payroll/runs -> [{employee,period,gross,deductions,net,notes}]
   deductions=0 is rejected by the backend (journal CHECK) — UI validates > 0. */
let cachedEmployees = [];
async function loadPayroll() {
  try { cachedEmployees = await api('/api/payroll/employees'); } catch { cachedEmployees = []; }
  const tb = $('#employeesTable tbody');
  tb.innerHTML = cachedEmployees.length ? cachedEmployees.map(emp => `
    <tr><td><strong>${escapeHtml(emp.name)}</strong></td><td>${escapeHtml(emp.role || '—')}</td>
    <td class="num">${fmtMoney(emp.base_salary)}</td>
    <td class="num"><button class="btn btn-primary" type="button" data-run-payroll="${escapeHtml(emp.id)}">Run payroll</button></td></tr>`).join('')
    : '<tr><td colspan="4" class="empty-cell">No employees yet — add your first employee.</td></tr>';
  try {
    const runs = await api('/api/payroll/runs?limit=30');
    $('#runsTable tbody').innerHTML = runs.length ? runs.map(r => `
      <tr><td>${escapeHtml(r.employee || '—')}</td><td>${escapeHtml(r.period || '—')}</td>
      <td class="num">${fmtMoney(r.gross)}</td><td class="num">${fmtMoney(r.deductions)}</td>
      <td class="num">${fmtMoney(r.net)}</td><td>${escapeHtml(r.notes || '—')}</td></tr>`).join('')
      : '<tr><td colspan="6" class="empty-cell">No payroll runs yet.</td></tr>';
  } catch { $('#runsTable tbody').innerHTML = '<tr><td colspan="6" class="empty-cell">Could not load runs.</td></tr>'; }
}
$('#btnRefreshPayroll').addEventListener('click', loadPayroll);
const employeeDialog = $('#employeeDialog'), payrollDialog = $('#payrollDialog');
$('#btnAddEmployee').addEventListener('click', () => { employeeDialog.showModal(); $('#employeeError').textContent = ''; });
$('#employeeCancel').addEventListener('click', () => employeeDialog.close());
$('#employeeForm').addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  const btn = e.submitter; setBusy(btn, true, 'Adding…');
  try {
    await api('/api/payroll/employees', { method: 'POST', body: JSON.stringify({ name: f.get('name'), role: f.get('role') || 'STAFF', base_salary: Number(f.get('base_salary') || 0) }) });
    employeeDialog.close(); e.target.reset(); await loadPayroll(); toast('Employee added.');
  } catch (err) { $('#employeeError').textContent = 'Could not add: ' + err.message + ' — your entries are kept, then try again.'; }
  finally { setBusy(btn, false); }
});
$('#employeesTable').addEventListener('click', e => {
  const b = e.target.closest('[data-run-payroll]'); if (!b) return;
  const emp = cachedEmployees.find(x => x.id === b.dataset.runPayroll); if (!emp) return;
  $('#payrollEmployeeId').value = emp.id;
  $('#payrollEmployeeName').textContent = `${emp.name} · base salary ${fmtMoney(emp.base_salary)}`;
  $('#payrollForm').querySelector('[name="gross"]').value = emp.base_salary ?? 0;
  $('#payrollForm').querySelector('[name="period"]').value = new Date().toISOString().slice(0, 7);
  $('#payrollError').textContent = '';
  payrollDialog.showModal();
});
$('#payrollCancel').addEventListener('click', () => payrollDialog.close());
$('#payrollForm').addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  const deductions = Number(f.get('deductions') || 0);
  if (!(deductions > 0)) { $('#payrollError').textContent = 'Deductions must be greater than 0 (the backend journal rejects a zero deductions line). Enter the statutory deductions for this period.'; return; }
  const btn = e.submitter; setBusy(btn, true, 'Posting…');
  try {
    await api('/api/payroll/run', { method: 'POST', body: JSON.stringify({ employee_id: f.get('employee_id'), period: f.get('period'), gross: Number(f.get('gross') || 0), deductions, notes: f.get('notes') || undefined }) });
    payrollDialog.close(); await loadPayroll(); toast('Payroll posted.');
  } catch (err) { $('#payrollError').textContent = 'Could not post: ' + err.message + ' — nothing was saved; check the details and try again.'; }
  finally { setBusy(btn, false); }
});

/* ---------- Settings ----------
   GET /api/settings -> {store_name, store_header, receipt_footer, currency_symbol, currency_position, ui_font_size}
   POST /api/settings {key: value, ...} -> {saved:true} */
function setSettingsDirty(dirty) {
  const btn = $('#btnSaveSettings');
  if (btn) btn.disabled = !dirty;
  const hint = $('#settingsDirtyHint');
  if (hint) hint.textContent = dirty ? 'Unsaved changes — click Save settings.' : 'No changes yet.';
}
async function loadSettings() {
  try {
    const s = await api('/api/settings');
    const form = $('#settingsForm');
    for (const [k, v] of Object.entries(s)) {
      const field = form.elements[k]; if (field) field.value = v ?? '';
    }
    setSettingsDirty(false);
  } catch { toast('Could not load settings — check the API is running, then click Reload.'); }
}
$('#settingsForm').addEventListener('input', () => setSettingsDirty(true));
$('#btnRefreshSettings').addEventListener('click', loadSettings);
$('#settingsForm').addEventListener('submit', async e => {
  e.preventDefault();
  const body = {};
  new FormData(e.target).forEach((v, k) => { body[k] = v; });
  const btn = e.submitter; setBusy(btn, true, 'Saving…');
  try {
    await api('/api/settings', { method: 'POST', body: JSON.stringify(body) });
    $('#settingsError').textContent = '';
    setSettingsDirty(false);
    const hint = $('#settingsDirtyHint'); if (hint) hint.textContent = 'All changes saved.';
    toast('Settings saved.');
  } catch (err) {
    $('#settingsError').textContent = 'Could not save ' + err.message + ' — your edits are kept; check the API, then try again.';
    setBusy(btn, false);
  }
});

/* ---------- Legal viewer (EULA / Privacy) ---------- */
const legalDialog = $('#legalDialog');
document.querySelectorAll('[data-legal]').forEach(btn => btn.addEventListener('click', async () => {
  const kind = btn.dataset.legal;
  $('#legalTitle').textContent = kind === 'eula' ? 'End-User License Agreement (EULA)' : 'Privacy Policy';
  $('#legalText').textContent = 'Loading…';
  legalDialog.showModal();
  try {
    const res = await fetch('legal/' + kind + '.txt');
    if (!res.ok) throw new Error('HTTP ' + res.status);
    $('#legalText').textContent = await res.text();
  } catch (err) { $('#legalText').textContent = 'Could not load this document (' + err.message + '). It is also included with the app as EULA.md / PRIVACY.md.'; }
}));
$('#legalClose').addEventListener('click', () => legalDialog.close());

/* ---------- Boot ---------- */
function skeletonRows(cols, n = 3) {
  return Array.from({ length: n }, () => `<tr>${'<td><span class="skel"></span></td>'.repeat(cols)}</tr>`).join('');
}
document.addEventListener('click', e => {
  if (e.target.closest('#emptyAddProduct')) $('#btnNewProduct').click();
});
(async function init() {
  // Show layout-shaped skeletons immediately (never a blank screen)
  $('#productsTable tbody').innerHTML = skeletonRows(9);
  $('#ledgerTable tbody').innerHTML = skeletonRows(5);
  const online = await checkHealth();
  if (online) { await loadProducts(); await loadLedger(); }
  renderProducts(); renderDashboard();
  window.addEventListener('resize', drawChart);
})();
