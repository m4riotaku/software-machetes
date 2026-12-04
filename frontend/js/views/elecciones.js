// Juntas de nombramiento (elecciones) y cargos de la directiva. Solo un
// feligrés bautizado y en alta puede ser nombrado; el historial de cargos
// queda visible en la ficha de cada persona.
import { h, icon, clear, fmtDate, formData, today, fullName, personAvatar } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { units, positions, invalidate, store, searchMembers, inScope } from '../lib/store.js';
import { pageHead, tabs, table, skeletonTable, emptyState, errorState, drawer, field, input, select, textarea, picker, submitForm, toast, confirmDialog, notice } from '../lib/ui.js';

export async function render({ page, isCurrent }) {
  let current = 'elecciones';
  const tabsBox = h('div');
  const body = h('div');
  const action = h('div');
  clear(page, pageHead({ title: 'Cargos *y elecciones*', sub: 'Cada junta de nombramientos define un periodo; dentro de él se asignan los oficiales de la directiva.', actions: action }), tabsBox, body);
  const paint = () => {
    clear(tabsBox, tabs([{ id: 'elecciones', label: 'Juntas de nombramiento' }, { id: 'cargos', label: 'Catálogo de cargos' }], current, (id) => { current = id; paint(); }));
    clear(action, current === 'elecciones'
      ? h('button', { class: 'btn btn-primary', onclick: () => newElection(() => paint()) }, icon('plus'), 'Nueva elección')
      : h('button', { class: 'btn btn-primary', onclick: () => newPosition(() => paint()) }, icon('plus'), 'Nuevo cargo'));
    (current === 'elecciones' ? elections : catalogView)(body, isCurrent);
  };
  paint();
}

async function elections(body, isCurrent) {
  clear(body, skeletonTable(4, 4));
  try {
    const [rows, unitList] = await Promise.all([api.all('/api/elecciones').then((r) => inScope(r, 'unidad_id')), units()]);
    if (!isCurrent()) return;
    rows.sort((a, b) => String(b.fecha_desde).localeCompare(String(a.fecha_desde)));
    const t = today();
    clear(body, table({
      rows,
      onRow: (e) => detail(e.id, unitList, () => elections(body, isCurrent)),
      columns: [
        { label: 'Unidad', render: (e) => h('div', null, h('div', { style: { fontWeight: 500 } }, unitList.find((u) => u.id === e.unidad_id)?.nombre || '—'), e.observaciones && h('div', { class: 'muted', style: { fontSize: 'var(--text-xs)' } }, e.observaciones)) },
        { label: 'Periodo', render: (e) => `${fmtDate(e.fecha_desde)} – ${fmtDate(e.fecha_hasta)}`, class: 'num' },
        { label: 'Elegida el', render: (e) => fmtDate(e.fecha_eleccion), class: 'hide-sm num' },
        { label: 'Estado', render: (e) => (e.fecha_hasta >= t && e.fecha_desde <= t ? h('span', { class: 'badge ok' }, 'En curso') : e.fecha_desde > t ? h('span', { class: 'badge pendiente' }, 'Próxima') : h('span', { class: 'badge plain' }, 'Concluida')) },
        { label: h('span', { class: 'sr-only' }, 'Abrir'), class: 'actions', render: () => icon('chevron-right', 'row-chevron') },
      ],
      empty: emptyState({ icon: 'vote', title: 'Sin elecciones registradas', text: 'Registre la junta de nombramientos (por ejemplo, cada tres años se elige al secretario) y luego asigne a los oficiales.' }),
    }));
  } catch (err) { clear(body, errorState(err, () => elections(body, isCurrent))); }
}

