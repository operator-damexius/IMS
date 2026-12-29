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
    if (s && s.currency_symbol) setCurrencySymbol(s.currency_symbol);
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
    const res = await fetch('assets/legal/' + kind + '.txt');
    if (!res.ok) throw new Error('HTTP ' + res.status);
    $('#legalText').textContent = await res.text();
  } catch (err) { $('#legalText').textContent = 'Could not load this document (' + err.message + '). It is also included with the app as EULA.md / PRIVACY.md.'; }
}));
$('#legalClose').addEventListener('click', () => legalDialog.close());
