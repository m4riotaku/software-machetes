// Estructura organizacional (División → Unión → Misión/Zona → Distrito
// misionero → Iglesia), datos de cada iglesia, su patrimonio y la baja
// guiada de una iglesia (trasladar feligreses y resolver patrimonio primero).
import { h, icon, clear, fmtDate, today, formData, NIVEL, NIVEL_PLURAL, NIVEL_NUEVO, NIVEL_ART, fmtNumber } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { units, catalog, invalidate, store } from '../lib/store.js';
import { pageHead, emptyState, drawer, confirmDialog, openMenu, field, input, select, textarea, submitForm, toast, notice, table } from '../lib/ui.js';
import { openTransfer } from './traslados.js';

const TENENCIA = { PROPIO: 'Propio', ALQUILADO: 'Alquilado', CEDIDO: 'Cedido', OTRO: 'Otro' };
const CONSERVACION = { BUENO: 'Bueno', REGULAR: 'Regular', MALO: 'Malo' };

export async function render({ page, params, isCurrent, setCrumbs }) {
  invalidate('units', 'churches');
  const list = await units();
  if (!isCurrent()) return;
  const selectedId = Number(params.id) || store.scope?.id || list.find((u) => u.nivel === 1)?.id;
  const byParent = new Map();
  for (const u of list) { const k = u.padre_id ?? 0; if (!byParent.has(k)) byParent.set(k, []); byParent.get(k).push(u); }
  for (const arr of byParent.values()) arr.sort((a, b) => a.nombre.localeCompare(b.nombre));

  // Expandir la rama hasta la unidad seleccionada
  const open = new Set(JSON.parse(sessionStorage.getItem('imssdarm.tree') || '[]'));
  let cursor = list.find((u) => u.id === selectedId);
  while (cursor?.padre_id) { open.add(cursor.padre_id); cursor = list.find((u) => u.id === cursor.padre_id); }

  const treeEl = h('ul', { class: 'tree', role: 'tree' });
  const paintTree = () => {
    const node = (u) => {
      const kids = byParent.get(u.id) || [];
      const isOpen = open.has(u.id);
      const closed = u.nivel === 5 && (u.activa === 0 || u.fecha_baja);
      const twisty = h('button', { class: `twisty ${kids.length ? '' : 'leaf'} ${isOpen ? 'open' : ''}`, 'aria-label': isOpen ? 'Contraer' : 'Expandir', onclick: (e) => {
        e.stopPropagation(); isOpen ? open.delete(u.id) : open.add(u.id); sessionStorage.setItem('imssdarm.tree', JSON.stringify([...open])); paintTree();
      } }, icon('chevron-right', 'icon-sm'));
      return h('li', { role: 'treeitem', 'aria-expanded': kids.length ? String(isOpen) : null },
        h('div', { class: `tree-row ${closed ? 'closed' : ''}`, 'aria-current': String(u.id === selectedId), tabindex: '0', onclick: () => { location.hash = `#/organizacion/${u.id}`; }, onkeydown: (e) => { if (e.key === 'Enter') location.hash = `#/organizacion/${u.id}`; } },
          twisty, icon(u.nivel === 5 ? 'church' : 'building-2', 'icon-sm'), h('span', { class: 'name' }, u.nombre), h('span', { class: 'lvl' }, NIVEL[u.nivel])),
        kids.length > 0 && isOpen && h('ul', { role: 'group' }, kids.map(node)));
    };
    clear(treeEl, (byParent.get(0) || list.filter((u) => !list.some((p) => p.id === u.padre_id))).map(node));
  };
  paintTree();

  const detailBox = h('div');
  clear(page,
    pageHead({ title: 'Estructura *e iglesias*', sub: 'La jerarquía organiza el acceso: cada secretario gestiona la unidad que le asignaron y todo lo que depende de ella.' }),
    h('div', { class: 'org-layout' }, h('nav', { class: 'panel', 'aria-label': 'Árbol organizacional' }, treeEl), detailBox));

  const unit = list.find((u) => u.id === selectedId);
  if (!unit) { clear(detailBox, emptyState({ icon: 'network', title: 'Seleccione una unidad' })); return; }
  setCrumbs([['Estructura e iglesias', '#/organizacion'], [unit.nombre]]);
  await (unit.nivel === 5 ? churchDetail : unitDetail)(detailBox, unit, list, byParent);
}

