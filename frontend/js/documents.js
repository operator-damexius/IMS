/* ---------- Documents (DMS) ----------
   Backend: POST/GET /api/dms/documents[/{id}[/versions|/download|/status]]
   Multipart upload + authenticated downloads (the JSON api() helper can't do either). */

let cachedDocs = [];
let docCountsByEntity = new Map();
let docCountsLoaded = false;
let selectedDocId = null;
let docEntityFilter = '';

function dmsToken() { try { return localStorage.getItem('ims-token'); } catch { return null; } }

async function dmsForm(path, fd, method = 'POST') {
  const headers = {};
  const tok = dmsToken();
  if (tok) headers.Authorization = 'Bearer ' + tok;
  const res = await fetch(API + path, { method, headers, body: fd });
  if (!res.ok) throw new Error((await res.text().catch(() => '')) || res.statusText);
  const text = await res.text();
  return text ? JSON.parse(text) : {};
}

async function dmsDownload(docId, version) {
  const headers = {};
  const tok = dmsToken();
  if (tok) headers.Authorization = 'Bearer ' + tok;
  const url = API + '/api/dms/documents/' + encodeURIComponent(docId) + '/download' + (version ? '?version=' + version : '');
  const res = await fetch(url, { headers });
  if (!res.ok) throw new Error('Download failed (' + res.status + ')');
  const blob = await res.blob();
  const cd = res.headers.get('Content-Disposition') || '';
  const m = cd.match(/filename="([^"]+)"/);
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = m ? m[1] : 'document';
  document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 4000);
}

function docStatusPill(s) {
  const cls = s === 'APPROVED' ? 'pill-ok' : s === 'PENDING_APPROVAL' ? 'pill-low' : s === 'VERIFIED' ? 'pill-blue' : 'pill-grey';
  return `<span class="pill ${cls}">${escapeHtml(s || 'DRAFT')}</span>`;
}

function docEntityLabel(d) {
  if (!d.entity_id) return '—';
  const type = d.entity_type || '';
  if (type === 'PRODUCT') {
    const p = (cachedProducts || []).find(x => x.id === d.entity_id);
    return 'Product: ' + escapeHtml(p ? p.name : d.entity_id);
  }
  return escapeHtml(type ? type + ': ' + d.entity_id : d.entity_id);
}

function fillDocEntityOptions() {
  const sel = $('#docEntityId'); if (!sel) return;
  const cur = sel.value;
  sel.innerHTML = '<option value="">—</option>' + (cachedProducts || []).map(p =>
    `<option value="${escapeHtml(p.id)}">${escapeHtml(p.name)} (${escapeHtml(p.sku || '')})</option>`).join('');
  sel.value = cur;
}

async function loadDocuments() {
  const params = new URLSearchParams();
  const q = $('#docSearch')?.value?.trim();
  if (q) params.set('q', q);
  const t = $('#docTypeFilter')?.value; if (t) params.set('doc_type', t);
  const s = $('#docStatusFilter')?.value; if (s) params.set('status', s);
  if (docEntityFilter) params.set('entity_id', docEntityFilter);
  try { cachedDocs = await api('/api/dms/documents?' + params.toString()); }
  catch { cachedDocs = []; }
  fillDocEntityOptions();
  renderDocuments();
  updateDocBadge();
}

