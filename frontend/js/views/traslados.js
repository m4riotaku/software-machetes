// Traslados entre iglesias: individuales o masivos (por ejemplo, al cerrar
// una iglesia). La iglesia de origen solicita y la de destino acepta o rechaza.
import { h, icon, clear, fullName, personAvatar, fmtDate, relative, formData, debounce } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { activeChurchOptions, churches, can } from '../lib/store.js';
import { pageHead, tabs, table, skeletonTable, emptyState, errorState, drawer, confirmDialog, openMenu, field, select, textarea, submitForm, toast, notice, input } from '../lib/ui.js';

const ESTADO = {
  PENDIENTE: { label: 'Pendiente', cls: 'pendiente' },
  ACEPTADO: { label: 'Aceptado', cls: 'ok' },
  RECHAZADO: { label: 'Rechazado', cls: 'baja' },
  CANCELADO: { label: 'Cancelado', cls: '' },
};

export async function render({ page, isCurrent, refreshBadges }) {
  let estado = 'PENDIENTE';
  const tabsBox = h('div');
  const results = h('div');
  clear(page,
    pageHead({
      title: 'Traslados *entre iglesias*',
      sub: 'La iglesia de origen solicita el traslado; la de destino lo acepta y desde ese momento el feligrés le pertenece.',
      actions: [can('TRASLADOS', 'CREAR') && h('button', { class: 'btn btn-primary', onclick: () => openTransfer({ onDone: () => { load(); refreshBadges(); } }) }, icon('arrow-right-left'), 'Nuevo traslado')],
    }),
    tabsBox, results);

  const paintTabs = () => clear(tabsBox, tabs([
    { id: 'PENDIENTE', label: 'Por resolver' }, { id: 'ACEPTADO', label: 'Aceptados' }, { id: 'RECHAZADO', label: 'Rechazados' }, { id: 'CANCELADO', label: 'Cancelados' }, { id: '', label: 'Todos' },
  ], estado, (id) => { estado = id; paintTabs(); load(); }));
  paintTabs();

  async function load() {
    clear(results, skeletonTable(5, 5));
    try {
      const rows = await api.all('/api/traslados', { estado: estado || undefined });
      if (!isCurrent()) return;
      rows.sort((a, b) => String(b.solicitado_en).localeCompare(String(a.solicitado_en)));
      clear(results, table({
        rows,
        onRow: (t) => detail(t.id, () => { load(); refreshBadges(); }),
        columns: [
          { label: 'Ruta', render: (t) => h('div', null, h('div', { style: { fontWeight: 500 } }, t.iglesia_origen, h('span', { class: 'muted' }, ' → '), t.iglesia_destino), t.motivo && h('div', { class: 'muted', style: { fontSize: 'var(--text-xs)' } }, t.motivo)) },
          { label: 'Tipo', render: (t) => (t.tipo === 'MASIVO' ? h('span', { class: 'badge plain' }, icon('users', 'icon-sm'), 'Masivo') : h('span', { class: 'badge plain' }, 'Individual')), class: 'hide-sm' },
          { label: 'Solicitado', render: (t) => h('span', { title: fmtDate(t.solicitado_en) }, relative(t.solicitado_en)), class: 'hide-sm' },
          { label: 'Estado', render: (t) => h('span', { class: `badge ${ESTADO[t.estado].cls}` }, ESTADO[t.estado].label) },
          { label: h('span', { class: 'sr-only' }, 'Abrir'), class: 'actions', render: () => icon('chevron-right', 'row-chevron') },
        ],
        empty: estado === 'PENDIENTE'
          ? emptyState({ icon: 'circle-check', title: 'No hay traslados por resolver', text: 'Cuando un feligrés cambie de residencia, inicie el traslado desde su ficha o con el botón Nuevo traslado.' })
          : emptyState({ icon: 'arrow-right-left', title: 'Sin traslados en este estado' }),
      }));
    } catch (err) { clear(results, errorState(err, load)); }
  }
  load();
}

