// Ficha del feligrés: identidad, condición, bautismo, currículum, cargos
// e historial completo (altas/bajas, afiliaciones y traslados).
import { h, icon, clear, fullName, personAvatar, conditionBadge, situationBadge, fmtDate, age, today, formData, CONDICION } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { units, can, ministers, catalog, officialsOf, activeChurchOptions, invalidate, FUNCION, ORIGEN } from '../lib/store.js';
import { tabs, drawer, confirmDialog, openMenu, field, input, select, textarea, segmented, submitForm, toast, toastError, notice, emptyState, errorState } from '../lib/ui.js';
import { openTransfer } from './traslados.js';
import { normalizeName } from './nuevo-feligres.js';

const TABS = [
  { id: 'resumen', label: 'Resumen', icon: 'id-card' },
  { id: 'curriculo', label: 'Currículum', icon: 'graduation-cap' },
  { id: 'cargos', label: 'Cargos', icon: 'award' },
  { id: 'historial', label: 'Historial', icon: 'history' },
];

export async function render(ctx) {
  const { page, params, setCrumbs, isCurrent } = ctx;
  const id = Number(params.id);
  const tab = TABS.some((t) => t.id === params.tab) ? params.tab : 'resumen';

  const [m, unitList] = await Promise.all([api.get(`/api/feligreses/${id}`), units()]);
  if (!isCurrent()) return;
  const unitName = (uid) => unitList.find((u) => u.id === Number(uid))?.nombre || '—';
  setCrumbs([['Feligreses', '#/feligreses'], [fullName(m)]]);

  const avatar = personAvatar(m, 'lg');
  const condBadge = conditionBadge(m.condicion);
  const years = age(m.fecha_nacimiento);

  const actions = h('div', { class: 'profile-actions' });
  const paintActions = () => {
    clear(actions);
    if (m.situacion === 'ALTA' && m.condicion === 'ESCUELA_SABATICA' && can('FELIGRESES', 'EDITAR')) actions.append(h('button', { class: 'btn btn-primary', onclick: () => baptize(m, ctx, { avatar, condBadge }) }, icon('droplets'), 'Registrar bautismo'));
    if (m.situacion === 'ALTA' && can('TRASLADOS', 'CREAR')) actions.append(h('button', { class: 'btn', onclick: () => openTransfer({ originId: m.iglesia_id, members: [m], onDone: () => ctx.refreshBadges() }) }, icon('arrow-right-left'), 'Trasladar'));
    const more = h('button', { class: 'btn btn-icon', 'aria-label': 'Más acciones', onclick: () => openMenu(more, [
      { text: 'Editar datos generales', icon: 'pencil', onSelect: () => editProfile(m, ctx) },
      { text: 'Imprimir currículum', icon: 'printer', onSelect: () => printCV(m, unitName) },
      m.condicion === 'BAUTIZADO' && { text: 'Emitir certificado de bautismo', icon: 'file-badge', onSelect: () => issueDocument('CERTIFICADO_BAUTISMO', m.id) },
      '-',
      m.situacion === 'ALTA'
        ? { text: 'Dar de baja', icon: 'user-x', danger: true, onSelect: () => changeSituation(m, 'BAJA', ctx) }
        : { text: 'Dar de alta nuevamente', icon: 'user-check', onSelect: () => changeSituation(m, 'ALTA', ctx) },
    ].filter(Boolean)) }, icon('ellipsis'));
    actions.append(more);
  };
  paintActions();

  const body = h('div');
  clear(page,
    h('header', { class: 'profile-head' },
      avatar,
      h('div', { class: 'who' },
        h('h1', { class: 'profile-name' }, fullName(m)),
        h('div', { class: 'profile-meta' },
          h('span', null, icon('id-card'), `${m.tipo_documento} ${m.numero_documento}`),
          h('span', null, icon('church'), unitName(m.iglesia_id)),
          years !== null && h('span', null, icon('cake'), `${years} años`),
          h('span', null, icon('calendar'), `Ingresó el ${fmtDate(m.fecha_ingreso)}`)),
        h('div', { class: 'profile-badges' }, condBadge, situationBadge(m.situacion))),
      actions),
    h('div', { style: { marginTop: '8px' } }, tabs(TABS, tab, (t) => { location.hash = `#/feligreses/${id}${t === 'resumen' ? '' : '/' + t}`; })),
    body);

  if (m.situacion === 'BAJA') body.before(h('div', { style: { margin: '-8px 0 20px' } }, notice('warn', 'Este feligrés está de baja: no puede participar en actividades, recibir cargos ni ser trasladado hasta que se le dé de alta nuevamente.')));

  const views = { resumen, curriculo, cargos, historial };
  try { await views[tab](body, m, { unitName, ctx }); }
  catch (err) { clear(body, errorState(err)); }
}