async function unitDetail(box, unit, list, byParent) {
  const kids = byParent.get(unit.id) || [];
  const parent = list.find((u) => u.id === unit.padre_id);
  clear(box,
    h('section', { class: 'panel' },
      h('div', { class: 'panel-pad' },
        h('div', { style: { display: 'flex', gap: '12px', alignItems: 'flex-start' } },
          h('div', { style: { flex: 1 } },
            h('div', { class: 'muted', style: { fontSize: 'var(--text-sm)' } }, `${NIVEL[unit.nivel]}${unit.tipo_nivel_cuatro === 'ASOCIACION' ? ' (asociación)' : ''}`),
            h('h2', { class: 'serif', style: { fontSize: '40px', lineHeight: 1, letterSpacing: '-0.02em', marginTop: '4px' } }, unit.nombre)),
          h('button', { class: 'btn', onclick: () => editUnit(unit) }, icon('pencil'), 'Editar')),
        h('dl', { class: 'facts', style: { marginTop: '18px' } },
          h('div', null, h('dt', null, 'Código'), h('dd', null, unit.codigo)),
          h('div', null, h('dt', null, 'Depende de'), h('dd', null, parent ? h('a', { href: `#/organizacion/${parent.id}` }, parent.nombre) : 'Sede central')),
          h('div', null, h('dt', null, 'Unidades dependientes'), h('dd', null, kids.length))))),
    h('section', { class: 'section' },
      h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, NIVEL_PLURAL[unit.nivel + 1]),
        unit.nivel < 5 && h('div', { class: 'right' }, h('button', { class: 'btn btn-sm btn-primary', onclick: () => createUnit(unit) }, icon('plus', 'icon-sm'), NIVEL_NUEVO[unit.nivel + 1]))),
      table({
        rows: kids,
        onRow: (u) => { location.hash = `#/organizacion/${u.id}`; },
        columns: [
          { label: 'Nombre', render: (u) => h('div', { class: 'cell-person' }, h('span', { class: 'avatar' }, icon(u.nivel === 5 ? 'church' : 'building-2', 'icon-sm')), h('div', null, h('div', { class: 'name' }, u.nombre), h('div', { class: 'sub' }, u.codigo))) },
          { label: 'Ubicación', render: (u) => u.distrito || '—', class: 'hide-sm' },
          { label: 'Estado', render: (u) => (u.nivel === 5 && (u.activa === 0 || u.fecha_baja) ? h('span', { class: 'badge baja' }, 'De baja') : h('span', { class: 'badge ok' }, 'Activa')) },
          { label: h('span', { class: 'sr-only' }, 'Abrir'), class: 'actions', render: () => icon('chevron-right', 'row-chevron') },
        ],
        empty: emptyState({ icon: 'network', title: 'Sin unidades dependientes', text: `Agregue ${NIVEL_ART[unit.nivel + 1]} de ${unit.nombre}.` }),
      })));
}

