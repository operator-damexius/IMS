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