// ---------- Resumen ----------
async function resumen(body, m, { unitName }) {
  const val = (v) => (v === null || v === undefined || v === '' ? h('dd', { class: 'empty-val' }, 'Sin registrar') : h('dd', null, v));
  const fact = (k, v) => h('div', null, h('dt', null, k), val(v));
  const blocks = [
    h('section', null, h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Datos generales')),
      h('dl', { class: 'facts' },
        fact('Nombres', m.nombres), fact('Apellidos', [m.apellido_paterno, m.apellido_materno].filter(Boolean).join(' ')),
        fact('Fecha de nacimiento', m.fecha_nacimiento && fmtDate(m.fecha_nacimiento, true)),
        fact('País de origen', country(m.pais_origen_codigo)), fact('Documento', `${m.tipo_documento} ${m.numero_documento} · ${country(m.pais_documento_codigo)}`),
        fact('Teléfono', m.telefono), fact('Correo', m.correo), fact('Dirección', m.direccion))),
  ];
  if (m.menor_al_registro) blocks.push(h('section', { class: 'section' }, h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Apoderado'), h('span', { class: 'muted' }, 'Registrado como menor de edad')),
    h('dl', { class: 'facts' }, fact('Nombre', m.apoderado_nombre), fact('Documento', m.apoderado_documento))));
  blocks.push(h('section', { class: 'section' }, h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Membresía')),
    h('dl', { class: 'facts' }, fact('Iglesia actual', unitName(m.iglesia_id)), fact('Iglesia de ingreso', unitName(m.iglesia_ingreso_id)), fact('Fecha de ingreso', fmtDate(m.fecha_ingreso, true)), fact('Condición', CONDICION[m.condicion].label))));

  const baptismSection = h('section', { class: 'section' }, h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Bautismo')));
  if (m.bautismo) {
    const list = await ministers().catch(() => []);
    const minister = list.find((x) => x.id === m.bautismo.ministro_id);
    baptismSection.append(h('dl', { class: 'facts' },
      fact('Fecha', fmtDate(m.bautismo.fecha_bautismo, true)),
      fact('Ministro', minister ? `${minister.nombres} ${minister.apellidos}` : `#${m.bautismo.ministro_id}`),
      fact('Tipo de ministro', `${FUNCION[minister?.funcion] || 'Ministro'} ${ORIGEN[m.bautismo.ministro_origen]?.toLowerCase() || ''}`),
      fact('Iglesia', m.bautismo.iglesia_bautismo_id && unitName(m.bautismo.iglesia_bautismo_id)),
      fact('Lugar', m.bautismo.lugar_bautismo), fact('Observaciones', m.bautismo.observaciones)));
  } else {
    baptismSection.append(h('p', { class: 'muted' }, 'Aún no registra bautismo. Mientras tanto pertenece a la Escuela Sabática y no puede ocupar cargos eclesiásticos.'));
  }
  blocks.push(baptismSection);
  clear(body, blocks);
}

// ---------- Currículum ----------
const CV = {
  familiares: { title: 'Familia', empty: 'Aún no hay familiares registrados.', icon: 'users', fields: [['parentesco', 'Parentesco', true], ['nombres_completos', 'Nombres completos', true], ['fecha_nacimiento', 'Fecha de nacimiento', false, 'date'], ['lugar_nacimiento', 'Lugar de nacimiento']],
    when: (x) => x.fecha_nacimiento ? fmtDate(x.fecha_nacimiento) : '—', what: (x) => x.nombres_completos, where: (x) => [x.parentesco, x.lugar_nacimiento].filter(Boolean).join(' · ') },
  estudios: { title: 'Estudios', empty: 'Aún no hay estudios registrados.', icon: 'graduation-cap', fields: [['institucion', 'Institución', true], ['nivel_estudio', 'Nivel', true], ['profesion_especialidad', 'Profesión o especialidad'], ['estado', 'Estado'], ['anio_inicio', 'Año de inicio', false, 'number'], ['anio_fin', 'Año de fin', false, 'number']],
    when: (x) => `${x.anio_inicio || '…'} – ${x.anio_fin || 'actual'}`, what: (x) => x.profesion_especialidad || x.nivel_estudio, where: (x) => [x.institucion, x.nivel_estudio, x.estado].filter(Boolean).join(' · ') },
  experiencias: { title: 'Experiencia laboral', empty: 'Aún no hay experiencia laboral registrada.', icon: 'briefcase', fields: [['institucion', 'Institución o empresa', true], ['cargo_desempenado', 'Cargo desempeñado', true], ['sector', 'Sector'], ['anio_inicio', 'Año de inicio', false, 'number'], ['anio_fin', 'Año de fin', false, 'number']],
    when: (x) => `${x.anio_inicio || '…'} – ${x.anio_fin || 'actual'}`, what: (x) => x.cargo_desempenado, where: (x) => [x.institucion, x.sector].filter(Boolean).join(' · ') },
  capacitaciones: { title: 'Capacitaciones', empty: 'Aún no hay capacitaciones registradas.', icon: 'presentation', fields: [['nombre', 'Nombre del curso', true], ['organizador', 'Organizador'], ['fecha_capacitacion', 'Fecha', false, 'date'], ['horas', 'Horas', false, 'number']],
    when: (x) => x.fecha_capacitacion ? fmtDate(x.fecha_capacitacion) : '—', what: (x) => x.nombre, where: (x) => [x.organizador, x.horas && `${x.horas} h`].filter(Boolean).join(' · ') },
};

async function curriculo(body, m, extra) {
  const types = Object.keys(CV);
  const data = await Promise.all(types.map((t) => api.get(`/api/feligreses/${m.id}/curriculo/${t}`)));
  const unitName = extra?.unitName || ((id) => `#${id}`);
  clear(body, h('div', { class: 'cv-toolbar' }, h('button', { class: 'btn', onclick: () => printCV(m, unitName) }, icon('printer'), 'Imprimir currículum')), types.map((t, i) => {
    const def = CV[t];
    return h('section', { class: 'cv-section' },
      h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, def.title), h('span', { class: 'muted' }, data[i].length || ''),
        h('div', { class: 'right' }, h('button', { class: 'btn btn-sm', onclick: () => cvForm(m, t, null, body, extra) }, icon('plus', 'icon-sm'), 'Agregar'))),
      data[i].length ? h('div', null, data[i].map((x) => {
        const more = h('button', { class: 'btn btn-ghost btn-sm btn-icon', 'aria-label': 'Acciones', onclick: () => openMenu(more, [
          { text: 'Editar', icon: 'pencil', onSelect: () => cvForm(m, t, x, body, extra) },
          { text: 'Archivar', icon: 'archive', danger: true, onSelect: () => confirmDialog({ title: 'Archivar registro', message: 'Dejará de mostrarse en el currículum. Puede restaurarse desde el backend.', confirmText: 'Archivar', danger: true,
            fields: field('Motivo', input({ name: 'motivo', required: true })),
            onConfirm: async (f) => { await api.post(`/api/feligreses/${m.id}/curriculo/${t}/${x.id}/archivar`, { motivo: formData(f).motivo || 'Sin motivo' }); curriculo(body, m, extra); } }) },
        ]) }, icon('ellipsis'));
        return h('div', { class: 'cv-item' }, h('div', { class: 'when' }, def.when(x)), h('div', null, h('div', { class: 'what' }, def.what(x)), h('div', { class: 'where' }, def.where(x))), more);
      })) : h('p', { class: 'muted', style: { fontSize: 'var(--text-sm)' } }, def.empty));
  }));
}