async function churchDetail(box, unit) {
  const [detail, members, assets, pending] = await Promise.all([
    api.get(`/api/unidades/${unit.id}`),
    api.all('/api/feligreses', { iglesiaId: unit.id, situacion: 'ALTA' }),
    api.all('/api/bienes', { unidadId: unit.id }),
    api.all('/api/traslados', { estado: 'PENDIENTE' }),
  ]);
  const c = detail.iglesia || {};
  const closed = !!c.fecha_baja;
  const openAssets = assets.filter((a) => !a.fecha_resolucion);
  const myPending = pending.filter((t) => t.iglesia_origen_id === unit.id || t.iglesia_destino_id === unit.id);
  const baptized = members.filter((m) => m.condicion === 'BAUTIZADO').length;

  const more = h('button', { class: 'btn btn-icon', 'aria-label': 'Más acciones', onclick: () => openMenu(more, [
    { text: 'Editar datos', icon: 'pencil', onSelect: () => editUnit(unit, c) },
    '-',
    closed ? { text: 'Reabrir iglesia', icon: 'rotate-ccw', onSelect: () => reopen(unit, c) }
      : { text: 'Dar de baja la iglesia', icon: 'circle-off', danger: true, onSelect: () => closeChurch(unit, c, members, openAssets, myPending) },
  ]) }, icon('ellipsis'));

  clear(box,
    closed && h('div', { style: { marginBottom: '16px' } }, notice('danger', `Dada de baja el ${fmtDate(c.fecha_baja, true)}${c.motivo_baja ? ` · ${c.motivo_baja}` : ''}. No admite registros nuevos.`, 'Iglesia cerrada.')),
    h('section', { class: 'panel' },
      h('div', { class: 'panel-pad' },
        h('div', { style: { display: 'flex', gap: '12px', alignItems: 'flex-start' } },
          h('div', { style: { flex: 1 } },
            h('div', { class: 'muted', style: { fontSize: 'var(--text-sm)' } }, `Iglesia · ${unit.codigo}`),
            h('h2', { class: 'serif', style: { fontSize: '40px', lineHeight: 1, letterSpacing: '-0.02em', marginTop: '4px' } }, unit.nombre)),
          h('a', { class: 'btn', href: `#/feligreses?iglesia=${unit.id}` }, icon('users'), 'Ver feligreses'), more),
        h('dl', { class: 'facts', style: { marginTop: '18px' } },
          h('div', null, h('dt', null, 'Dirección'), h('dd', null, c.direccion || '—')),
          h('div', null, h('dt', null, 'Distrito / provincia'), h('dd', null, [c.distrito, c.provincia, c.departamento].filter(Boolean).join(', ') || '—')),
          h('div', null, h('dt', null, 'Zona misionera'), h('dd', null, c.zona_misionera || '—')),
          h('div', null, h('dt', null, 'Feligreses en alta'), h('dd', { class: 'num' }, `${fmtNumber(members.length)} · ${baptized} bautizados`))))),
    h('section', { class: 'section' },
      h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Patrimonio'), h('span', { class: 'muted' }, 'Infraestructura, terrenos y bienes de la iglesia'),
        !closed && h('div', { class: 'right' }, h('button', { class: 'btn btn-sm', onclick: () => assetForm(unit) }, icon('plus', 'icon-sm'), 'Registrar bien'))),
      table({
        rows: assets,
        columns: [
          { label: 'Bien', render: (a) => h('div', null, h('div', { style: { fontWeight: 500 } }, a.nombre), h('div', { class: 'muted', style: { fontSize: 'var(--text-xs)' } }, [a.codigo_inventario, a.material_construccion].filter(Boolean).join(' · '))) },
          { label: 'Tipo', render: (a) => a.tipo_bien.charAt(0) + a.tipo_bien.slice(1).toLowerCase(), class: 'hide-sm' },
          { label: 'Tenencia', render: (a) => TENENCIA[a.tipo_tenencia] || a.tipo_tenencia },
          { label: 'Estado', render: (a) => (a.fecha_resolucion ? h('span', { class: 'badge plain' }, 'Resuelto') : h('span', { class: `badge ${a.conservacion === 'MALO' ? 'danger' : a.conservacion === 'REGULAR' ? 'escuela' : 'ok'}` }, CONSERVACION[a.conservacion] || 'Sin evaluar')) },
          { label: h('span', { class: 'sr-only' }, 'Acciones'), class: 'actions', render: (a) => !a.fecha_resolucion && h('button', { class: 'btn btn-ghost btn-sm', onclick: () => resolveAsset(a, unit) }, 'Resolver') },
        ],
        empty: emptyState({ icon: 'landmark', title: 'Sin patrimonio registrado', text: 'Registre el templo, el terreno y los bienes importantes: si es propio o alquilado, de qué material está hecho y en qué condiciones se encuentra.' }),
      })));
}

