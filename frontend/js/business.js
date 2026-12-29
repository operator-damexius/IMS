/* Business screens backed by the new ApiServer endpoints:
   GET/POST /api/clients · /api/invoices · /api/expenses (added with the merged source). */
let cachedClients = [], cachedInvoices = [], cachedExpenses = [];

document.querySelectorAll('[data-close-dialog]').forEach(b =>
  b.addEventListener('click', () => b.closest('dialog')?.close()));

function statusPill(s) {
  const v = String(s || 'UNPAID').toUpperCase();
  const cls = v === 'PAID' ? 'pill-ok' : 'pill-low';
  return `<span class="pill ${cls}">${escapeHtml(v)}</span>`;
}

async function loadClients() {
  try { cachedClients = await api('/api/clients'); } catch { cachedClients = []; }
  const tb = $('#clientsTable tbody');
  tb.innerHTML = cachedClients.length ? cachedClients.map(c => `
    <tr><td><strong>${escapeHtml(c.name)}</strong></td><td>${escapeHtml(c.phone || '—')}</td>
    <td>${escapeHtml(c.email || '—')}</td><td>${escapeHtml(c.address || '—')}</td>
    <td class="num">${fmtMoney(c.balance)}</td></tr>`).join('')
    : '<tr><td colspan="5" class="empty-cell">No clients yet — add your first customer.</td></tr>';
  animateRows(tb);
  return cachedClients;
}

async function loadInvoices() {
  try { cachedInvoices = await api('/api/invoices'); } catch { cachedInvoices = []; }
  const tb = $('#invoicesTable tbody');
  tb.innerHTML = cachedInvoices.length ? cachedInvoices.map(i => `
    <tr><td><strong>${escapeHtml(i.invoice_no || '—')}</strong></td><td>${escapeHtml(i.client || '—')}</td>
    <td class="num">${fmtMoney(i.amount)}</td><td>${escapeHtml(i.due_date || '—')}</td>
    <td>${statusPill(i.status)}</td><td>${escapeHtml(String(i.created_at || '').slice(0, 10) || '—')}</td></tr>`).join('')
    : '<tr><td colspan="6" class="empty-cell">No invoices yet — create your first billing.</td></tr>';
  animateRows(tb);
}

async function loadExpenses() {
  try { cachedExpenses = await api('/api/expenses'); } catch { cachedExpenses = []; }
  const tb = $('#expensesTable tbody');
  tb.innerHTML = cachedExpenses.length ? cachedExpenses.map(x => `
    <tr><td>${escapeHtml(x.date || '—')}</td><td>${escapeHtml(x.category || '—')}</td>
    <td class="num">${fmtMoney(x.amount)}</td><td>${escapeHtml(x.account_code || '—')}</td>
    <td>${escapeHtml(x.payer || '—')}</td><td>${escapeHtml(x.notes || '—')}</td></tr>`).join('')
    : '<tr><td colspan="6" class="empty-cell">No expenses recorded yet.</td></tr>';
  animateRows(tb);
  $('#expensesTotal').textContent = cachedExpenses.length
    ? `Total expenses: ${fmtMoney(cachedExpenses.reduce((s, x) => s + Number(x.amount || 0), 0))} · ${cachedExpenses.length} entr${cachedExpenses.length === 1 ? 'y' : 'ies'}`
    : '—';
}

$('#btnRefreshClients')?.addEventListener('click', async () => { await loadClients(); toast('Clients refreshed.'); });
$('#btnRefreshInvoices')?.addEventListener('click', async () => { await loadInvoices(); toast('Invoices refreshed.'); });
$('#btnRefreshExpenses')?.addEventListener('click', async () => { await loadExpenses(); toast('Expenses refreshed.'); });

const clientDialog = $('#clientDialog'), invoiceDialog = $('#invoiceDialog'), expenseDialog = $('#expenseDialog');
$('#btnAddClient')?.addEventListener('click', () => { $('#clientError').textContent = ''; clientDialog.showModal(); });
$('#btnAddInvoice')?.addEventListener('click', async () => {
  $('#invoiceError').textContent = '';
  await loadClients();
  const sel = $('#invoiceClientSelect');
  sel.innerHTML = cachedClients.length
    ? cachedClients.map(c => `<option value="${escapeHtml(c.id)}">${escapeHtml(c.name)}</option>`).join('')
    : '<option value="">— no clients yet, add one first —</option>';
  invoiceDialog.showModal();
});
$('#btnAddExpense')?.addEventListener('click', () => {
  $('#expenseError').textContent = '';
  $('#expenseForm').querySelector('[name="date"]').value = new Date().toISOString().slice(0, 10);
  expenseDialog.showModal();
});

$('#clientForm')?.addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  const btn = e.submitter; setBusy(btn, true, 'Adding…');
  try {
    await api('/api/clients', { method: 'POST', body: JSON.stringify({
      name: f.get('name'), phone: f.get('phone') || undefined, email: f.get('email') || undefined,
      address: f.get('address') || undefined, balance: Number(f.get('balance') || 0),
    }) });
    clientDialog.close(); e.target.reset(); await loadClients(); toast('Client added.');
  } catch (err) { $('#clientError').textContent = 'Could not add: ' + err.message + ' — entries kept, try again.'; }
  finally { setBusy(btn, false); }
});

$('#invoiceForm')?.addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  if (!f.get('client_id')) { $('#invoiceError').textContent = 'Add a client first, then create the invoice.'; return; }
  const btn = e.submitter; setBusy(btn, true, 'Creating…');
  try {
    const r = await api('/api/invoices', { method: 'POST', body: JSON.stringify({
      client_id: f.get('client_id'), invoice_no: f.get('invoice_no') || undefined,
      amount: Number(f.get('amount') || 0), due_date: f.get('due_date') || undefined, status: f.get('status'),
    }) });
    invoiceDialog.close(); e.target.reset(); await loadInvoices(); toast('Invoice created: ' + (r.invoice_no || ''));
  } catch (err) { $('#invoiceError').textContent = 'Could not create: ' + err.message + ' — entries kept, try again.'; }
  finally { setBusy(btn, false); }
});

$('#expenseForm')?.addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  const btn = e.submitter; setBusy(btn, true, 'Adding…');
  try {
    await api('/api/expenses', { method: 'POST', body: JSON.stringify({
      date: f.get('date'), category: f.get('category') || 'General', amount: Number(f.get('amount') || 0),
      account_code: f.get('account_code') || undefined, payer: f.get('payer') || undefined, notes: f.get('notes') || undefined,
    }) });
    expenseDialog.close(); e.target.reset(); await loadExpenses(); toast('Expense recorded.');
  } catch (err) { $('#expenseError').textContent = 'Could not add: ' + err.message + ' — entries kept, try again.'; }
  finally { setBusy(btn, false); }
});
