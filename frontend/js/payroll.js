/* ---------- Payroll ----------
   Verified in sandbox:
   POST /api/payroll/employees {name, role?, base_salary} -> {id}
   GET  /api/payroll/employees -> [{id,name,role,base_salary}]
   POST /api/payroll/run {employee_id, period, gross, deductions, notes?} -> {id}
   GET  /api/payroll/runs -> [{employee,period,gross,deductions,net,notes}]
   deductions=0 is rejected by the backend (journal CHECK) — UI validates > 0. */
let cachedEmployees = [];
async function loadPayroll() {
  try { cachedEmployees = await api('/api/payroll/employees'); } catch { cachedEmployees = []; }
  const tb = $('#employeesTable tbody');
  tb.innerHTML = cachedEmployees.length ? cachedEmployees.map(emp => `
    <tr><td><strong>${escapeHtml(emp.name)}</strong></td><td>${escapeHtml(emp.role || '—')}</td>
    <td class="num">${fmtMoney(emp.base_salary)}</td>
    <td class="num"><button class="btn btn-primary" type="button" data-run-payroll="${escapeHtml(emp.id)}">Run payroll</button></td></tr>`).join('')
    : '<tr><td colspan="4" class="empty-cell">No employees yet — add your first employee.</td></tr>';
  try {
    const runs = await api('/api/payroll/runs?limit=30');
    $('#runsTable tbody').innerHTML = runs.length ? runs.map(r => `
      <tr><td>${escapeHtml(r.employee || '—')}</td><td>${escapeHtml(r.period || '—')}</td>
      <td class="num">${fmtMoney(r.gross)}</td><td class="num">${fmtMoney(r.deductions)}</td>
      <td class="num">${fmtMoney(r.net)}</td><td>${escapeHtml(r.notes || '—')}</td></tr>`).join('')
      : '<tr><td colspan="6" class="empty-cell">No payroll runs yet.</td></tr>';
  } catch { $('#runsTable tbody').innerHTML = '<tr><td colspan="6" class="empty-cell">Could not load runs.</td></tr>'; }
}
$('#btnRefreshPayroll').addEventListener('click', loadPayroll);
const employeeDialog = $('#employeeDialog'), payrollDialog = $('#payrollDialog');
$('#btnAddEmployee').addEventListener('click', () => { employeeDialog.showModal(); $('#employeeError').textContent = ''; });
$('#employeeCancel').addEventListener('click', () => employeeDialog.close());
$('#employeeForm').addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  const btn = e.submitter; setBusy(btn, true, 'Adding…');
  try {
    await api('/api/payroll/employees', { method: 'POST', body: JSON.stringify({ name: f.get('name'), role: f.get('role') || 'STAFF', base_salary: Number(f.get('base_salary') || 0) }) });
    employeeDialog.close(); e.target.reset(); await loadPayroll(); toast('Employee added.');
  } catch (err) { $('#employeeError').textContent = 'Could not add: ' + err.message + ' — your entries are kept, then try again.'; }
  finally { setBusy(btn, false); }
});
$('#employeesTable').addEventListener('click', e => {
  const b = e.target.closest('[data-run-payroll]'); if (!b) return;
  const emp = cachedEmployees.find(x => x.id === b.dataset.runPayroll); if (!emp) return;
  $('#payrollEmployeeId').value = emp.id;
  $('#payrollEmployeeName').textContent = `${emp.name} · base salary ${fmtMoney(emp.base_salary)}`;
  $('#payrollForm').querySelector('[name="gross"]').value = emp.base_salary ?? 0;
  $('#payrollForm').querySelector('[name="period"]').value = new Date().toISOString().slice(0, 7);
  $('#payrollError').textContent = '';
  payrollDialog.showModal();
});
$('#payrollCancel').addEventListener('click', () => payrollDialog.close());
$('#payrollForm').addEventListener('submit', async e => {
  e.preventDefault();
  const f = new FormData(e.target);
  const deductions = Number(f.get('deductions') || 0);
  if (!(deductions > 0)) { $('#payrollError').textContent = 'Deductions must be greater than 0 (the backend journal rejects a zero deductions line). Enter the statutory deductions for this period.'; return; }
  const btn = e.submitter; setBusy(btn, true, 'Posting…');
  try {
    await api('/api/payroll/run', { method: 'POST', body: JSON.stringify({ employee_id: f.get('employee_id'), period: f.get('period'), gross: Number(f.get('gross') || 0), deductions, notes: f.get('notes') || undefined }) });
    payrollDialog.close(); await loadPayroll(); toast('Payroll posted.');
  } catch (err) { $('#payrollError').textContent = 'Could not post: ' + err.message + ' — nothing was saved; check the details and try again.'; }
  finally { setBusy(btn, false); }
});
