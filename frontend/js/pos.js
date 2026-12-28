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
