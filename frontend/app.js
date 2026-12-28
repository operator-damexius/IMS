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
  jobcosting: 'Job Costing', pos: 'POS / Checkout', reports: 'Reports', settings: 'Settings',
};
function showView(name) {
  document.querySelectorAll('.view').forEach(v => v.classList.toggle('is-visible', v.id === 'view-' + name));
  document.querySelectorAll('.nav-item').forEach(b => b.classList.toggle('is-active', b.dataset.view === name));
  $('#crumbView').textContent = VIEW_TITLES[name] || name;
  const hint = $('#view-' + name);
  if (hint && !hint.dataset.filled && ['staging','production','assembly','jobcosting','pos','reports','settings'].includes(name)) {
    hint.dataset.filled = '1';
    hint.innerHTML = `<article class="card"><header class="card-head"><div><h2>${VIEW_TITLES[name]}</h2>
      <p class="card-sub">Next increment — this screen is scaffolded and will be wired to the API next.</p></div></header></article>`;
  }
  if (name === 'inventory') renderProducts();
  if (name === 'dashboard') renderDashboard();
}
$('#mainNav').addEventListener('click', e => {
  const btn = e.target.closest('[data-view]'); if (btn) showView(btn.dataset.view);
});
document.querySelectorAll('[data-goto]').forEach(b => b.addEventListener('click', () => showView(b.dataset.goto)));

/* ---------- Health / operator ---------- */
async function checkHealth() {
  const el = $('#apiState');
  try {
    const h = await api('/api/health');
    el.innerHTML = `<span class="dot dot-ok"></span> API: online · v${h.version || ''}`;
    $('#brandVersion').textContent = 'Industrial Manufacturing Suite';
    return true;
  } catch {
    el.innerHTML = '<span class="dot dot-err"></span> API: offline — run IMS.bat --api';
    return false;
  }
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
      <td class="num"><button class="btn-danger-ghost" data-del="${escapeHtml(p.id)}" type="button">Delete</button></td>
    </tr>`).join('')
    : '<tr><td colspan="9" class="empty-cell">No products match. Add one with “+ New Product”, or check the API is running.</td></tr>';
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
}

function drawChart() {
  const cv = $('#mainChart'); if (!cv || !cachedProducts.length) return;
  const dpr = window.devicePixelRatio || 1;
  const cssW = cv.clientWidth || 900, cssH = 220;
  cv.width = cssW * dpr; cv.height = cssH * dpr;
  const ctx = cv.getContext('2d'); ctx.scale(dpr, dpr);
  const W = cssW, H = cssH, padL = 54, padB = 28, padT = 14;
  const values = cachedProducts.map(p => Number(p.stock || 0) * Number(p.retail_price || 0));
  const units = cachedProducts.map(p => Number(p.stock || 0));
  const maxV = Math.max(...values, 1), maxU = Math.max(...units, 1);
  ctx.clearRect(0, 0, W, H);
  ctx.font = '11px Segoe UI, sans-serif'; ctx.fillStyle = '#94A3B8'; ctx.strokeStyle = '#E2E8F0';
  for (let i = 0; i <= 4; i++) {
    const y = padT + (H - padT - padB) * i / 4;
    ctx.beginPath(); ctx.moveTo(padL, y); ctx.lineTo(W - 10, y); ctx.stroke();
    ctx.fillText(fmtMoney(maxV * (1 - i / 4)).replace('.00', ''), 6, y + 3);
  }
  const slot = (W - padL - 70) / Math.max(cachedProducts.length, 1);
  cachedProducts.forEach((p, i) => {
    const x = padL + i * slot + slot * 0.18, bw = slot * 0.64;
    const hv = (H - padT - padB) * values[i] / maxV;
    const hu = (H - padT - padB) * units[i] / maxU;
    ctx.fillStyle = '#2563EB'; ctx.fillRect(x, H - padB - hv, bw * 0.55, hv);
    ctx.fillStyle = '#D97706'; ctx.fillRect(x + bw * 0.55, H - padB - hu, bw * 0.45, hu);
    ctx.fillStyle = '#475569';
    const label = (p.name || p.sku || '').slice(0, Math.max(4, Math.floor(slot / 7)));
    ctx.fillText(label, x, H - 8);
  });
}

/* ---------- Ledger ---------- */
async function loadLedger() {
  try { cachedLedger = await api('/api/ledger?limit=20'); } catch { cachedLedger = []; }
  const tb = $('#ledgerTable tbody');
  const nameOf = id => (cachedProducts.find(p => p.id === id) || {}).name || String(id || '—').slice(0, 8);
  tb.innerHTML = cachedLedger.length ? cachedLedger.map(l => `
    <tr><td>${escapeHtml(nameOf(l.product_id))}</td>
    <td class="num ${Number(l.quantity_change) < 0 ? 'qty-neg' : 'qty-pos'}">${fmtNum(l.quantity_change)}</td>
    <td>${escapeHtml(titleCase(l.movement_type || '—'))}</td>
    <td>${escapeHtml(String(l.reference_id || '—').slice(0, 12))}</td>
    <td>${escapeHtml(l.notes || '—')}</td></tr>`).join('')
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
  try {
    await api('/api/products', { method: 'POST', body: JSON.stringify(body) });
    productDialog.close(); e.target.reset(); await loadProducts(); renderProducts(); renderDashboard(); toast('Product saved.');
  } catch (err) { $('#productError').textContent = 'Save failed: ' + err.message; }
});

/* ---------- Boot ---------- */
(async function init() {
  const online = await checkHealth();
  if (online) { await loadProducts(); await loadLedger(); }
  renderProducts(); renderDashboard();
  window.addEventListener('resize', drawChart);
})();