function cvForm(m, type, item, body, extra) {
  const def = CV[type];
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'cv-form' }, item ? 'Guardar cambios' : 'Agregar');
  const form = h('form', { id: 'cv-form', class: 'form-grid' }, def.fields.map(([name, label, req, type2]) =>
    field(label, input({ name, type: type2 || 'text', required: !!req, value: item?.[name] ?? '' }), { required: !!req })));
  const d = drawer({ title: `${item ? 'Editar' : 'Agregar'} · ${def.title}`, subtitle: fullName(m), body: form,
    foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const data = formData(form);
    for (const [name, , , t] of def.fields) if (t === 'number' && data[name] !== null) data[name] = Number(data[name]);
    try {
      await submitForm(form, submit, () => item ? api.patch(`/api/feligreses/${m.id}/curriculo/${type}/${item.id}`, data) : api.post(`/api/feligreses/${m.id}/curriculo/${type}`, data));
      d.close(); toast(item ? 'Cambios guardados' : `${def.title}: registro agregado`); curriculo(body, m, extra);
    } catch { /* mostrado */ }
  });
}

// ---------- Cargos ----------
async function cargos(body, m) {
  const rows = await officialsOf(m);
  const intro = m.condicion === 'BAUTIZADO'
    ? null
    : notice('info', 'Solo los feligreses bautizados pueden ser elegidos para cargos eclesiásticos y administrativos de la directiva.');
  if (!rows.length) { clear(body, intro, emptyState({ icon: 'award', title: 'Sin cargos registrados', text: 'Los cargos se asignan desde Cargos y elecciones, dentro del periodo de cada junta de nombramientos.', action: h('a', { class: 'btn', href: '#/elecciones' }, 'Ir a elecciones') })); return; }
  const todayStr = today();
  clear(body, intro, h('ol', { class: 'timeline' }, rows.map((r) => {
    const vigente = !r.fecha_cese && (!r.fecha_hasta || r.fecha_hasta >= todayStr);
    return h('li', null,
      h('span', { class: `node ${vigente ? 'bautizado' : ''}` }, icon('award')),
      h('div', null,
        h('div', { class: 't-title' }, r.cargo, ' ', vigente ? h('span', { class: 'badge ok' }, 'Vigente') : h('span', { class: 'badge plain' }, r.fecha_cese ? 'Cesado' : 'Concluido')),
        h('div', { class: 't-meta' }, `${r.unidad} · ${fmtDate(r.fecha_inicio)} – ${r.fecha_cese ? fmtDate(r.fecha_cese) : fmtDate(r.fecha_hasta)}`),
        r.motivo_cese && h('div', { class: 't-body' }, `Motivo del cese: ${r.motivo_cese}`)));
  })));
}

