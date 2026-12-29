/* Product Profile — full product creation + editing with every backend field
   (POST /api/products to create, PUT /api/products/{id} to update — both
   implemented in ApiServer). The GET /api/products payload has no barcode,
   so that field shows as unset for existing products until re-saved. */
let profileProduct = null;

function profileDetailRows(p, { live = false } = {}) {
  const cost = Number(p.avg_cost || 0), price = Number(p.retail_price || 0);
  const margin = price - cost, pct = price > 0 ? (margin / price * 100) : 0;
  const stock = Number(p.stock ?? 0);
  const rows = [
    ['SKU', p.sku || '—'],
    ['Barcode', p.barcode || '— (not returned by API)'],
    ['Category', p.category || '—'],
    ['Average cost', fmtMoney(cost)],
    ['Retail price', fmtMoney(price)],
    ['Margin', `${fmtMoney(margin)} (${pct.toFixed(1)}%)`],
    ['Reorder level', fmtNum(p.reorder_level)],
    ['Stock on hand', live ? '— (set after creation via Stock in)' : fmtNum(stock)],
    ['Stock value (retail)', live ? '—' : fmtMoney(stock * price)],
    ['Status', live ? '<span class="pill pill-ok">New</span>' : `<span class="pill ${isLow(p) ? 'pill-low' : 'pill-ok'}">${isLow(p) ? 'Low stock' : 'In stock'}</span>`],
  ];
  return `<dl class="detail-list">${rows.map(([k, v]) => `<div><dt>${k}</dt><dd>${typeof v === 'string' && v.startsWith('<') ? v : escapeHtml(v)}</dd></div>`).join('')}</dl>`;
}

function renderProfileView() {
  const form = $('#profileForm');
  const submit = $('#profileSubmit');
  if (profileProduct) {
    $('#profileFormTitle').textContent = 'Product profile — ' + (profileProduct.name || '');
    $('#profileDetailsSub').textContent = 'Edit any field, then Save changes (PUT /api/products/{id}).';
    form.querySelectorAll('input').forEach(i => { i.disabled = false; });
    submit.style.display = '';
    submit.textContent = 'Save changes';
    $('#profileDetails').innerHTML = profileDetailRows(profileProduct);
  } else {
    $('#profileFormTitle').textContent = 'New product profile';
    $('#profileDetailsSub').textContent = 'Preview updates as you type.';
    form.querySelectorAll('input').forEach(i => { i.disabled = false; });
    submit.style.display = '';
    submit.textContent = 'Create product';
    formPreview();
  }
}

function formPreview() {
  if (profileProduct) return;
  const f = new FormData($('#profileForm'));
  $('#profileDetails').innerHTML = profileDetailRows({
    sku: f.get('sku'), barcode: f.get('barcode'), category: f.get('category'),
    avg_cost: Number(f.get('avg_cost') || 0), retail_price: Number(f.get('retail_price') || 0),
    reorder_level: Number(f.get('reorder_level') || 0),
  }, { live: true });
}

function showProfileCreate() {
  profileProduct = null;
  const form = $('#profileForm');
  form.reset();
  form.querySelector('[name="category"]').value = 'General';
  form.querySelector('[name="reorder_level"]').value = 10;
  $('#profileError').textContent = '';
  showView('profile');
  renderProfileView();
  form.querySelector('[name="name"]').focus();
}

function openProfile(product) {
  if (!product) return;
  profileProduct = product;
  const form = $('#profileForm');
  form.reset();
  const set = (k, v) => { const el = form.querySelector(`[name="${k}"]`); if (el) el.value = v ?? ''; };
  set('name', product.name); set('sku', product.sku); set('category', product.category);
  set('avg_cost', product.avg_cost); set('retail_price', product.retail_price); set('reorder_level', product.reorder_level);
  showView('profile');
  renderProfileView();
}

$('#profileForm').addEventListener('input', formPreview);
$('#profileForm').addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  const btn = e.submitter; setBusy(btn, true, 'Creating…');
  const body = {
    name: String(f.get('name') || '').trim(),
    sku: String(f.get('sku') || '').trim() || undefined,
    barcode: String(f.get('barcode') || '').trim() || undefined,
    category: String(f.get('category') || '').trim() || 'General',
    avg_cost: Number(f.get('avg_cost') || 0),
    retail_price: Number(f.get('retail_price') || 0),
    reorder_level: Number(f.get('reorder_level') || 0),
  };
  try {
    if (profileProduct) {
      await api('/api/products/' + encodeURIComponent(profileProduct.id), { method: 'PUT', body: JSON.stringify(body) });
      await loadProducts();
      renderProducts(); renderDashboard(); renderPos();
      toast('Product updated: ' + body.name);
      openProfile(cachedProducts.find(p => p.id === profileProduct.id) || null);
    } else {
      const r = await api('/api/products', { method: 'POST', body: JSON.stringify(body) });
      await loadProducts();
      renderProducts(); renderDashboard(); renderPos();
      toast('Product created: ' + body.name);
      const created = (r && r.id) ? cachedProducts.find(p => p.id === r.id) : cachedProducts.find(p => p.name === body.name);
      if (created) openProfile(created); else renderProfileView();
    }
  } catch (err) {
    $('#profileError').textContent = 'Could not save: ' + err.message + ' — your entries are kept; check the details and try again.';
  } finally { setBusy(btn, false); }
});

$('#btnNewProductInv')?.addEventListener('click', showProfileCreate);
document.addEventListener('click', e => {
  const b = e.target.closest('[data-profile]'); if (!b) return;
  openProfile(cachedProducts.find(p => p.id === b.dataset.profile));
});
