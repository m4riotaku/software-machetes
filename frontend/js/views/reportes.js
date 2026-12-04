// Reportes con vista previa y exportación a Excel o PDF (backend real).
import { h, icon, clear, fmtNumber, fmtMoney, fmtDate, today, CONDICION, SITUACION, NIVEL } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { store, units } from '../lib/store.js';
import { pageHead, tabs, table, skeletonTable, emptyState, errorState, field, input, select, toast, toastError, busy } from '../lib/ui.js';

const REPORTS = [
  { id: 'FELIGRESIA', label: 'Feligresía', icon: 'users', filters: ['condicion', 'situacion', 'corte'], sub: 'Listado de feligreses de la unidad a una fecha de corte.' },
  { id: 'CONDICION', label: 'Bautizados vs. Escuela Sabática', icon: 'chart-pie', filters: ['corte'], sub: 'Composición de la feligresía por condición y situación.' },
  { id: 'APORTES', label: 'Diezmos y aportes', icon: 'hand-coins', filters: ['desde', 'hasta'], sub: 'Totales por iglesia, concepto y moneda en el rango elegido.' },
  { id: 'MISION_TRIMESTRAL', label: 'Misión trimestral', icon: 'footprints', filters: ['desde', 'hasta'], sub: 'Actividad misionera agregada por iglesia y trimestre.' },
  { id: 'MISION_SEMESTRAL', label: 'Misión semestral', icon: 'footprints', filters: ['desde', 'hasta'], sub: 'Actividad misionera agregada por distrito y semestre.' },
  { id: 'OFICIALES', label: 'Oficiales vigentes', icon: 'award', filters: ['corte'], sub: 'Quién ocupa cada cargo a la fecha de corte.' },
];

const LABELS = { nombres: 'Nombres', apellido_paterno: 'Ap. paterno', apellido_materno: 'Ap. materno', iglesia: 'Iglesia', condicion: 'Condición', situacion: 'Situación', total: 'Total',
  concepto: 'Concepto', moneda: 'Moneda', operaciones: 'Operaciones', agrupacion: 'Agrupación', anio: 'Año', periodo: 'Periodo', personas_visitadas: 'Visitas', enfermos_visitados: 'Enfermos',
  nuevos_contactos: 'Contactos', estudios_biblicos: 'Estudios', bautizos_reportados: 'Bautismos', unidad: 'Unidad', cargo: 'Cargo', oficial: 'Oficial', fecha_inicio: 'Inicio', fecha_hasta: 'Hasta', nivel: 'Nivel' };
const HIDDEN = new Set(['id', 'unidad_id', 'agrupacion_id', 'fecha_cese']);
const CONCEPTO = { DIEZMO: 'Diezmo', OFRENDA: 'Ofrenda' };
const NUMERIC = new Set(['total', 'operaciones', 'personas_visitadas', 'enfermos_visitados', 'nuevos_contactos', 'estudios_biblicos', 'bautizos_reportados']);

// Cómo mostrar cada columna (el backend devuelve códigos y fechas ISO).
function cell(c, r, def) {
  const v = r[c];
  if (v === null || v === undefined || v === '') return '—';
  if (c === 'condicion') return CONDICION[v]?.label || v;
  if (c === 'situacion') return SITUACION[v]?.label || v;
  if (c === 'concepto') return CONCEPTO[v] || v;
  if (c === 'nivel') return NIVEL[v] || v;
  if (c === 'anio') return String(v);
  if (c === 'periodo') return def.id === 'MISION_SEMESTRAL' ? `${v}.º semestre` : `${v}.º trimestre`;
  if (c === 'total' && r.moneda) return fmtMoney(v, r.moneda);
  if (/^fecha/.test(c)) return fmtDate(v);
  return typeof v === 'number' ? fmtNumber(v) : v;
}

export async function render({ page }) {
  let current = REPORTS[0].id;
  const tabsBox = h('div');
  const body = h('div');
  clear(page, pageHead({ title: 'Reportes *de la unidad*', sub: `Calculados sobre ${store.scope?.nombre || 'la unidad activa'} y todo lo que depende de ella.` }), tabsBox, body);
  const paint = () => { clear(tabsBox, tabs(REPORTS.map((r) => ({ id: r.id, label: r.label })), current, (id) => { current = id; paint(); })); report(body, REPORTS.find((r) => r.id === current)); };
  paint();
}