// ---------- Historial ----------
async function historial(body, m, { unitName }) {
  const hist = await api.get(`/api/feligreses/${m.id}/historial`);
  const events = [];
  events.push({ date: m.fecha_ingreso, cls: 'escuela', icon: 'user-plus', title: 'Ingresó a la Escuela Sabática', meta: unitName(m.iglesia_ingreso_id) });
  if (m.bautismo) events.push({ date: m.bautismo.fecha_bautismo, cls: 'bautizado', icon: 'droplets', title: 'Fue bautizado', meta: [m.bautismo.lugar_bautismo, m.bautismo.iglesia_bautismo_id && unitName(m.bautismo.iglesia_bautismo_id)].filter(Boolean).join(' · ') });
  for (const s of hist.situaciones) events.push({ date: s.fecha_movimiento, cls: s.situacion_nueva === 'BAJA' ? 'baja' : 'bautizado', icon: s.situacion_nueva === 'BAJA' ? 'user-x' : 'user-check',
    title: s.situacion_nueva === 'BAJA' ? 'Dado de baja' : 'Dado de alta nuevamente', meta: unitName(s.iglesia_id), body: [s.motivo, s.observaciones].filter(Boolean).join(' — ') });
  for (const t of hist.traslados) events.push({ date: (t.resuelto_en || t.solicitado_en || '').slice(0, 10), cls: t.estado === 'PENDIENTE' ? 'pendiente' : t.estado === 'ACEPTADO' ? '' : 'baja', icon: 'arrow-right-left',
    title: { PENDIENTE: 'Traslado solicitado', ACEPTADO: 'Traslado aceptado', RECHAZADO: 'Traslado rechazado', CANCELADO: 'Traslado cancelado' }[t.estado],
    meta: `${unitName(t.iglesia_origen_id)} → ${unitName(t.iglesia_destino_id)}`, body: t.motivo_resolucion || t.motivo });
  events.sort((a, b) => String(b.date).localeCompare(String(a.date)));

  const affiliations = hist.afiliaciones.map((a) => h('div', { class: 'list-row' },
    h('span', { class: 'avatar' }, icon('church', 'icon-sm')),
    h('div', { class: 'grow' }, h('div', { class: 'title' }, unitName(a.iglesia_id)), h('div', { class: 'sub' }, `${fmtDate(a.vigente_desde)} – ${a.vigente_hasta ? fmtDate(a.vigente_hasta) : 'actualidad'} · ${a.motivo || ''}`)),
    !a.vigente_hasta && h('span', { class: 'badge ok' }, 'Actual')));

  clear(body, h('div', { class: 'grid-2' },
    h('section', null, h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Línea de tiempo')),
      h('ol', { class: 'timeline' }, events.map((e) => h('li', null, h('span', { class: `node ${e.cls}` }, icon(e.icon)),
        h('div', null, h('div', { class: 't-title' }, e.title), h('div', { class: 't-meta' }, `${fmtDate(e.date)}${e.meta ? ' · ' + e.meta : ''}`), e.body && h('div', { class: 't-body' }, e.body)))))),
    h('section', { class: 'panel' }, h('div', { class: 'panel-head' }, h('h3', null, 'Iglesias a las que perteneció')), h('div', { class: 'list' }, affiliations))));
}

