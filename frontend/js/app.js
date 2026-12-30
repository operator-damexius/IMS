/* I.M.S. frontend — app shell: navigation (hash routing), health/offline, login & product dialogs, boot. */
/* ---------- View switching ---------- */
const VIEW_TITLES = {
  dashboard: 'Home', inventory: 'Inventory', documents: 'Documents', staging: 'Pattern Staging',
  production: 'Production Bay', assembly: 'Assembly & Fitment', profile: 'Product Profile',
  jobcosting: 'Job Costing', pos: 'POS / Checkout', payroll: 'Payroll',
  clients: 'Clients', invoices: 'Invoices', expenses: 'Expenses', api: 'API Status', reports: 'Reports', settings: 'Settings',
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
  if (name === 'documents') loadDocuments();
  if (name === 'dashboard') renderDashboard();
  if (name === 'pos') renderPos();
  if (name === 'reports') loadJournal();
  if (name === 'staging') renderStaging();
  if (name === 'production') renderProduction();
  if (name === 'assembly') renderQc();
  if (name === 'jobcosting') renderJobCosting();
  if (name === 'profile') renderProfileView();
  if (name === 'payroll') loadPayroll();
  if (name === 'clients') loadClients();
  if (name === 'invoices') loadInvoices();
  if (name === 'expenses') loadExpenses();
  if (name === 'api') loadApiPanel();
  if (name === 'settings') loadSettings();
  animateViewIn($('#view-' + name));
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
const loginDialog = $('#loginDialog');
function showSignedIn(user) {
  currentUser = user;
  $('#operatorName').textContent = user.username || 'Signed in';
  $('#operatorAvatar').textContent = (user.username || '?')[0].toUpperCase();
}

/* Login route/screen (#/login): the app shell stays hidden until auth succeeds */
function showLoginScreen() {
  const screen = $('#loginScreen'), app = document.querySelector('.app');
  if (screen) screen.hidden = false;
  if (app) app.hidden = true;
  try { history.replaceState(null, '', '#/login'); } catch {}
  setTimeout(() => $('#loginScreenForm [name="username"]')?.focus(), 30);
}
function hideLoginScreen() {
  const screen = $('#loginScreen'), app = document.querySelector('.app');
  if (screen) screen.hidden = true;
  if (app) app.hidden = false;
}
async function attemptLogin(username, password, errEl, btn) {
  setBusy(btn, true, 'Signing in…');
  try {
    const r = await api('/api/auth/login', { method: 'POST', body: JSON.stringify({ username, password }) });
    currentUser = r.user || r;
    try {
      localStorage.setItem('ims-user', JSON.stringify(currentUser));
      if (r.token) localStorage.setItem('ims-token', r.token);
    } catch {}
    showSignedIn(currentUser);
    if (loginDialog.open) loginDialog.close();
    hideLoginScreen();
    toast(`Signed in as ${currentUser.username || 'user'}.`);
    await loadProducts(); await loadLedger(); renderProducts(); renderDashboard(); renderPos();
    const target = (location.hash || '').replace('#/', '');
    showView(VIEW_TITLES[target] && target !== 'login' ? target : 'dashboard', false);
    return true;
  } catch (err) {
    if (errEl) errEl.textContent = 'Sign-in failed: ' + err.message + ' — check username/password and try again.';
    return false;
  } finally { setBusy(btn, false); }
}
$('#operatorBadge').addEventListener('click', () => {
  if (currentUser) {
    if (confirm(`Signed in as ${currentUser.username} [${currentUser.role || ''}]. Sign out?`)) {
      currentUser = null;
      api('/api/auth/logout', { method: 'POST', body: '{}' }).catch(() => {}); // before clearing token
      try { localStorage.removeItem('ims-user'); localStorage.removeItem('ims-token'); } catch {}
      $('#operatorName').textContent = 'Not signed in';
      $('#operatorAvatar').textContent = '?';
      toast('Signed out.');
      setTimeout(() => location.reload(), 350);
    }
    return;
  }
  showLoginScreen();
});
$('#loginCancel').addEventListener('click', () => loginDialog.close());
$('#loginForm').addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  await attemptLogin(f.get('username'), f.get('password'), $('#loginError'), e.submitter);
});
$('#loginScreenForm')?.addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  setBusy(e.submitter, true, 'Signing in…');
  await attemptLogin(f.get('username'), f.get('password'), $('#loginScreenError'), e.submitter);
});
/* Product creation/profile lives in js/profile.js (Product Profile tab) */

/* Header ✕ buttons close their dialog (generic, all dialogs) */
document.querySelectorAll('.js-close').forEach(b =>
  b.addEventListener('click', () => b.closest('dialog')?.close()));

/* ---------- Boot ---------- */
function skeletonRows(cols, n = 3) {
  return Array.from({ length: n }, () => `<tr>${'<td><span class="skel"></span></td>'.repeat(cols)}</tr>`).join('');
}
document.addEventListener('click', e => {
  if (e.target.closest('#emptyAddProduct')) showProfileCreate();
});
(async function init() {
  // Restore a previous sign-in (persisted in this browser) so refresh keeps you signed in
  try {
    const saved = JSON.parse(localStorage.getItem('ims-user') || 'null');
    if (saved && saved.username) showSignedIn(saved);
  } catch {}
  // Validate the restored session against the backend; drop it if the token died (e.g. restart)
  if (currentUser) {
    api('/api/auth/me').then(() => {}).catch(() => {
      currentUser = null;
      try { localStorage.removeItem('ims-user'); localStorage.removeItem('ims-token'); } catch {}
      const n = $('#operatorName'); if (n) n.textContent = 'Not signed in';
      const a = $('#operatorAvatar'); if (a) a.textContent = '?';
    });
  }
  // Show layout-shaped skeletons immediately (never a blank screen)
  $('#productsTable tbody').innerHTML = skeletonRows(9);
  $('#ledgerTable tbody').innerHTML = skeletonRows(5);
  const online = await checkHealth();
  const lsState = $('#loginApiState');
  if (lsState) lsState.textContent = online ? 'online' : 'offline — start IMS.bat, then refresh';
  if (online) { await loadProducts(); await loadLedger(); }
  renderProducts(); renderDashboard();
  if (!currentUser) showLoginScreen(); // route first: no session, no app shell
  window.addEventListener('resize', drawChart);
  // Deep link: honor #/view on load and on back/forward navigation
  const fromHash = () => (location.hash || '').replace('#/', '');
  if (VIEW_TITLES[fromHash()]) showView(fromHash(), false);
  window.addEventListener('hashchange', () => { if (VIEW_TITLES[fromHash()]) showView(fromHash(), false); });
})();
