/* ---------- Reports: Z-report, backup, journal ---------- */
async function loadJournal() {
  const tb = $('#journalTable tbody');
  try {
    const rows = await api('/api/journal?limit=30');
    tb.innerHTML = rows.length ? rows.map(j => `
      <tr><td>${escapeHtml(j.posted_at || '—')}</td><td>${escapeHtml(j.ref || '—')}</td><td>${escapeHtml(j.account || '—')}</td>
      <td class="num">${Number(j.debit) ? fmtMoney(j.debit) : ''}</td><td class="num">${Number(j.credit) ? fmtMoney(j.credit) : ''}</td>
      <td>${escapeHtml(j.narration || '—')}</td></tr>`).join('')
      : '<tr><td colspan="6" class="empty-cell">No journal entries yet — they appear when sales, adjustments, or payroll are posted.</td></tr>';
  } catch { tb.innerHTML = '<tr><td colspan="6" class="empty-cell">Could not load journal (is the API running?).</td></tr>'; }
}
$('#btnRefreshJournal').addEventListener('click', loadJournal);
$('#btnZReport').addEventListener('click', async e => {
  const btn = e.currentTarget, out = $('#zReportResult');
  btn.disabled = true; out.textContent = 'Generating…';
  try { const r = await api('/api/reports/z'); out.textContent = '✔ Saved to ' + r.file; toast('Z-Report generated.'); }
  catch (err) { out.textContent = 'Failed: ' + err.message; }
  finally { btn.disabled = false; }
});
$('#btnBackup').addEventListener('click', async e => {
  const btn = e.currentTarget, out = $('#backupResult');
  btn.disabled = true; out.textContent = 'Backing up…';
  try { const r = await api('/api/backup', { method: 'POST', body: '{}' }); out.textContent = '✔ Saved to ' + r.file; toast('Backup complete.'); }
  catch (err) { out.textContent = 'Failed: ' + err.message; }
  finally { btn.disabled = false; }
});