// ---------- Acciones ----------
async function baptize(m, ctx, { avatar, condBadge }) {
  const [list, churchOpts] = await Promise.all([ministers(), activeChurchOptions()]);
  const date = input({ name: 'fecha_bautismo', type: 'date', required: true, max: today(), min: m.fecha_nacimiento || undefined, value: today() });
  const ministerSel = h('div');
  const origin = { value: 'INTERNO' };
  const ministerHidden = h('input', { type: 'hidden', name: 'ministro_id' });
  const termCache = new Map();

  async function termsOf(id) {
    if (!termCache.has(id)) termCache.set(id, api.get(`/api/catalogos/ministros/${id}/vigencias`).catch(() => []));
    return termCache.get(id);
  }
  async function paintMinisters() {
    const keep = ministerHidden.value;
    const pool = list.filter((x) => x.origen === origin.value);
    const day = date.value;
    const rows = await Promise.all(pool.map(async (x) => {
      if (x.origen === 'EXTERNO') return { x, ok: true };
      const terms = await termsOf(x.id);
      const ok = terms.some((t) => t.fecha_desde <= day && (!t.fecha_hasta || t.fecha_hasta >= day));
      return { x, ok };
    }));
    rows.sort((a, b) => Number(b.ok) - Number(a.ok));
    // Si el ministro elegido sigue siendo válido en la nueva fecha, se conserva.
    ministerHidden.value = rows.some(({ x, ok }) => ok && String(x.id) === keep) ? keep : '';
    clear(ministerSel, rows.length ? h('div', { class: 'member-pick' }, h('div', { class: 'mp-list' }, rows.map(({ x, ok }) => {
      const radio = h('input', { type: 'radio', name: '_ministro', value: x.id, disabled: !ok, checked: ok && String(x.id) === ministerHidden.value, onchange: () => { ministerHidden.value = x.id; ministerSel.querySelectorAll('.mp-row').forEach((r) => r.classList.toggle('is-checked', r.contains(radio))); } });
      return h('label', { class: `mp-row ${radio.checked ? 'is-checked' : ''}`, style: ok ? null : { opacity: 0.55, cursor: 'not-allowed' } }, radio,
        h('span', { class: 'avatar' }, `${x.nombres[0]}${x.apellidos[0]}`),
        h('div', { class: 'grow' }, h('div', null, `${x.nombres} ${x.apellidos}`), h('div', { class: 'sub muted', style: { fontSize: 'var(--text-xs)' } }, ok ? `${FUNCION[x.funcion]} · ${country(x.pais_codigo)}` : 'Sin cargo eclesiástico vigente en esa fecha')));
    })))
      : h('p', { class: 'muted', style: { fontSize: 'var(--text-sm)' } }, origin.value === 'EXTERNO' ? 'No hay pastores externos registrados.' : 'No hay pastores internos registrados.'));
    if (origin.value === 'EXTERNO') ministerSel.append(h('button', { type: 'button', class: 'btn btn-sm', style: { marginTop: '10px' }, onclick: addExternal }, icon('plus', 'icon-sm'), 'Registrar pastor externo'));
  }
  async function addExternal() {
    const countries = await catalog('paises');
    await confirmDialog({
      title: 'Pastor externo', message: 'Pastores invitados o de otra unión que no pertenecen a la organización. No necesitan cargo eclesiástico vigente.', confirmText: 'Registrar',
      fields: h('div', { class: 'form-grid' },
        field('Nombres', input({ name: 'nombres', required: true }), { required: true }),
        field('Apellidos', input({ name: 'apellidos', required: true }), { required: true }),
        field('Función', select({ name: 'funcion', value: 'PASTOR_INVITADO' }, Object.entries(FUNCION).map(([value, label]) => ({ value, label })))),
        field('País', select({ name: 'pais_codigo', value: 'US' }, countries.map((c) => ({ value: c.codigo_iso2, label: c.nombre }))))),
      onConfirm: async (f) => {
        const data = formData(f);
        if (!data.nombres || !data.apellidos) throw new Error('Complete nombres y apellidos.');
        const created = await api.post('/api/catalogos/ministros', { ...data, origen: 'EXTERNO' });
        invalidate('ministers'); list.push({ ...data, origen: 'EXTERNO', id: created.id });
        await paintMinisters();
        ministerSel.querySelector(`input[value="${created.id}"]`)?.click();
      },
    });
  }
  date.addEventListener('change', paintMinisters);

  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'bap-form' }, icon('droplets'), 'Registrar bautismo');
  const form = h('form', { id: 'bap-form', style: { display: 'grid', gap: '18px' } },
    field('Fecha del bautismo', date, { required: true, hint: 'Los pastores internos se filtran por su cargo eclesiástico vigente en esta fecha.' }),
    h('div', { class: 'field' }, h('span', { class: 'label req' }, 'Ministro que bautizó'),
      segmented('_origen', [{ value: 'INTERNO', label: 'De la organización' }, { value: 'EXTERNO', label: 'Externo o invitado' }], 'INTERNO', (v) => { origin.value = v; paintMinisters(); }),
      ministerSel, ministerHidden),
    h('div', { class: 'form-grid' },
      field('Iglesia donde se bautizó', select({ name: 'iglesia_bautismo_id', value: m.iglesia_id }, churchOpts, { placeholder: 'Otra / no aplica' })),
      field('Lugar', input({ name: 'lugar_bautismo', placeholder: 'Ej. Río Cumbaza' })),
      field('Observaciones', textarea({ name: 'observaciones', rows: 2 }), { span: true })));

  const d = drawer({ title: 'Registrar bautismo', subtitle: `${fullName(m)} pasará de Escuela Sabática a bautizado.`, body: form,
    foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  paintMinisters();

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const data = formData(form);
    delete data._origen; delete data._ministro;
    if (!data.ministro_id) { toastError({ message: 'Seleccione el ministro que realizó el bautismo.' }); return; }
    data.ministro_id = Number(data.ministro_id);
    if (data.iglesia_bautismo_id) data.iglesia_bautismo_id = Number(data.iglesia_bautismo_id);
    try {
      await submitForm(form, submit, () => api.post(`/api/feligreses/${m.id}/bautismo`, data));
      d.close();
      // Momento autoral: la condición cambia en sitio, sin recargar la ficha.
      setTimeout(() => {
        condBadge.className = 'badge bautizado'; condBadge.textContent = 'Bautizado';
        avatar.classList.remove('escuela'); avatar.classList.add('bautizado', 'condition-shift');
        toast(`${m.nombres} ahora es feligrés bautizado`, { sub: `Bautismo del ${fmtDate(data.fecha_bautismo, true)}` });
        setTimeout(() => ctx.page.isConnected && window.dispatchEvent(new HashChangeEvent('hashchange')), 1300);
      }, 380);
    } catch { /* mostrado */ }
  });
}

