/* I.M.S. frontend — app shell: navigation (hash routing), health/offline, login & product dialogs, boot. */
/* ---------- View switching ---------- */
const VIEW_TITLES = {
  dashboard: 'Home', inventory: 'Inventory', staging: 'Pattern Staging',
  production: 'Production Bay', assembly: 'Assembly & Fitment',
  jobcosting: 'Job Costing', pos: 'POS / Checkout', payroll: 'Payroll', reports: 'Reports', settings: 'Settings',
};
function showView(name, push = true) {
  document.querySelectorAll('.view').forEach(v => v.classList.toggle('is-visible', v.id === 'view-' + name));
  document.querySelectorAll('.nav-item').forEach(b => {
    const active = b.dataset.view === name;
    b.classList.toggle('is-active', active);
    if (active) b.setAttribute('aria-current', 'page'); else b.removeAttribute('aria-current');
  });
  $('#crumbView').textContent = VIEW_TITLES[name] || name;
  document.title = (VIEW_TITLES[name] || name) + ' · I.M.S.';
  // Deep-linkable views: nav clicks push a history entry (Back works);
  // hashchange-driven calls pass push=false and just sync in place.
  try { history[push ? 'pushState' : 'replaceState'](null, '', '#/' + name); } catch {}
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

/* Header ✕ buttons close their dialog (generic, all dialogs) */
document.querySelectorAll('.js-close').forEach(b =>
  b.addEventListener('click', () => b.closest('dialog')?.close()));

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
  // Deep link: honor #/view on load and on back/forward navigation
  const fromHash = () => (location.hash || '').replace('#/', '');
  if (VIEW_TITLES[fromHash()]) showView(fromHash(), false);
  window.addEventListener('hashchange', () => { if (VIEW_TITLES[fromHash()]) showView(fromHash(), false); });
})();
