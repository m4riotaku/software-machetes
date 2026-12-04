// Actividad misionera: cada iglesia reporta por mes (o trimestre) a cuántas
// personas visitó, enfermos atendidos, nuevos contactos y estudios bíblicos.
import { h, icon, clear, fmtMonth, formData, fmtNumber } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { activeChurchOptions, churches, store, inScope } from '../lib/store.js';
import { pageHead, table, skeletonTable, emptyState, errorState, drawer, field, input, select, textarea, segmented, submitForm, toast } from '../lib/ui.js';

const METRICS = [
  ['personas_visitadas', 'Personas visitadas', 'users'],
  ['enfermos_visitados', 'Enfermos visitados', 'heart-pulse'],
  ['nuevos_contactos', 'Nuevos contactos', 'user-plus'],
  ['estudios_biblicos', 'Estudios bíblicos', 'book-open'],
  ['bautizos_reportados', 'Bautismos', 'droplets'],
];

export async function render({ page, isCurrent }) {
  const results = h('div');
  clear(page, pageHead({ title: 'Actividad *misionera*', sub: 'Reporte mensual de visitas y contactos. Los nuevos interesados ingresan como feligreses de Escuela Sabática.',
    actions: [h('button', { class: 'btn btn-primary', onclick: () => form(null, load) }, icon('plus'), 'Nuevo reporte')] }), results);

  async function load() {
    clear(results, skeletonTable(6, 5));
    try {
      const [rows, list] = await Promise.all([api.all('/api/actividades').then((r) => inScope(r, 'iglesia_id')), churches()]);
      if (!isCurrent()) return;
      rows.sort((a, b) => String(b.periodo_inicio).localeCompare(String(a.periodo_inicio)));
      const totals = Object.fromEntries(METRICS.map(([k]) => [k, rows.reduce((s, r) => s + Number(r[k] || 0), 0)]));
      clear(results,
        rows.length > 0 && h('div', { class: 'stat-strip', style: { gridTemplateColumns: 'repeat(5, minmax(0,1fr))', marginBottom: '24px' } },
          METRICS.map(([k, label]) => h('div', { class: 'stat' }, h('div', { class: 'label' }, label), h('div', { class: 'value' }, fmtNumber(totals[k]))))),
        table({
          rows,
          onRow: (r) => form(r, load),
          columns: [
            { label: 'Periodo', render: (r) => h('div', null, h('div', { style: { fontWeight: 500, textTransform: 'capitalize' } }, fmtMonth(r.periodo_inicio)), h('div', { class: 'muted', style: { fontSize: 'var(--text-xs)' } }, r.periodo_tipo === 'TRIMESTRAL' ? 'Trimestral' : 'Mensual')) },
            { label: 'Iglesia', render: (r) => list.find((c) => c.id === r.iglesia_id)?.nombre || '—' },
            ...METRICS.slice(0, 4).map(([k, label]) => ({ label, class: 'num hide-sm', render: (r) => fmtNumber(r[k]) })),
            { label: 'Bautismos', class: 'num', render: (r) => fmtNumber(r.bautizos_reportados) },
          ],
          empty: emptyState({ icon: 'footprints', title: 'Sin reportes misioneros', text: 'Registre lo que la iglesia hizo este mes: visitas, enfermos atendidos y nuevos contactos.' }),
        }));
    } catch (err) { clear(results, errorState(err, load)); }
  }
  load();
}

async function form(row, done) {
  const churchOpts = await activeChurchOptions();
  const now = new Date();
  const month = h('input', { class: 'input', type: 'month', name: '_mes', required: true, value: row ? row.periodo_inicio.slice(0, 7) : `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`, disabled: !!row });
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'mis-form' }, row ? 'Guardar cambios' : 'Registrar reporte');
  const el = h('form', { id: 'mis-form', style: { display: 'grid', gap: '20px' } },
    h('div', { class: 'form-grid' },
      field('Iglesia', select({ name: 'iglesia_id', required: true, disabled: !!row, value: row?.iglesia_id ?? (store.scope?.nivel === 5 ? store.scope.id : '') }, churchOpts, { placeholder: 'Seleccione' }), { required: true }),
      field('Mes', month, { required: true, hint: row ? 'Para corregir la iglesia o el periodo, registre un reporte nuevo.' : 'Para un reporte trimestral elija el primer mes del trimestre.' }),
      !row && h('div', { class: 'field span-2' }, h('span', { class: 'label' }, 'Tipo de periodo'), segmented('periodo_tipo', [{ value: 'MENSUAL', label: 'Mensual' }, { value: 'TRIMESTRAL', label: 'Trimestral' }], 'MENSUAL'))),
    h('div', { class: 'form-grid cols-3' }, METRICS.map(([k, label]) => field(label, input({ name: k, type: 'number', min: 0, step: 1, value: row?.[k] ?? 0, class: 'input num' })))),
    field('Informe', textarea({ name: 'informe', rows: 3, value: row?.informe || '', placeholder: 'Qué se hizo: campañas, visitas al hospital, grupos pequeños…' })),
    field('Plan de seguimiento', textarea({ name: 'plan_seguimiento', rows: 2, value: row?.plan_seguimiento || '' })));
  const d = drawer({ title: row ? 'Reporte misionero' : 'Nuevo reporte misionero', subtitle: row ? fmtMonth(row.periodo_inicio) : undefined, body: el, wide: true,
    foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  el.addEventListener('submit', async (e) => {
    e.preventDefault(); if (!el.reportValidity()) return;
    const data = formData(el);
    for (const [k] of METRICS) data[k] = Number(data[k] || 0);
    delete data._mes;
    try {
      if (row) {
        delete data.iglesia_id; delete data.periodo_tipo;
        await submitForm(el, submit, () => api.patch(`/api/actividades/${row.id}`, { ...data, version_fila: row.version_fila }));
      } else {
        await submitForm(el, submit, () => api.post('/api/actividades', { ...data, iglesia_id: Number(data.iglesia_id), periodo_inicio: `${month.value}-01` }));
      }
      d.close(); toast(row ? 'Reporte actualizado' : 'Reporte registrado'); done();
    } catch { /* mostrado */ }
  });
}