function renderDocuments() {
  const tb = $('#docsTable tbody'); if (!tb) return;
  tb.innerHTML = cachedDocs.length ? cachedDocs.map(d => `
    <tr>
      <td>${escapeHtml(d.doc_code || '—')}</td>
      <td><strong>${escapeHtml(d.title || '—')}</strong></td>
      <td>${escapeHtml(d.doc_type || '—')}</td>
      <td>${docEntityLabel(d)}</td>
      <td class="num">v${escapeHtml(d.current_version ?? 1)}</td>
      <td>${docStatusPill(d.status)}</td>
      <td class="num">
        <button class="btn btn-ghost" data-docopen="${escapeHtml(d.id)}" type="button">Open</button>
        <button class="btn btn-ghost" data-docdownload="${escapeHtml(d.id)}" type="button">Download</button>
      </td>
    </tr>`).join('')
    : '<tr><td colspan="7" class="empty-cell">No documents yet. Upload the first file above.</td></tr>';
  $('#docCount').textContent = `${cachedDocs.length} document${cachedDocs.length === 1 ? '' : 's'}` + (docEntityFilter ? ' (filtered to one product — clear via the search box)' : '');
  animateRows?.(tb);
}

async function openDocument(id) {
  selectedDocId = id;
  let doc;
  try { doc = await api('/api/dms/documents/' + encodeURIComponent(id)); }
  catch (err) { toast('Could not open document: ' + err.message); return; }
  $('#docDetailCard').hidden = false;
  $('#docDetailTitle').textContent = doc.title || doc.doc_code || 'Document';
  $('#docDetailMeta').innerHTML = `${escapeHtml(doc.doc_code || '')} · ${escapeHtml(doc.doc_type || '')} · ${docEntityLabel(doc)} · by ${escapeHtml(doc.created_by || '—')} · ${escapeHtml(doc.created_at || '')}`;
  $('#docDetailStatus').innerHTML = docStatusPill(doc.status);
  const vs = doc.versions || [];
  $('#docVersionsTable tbody').innerHTML = vs.length ? vs.map(v => `
    <tr>
      <td>v${escapeHtml(v.version_num)}</td><td>${escapeHtml(v.original_filename || '—')}</td>
      <td class="num">${fmtNum(v.size_bytes)} B</td>
      <td><code title="${escapeHtml(v.sha256 || '')}">${escapeHtml((v.sha256 || '').slice(0, 12))}…</code></td>
      <td>${escapeHtml(v.uploaded_by || '—')}</td>
      <td class="num"><button class="btn btn-ghost" data-docdownload="${escapeHtml(doc.id)}" data-version="${escapeHtml(v.version_num)}" type="button">Download</button></td>
    </tr>`).join('')
    : '<tr><td colspan="6" class="empty-cell">No versions recorded.</td></tr>';
  $('#docDetailCard').scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

async function updateDocBadge() {
  const badge = $('#navDocBadge'); if (!badge) return;
  try {
    const pending = await api('/api/dms/documents?status=PENDING_APPROVAL');
    const n = Array.isArray(pending) ? pending.length : 0;
    badge.hidden = n === 0;
    badge.textContent = n ? `${n} pending` : '';
  } catch { badge.hidden = true; }
}

/* Inventory integration: per-product counts + attach */
async function loadDocCounts() {
  if (!dmsToken()) return false; // not signed in yet; caller re-renders after login
  try {
    const all = await api('/api/dms/documents?entity_type=PRODUCT');
    docCountsByEntity = new Map();
    for (const d of (all || [])) if (d.entity_id) docCountsByEntity.set(d.entity_id, (docCountsByEntity.get(d.entity_id) || 0) + 1);
  } catch { docCountsByEntity = new Map(); }
  docCountsLoaded = true;
  return true;
}
function docCountFor(productId) { return docCountsByEntity.get(productId) || 0; }
function goToProductDocs(productId) {
  docEntityFilter = productId;
  showView('documents');
}

async function uploadDocFile(file, meta) {
  const fd = new FormData();
  fd.append('file', file);
  for (const [k, v] of Object.entries(meta || {})) if (v) fd.append(k, v);
  return dmsForm('/api/dms/documents', fd);
}

$('#docUploadForm')?.addEventListener('submit', async e => {
  e.preventDefault();
  const file = $('#docFile').files[0];
  if (!file) { toast('Choose a file to upload.'); return; }
  const btn = $('#btnDocUpload'); btn.disabled = true; btn.textContent = 'Uploading…';
  try {
    const doc = await uploadDocFile(file, {
      doc_type: $('#docType').value,
      title: $('#docTitle').value.trim(),
      entity_type: $('#docEntityType').value,
      entity_id: $('#docEntityId').value,
    });
    toast('Document uploaded: ' + (doc.title || file.name));
    $('#docFile').value = ''; $('#docTitle').value = '';
    docEntityFilter = ''; await loadDocuments(); await loadDocCounts();
    if (typeof renderProducts === 'function') renderProducts();
  } catch (err) { toast('Upload failed: ' + err.message); }
  finally { btn.disabled = false; btn.textContent = 'Upload'; }
});

$('#docSearch')?.addEventListener('input', () => { docEntityFilter = ''; loadDocuments(); });
$('#docTypeFilter')?.addEventListener('change', loadDocuments);
$('#docStatusFilter')?.addEventListener('change', loadDocuments);
$('#btnRefreshDocs')?.addEventListener('click', async () => { await loadDocuments(); toast('Documents refreshed.'); });
$('#docEntityType')?.addEventListener('change', e => { $('#docEntityId').closest('label').style.display = e.target.value === 'PRODUCT' ? '' : 'none'; });

$('#docsTable')?.addEventListener('click', async e => {
  const open = e.target.closest('[data-docopen]');
  if (open) { openDocument(open.dataset.docopen); return; }
  const dl = e.target.closest('[data-docdownload]');
  if (dl) { try { await dmsDownload(dl.dataset.docdownload); } catch (err) { toast(err.message); } }
});

$('#docDetailCard')?.addEventListener('click', async e => {
  const dl = e.target.closest('[data-docdownload]');
  if (dl) { try { await dmsDownload(dl.dataset.docdownload, dl.dataset.version); } catch (err) { toast(err.message); } return; }
  const st = e.target.closest('[data-docstatus]');
  if (st && selectedDocId) {
    try {
      const doc = await api('/api/dms/documents/' + encodeURIComponent(selectedDocId) + '/status', { method: 'PATCH', body: JSON.stringify({ status: st.dataset.docstatus }) });
      $('#docDetailStatus').innerHTML = docStatusPill(doc.status);
      await loadDocuments(); toast('Status set to ' + st.dataset.docstatus + '.');
    } catch (err) { toast('Status change failed: ' + err.message); }
  }
});

$('#btnDocNewVersion')?.addEventListener('click', async () => {
  const file = $('#docNewVersionFile').files[0];
  if (!selectedDocId) { toast('Open a document first.'); return; }
  if (!file) { toast('Choose a file for the new version.'); return; }
  const fd = new FormData(); fd.append('file', file);
  try {
    await dmsForm('/api/dms/documents/' + encodeURIComponent(selectedDocId) + '/versions', fd);
    $('#docNewVersionFile').value = '';
    await openDocument(selectedDocId); await loadDocuments();
    toast('New version uploaded.');
  } catch (err) { toast('Version upload failed: ' + err.message); }
});

/* Inventory attach: one hidden input, target product remembered */
let invAttachProductId = null;
$('#productsTable')?.addEventListener('click', e => {
  const b = e.target.closest('[data-docs]'); if (b) { goToProductDocs(b.dataset.docs); return; }
  const a = e.target.closest('[data-attach]');
  if (a) { invAttachProductId = a.dataset.attach; $('#invDocFile')?.click(); }
});
$('#invDocFile')?.addEventListener('change', async e => {
  const file = e.target.files[0]; e.target.value = '';
  if (!file || !invAttachProductId) return;
  try {
    await uploadDocFile(file, { doc_type: 'OTHER', entity_type: 'PRODUCT', entity_id: invAttachProductId });
    toast('Attached ' + file.name + ' to product.');
    await loadDocCounts(); renderProducts();
  } catch (err) { toast('Attach failed: ' + err.message); }
});