async function changeSituation(m, next, ctx) {
  const toBaja = next === 'BAJA';
  await confirmDialog({
    title: toBaja ? `Dar de baja a ${m.nombres}` : `Dar de alta a ${m.nombres}`,
    message: toBaja ? 'Quedará en el historial con su motivo. Podrá darse de alta nuevamente cuando corresponda.' : 'Volverá a figurar como feligrés activo de su iglesia.',
    confirmText: toBaja ? 'Dar de baja' : 'Dar de alta', danger: toBaja,
    fields: h('div', { style: { display: 'grid', gap: '14px' } },
      field('Fecha', input({ name: 'fecha_movimiento', type: 'date', value: today(), max: today(), min: m.fecha_ingreso, required: true }), { required: true }),
      field('Motivo', select({ name: 'motivo', required: true }, (toBaja ? ['Inasistencia prolongada', 'Fallecimiento', 'Solicitud propia', 'Disciplina eclesiástica', 'Otro'] : ['Reincorporación', 'Reconciliación', 'Corrección de registro', 'Otro']).map((x) => ({ value: x, label: x })), { placeholder: 'Seleccione' }), { required: true }),
      field('Observaciones', textarea({ name: 'observaciones', rows: 2 }))),
    onConfirm: async (f) => {
      const data = formData(f);
      if (!data.motivo) throw new Error('Seleccione el motivo.');
      await api.post(`/api/feligreses/${m.id}/situacion`, { ...data, situacion: next, version_fila: m.version_fila });
      toast(toBaja ? `Baja registrada: ${m.nombres}` : `Alta registrada: ${m.nombres}`);
      window.dispatchEvent(new HashChangeEvent('hashchange'));
    },
  });
}

