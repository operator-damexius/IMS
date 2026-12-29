/* I.M.S. frontend — core: API client, formatting, shared state.
   The Java backend (IMS.exe --api) owns the database; this UI is only screens. */
'use strict';
const API = (location.port === '5500' || location.protocol === 'file:')
  ? 'http://localhost:8080' : ''; // same-origin when served by the API/backend, else dev fallback

const $ = (s, r = document) => r.querySelector(s);
const titleCase = s => s ? s[0].toUpperCase() + s.slice(1) : s;
let currencySymbol = '₱';
function setCurrencySymbol(s) { if (s) currencySymbol = s; }
const curSym = () => currencySymbol;
const fmtMoney = n => curSym() + Number(n || 0).toLocaleString('en-PH', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const fmtNum = n => Number(n || 0).toLocaleString('en-PH', { maximumFractionDigits: 2 });

let cachedProducts = [];
let cachedLedger = [];
let currentUser = null;

async function api(path, opts = {}) {
  const headers = { 'Content-Type': 'application/json', ...(opts.headers || {}) };
  let token = null;
  try { token = localStorage.getItem('ims-token'); } catch {}
  if (token) headers.Authorization = 'Bearer ' + token;
  const res = await fetch(API + path, { ...opts, headers });
  if (res.status === 401 && !path.includes('/auth/login')) {
    // Session missing/expired: clear it and send the user back to sign-in (absolute auth).
    // Only call it "expired" if there WAS a session; first-ever visit just needs sign-in.
    let hadSession = false;
    try { hadSession = !!localStorage.getItem('ims-token'); } catch {}
    try { localStorage.removeItem('ims-user'); localStorage.removeItem('ims-token'); } catch {}
    const nameEl = document.querySelector('#operatorName');
    if (nameEl) nameEl.textContent = 'Not signed in';
    const av = document.querySelector('#operatorAvatar');
    if (av) av.textContent = '?';
    if (hadSession && typeof toast === 'function') toast('Session expired — please sign in again.');
    if (typeof showLoginScreen === 'function') showLoginScreen();
    else {
      const dlg = document.querySelector('#loginDialog');
      if (dlg && !dlg.open) { try { dlg.showModal(); } catch {} }
    }
    throw new Error('Unauthorized — sign-in required');
  }
  if (!res.ok) throw new Error((await res.text().catch(() => '')) || res.statusText);
  const text = await res.text();
  return text ? JSON.parse(text) : {};
}

function toast(msg) {
  const el = $('#toast'); el.textContent = msg; el.classList.add('is-show');
  clearTimeout(toast._t); toast._t = setTimeout(() => el.classList.remove('is-show'), 3500);
}

// Best-effort: adopt the currency symbol from /api/settings (used by fmtMoney).
// /api/settings needs a session token, so wait briefly for sign-in first.
(async () => {
  for (let i = 0; i < 40; i++) {
    try { if (localStorage.getItem('ims-token')) break; } catch { /* ignore */ }
    await new Promise(r => setTimeout(r, 500));
  }
  try {
    const s = await api('/api/settings');
    if (s && s.currency_symbol) {
      setCurrencySymbol(s.currency_symbol);
      if (typeof renderDashboard === 'function') renderDashboard();
    }
  } catch { /* settings screen loads it later */ }
})();