async function detail(id, unitList, refresh) {
  const e = await api.get(`/api/elecciones/${id}`);
  const unitName = unitList.find((u) => u.id === e.unidad_id)?.nombre || '—';
  const list = h('div');
  const paintList = () => clear(list, e.oficiales.length ? table({
    rows: e.oficiales,
    columns: [
      { label: 'Cargo', render: (o) => h('span', { style: { fontWeight: 500 } }, o.cargo) },
      { label: 'Oficial', render: (o) => h('a', { href: `#/feligreses/${o.feligres_id}`, class: 'cell-person', style: { textDecoration: 'none', color: 'inherit' }, onclick: () => d.close() }, personAvatar({ ...o, condicion: 'BAUTIZADO' }), h('span', null, fullName(o))) },
      { label: 'Estado', render: (o) => (o.fecha_cese ? h('span', { class: 'badge plain', title: o.motivo_cese || '' }, `Cesó ${fmtDate(o.fecha_cese)}`) : h('span', { class: 'badge ok' }, `Desde ${fmtDate(o.fecha_inicio)}`)) },
      { label: h('span', { class: 'sr-only' }, 'Acciones'), class: 'actions', render: (o) => !o.fecha_cese && h('button', { class: 'btn btn-ghost btn-sm', onclick: () => endOfficial(e, o, reload) }, 'Registrar cese') },
    ],
  }) : emptyState({ icon: 'award', title: 'Sin oficiales nombrados', text: 'Asigne el primer cargo de esta junta.' }));
  async function reload() { Object.assign(e, await api.get(`/api/elecciones/${id}`)); paintList(); refresh(); }
  paintList();
  const d = drawer({ title: unitName, subtitle: `Periodo ${fmtDate(e.fecha_desde)} – ${fmtDate(e.fecha_hasta)} · elegida el ${fmtDate(e.fecha_eleccion)}`, wide: true,
    body: h('div', { style: { display: 'grid', gap: '16px' } }, notice('info', `Solo pueden nombrarse feligreses bautizados y en alta al ${fmtDate(e.fecha_eleccion, true)}, fecha de la elección.`), list),
    foot: [h('button', { class: 'btn', onclick: () => d.close() }, 'Cerrar'), h('button', { class: 'btn btn-primary', onclick: () => assign(e, reload) }, icon('user-plus'), 'Asignar cargo')] });
}

async function assign(e, done) {
  const cargos = await positions();
  const who = picker({ name: 'feligres_id', placeholder: 'Buscar feligrés', search: (term) => searchMembers(term, { filter: (r) => (r.condicion !== 'BAUTIZADO' ? 'Escuela Sabática: no puede ocupar cargos' : r.situacion === 'BAJA' ? 'Está de baja' : null) }) });
  await confirmDialog({
    title: 'Asignar cargo', confirmText: 'Asignar',
    fields: h('div', { style: { display: 'grid', gap: '14px' } },
      field('Cargo', select({ name: 'cargo_id', required: true }, cargos.map((c) => ({ value: c.id, label: `${c.nombre} · ${c.tipo === 'ECLESIASTICO' ? 'eclesiástico' : 'administrativo'}` })), { placeholder: 'Seleccione' }), { required: true }),
      field('Feligrés', who, { required: true }),
      field('Inicio', input({ name: 'fecha_inicio', type: 'date', value: e.fecha_desde, min: e.fecha_desde, max: e.fecha_hasta, required: true }), { required: true })),
    onConfirm: async (f) => {
      const data = formData(f);
      if (!data.cargo_id || !data.feligres_id) throw new Error('Seleccione el cargo y el feligrés.');
      // La regla se evalúa a la fecha de la elección: se avisa antes de enviar.
      const person = await api.get(`/api/feligreses/${data.feligres_id}`);
      const baptized = person.bautismo?.fecha_bautismo;
      if (!baptized || baptized > e.fecha_eleccion) throw new Error(`${person.nombres} fue bautizado el ${fmtDate(baptized)}, después de la elección del ${fmtDate(e.fecha_eleccion)}. Solo pueden nombrarse quienes ya estaban bautizados ese día.`);
      await api.post(`/api/elecciones/${e.id}/oficiales`, { cargo_id: Number(data.cargo_id), feligres_id: Number(data.feligres_id), fecha_inicio: data.fecha_inicio });
      toast('Cargo asignado'); done();
    },
  });
}