async function editProfile(m) {
  const [countries, docTypes] = await Promise.all([catalog('paises'), catalog('tipos-identificacion')]);
  const cOpts = countries.map((c) => ({ value: c.codigo_iso2, label: c.nombre }));
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'edit-form' }, 'Guardar cambios');
  const form = h('form', { id: 'edit-form', class: 'form-grid' },
    field('Nombres', input({ name: 'nombres', value: m.nombres, required: true }), { required: true }),
    field('Apellido paterno', input({ name: 'apellido_paterno', value: m.apellido_paterno, required: true }), { required: true }),
    field('Apellido materno', input({ name: 'apellido_materno', value: m.apellido_materno || '' })),
    field('Fecha de nacimiento', input({ name: 'fecha_nacimiento', type: 'date', value: m.fecha_nacimiento || '', max: today() })),
    field('Tipo de documento', select({ name: 'tipo_documento', value: m.tipo_documento }, docTypes.map((t) => ({ value: t.codigo, label: t.nombre })))),
    field('Número de documento', input({ name: 'numero_documento', value: m.numero_documento, required: true }), { required: true }),
    field('País emisor', select({ name: 'pais_documento_codigo', value: m.pais_documento_codigo }, cOpts)),
    field('País de origen', select({ name: 'pais_origen_codigo', value: m.pais_origen_codigo }, cOpts)),
    field('Teléfono', input({ name: 'telefono', type: 'tel', value: m.telefono || '' })),
    field('Correo', input({ name: 'correo', type: 'email', value: m.correo || '' })),
    field('Dirección', input({ name: 'direccion', value: m.direccion || '' }), { span: true }),
    m.menor_al_registro && field('Apoderado', input({ name: 'apoderado_nombre', value: m.apoderado_nombre || '' })),
    m.menor_al_registro && field('Documento del apoderado', input({ name: 'apoderado_documento', value: m.apoderado_documento || '' })));
  const d = drawer({ title: 'Editar datos generales', subtitle: fullName(m), body: form, wide: true,
    foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!form.reportValidity()) return;
    const data = formData(form);
    for (const k of ['nombres', 'apellido_paterno', 'apellido_materno']) if (data[k]) data[k] = normalizeName(data[k]);
    try {
      await submitForm(form, submit, () => api.patch(`/api/feligreses/${m.id}`, { ...data, version_fila: m.version_fila }));
      d.close(); toast('Datos actualizados');
      window.dispatchEvent(new HashChangeEvent('hashchange'));
    } catch { /* mostrado */ }
  });
}

export async function issueDocument(tipo, referenciaId) {
  try {
    const doc = await api.post('/api/documentos', { tipo, referencia_id: referenciaId });
    await api.download(`/api/documentos/${doc.id}/archivo`, `${tipo.toLowerCase()}-${referenciaId}.pdf`);
    toast('Documento emitido');
  } catch (err) { toastError(err); }
}