// ---------- Formularios ----------
async function createUnit(parent) {
  const level = parent.nivel + 1;
  const countries = level === 2 ? await catalog('paises') : [];
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'unit-form' }, 'Crear');
  const form = h('form', { id: 'unit-form', class: 'form-grid' },
    field('Nombre', input({ name: 'nombre', required: true }), { required: true, span: true }),
    field('Código', input({ name: 'codigo', required: true, placeholder: 'Ej. IG-TAR-03' }), { required: true }),
    level === 2 && field('País', select({ name: 'pais_codigo', value: 'PE' }, countries.map((c) => ({ value: c.codigo_iso2, label: c.nombre }))), { required: true }),
    level === 4 && field('Tipo', select({ name: 'tipo_nivel_cuatro', value: 'DISTRITO_MISIONERO' }, [{ value: 'DISTRITO_MISIONERO', label: 'Distrito misionero' }, { value: 'ASOCIACION', label: 'Asociación' }])),
    level === 5 && [
      field('Dirección', input({ name: 'direccion' }), { span: true }),
      field('Departamento', input({ name: 'departamento' })), field('Provincia', input({ name: 'provincia' })),
      field('Distrito', input({ name: 'distrito' })), field('Zona misionera', input({ name: 'zona_misionera' })),
    ],
    field('Descripción', textarea({ name: 'descripcion', rows: 2 }), { span: true }));
  const d = drawer({ title: NIVEL_NUEVO[level], subtitle: `Dependerá de ${parent.nombre}.`, body: form, foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (e) => {
    e.preventDefault(); if (!form.reportValidity()) return;
    try {
      const res = await submitForm(form, submit, () => api.post('/api/unidades', { ...formData(form), nivel: level, padre_id: parent.id }));
      d.close(); invalidate('units', 'churches'); toast(`${NIVEL[level]} registrada`); location.hash = `#/organizacion/${res.id}`;
    } catch { /* mostrado */ }
  });
}

function editUnit(unit, church) {
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'unit-edit' }, 'Guardar cambios');
  const form = h('form', { id: 'unit-edit', class: 'form-grid' },
    field('Nombre', input({ name: 'nombre', value: unit.nombre, required: true }), { required: true, span: true }),
    field('Código', input({ name: 'codigo', value: unit.codigo, required: true }), { required: true }),
    church && [
      field('Dirección', input({ name: 'direccion', value: church.direccion || '' }), { span: true }),
      field('Departamento', input({ name: 'departamento', value: church.departamento || '' })), field('Provincia', input({ name: 'provincia', value: church.provincia || '' })),
      field('Distrito', input({ name: 'distrito', value: church.distrito || '' })), field('Zona misionera', input({ name: 'zona_misionera', value: church.zona_misionera || '' })),
    ]);
  const d = drawer({ title: 'Editar datos', subtitle: unit.nombre, body: form, foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (e) => {
    e.preventDefault(); if (!form.reportValidity()) return;
    try {
      await submitForm(form, submit, () => api.patch(`/api/unidades/${unit.id}`, { ...formData(form), version_fila: unit.version_fila }));
      d.close(); invalidate('units', 'churches'); toast('Datos actualizados'); window.dispatchEvent(new HashChangeEvent('hashchange'));
    } catch { /* mostrado */ }
  });
}

