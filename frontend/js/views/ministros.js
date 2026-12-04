// Pastores y ancianos. Los internos se toman de la feligresía (son
// feligreses bautizados, no usuarios del sistema) y tienen vigencias por
// unidad; los externos o invitados se registran con sus datos básicos.
import { h, icon, clear, fmtDate, formData, today, fullName } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { ministers, catalog, invalidate, units, searchMembers, FUNCION, ORIGEN } from '../lib/store.js';
import { pageHead, tabs, table, skeletonTable, emptyState, errorState, drawer, field, input, select, segmented, picker, submitForm, toast, confirmDialog, openMenu, notice } from '../lib/ui.js';

export async function render({ page, isCurrent }) {
  let origen = 'INTERNO';
  const tabsBox = h('div');
  const results = h('div');
  clear(page,
    pageHead({ title: 'Pastores *y ancianos*', sub: 'Los pastores internos son feligreses con un cargo eclesiástico vigente; los externos son invitados que no pertenecen a la organización.',
      actions: [h('button', { class: 'btn btn-primary', onclick: () => create(load) }, icon('user-plus'), 'Registrar ministro')] }),
    tabsBox, results);
  const paintTabs = () => clear(tabsBox, tabs([{ id: 'INTERNO', label: 'Internos' }, { id: 'EXTERNO', label: 'Externos e invitados' }], origen, (id) => { origen = id; paintTabs(); load(); }));
  paintTabs();

  async function load() {
    clear(results, skeletonTable(4, 4));
    invalidate('ministers');
    try {
      const [list, unitList] = await Promise.all([ministers(), units()]);
      const rows = list.filter((m) => m.origen === origen);
      const terms = Object.fromEntries(await Promise.all(rows.map(async (m) => [m.id, m.origen === 'INTERNO' ? await api.get(`/api/catalogos/ministros/${m.id}/vigencias`).catch(() => []) : []])));
      if (!isCurrent()) return;
      const t = today();
      clear(results, table({
        rows,
        onRow: (m) => detail(m, terms[m.id], unitList, load),
        columns: [
          { label: 'Nombre', render: (m) => h('div', { class: 'cell-person' }, h('span', { class: 'avatar' }, `${m.nombres[0]}${m.apellidos[0]}`), h('div', null, h('div', { class: 'name' }, `${m.nombres} ${m.apellidos}`), h('div', { class: 'sub' }, m.numero_documento ? `${m.tipo_documento} ${m.numero_documento}` : m.pais_codigo))) },
          { label: 'Función', render: (m) => FUNCION[m.funcion] || m.funcion },
          origen === 'INTERNO'
            ? { label: 'Cargo eclesiástico', render: (m) => { const v = terms[m.id].find((x) => x.fecha_desde <= t && (!x.fecha_hasta || x.fecha_hasta >= t)); return v ? h('span', { class: 'badge ok' }, `Vigente · ${unitList.find((u) => u.id === v.unidad_id)?.nombre || ''}`) : h('span', { class: 'badge plain' }, 'Sin vigencia actual'); } }
            : { label: 'País', render: (m) => m.pais_codigo },
          { label: h('span', { class: 'sr-only' }, 'Abrir'), class: 'actions', render: () => icon('chevron-right', 'row-chevron') },
        ],
        empty: emptyState({ icon: 'book-open', title: origen === 'INTERNO' ? 'Sin pastores internos' : 'Sin ministros externos', text: origen === 'INTERNO' ? 'Registre a los pastores y ancianos de la organización a partir de la ficha de feligrés.' : 'Registre a los pastores invitados que realizan bautismos.' }),
      }));
    } catch (err) { clear(results, errorState(err, load)); }
  }
  load();
}

async function create(done) {
  const [countries, docTypes] = await Promise.all([catalog('paises'), catalog('tipos-identificacion')]);
  const nameBox = h('div', { class: 'form-grid' });
  const fromMember = picker({ name: '_feligres', placeholder: 'Buscar feligrés bautizado', search: (term) => searchMembers(term, { filter: (r) => (r.condicion !== 'BAUTIZADO' ? 'Debe estar bautizado' : r.situacion === 'BAJA' ? 'Está de baja' : null) }),
    onChange: (opt) => {
      if (!opt) return;
      const r = opt.data;
      form.nombres.value = r.nombres; form.apellidos.value = [r.apellido_paterno, r.apellido_materno].filter(Boolean).join(' ');
      form.tipo_documento.value = r.tipo_documento; form.numero_documento.value = r.numero_documento;
    } });
  const memberField = field('Feligrés', fromMember, { hint: 'Un pastor interno no es usuario del sistema: es un feligrés con cargo eclesiástico.' });
  const funcion = select({ name: 'funcion', value: 'PASTOR' }, Object.entries(FUNCION).map(([value, label]) => ({ value, label })));
  const form = h('form', { id: 'min-form', style: { display: 'grid', gap: '18px' } },
    h('div', { class: 'field' }, h('span', { class: 'label' }, 'Origen'), segmented('origen', [{ value: 'INTERNO', label: 'Interno' }, { value: 'EXTERNO', label: 'Externo o invitado' }], 'INTERNO', (v) => { memberField.hidden = v !== 'INTERNO'; funcion.value = v === 'INTERNO' ? 'PASTOR' : 'PASTOR_INVITADO'; })),
    memberField, nameBox);
  nameBox.append(
    field('Nombres', input({ name: 'nombres', required: true }), { required: true }),
    field('Apellidos', input({ name: 'apellidos', required: true }), { required: true }),
    field('Función', funcion),
    field('País', select({ name: 'pais_codigo', value: 'PE' }, countries.map((c) => ({ value: c.codigo_iso2, label: c.nombre })))),
    field('Tipo de documento', select({ name: 'tipo_documento' }, docTypes.map((t) => ({ value: t.codigo, label: t.nombre })), { placeholder: 'Sin documento' })),
    field('Número de documento', input({ name: 'numero_documento' })));
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'min-form' }, 'Registrar');
  const d = drawer({ title: 'Registrar ministro', body: form, foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (e) => {
    e.preventDefault(); if (!form.reportValidity()) return;
    const data = formData(form); delete data._feligres;
    if (data.numero_documento) data.pais_documento_codigo = data.pais_codigo; else { delete data.tipo_documento; delete data.numero_documento; }
    try {
      await submitForm(form, submit, () => api.post('/api/catalogos/ministros', data));
      d.close(); invalidate('ministers'); toast('Ministro registrado', { sub: data.origen === 'INTERNO' ? 'Agregue su vigencia para que pueda figurar en los bautismos.' : undefined }); done();
    } catch { /* mostrado */ }
  });
}