async function detail(id, onChange) {
  const t = await api.get(`/api/traslados/${id}`);
  const list = await churches();
  const name = (cid) => list.find((c) => c.id === cid)?.nombre || '—';
  const pending = t.estado === 'PENDIENTE';

  const body = h('div', { style: { display: 'grid', gap: '22px' } },
    h('div', { class: 'route', style: { alignItems: 'center' } },
      h('div', null, h('div', { class: 'label' }, 'Origen'), h('div', { style: { fontWeight: 500 } }, name(t.iglesia_origen_id))),
      h('div', { class: 'arrow' }, icon('arrow-right')),
      h('div', null, h('div', { class: 'label' }, 'Destino'), h('div', { style: { fontWeight: 500 } }, name(t.iglesia_destino_id)))),
    h('dl', { class: 'facts' },
      h('div', null, h('dt', null, 'Estado'), h('dd', null, h('span', { class: `badge ${ESTADO[t.estado].cls}` }, ESTADO[t.estado].label))),
      h('div', null, h('dt', null, 'Solicitado'), h('dd', null, fmtDate(t.solicitado_en, true))),
      t.resuelto_en && h('div', null, h('dt', null, 'Resuelto'), h('dd', null, fmtDate(t.resuelto_en, true))),
      h('div', null, h('dt', null, 'Motivo'), h('dd', null, t.motivo || '—')),
      t.motivo_resolucion && h('div', null, h('dt', null, 'Respuesta'), h('dd', null, t.motivo_resolucion))),
    h('section', null,
      h('div', { class: 'section-head' }, h('h3', { class: 'section-title', style: { fontSize: 'var(--text-md)' } }, 'Feligreses'), h('span', { class: 'muted' }, t.participantes.length)),
      h('div', { class: 'member-pick' }, h('div', { class: 'mp-list' }, t.participantes.map((p) => h('a', { class: 'mp-row list-row', href: `#/feligreses/${p.feligres_id}`, style: { padding: '9px 12px' } }, personAvatar(p), h('span', null, fullName(p))))))),
    pending && notice('info', 'Al aceptar, cada feligrés deja su afiliación en la iglesia de origen y queda registrado en la de destino con fecha de hoy.'));

  const resolve = (estado) => confirmDialog({
    title: { ACEPTADO: 'Aceptar traslado', RECHAZADO: 'Rechazar traslado', CANCELADO: 'Cancelar solicitud' }[estado],
    message: estado === 'ACEPTADO' ? `${t.participantes.length === 1 ? '1 feligrés pasará' : `${t.participantes.length} feligreses pasarán`} a ${name(t.iglesia_destino_id)}.` : 'Los feligreses permanecerán en su iglesia de origen.',
    confirmText: { ACEPTADO: 'Aceptar', RECHAZADO: 'Rechazar', CANCELADO: 'Cancelar solicitud' }[estado], danger: estado !== 'ACEPTADO',
    fields: field(estado === 'ACEPTADO' ? 'Observación (opcional)' : 'Motivo', textarea({ name: 'motivo', rows: 2, required: estado !== 'ACEPTADO' }), { required: estado !== 'ACEPTADO' }),
    onConfirm: async (f) => {
      const { motivo } = formData(f);
      if (estado !== 'ACEPTADO' && !motivo) throw new Error('Indique el motivo.');
      await api.post(`/api/traslados/${t.id}/resolver`, { estado, motivo, version_fila: t.version_fila });
      d.close(); toast({ ACEPTADO: 'Traslado aceptado', RECHAZADO: 'Traslado rechazado', CANCELADO: 'Solicitud cancelada' }[estado]);
      onChange();
    },
  });

  const more = h('button', { class: 'btn btn-ghost', type: 'button', onclick: () => openMenu(more, [{ text: 'Cancelar solicitud', icon: 'ban', danger: true, onSelect: () => resolve('CANCELADO') }], { align: 'left' }) }, 'Más', icon('chevron-down', 'icon-sm'));
  const d = drawer({
    title: t.tipo === 'MASIVO' ? 'Traslado masivo' : 'Traslado individual', subtitle: `Solicitud n.º ${t.id}`, body,
    foot: pending ? [more, h('span', { style: { flex: 1 } }), h('button', { class: 'btn', onclick: () => resolve('RECHAZADO') }, 'Rechazar'), h('button', { class: 'btn btn-primary', onclick: () => resolve('ACEPTADO') }, icon('check'), 'Aceptar traslado')]
      : [h('button', { class: 'btn', onclick: () => d.close() }, 'Cerrar')],
  });
}