// ---------- Currículum imprimible ----------
// Hoja A4 con membrete de la iglesia. Se arma fuera de la app, se imprime con el
// diálogo del navegador (o "Guardar como PDF") y se retira al terminar.
export async function printCV(m, unitName) {
  let data, minister = null;
  try {
    data = await Promise.all(Object.keys(CV).map((t) => api.get(`/api/feligreses/${m.id}/curriculo/${t}`)));
    if (m.bautismo) minister = (await ministers().catch(() => [])).find((x) => x.id === m.bautismo.ministro_id) || null;
  } catch (err) { toastError(err); return; }
  const [familia, estudios, experiencias, capacitaciones] = data;
  const church = unitName(m.iglesia_id);
  const years = age(m.fecha_nacimiento);
  const row = (k, v) => v ? h('div', { class: 'pd-fact' }, h('dt', null, k), h('dd', null, v)) : null;
  const section = (title, items, empty) => h('section', { class: 'pd-section' },
    h('h2', null, title),
    items.length ? items : h('p', { class: 'pd-empty' }, empty));
  const entry = (when, what, where) => h('div', { class: 'pd-entry' }, h('div', { class: 'pd-when' }, when), h('div', null, h('div', { class: 'pd-what' }, what), where && h('div', { class: 'pd-where' }, where)));

  const doc = h('article', { class: 'print-doc', 'aria-hidden': 'true' },
    h('header', { class: 'pd-head' },
      h('img', { src: 'assets/logo-simbolo.png', alt: '' }),
      h('div', { class: 'pd-org' }, h('div', { class: 'pd-kicker' }, 'Iglesia Adventista del Séptimo Día'), h('div', { class: 'pd-church' }, church)),
      h('div', { class: 'pd-doc' }, h('div', { class: 'pd-kicker' }, 'Currículum'), h('div', null, fmtDate(today(), true)))),
    h('div', { class: 'pd-rule' }),
    h('div', { class: 'pd-hero' },
      h('h1', null, fullName(m)),
      h('p', null, [`${m.tipo_documento} ${m.numero_documento}`, years !== null && `${years} años`, CONDICION[m.condicion]?.label, `Miembro desde ${fmtDate(m.fecha_ingreso, true)}`].filter(Boolean).join('  ·  '))),
    h('div', { class: 'pd-cols' },
      h('section', { class: 'pd-section' }, h('h2', null, 'Datos personales'), h('dl', { class: 'pd-facts' },
        row('Nacimiento', m.fecha_nacimiento && fmtDate(m.fecha_nacimiento, true)), row('País de origen', country(m.pais_origen_codigo)),
        row('Teléfono', m.telefono), row('Correo', m.correo), row('Dirección', m.direccion))),
      h('section', { class: 'pd-section' }, h('h2', null, 'Vida en la iglesia'), h('dl', { class: 'pd-facts' },
        row('Iglesia', church), row('Iglesia de ingreso', m.iglesia_ingreso_id !== m.iglesia_id && unitName(m.iglesia_ingreso_id)),
        row('Bautismo', m.bautismo ? fmtDate(m.bautismo.fecha_bautismo, true) : 'Escuela Sabática, aún sin bautismo'),
        row('Bautizado por', minister && `${minister.nombres} ${minister.apellidos}`),
        row('Situación', m.situacion === 'ALTA' ? 'Activo' : 'De baja')))),
    section('Estudios', estudios.map((x) => entry(CV.estudios.when(x), CV.estudios.what(x), CV.estudios.where(x))), 'Sin estudios registrados.'),
    section('Experiencia laboral', experiencias.map((x) => entry(CV.experiencias.when(x), CV.experiencias.what(x), CV.experiencias.where(x))), 'Sin experiencia laboral registrada.'),
    section('Capacitaciones', capacitaciones.map((x) => entry(CV.capacitaciones.when(x), CV.capacitaciones.what(x), CV.capacitaciones.where(x))), 'Sin capacitaciones registradas.'),
    section('Familia', familia.map((x) => entry(x.parentesco, x.nombres_completos, [x.fecha_nacimiento && `Nació el ${fmtDate(x.fecha_nacimiento, true)}`, x.lugar_nacimiento].filter(Boolean).join(' · '))), 'Sin familiares registrados.'),
    h('footer', { class: 'pd-foot' }, h('span', null, `Emitido por ${church}`), h('span', null, 'Documento de uso interno · IMSSDARM')));

  document.querySelector('.print-doc')?.remove();
  document.body.append(doc);
  document.documentElement.classList.add('printing');
  const previousTitle = document.title;
  document.title = `CV - ${fullName(m)}`;
  const done = () => { doc.remove(); document.documentElement.classList.remove('printing'); document.title = previousTitle; };
  window.addEventListener('afterprint', done, { once: true });
  const img = doc.querySelector('img');
  if (!img.complete) await new Promise((r) => { img.onload = img.onerror = r; });
  await document.fonts?.ready;
  window.print();
}

const regionNames = new Intl.DisplayNames(['es'], { type: 'region' });
function country(code) { try { return code ? regionNames.of(code) : '—'; } catch { return code; } }