function endOfficial(e, o, done) {
  confirmDialog({ title: `Cese de ${o.cargo}`, message: fullName(o), confirmText: 'Registrar cese', danger: true,
    fields: h('div', { style: { display: 'grid', gap: '14px' } },
      field('Fecha de cese', input({ name: 'fecha_cese', type: 'date', value: today(), min: o.fecha_inicio, required: true }), { required: true }),
      field('Motivo', input({ name: 'motivo', required: true }), { required: true })),
    onConfirm: async (f) => {
      const data = formData(f); if (!data.motivo) throw new Error('Indique el motivo.');
      await api.post(`/api/elecciones/${e.id}/oficiales/${o.id}/cese`, data);
      toast('Cese registrado'); done();
    } });
}

async function newElection(done) {
  const unitList = await units();
  const options = unitList.filter((u) => u.nivel >= 3 && !(u.nivel === 5 && (u.activa === 0 || u.fecha_baja))).map((u) => ({ value: u.id, label: u.nombre }));
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'el-form' }, 'Registrar elección');
  const form = h('form', { id: 'el-form', class: 'form-grid' },
    field('Unidad', select({ name: 'unidad_id', required: true, value: store.scope?.nivel >= 3 ? store.scope.id : '' }, options, { placeholder: 'Seleccione' }), { required: true, span: true }),
    field('Fecha de la elección', input({ name: 'fecha_eleccion', type: 'date', required: true, value: today() }), { required: true }), h('div'),
    field('Periodo desde', input({ name: 'fecha_desde', type: 'date', required: true }), { required: true }),
    field('Periodo hasta', input({ name: 'fecha_hasta', type: 'date', required: true }), { required: true, hint: 'Suele ser de tres años.' }),
    field('Observaciones', textarea({ name: 'observaciones', rows: 2 }), { span: true }));
  const d = drawer({ title: 'Nueva elección', subtitle: 'Junta de nombramientos de iglesia, distrito o misión.', body: form, foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (ev) => {
    ev.preventDefault(); if (!form.reportValidity()) return;
    const data = formData(form);
    try { await submitForm(form, submit, () => api.post('/api/elecciones', { ...data, unidad_id: Number(data.unidad_id) })); d.close(); toast('Elección registrada'); done(); }
    catch { /* mostrado */ }
  });
}

async function catalogView(body) {
  invalidate('positions');
  const rows = await positions();
  clear(body, table({
    rows: rows.slice().sort((a, b) => a.tipo.localeCompare(b.tipo) || a.nombre.localeCompare(b.nombre)),
    columns: [
      { label: 'Cargo', render: (c) => h('span', { style: { fontWeight: 500 } }, c.nombre) },
      { label: 'Tipo', render: (c) => (c.tipo === 'ECLESIASTICO' ? h('span', { class: 'badge ok' }, 'Eclesiástico') : h('span', { class: 'badge info' }, 'Administrativo')) },
      { label: 'Nivel', render: (c) => ['', 'División', 'Unión', 'Misión', 'Distrito', 'Iglesia'][c.nivel] || c.nivel },
    ],
    empty: emptyState({ icon: 'award', title: 'Sin cargos', text: 'Ej. Anciano, Director de música, Encargado de oración (eclesiásticos) o Secretario, Tesorero (administrativos).' }),
  }));
}

function newPosition(done) {
  confirmDialog({ title: 'Nuevo cargo', confirmText: 'Crear',
    fields: h('div', { style: { display: 'grid', gap: '14px' } },
      field('Nombre', input({ name: 'nombre', required: true }), { required: true }),
      h('div', { class: 'form-grid' },
        field('Tipo', select({ name: 'tipo' }, [{ value: 'ECLESIASTICO', label: 'Eclesiástico' }, { value: 'ADMINISTRATIVO', label: 'Administrativo' }])),
        field('Nivel', select({ name: 'nivel', value: '5' }, [3, 4, 5].map((n) => ({ value: n, label: ['', '', '', 'Misión', 'Distrito', 'Iglesia'][n] })))))),
    onConfirm: async (f) => { const data = formData(f); if (!data.nombre) throw new Error('Indique el nombre.'); await api.post('/api/catalogos/cargos', { ...data, nivel: Number(data.nivel) }); invalidate('positions'); toast('Cargo creado'); done(); } });
}