async function report(body, def) {
  const year = new Date().getFullYear();
  const unitList = await units();
  const controls = {
    unidad_id: select({ 'aria-label': 'Unidad', value: store.scope?.id }, unitList.filter((u) => u.nivel <= 5).map((u) => ({ value: u.id, label: u.nombre }))),
    corte: input({ type: 'date', value: today(), max: today() }),
    desde: input({ type: 'date', value: `${year}-01-01` }),
    hasta: input({ type: 'date', value: today() }),
    condicion: select({}, Object.entries(CONDICION).map(([value, v]) => ({ value, label: v.label })), { placeholder: 'Todas' }),
    situacion: select({}, Object.entries(SITUACION).map(([value, v]) => ({ value, label: v.label })), { placeholder: 'Todas' }),
  };
  const names = { unidad_id: 'Unidad', corte: 'Fecha de corte', desde: 'Desde', hasta: 'Hasta', condicion: 'Condición', situacion: 'Situación' };
  const results = h('div');
  const filters = () => Object.fromEntries(['unidad_id', ...def.filters].map((k) => [k, controls[k].value || undefined]));
  const run = h('button', { class: 'btn btn-primary', onclick: () => preview() }, icon('play'), 'Generar');
  const exp = (formato) => h('button', { class: 'btn', onclick: (e) => busy(e.currentTarget, async () => {
    try {
      const f = filters();
      const res = await api.post(`/api/reportes/${def.id}/exportaciones`, { formato, filtros: f });
      await api.download(res.descarga, `${def.id.toLowerCase()}.${formato.toLowerCase()}`);
      toast(`Exportado: ${res.filas} filas`);
    } catch (err) { toastError(err); }
  }) }, icon(formato === 'PDF' ? 'file-text' : 'file-spreadsheet'), formato === 'PDF' ? 'PDF' : 'Excel');

  clear(body,
    h('p', { class: 'muted', style: { marginBottom: '16px' } }, def.sub),
    h('div', { style: { display: 'flex', gap: '12px', flexWrap: 'wrap', alignItems: 'flex-end', marginBottom: '20px' } },
      ['unidad_id', ...def.filters].map((k) => h('div', { style: { minWidth: k === 'unidad_id' ? '260px' : '160px' } }, field(names[k], controls[k]))),
      run, h('div', { style: { marginLeft: 'auto', display: 'flex', gap: '8px' } }, exp('XLSX'), exp('PDF'))),
    results);

  async function preview() {
    clear(results, skeletonTable(5, 6));
    try {
      const res = await api.get(`/api/reportes/${def.id}`, { ...filters(), limite: 200 });
      const cols = (res.columnas || []).filter((c) => !HIDDEN.has(c));
      if (def.id === 'CONDICION') { clear(results, conditionChart(res.filas)); return; }
      clear(results, table({
        rows: res.filas,
        columns: cols.map((c) => ({ label: LABELS[c] || c, class: NUMERIC.has(c) ? 'num' : '', render: (r) => cell(c, r, def) })),
        empty: emptyState({ icon: 'chart-column', title: 'Sin datos para esos filtros', text: 'Amplíe el rango de fechas o elija una unidad superior.' }),
        foot: `${res.filas.length} filas en la vista previa`,
      }));
    } catch (err) { clear(results, errorState(err, preview)); }
  }
  preview();
}

function conditionChart(rows) {
  const get = (c, s) => rows.filter((r) => r.condicion === c && r.situacion === s).reduce((a, r) => a + Number(r.total), 0);
  const data = [
    ['Bautizados en alta', get('BAUTIZADO', 'ALTA'), 'var(--accent)'],
    ['Escuela Sabática en alta', get('ESCUELA_SABATICA', 'ALTA'), 'var(--ochre)'],
    ['Bautizados de baja', get('BAUTIZADO', 'BAJA'), 'var(--rust)'],
    ['Escuela Sabática de baja', get('ESCUELA_SABATICA', 'BAJA'), 'var(--ink-4)'],
  ];
  const max = Math.max(1, ...data.map((d) => d[1]));
  if (!data.some((d) => d[1])) return emptyState({ icon: 'chart-pie', title: 'Sin feligreses en la unidad' });
  return h('div', { class: 'panel panel-pad' }, h('div', { class: 'bars' }, data.map(([label, v, color], i) => h('div', { class: 'bar-row' },
    h('span', null, label), h('div', { class: 'track' }, h('div', { class: 'fill', style: { width: `${(v / max) * 100}%`, background: color, animationDelay: `${i * 60}ms` } })), h('span', { class: 'v' }, fmtNumber(v))))));
}