function detail(m, terms, unitList, done) {
  const body = h('div', { style: { display: 'grid', gap: '22px' } },
    h('dl', { class: 'facts' },
      h('div', null, h('dt', null, 'Función'), h('dd', null, FUNCION[m.funcion])),
      h('div', null, h('dt', null, 'Origen'), h('dd', null, ORIGEN[m.origen])),
      h('div', null, h('dt', null, 'País'), h('dd', null, m.pais_codigo)),
      h('div', null, h('dt', null, 'Documento'), h('dd', null, m.numero_documento ? `${m.tipo_documento} ${m.numero_documento}` : '—'))),
    m.origen === 'INTERNO' ? h('section', null,
      h('div', { class: 'section-head' }, h('h3', { class: 'section-title', style: { fontSize: 'var(--text-md)' } }, 'Vigencias del cargo eclesiástico'),
        h('div', { class: 'right' }, h('button', { class: 'btn btn-sm', onclick: () => addTerm(m, unitList, () => { d.close(); done(); }) }, icon('plus', 'icon-sm'), 'Agregar vigencia'))),
      terms.length ? h('ol', { class: 'timeline' }, terms.slice().sort((a, b) => b.fecha_desde.localeCompare(a.fecha_desde)).map((v) => h('li', null,
        h('span', { class: `node ${!v.fecha_hasta || v.fecha_hasta >= today() ? 'bautizado' : ''}` }, icon('calendar-range')),
        h('div', null, h('div', { class: 't-title' }, unitList.find((u) => u.id === v.unidad_id)?.nombre || '—'), h('div', { class: 't-meta' }, `${fmtDate(v.fecha_desde)} – ${v.fecha_hasta ? fmtDate(v.fecha_hasta) : 'sin fecha de término'}`)))))
        : notice('warn', 'Sin vigencias: no aparecerá como opción al registrar bautismos.'))
      : notice('info', 'Los ministros externos no necesitan vigencia y siempre pueden elegirse al registrar un bautismo.'));
  const more = h('button', { class: 'btn btn-ghost', onclick: () => openMenu(more, [{ text: 'Archivar ministro', icon: 'archive', danger: true, onSelect: () => confirmDialog({
    title: 'Archivar ministro', message: 'Dejará de aparecer en los selectores. Los bautismos ya registrados no cambian.', confirmText: 'Archivar', danger: true,
    fields: field('Motivo', input({ name: 'motivo', required: true }), { required: true }),
    onConfirm: async (f) => { const { motivo } = formData(f); if (!motivo) throw new Error('Indique el motivo.'); await api.post(`/api/catalogos/ministros/${m.id}/archivar`, { motivo }); d.close(); toast('Ministro archivado'); done(); } }) }], { align: 'left' }) }, 'Más', icon('chevron-down', 'icon-sm'));
  const d = drawer({ title: `${m.nombres} ${m.apellidos}`, subtitle: `${FUNCION[m.funcion]} ${ORIGEN[m.origen].toLowerCase()}`, body, foot: [more, h('span', { style: { flex: 1 } }), h('button', { class: 'btn', onclick: () => d.close() }, 'Cerrar')] });
}

function addTerm(m, unitList, done) {
  confirmDialog({ title: 'Agregar vigencia', message: `Periodo en que ${m.nombres} ejerce el cargo eclesiástico.`, confirmText: 'Agregar',
    fields: h('div', { style: { display: 'grid', gap: '14px' } },
      field('Unidad', select({ name: 'unidad_id', required: true }, unitList.filter((u) => u.nivel >= 3).map((u) => ({ value: u.id, label: u.nombre })), { placeholder: 'Seleccione' }), { required: true }),
      h('div', { class: 'form-grid' }, field('Desde', input({ name: 'fecha_desde', type: 'date', required: true }), { required: true }), field('Hasta', input({ name: 'fecha_hasta', type: 'date' }), { hint: 'Vacío si sigue vigente' }))),
    onConfirm: async (f) => {
      const data = formData(f);
      if (!data.unidad_id || !data.fecha_desde) throw new Error('Complete la unidad y la fecha de inicio.');
      await api.post(`/api/catalogos/ministros/${m.id}/vigencias`, { ...data, unidad_id: Number(data.unidad_id) });
      toast('Vigencia registrada'); done();
    } });
}

