/* amCharts 5 (vendored locally in vendor/, works offline — see
   https://live.amcharts.com/ ). Single honest series: retail value on hand
   per product. Amber when at/below reorder level, industrial blue otherwise. */
let imsChartRoot = null;
function drawChart() {
  const el = $('#mainChart'); if (!el || !window.am5 || !window.am5xy) return;
  if (imsChartRoot) { imsChartRoot.dispose(); imsChartRoot = null; }
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const root = am5.Root.new(el);
  imsChartRoot = root;
  root.setThemes([]); // booklet locks the light theme; no amCharts theme override

  const chart = root.container.children.push(am5xy.XYChart.new(root, {
    panX: false, panY: false, wheelX: 'none', wheelY: 'none', layout: root.verticalLayout,
  }));

  const xAxis = chart.xAxes.push(am5xy.CategoryAxis.new(root, {
    categoryField: 'category',
    renderer: am5xy.AxisRendererX.new(root, { minGridDistance: 24, cellStartLocation: 0.2, cellEndLocation: 0.8 }),
    tooltip: am5.Tooltip.new(root, {}),
  }));
  xAxis.get('renderer').labels.template.setAll({ fill: am5.color(0x475569), fontSize: 11 });
  xAxis.get('renderer').grid.template.set('strokeOpacity', 0);

  const SYM = (typeof curSym === 'function') ? curSym() : '₱';
  const yAxis = chart.yAxes.push(am5xy.ValueAxis.new(root, {
    renderer: am5xy.AxisRendererY.new(root, {}),
    numberFormatter: am5.NumberFormatter.new(root, { numberFormat: "'" + SYM + "'#,###", numericFields: ['value'] }),
  }));
  yAxis.set('min', 0); // never zoom the axis: values must start at zero
  yAxis.get('renderer').grid.template.setAll({ stroke: am5.color(0xE2E8F0), strokeOpacity: 1 });
  yAxis.get('renderer').labels.template.setAll({ fill: am5.color(0x64748B), fontSize: 11 });

  const series = chart.series.push(am5xy.ColumnSeries.new(root, {
    name: 'Retail value on hand', xAxis, yAxis, valueYField: 'value', categoryXField: 'category', clustered: false,
    tooltip: am5.Tooltip.new(root, {
      labelText: '[bold {categoryX}]\nValue: ' + SYM + '{valueY}\nStock: {stock} × ' + SYM + '{price}\n{status}',
      paddingTop: 8, paddingBottom: 8, paddingLeft: 12, paddingRight: 12,
    }),
  }));
  series.columns.template.setAll({ width: am5.percent(58), maxWidth: 90, strokeOpacity: 0, cornerRadiusTR: 6, cornerRadiusTL: 6 });
  series.columns.template.adapters.add('fill', (fill, target) =>
    target.dataItem?.dataContext?.low ? am5.color(0xD97706) : am5.color(0x2563EB));
  series.columns.template.adapters.add('stroke', (stroke, target) =>
    target.dataItem?.dataContext?.low ? am5.color(0xD97706) : am5.color(0x2563EB));
  series.set('cursorOverStyle', 'pointer');

  const data = cachedProducts.map(p => ({
    category: p.name || p.sku || '—',
    value: Number(p.stock || 0) * Number(p.retail_price || 0),
    stock: fmtNum(p.stock), price: fmtNum(p.retail_price),
    status: isLow(p) ? `Low stock (reorder at ${fmtNum(p.reorder_level)})` : 'In stock',
    low: isLow(p),
  }));
  xAxis.data.setAll(data);
  series.data.setAll(data);

  if (!data.length) {
    chart.children.push(am5.Label.new(root, {
      text: 'No products yet — add one from Inventory to see value on hand.',
      fill: am5.color(0x64748B), fontSize: 13, x: am5.percent(50), centerX: am5.percent(50), y: 20,
    }));
  }
  chart.set('cursor', am5xy.XYCursor.new(root, {}));
  // No entrance animation: when a chart is (re)created during a view switch +
  // fade-in, amCharts can measure a transient size and leave bars unpainted.
  // Instant final-state rendering is also calmer for a daily-use data tool.
  setTimeout(() => { try { root.resize(); } catch {} }, 60);
}