async function assetForm(unit) {
  const types = await catalog('tipos-bien');
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'asset-form' }, 'Registrar bien');
  const form = h('form', { id: 'asset-form', class: 'form-grid' },
    field('Nombre del bien', input({ name: 'nombre', required: true, placeholder: 'Ej. Templo principal' }), { required: true, span: true }),
    field('Tipo', select({ name: 'tipo_bien', required: true }, types.map((t) => ({ value: t.codigo, label: t.nombre }))), { required: true }),
    field('Tenencia', select({ name: 'tipo_tenencia', required: true }, Object.entries(TENENCIA).map(([value, label]) => ({ value, label }))), { required: true }),
    field('Material de construcción', input({ name: 'material_construccion', placeholder: 'Ladrillo, adobe, madera…' })),
    field('Conservación', select({ name: 'conservacion' }, Object.entries(CONSERVACION).map(([value, label]) => ({ value, label })), { placeholder: 'Sin evaluar' })),
    field('Código de inventario', input({ name: 'codigo_inventario' })),
    field('Fecha de alta', input({ name: 'fecha_alta', type: 'date', value: today(), max: today(), required: true }), { required: true }),
    field('Dirección', input({ name: 'direccion' }), { span: true }),
    field('Descripción', textarea({ name: 'descripcion', rows: 2 }), { span: true }));
  const d = drawer({ title: 'Registrar bien patrimonial', subtitle: unit.nombre, body: form, foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (e) => {
    e.preventDefault(); if (!form.reportValidity()) return;
    try {
      await submitForm(form, submit, () => api.post('/api/bienes', { ...formData(form), iglesia_id: unit.id }));
      d.close(); toast('Bien registrado'); window.dispatchEvent(new HashChangeEvent('hashchange'));
    } catch { /* mostrado */ }
  });
}

async function resolveAsset(asset, unit, after) {
  const all = await units();
  const others = all.filter((u) => u.nivel === 5 && u.id !== unit.id && u.activa !== 0 && !u.fecha_baja);
  const dest = select({ name: 'iglesia_destino_id' }, others.map((c) => ({ value: c.id, label: c.nombre })), { placeholder: 'Seleccione' });
  const destField = field('Iglesia que lo recibe', dest);
  const kind = select({ name: 'tipo', required: true, value: 'TRANSFERENCIA', onchange: () => { destField.hidden = kind.value !== 'TRANSFERENCIA'; } },
    [{ value: 'TRANSFERENCIA', label: 'Transferir a otra iglesia' }, { value: 'LIQUIDACION', label: 'Liquidar (venta)' }, { value: 'DEVOLUCION', label: 'Devolver al propietario' }, { value: 'BAJA', label: 'Dar de baja (pérdida o deterioro)' }]);
  await confirmDialog({
    title: `Resolver: ${asset.nombre}`, message: 'Una iglesia no puede darse de baja mientras tenga patrimonio sin resolver.', confirmText: 'Registrar',
    fields: h('div', { style: { display: 'grid', gap: '14px' } }, field('Resolución', kind), destField,
      field('Fecha', input({ name: 'fecha_movimiento', type: 'date', value: today(), max: today(), required: true })), field('Motivo', input({ name: 'motivo', required: true }), { required: true })),
    onConfirm: async (f) => {
      const data = formData(f);
      if (!data.motivo) throw new Error('Indique el motivo.');
      if (data.tipo === 'TRANSFERENCIA' && !data.iglesia_destino_id) throw new Error('Seleccione la iglesia que recibe el bien.');
      if (data.tipo !== 'TRANSFERENCIA') delete data.iglesia_destino_id; else data.iglesia_destino_id = Number(data.iglesia_destino_id);
      await api.post(`/api/bienes/${asset.id}/movimientos`, { ...data, version_fila: asset.version_fila });
      toast('Patrimonio resuelto');
      after ? after() : window.dispatchEvent(new HashChangeEvent('hashchange'));
    },
  });
}

