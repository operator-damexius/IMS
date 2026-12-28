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
