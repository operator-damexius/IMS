/* API Status panel: system info, endpoint health probes, activity history.
   Probes only fire GET endpoints (never mutating calls like checkout/PUT/DELETE);
   /api/reports/z is listed but skipped because it writes a file. */
function fmtUptime(sec) {
  sec = Number(sec || 0);
  const d = Math.floor(sec / 86400), h = Math.floor(sec % 86400 / 3600), m = Math.floor(sec % 3600 / 60);
  return d > 0 ? `${d}d ${h}h` : h > 0 ? `${h}h ${m}m` : `${m}m ${sec % 60}s`;
}
function fmtBytes(n) {
  n = Number(n || 0);
  if (n < 1024) return n + ' B';
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB';
  return (n / 1024 / 1024).toFixed(2) + ' MB';
}

async function loadSystemStatus() {
  try {
    const s = await api('/api/system/status');
    $('#sysVersion').textContent = 'v' + (s.version || '—');
    $('#sysUptime').textContent = 'uptime ' + fmtUptime(s.uptimeSeconds);
    $('#sysDbSize').textContent = s.dbExists ? fmtBytes(s.dbSizeBytes) : 'MISSING';
    $('#sysDbPath').textContent = s.dbPath || '—';
    countUp($('#sysTokens'), s.counts?.auth_tokens ?? 0, v => String(Math.round(v)));
    $('#sysRuntime').textContent = `${s.os || ''} · Java ${s.javaVersion || ''} · started ${String(s.startedAt || '').replace('T', ' ').slice(0, 19)}`;
    const c = s.counts || {};
    $('#sysCounts').textContent = Object.entries(c)
      .map(([k, v]) => `${k}: ${v < 0 ? '—' : v}`).join(' · ');
  } catch (err) {
    $('#sysVersion').textContent = 'offline';
    toast('Could not load system status: ' + err.message);
  }
}

async function loadHistory() {
  const tb = $('#historyTable tbody');
  try {
    const rows = await api('/api/system/history?limit=40');
    tb.innerHTML = rows.length ? rows.map(h => `
      <tr><td>${escapeHtml(String(h.created_at || '').slice(0, 19) || '—')}</td>
      <td>${escapeHtml(h.user_id || '—')}</td><td><strong>${escapeHtml(h.action || '—')}</strong></td>
      <td>${escapeHtml(h.details || '—')}</td></tr>`).join('')
      : '<tr><td colspan="4" class="empty-cell">No activity recorded yet.</td></tr>';
    animateRows(tb);
  } catch {
    tb.innerHTML = '<tr><td colspan="4" class="empty-cell">Could not load history.</td></tr>';
  }
}

async function runEndpointChecks() {
  const tb = $('#apiEndpointsTable tbody');
  const btn = $('#btnRunChecks');
  btn.disabled = true; btn.textContent = 'Checking…';
  let docs = [];
  try { docs = (await api('/api/docs')).endpoints || []; }
  catch (err) { toast('Could not load endpoint list: ' + err.message); btn.disabled = false; btn.textContent = 'Run endpoint checks'; return; }

  const token = (() => { try { return localStorage.getItem('ims-token'); } catch { return null; } })();
  let okCount = 0, checked = 0;
  tb.innerHTML = '';
  // Progressive rendering: each row lands (and animates in) as its probe completes
  const appendRow = r => {
    const tr = document.createElement('tr');
    tr.innerHTML = `<td><strong>${escapeHtml(r.method)}</strong></td><td><code>${escapeHtml(r.path)}</code></td>
    <td>${r.ok === true ? `<span class="pill pill-ok">${r.status} OK</span>`
        : r.ok === false ? `<span class="pill pill-low">${r.status}</span>` : '—'}</td>
    <td class="num">${r.ms === '—' ? '—' : r.ms + ' ms'}</td><td>${escapeHtml(r.result)}</td>`;
    tb.appendChild(tr);
    if (typeof IMS_GSAP !== 'undefined' && IMS_GSAP) {
      IMS_GSAP.fromTo(tr, { autoAlpha: 0, x: -6 }, { autoAlpha: 1, x: 0, duration: 0.28, ease: 'power2.out', overwrite: 'auto', clearProps: 'transform' });
    }
    if (checked) {
      $('#sysChecks').textContent = `${okCount}/${checked}`;
      $('#sysChecksSub').textContent = 'checking…';
    }
  };
  for (const entry of docs) {
    // entries look like "GET /api/products?q=&limit=", "GET/POST /api/clients", "POST /api/backup"
    const m = String(entry).match(/^([A-Z/]+)\s+(\S+)$/);
    if (!m) continue;
    const methods = m[1].split('/');
    const rawPath = m[2].split('?')[0];
    const gettable = methods.includes('GET') && !rawPath.includes('{');
    if (!gettable) {
      appendRow({ method: methods.join('/'), path: rawPath, status: '—', ms: '—', result: 'configured (not probed)', ok: null });
      continue;
    }
    if (rawPath === '/api/reports/z') {
      appendRow({ method: 'GET', path: rawPath, status: '—', ms: '—', result: 'skipped (generates a file)', ok: null });
      continue;
    }
    const t0 = performance.now();
    try {
      const res = await fetch(API + rawPath, {
        headers: token ? { Authorization: 'Bearer ' + token } : {},
      });
      const ms = Math.round(performance.now() - t0);
      checked++;
      const ok = res.ok;
      if (ok) okCount++;
      appendRow({ method: 'GET', path: rawPath, status: res.status, ms, result: ok ? 'OK' : ('HTTP ' + res.status), ok });
    } catch (err) {
      checked++;
      appendRow({ method: 'GET', path: rawPath, status: 'ERR', ms: Math.round(performance.now() - t0), result: err.message, ok: false });
    }
  }
  $('#sysChecks').textContent = checked ? `${okCount}/${checked}` : '—';
  $('#sysChecksSub').textContent = checked ? (okCount === checked ? 'all probed endpoints healthy' : 'some endpoints failing — see table') : 'not run yet';
  btn.disabled = false; btn.textContent = 'Run endpoint checks';
  toast(checked ? `Endpoint checks: ${okCount}/${checked} OK.` : 'No GET endpoints to probe.');
}

$('#btnRefreshSystem')?.addEventListener('click', async () => { await loadSystemStatus(); toast('System status refreshed.'); });
$('#btnRefreshHistory')?.addEventListener('click', loadHistory);
$('#btnRunChecks')?.addEventListener('click', runEndpointChecks);

async function loadApiPanel() {
  await loadSystemStatus();
  await loadHistory();
}
