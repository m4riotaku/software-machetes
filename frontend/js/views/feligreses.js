// Directorio de feligreses: búsqueda instantánea, filtros por condición y
// situación, y paginación por cursor (como el backend: ?despues=<id>).
import { h, icon, clear, fullName, personAvatar, conditionBadge, situationBadge, debounce, age } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { churchesInScope, can } from '../lib/store.js';
import { pageHead, table, skeletonTable, emptyState, errorState, select, tabs } from '../lib/ui.js';

const PAGE = 50;

export async function render({ page, isCurrent }) {
  const params = new URLSearchParams(location.hash.split('?')[1] || '');
  const state = { buscar: params.get('q') || '', condicion: params.get('condicion') || '', situacion: params.get('situacion') ?? 'ALTA', iglesiaId: params.get('iglesia') || '', rows: [], done: false };

  const churchList = await churchesInScope();
  if (!isCurrent()) return;

  const search = h('input', { class: 'input', type: 'search', placeholder: 'Buscar por nombre o documento', value: state.buscar, 'aria-label': 'Buscar feligrés' });
  const churchSel = select({ 'aria-label': 'Iglesia', value: state.iglesiaId }, churchList.map((c) => ({ value: c.id, label: c.nombre })), { placeholder: 'Todas las iglesias' });
  const sitSel = select({ 'aria-label': 'Situación', value: state.situacion }, [{ value: 'ALTA', label: 'En alta' }, { value: 'BAJA', label: 'De baja' }], { placeholder: 'Cualquier situación' });
  const tabsBox = h('div');
  const results = h('div');

  const paintTabs = () => clear(tabsBox, tabs([
    { id: '', label: 'Todos' },
    { id: 'BAUTIZADO', label: 'Bautizados' },
    { id: 'ESCUELA_SABATICA', label: 'Escuela Sabática' },
  ], state.condicion, (id) => { state.condicion = id; paintTabs(); load(); }));
  paintTabs();

  clear(page,
    pageHead({
      title: 'Feligreses *de la iglesia*',
      sub: 'Toda persona ingresa como feligrés de Escuela Sabática; al bautizarse cambia su condición en la misma ficha.',
      actions: [can('FELIGRESES', 'CREAR') && h('a', { class: 'btn btn-primary', href: '#/feligreses/nuevo' }, icon('user-plus'), 'Nuevo feligrés')],
    }),
    tabsBox,
    h('div', { class: 'toolbar' }, h('div', { class: 'input-group' }, icon('search'), search), churchSel, sitSel),
    results);

  const columns = [
    { label: 'Feligrés', render: (r) => h('div', { class: 'cell-person' }, personAvatar(r), h('div', null, h('div', { class: 'name' }, fullName(r)), h('div', { class: 'sub' }, `${r.tipo_documento} ${r.numero_documento}`))) },
    { label: 'Iglesia', render: (r) => r.iglesia, class: 'hide-sm' },
    { label: 'Condición', render: (r) => conditionBadge(r.condicion) },
    { label: 'Situación', render: (r) => situationBadge(r.situacion), class: 'hide-sm' },
    { label: h('span', { class: 'sr-only' }, 'Abrir'), class: 'actions', render: () => icon('chevron-right', 'row-chevron') },
  ];

  let seq = 0;
  async function load(more = false) {
    const mine = ++seq;
    if (!more) { state.rows = []; state.done = false; clear(results, skeletonTable(5, 8)); }
    syncUrl();
    try {
      const after = more ? state.rows[state.rows.length - 1]?.id : 0;
      const rows = await api.get('/api/feligreses', { buscar: state.buscar || undefined, condicion: state.condicion || undefined, situacion: state.situacion || undefined, iglesiaId: state.iglesiaId || undefined, limite: PAGE, despues: after || undefined });
      if (mine !== seq || !isCurrent()) return;
      state.rows.push(...rows); state.done = rows.length < PAGE;
      paint();
    } catch (err) { if (mine === seq) clear(results, errorState(err, () => load())); }
  }

  function paint() {
    const filtered = state.buscar || state.condicion || state.iglesiaId || state.situacion !== 'ALTA';
    clear(results, table({
      columns, rows: state.rows,
      onRow: (r) => { location.hash = `#/feligreses/${r.id}`; },
      empty: filtered
        ? emptyState({ icon: 'search-x', title: 'Ningún feligrés coincide', text: 'Pruebe con otro nombre, el número de documento completo o quite algún filtro.', action: h('button', { class: 'btn', onclick: reset }, 'Quitar filtros') })
        : emptyState({ icon: 'users', title: 'Aún no hay feligreses registrados', text: 'Registre a la primera persona que asiste a Escuela Sabática. Luego podrá registrar su bautismo desde su ficha.', action: h('a', { class: 'btn btn-primary', href: '#/feligreses/nuevo' }, icon('user-plus'), 'Registrar feligrés') }),
      foot: h('span', null, `${state.rows.length} feligrés${state.rows.length === 1 ? '' : 'es'} ${state.done ? '' : 'cargados'}`,
        !state.done && h('button', { class: 'btn btn-sm', style: { marginLeft: '12px' }, onclick: (e) => { e.currentTarget.setAttribute('aria-busy', 'true'); load(true); } }, 'Cargar más')),
    }));
  }

  function reset() {
    state.buscar = ''; state.condicion = ''; state.situacion = 'ALTA'; state.iglesiaId = '';
    search.value = ''; sitSel.value = 'ALTA'; churchSel.value = ''; paintTabs(); load();
  }
  function syncUrl() {
    const q = new URLSearchParams();
    if (state.buscar) q.set('q', state.buscar);
    if (state.condicion) q.set('condicion', state.condicion);
    if (state.situacion !== 'ALTA') q.set('situacion', state.situacion);
    if (state.iglesiaId) q.set('iglesia', state.iglesiaId);
    history.replaceState(null, '', `#/feligreses${q.toString() ? '?' + q : ''}`);
  }

  search.addEventListener('input', debounce(() => { state.buscar = search.value.trim(); load(); }, 220));
  churchSel.addEventListener('change', () => { state.iglesiaId = churchSel.value; load(); });
  sitSel.addEventListener('change', () => { state.situacion = sitSel.value; load(); });
  search.focus();
  load();
}