// Panel para crear un traslado. Se usa desde la lista, la ficha y la baja de iglesia.
export async function openTransfer({ originId, members, selectAll = false, onDone, lockOrigin = false } = {}) {
  const churchOpts = await activeChurchOptions();
  const origin = select({ name: 'iglesia_origen_id', required: true, value: originId || '', disabled: lockOrigin }, churchOpts, { placeholder: 'Seleccione la iglesia de origen' });
  const destination = select({ name: 'iglesia_destino_id', required: true }, churchOpts.filter((c) => c.value !== Number(originId)), { placeholder: 'Seleccione la iglesia de destino' });
  const chosen = new Set((members || []).map((m) => m.id));
  const counter = h('span', { class: 'left' });
  const listBox = h('div');
  const filter = input({ type: 'search', placeholder: 'Filtrar por nombre o documento', 'aria-label': 'Filtrar feligreses' });
  let pool = [];

  function paintList() {
    const term = filter.value.trim().toLowerCase();
    const visible = pool.filter((m) => !term || `${fullName(m)} ${m.numero_documento}`.toLowerCase().includes(term));
    const all = h('input', { type: 'checkbox', 'aria-label': 'Seleccionar todos', checked: visible.length > 0 && visible.every((m) => chosen.has(m.id)),
      onchange: (e) => { visible.forEach((m) => (e.target.checked ? chosen.add(m.id) : chosen.delete(m.id))); paintList(); } });
    clear(listBox, !origin.value ? h('p', { class: 'muted', style: { fontSize: 'var(--text-sm)' } }, 'Elija primero la iglesia de origen para ver a sus feligreses en alta.')
      : h('div', { class: 'member-pick' },
        h('div', { class: 'mp-head' }, all, h('div', { class: 'input-group', style: { flex: 1 } }, icon('search'), filter)),
        h('div', { class: 'mp-list' }, visible.length ? visible.map((m) => h('label', { class: `mp-row ${chosen.has(m.id) ? 'is-checked' : ''}` },
          h('input', { type: 'checkbox', checked: chosen.has(m.id), onchange: (e) => { e.target.checked ? chosen.add(m.id) : chosen.delete(m.id); e.target.closest('.mp-row').classList.toggle('is-checked', e.target.checked); paintCount(); all.checked = visible.every((x) => chosen.has(x.id)); } }),
          personAvatar(m), h('div', { style: { flex: 1, minWidth: 0 } }, h('div', null, fullName(m)), h('div', { class: 'muted', style: { fontSize: 'var(--text-xs)' } }, `${m.tipo_documento} ${m.numero_documento}`))))
          : h('div', { class: 'picker-empty' }, 'Sin feligreses en alta que coincidan.'))));
    paintCount();
  }
  function paintCount() { counter.textContent = chosen.size ? `${chosen.size} feligrés${chosen.size === 1 ? '' : 'es'} · ${chosen.size === 1 ? 'individual' : 'masivo'}` : 'Ningún feligrés seleccionado'; }

  async function loadPool() {
    destination.querySelectorAll('option').forEach((o) => { o.disabled = o.value && o.value === origin.value; });
    if (!origin.value) { pool = []; paintList(); return; }
    clear(listBox, h('div', { class: 'skeleton', style: { height: '120px' } }));
    pool = [];
    let after = 0;
    for (let i = 0; i < 10; i++) {
      const rows = await api.get('/api/feligreses', { iglesiaId: origin.value, situacion: 'ALTA', limite: 200, despues: after || undefined });
      pool.push(...rows); if (rows.length < 200) break; after = rows[rows.length - 1].id;
    }
    if (selectAll) pool.forEach((m) => chosen.add(m.id));
    for (const id of [...chosen]) if (!pool.some((m) => m.id === id)) chosen.delete(id);
    paintList();
  }
  origin.addEventListener('change', () => { chosen.clear(); loadPool(); });
  filter.addEventListener('input', debounce(paintList, 120));

  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'tr-form' }, 'Solicitar traslado');
  const form = h('form', { id: 'tr-form', style: { display: 'grid', gap: '20px' } },
    h('div', { class: 'route' }, field('Iglesia de origen', origin, { required: true }), h('div', { class: 'arrow' }, icon('arrow-right')), field('Iglesia de destino', destination, { required: true })),
    field('Motivo', textarea({ name: 'motivo', rows: 2, placeholder: 'Ej. cambio de residencia, cierre de la iglesia de origen…' })),
    h('div', { class: 'field' }, h('span', { class: 'label req' }, 'Feligreses a trasladar'), listBox));

  const d = drawer({ title: 'Nuevo traslado', subtitle: 'Puede trasladar a una persona o a un grupo completo.', body: form, wide: true,
    foot: [counter, h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  loadPool();

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!origin.value || !destination.value) { form.reportValidity(); return; }
    if (!chosen.size) { toast('Seleccione al menos un feligrés.', { type: 'error' }); return; }
    const data = formData(form);
    try {
      const res = await submitForm(form, submit, () => api.post('/api/traslados', { iglesia_origen_id: Number(origin.value), iglesia_destino_id: Number(destination.value), feligreses: [...chosen], motivo: data.motivo }));
      d.close();
      toast(res.tipo === 'MASIVO' ? `Traslado masivo de ${chosen.size} feligreses solicitado` : 'Traslado solicitado', { sub: 'Queda pendiente hasta que la iglesia de destino lo acepte.' });
      onDone?.(res);
    } catch { /* mostrado */ }
  });
}
