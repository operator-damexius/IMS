/* ---------- Dashboard ---------- */
function renderDashboard() {
  countUp($('#kpiProducts'), cachedProducts.length, v => String(Math.round(v)));
  countUp($('#kpiStockValue'), cachedProducts.reduce((s, p) => s + Number(p.stock || 0) * Number(p.retail_price || 0), 0), fmtMoney);
  countUp($('#kpiLedger'), cachedLedger.length, v => String(Math.round(v)));
  updateAlerts();
  if (typeof updateDocBadge === 'function') updateDocBadge();
  drawChart();
  drawTrendChart();
}

/* amCharts line: daily stock-movement cost throughput from the ledger */
let imsTrendRoot = null;
function drawTrendChart() {
  const el = $('#trendChart'); if (!el || !window.am5 || !window.am5xy) return;
  if (imsTrendRoot) { imsTrendRoot.dispose(); imsTrendRoot = null; }
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const byDay = new Map();
  for (const l of cachedLedger) {
    const raw = l.created_at || '';
    const day = String(raw).slice(0, 10);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(day)) continue;
    const change = Number(l.change ?? l.quantity_change ?? 0);
    const cost = Number(l.unit_cost || 0);
    byDay.set(day, (byDay.get(day) || 0) + Math.abs(change * cost));
  }
  const data = [...byDay.entries()].sort().map(([d, v]) => ({ date: new Date(d + 'T00:00:00').getTime(), value: Math.round(v * 100) / 100 }));

  const root = am5.Root.new(el);
  imsTrendRoot = root;
  const chart = root.container.children.push(am5xy.XYChart.new(root, {
    panX: false, panY: false, wheelX: 'none', wheelY: 'none', layout: root.verticalLayout,
  }));
  const xAxis = chart.xAxes.push(am5xy.DateAxis.new(root, {
    baseInterval: { timeUnit: 'day', count: 1 },
    renderer: am5xy.AxisRendererX.new(root, { minGridDistance: 60 }),
    tooltip: am5.Tooltip.new(root, {}),
  }));
  xAxis.get('renderer').labels.template.setAll({ fill: am5.color(0x64748B), fontSize: 11 });
  xAxis.get('renderer').grid.template.set('strokeOpacity', 0);
  xAxis.set('numberFormat', 'MMM d');

  const SYM = (typeof curSym === 'function') ? curSym() : '₱';
  const yAxis = chart.yAxes.push(am5xy.ValueAxis.new(root, {
    renderer: am5xy.AxisRendererY.new(root, {}),
    numberFormatter: am5.NumberFormatter.new(root, { numberFormat: "'" + SYM + "'#,###", numericFields: ['value'] }),
  }));
  yAxis.set('min', 0);
  yAxis.get('renderer').grid.template.setAll({ stroke: am5.color(0xE2E8F0), strokeOpacity: 1 });
  yAxis.get('renderer').labels.template.setAll({ fill: am5.color(0x64748B), fontSize: 11 });

  // A line needs >= 2 days; with a single day of data, columns tell the story better.
  const useLine = data.length > 1;
  const tooltip = am5.Tooltip.new(root, { labelText: '[bold {dateX.formatDate("MMM d, yyyy")}]\n' + SYM + '{valueY} throughput' });
  let series;
  if (useLine) {
    series = chart.series.push(am5xy.LineSeries.new(root, {
      name: 'Daily throughput', xAxis, yAxis, valueYField: 'value', valueXField: 'date', clustered: false,
      stroke: am5.color(0x2563EB), fill: am5.color(0x2563EB), strokeWidth: 2.5, tooltip,
    }));
    // Smooth curve through daily points (SmoothedXYSeries isn't in this build)
    series.setAll({ tensionX: 0.7, tensionY: 0.7 });
    series.strokes.template.setAll({ tooltipText: undefined });
    series.fills.template.setAll({ fillOpacity: 0.08, visible: true });
    series.bullets.push(r => am5.Circle.new(r, { radius: 4, fill: am5.color(0x2563EB), stroke: am5.color(0xFFFFFF), strokeWidth: 2 }));
  } else {
    series = chart.series.push(am5xy.ColumnSeries.new(root, {
      name: 'Daily throughput', xAxis, yAxis, valueYField: 'value', valueXField: 'date', clustered: false, tooltip,
    }));
    series.columns.template.setAll({ width: am5.percent(42), maxWidth: 90, strokeOpacity: 0, cornerRadiusTR: 6, cornerRadiusTL: 6, fill: am5.color(0x2563EB) });
  }

  if (!data.length) {
    chart.children.push(am5.Label.new(root, {
      text: 'No dated stock movements yet — throughput will chart here as you sell and adjust stock.',
      fill: am5.color(0x64748B), fontSize: 13, x: am5.percent(50), centerX: am5.percent(50), y: 20,
    }));
  }
  series.data.setAll(data);
  chart.set('cursor', am5xy.XYCursor.new(root, { behavior: 'none' }));
  // No entrance animation (see charts.js) — instant, reliable final render.
  setTimeout(() => { try { root.resize(); } catch {} }, 60);
}

/* ---------- Ledger ---------- */
async function loadLedger() {
  try { cachedLedger = await api('/api/ledger?limit=20'); } catch { cachedLedger = []; }
  const tb = $('#ledgerTable tbody');
  // GET /api/ledger returns {created_at, sku, product, change, unit_cost, type, ref, notes}
  const nameOf = l => l.product || l.sku || (cachedProducts.find(p => p.id === l.product_id) || {}).name || '—';
  tb.innerHTML = cachedLedger.length ? cachedLedger.map(l => {
    const change = l.change ?? l.quantity_change ?? 0;
    return `
    <tr><td>${escapeHtml(nameOf(l))}</td>
    <td class="num ${Number(change) < 0 ? 'qty-neg' : 'qty-pos'}">${fmtNum(change)}</td>
    <td>${escapeHtml(titleCase(l.type || l.movement_type || '—'))}</td>
    <td>${escapeHtml(String(l.ref || l.reference_id || '—').slice(0, 12))}</td>
    <td>${escapeHtml(l.notes || '—')}</td></tr>`;
  }).join('')
    : '<tr><td colspan="5" class="empty-cell">No ledger movements yet.</td></tr>';
  animateRows(tb);
}
