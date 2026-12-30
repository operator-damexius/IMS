/* ---------- Products ---------- */
async function loadProducts() {
  try { cachedProducts = await api('/api/products'); }
  catch { cachedProducts = []; }
  return cachedProducts;
}
function isLow(p) { return Number(p.stock ?? 0) <= Number(p.reorder_level ?? 0); }

let docCountsLoading = false;
function renderProducts() {
  if (typeof loadDocCounts === 'function' && !docCountsLoading && !docCountsLoaded) {
    docCountsLoading = true;
    loadDocCounts().then(fetched => { docCountsLoading = false; if (fetched) renderProducts(); }).catch(() => { docCountsLoading = false; });
  }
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
      <td class="num"><button class="btn btn-ghost" data-docs="${escapeHtml(p.id)}" type="button" title="View documents for this product">Docs <span class="doc-count-badge">${typeof docCountFor === 'function' ? docCountFor(p.id) : 0}</span></button></td>
      <td class="num">
        <button class="btn btn-ghost" data-attach="${escapeHtml(p.id)}" type="button">Attach</button>
        <button class="btn btn-ghost" data-profile="${escapeHtml(p.id)}" type="button">Profile</button>
        <button class="btn btn-ghost" data-stockin="${escapeHtml(p.id)}" type="button">Stock in</button>
        <button class="btn btn-ghost" data-adjust="${escapeHtml(p.id)}" type="button">Adjust</button>
        <button class="btn-danger-ghost" data-del="${escapeHtml(p.id)}" type="button">Delete</button>
      </td>
    </tr>`).join('')
    : cachedProducts.length
      ? '<tr><td colspan="10" class="empty-cell">No products match your filters.</td></tr>'
      : `<tr><td colspan="10" class="empty-cell">No products yet. <button class="btn btn-primary" type="button" id="emptyAddProduct">+ Add your first product</button></td></tr>`;
  $('#invCount').textContent = `${rows.length} of ${cachedProducts.length} products`;
  updateAlerts();
  animateRows(tb);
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