// Baja guiada: muestra qué falta y permite resolverlo sin salir del panel.
function closeChurch(unit, church, members, openAssets, pending) {
  const reload = () => { d.close(); window.dispatchEvent(new HashChangeEvent('hashchange')); };
  const item = (ok, title, sub, action) => h('li', null, h('span', { class: `state ${ok ? 'ok' : 'todo'}` }, icon(ok ? 'check' : 'circle-dashed')), h('div', null, h('div', { style: { fontWeight: 500 } }, title), h('div', { class: 'sub' }, sub)), !ok && action);
  const ready = !members.length && !openAssets.length && !pending.length;
  const date = input({ name: 'fecha_baja', type: 'date', value: today(), max: today(), required: true });
  const reason = textarea({ name: 'motivo', rows: 2, required: true, placeholder: 'Ej. fusión con la iglesia Morales por cercanía' });
  const submit = h('button', { class: 'btn btn-danger', type: 'submit', form: 'close-form', disabled: !ready }, 'Dar de baja la iglesia');
  const form = h('form', { id: 'close-form', style: { display: 'grid', gap: '22px' } },
    h('ul', { class: 'checklist' },
      item(!members.length, members.length ? (members.length === 1 ? '1 feligrés sigue en alta' : `${members.length} feligreses siguen en alta`) : 'Sin feligreses en alta', 'Trasládelos a la iglesia más cercana antes del cierre.',
        h('button', { class: 'btn btn-sm', type: 'button', onclick: () => openTransfer({ originId: unit.id, lockOrigin: true, selectAll: true, onDone: reload }) }, 'Trasladar a todos')),
      item(!pending.length, pending.length ? (pending.length === 1 ? '1 traslado pendiente' : `${pending.length} traslados pendientes`) : 'Sin traslados pendientes', 'Deben aceptarse o cancelarse.', h('a', { class: 'btn btn-sm', href: '#/traslados', onclick: () => d.close() }, 'Revisar')),
      item(!openAssets.length, openAssets.length ? (openAssets.length === 1 ? '1 bien sin resolver' : `${openAssets.length} bienes sin resolver`) : 'Patrimonio resuelto', 'Transfiera, liquide o dé de baja cada bien.',
        h('button', { class: 'btn btn-sm', type: 'button', onclick: () => resolveAsset(openAssets[0], unit, reload) }, 'Resolver'))),
    h('div', { class: 'form-grid' }, field('Fecha de baja', date, { required: true }), h('div'), field('Motivo', reason, { required: true, span: true })),
    !ready && notice('warn', 'Complete los pasos pendientes para habilitar la baja.'));
  const d = drawer({ title: 'Dar de baja la iglesia', subtitle: unit.nombre, body: form, foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (e) => {
    e.preventDefault(); if (!form.reportValidity()) return;
    try {
      await submitForm(form, submit, () => api.post(`/api/iglesias/${unit.id}/baja`, { ...formData(form), version_fila: church.version_fila }));
      d.close(); invalidate('units', 'churches'); toast(`${unit.nombre} fue dada de baja`); window.dispatchEvent(new HashChangeEvent('hashchange'));
    } catch { /* mostrado */ }
  });
}

function reopen(unit, church) {
  confirmDialog({ title: `Reabrir ${unit.nombre}`, message: 'Volverá a admitir feligreses, aportes y actividades.', confirmText: 'Reabrir',
    fields: field('Motivo', input({ name: 'motivo', required: true }), { required: true }),
    onConfirm: async (f) => {
      const { motivo } = formData(f); if (!motivo) throw new Error('Indique el motivo.');
      await api.post(`/api/unidades/${unit.id}/restaurar`, { motivo, version_fila: church.version_fila });
      invalidate('units', 'churches'); toast('Iglesia reabierta'); window.dispatchEvent(new HashChangeEvent('hashchange'));
    } });
}
