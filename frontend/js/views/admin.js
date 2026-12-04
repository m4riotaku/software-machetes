// Administración: usuarios del sistema (secretarios), perfiles con sus
// permisos por módulo y auditoría. Los pastores NO son usuarios.
import { h, icon, clear, fmtDate, formData, relative } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { units } from '../lib/store.js';
import { pageHead, tabs, table, skeletonTable, emptyState, errorState, drawer, field, input, select, textarea, submitForm, toast, notice } from '../lib/ui.js';

export async function render({ page, params }) {
  const current = params.tab || 'usuarios';
  const body = h('div');
  const action = current === 'usuarios' ? h('button', { class: 'btn btn-primary', onclick: () => createUser(() => users(body)) }, icon('user-plus'), 'Nuevo usuario')
    : current === 'perfiles' ? h('button', { class: 'btn btn-primary', onclick: () => createProfile(() => profiles(body)) }, icon('shield-plus'), 'Nuevo perfil') : null;
  clear(page,
    pageHead({ title: 'Usuarios *y perfiles*', sub: 'Los usuarios son quienes operan el sistema (secretarios de iglesia, distrito o unión). Cada uno trabaja dentro de la unidad que se le asigna.', actions: action }),
    tabs([{ id: 'usuarios', label: 'Usuarios' }, { id: 'perfiles', label: 'Perfiles y permisos' }, { id: 'auditoria', label: 'Auditoría' }], current, (id) => { location.hash = `#/admin/${id}`; }),
    body);
  ({ usuarios: users, perfiles: profiles, auditoria: audit })[current](body);
}

async function users(body) {
  clear(body, skeletonTable(4, 4));
  try {
    const rows = await api.all('/api/admin/usuarios');
    clear(body, table({
      rows,
      columns: [
        { label: 'Usuario', render: (u) => h('div', { class: 'cell-person' }, h('span', { class: 'avatar' }, `${(u.nombres || '?')[0]}${(u.apellidos || '')[0] || ''}`), h('div', null, h('div', { class: 'name' }, `${u.nombres || ''} ${u.apellidos || ''}`), h('div', { class: 'sub' }, u.nombre_usuario))) },
        { label: 'Correo', render: (u) => u.correo || '—', class: 'hide-sm' },
        { label: 'Estado', render: (u) => (u.archivado_en ? h('span', { class: 'badge baja' }, 'Archivado') : h('span', { class: 'badge ok' }, 'Activo')) },
      ],
      empty: emptyState({ icon: 'user-cog', title: 'Sin usuarios' }),
    }));
  } catch (err) { clear(body, errorState(err, () => users(body))); }
}

async function createUser(done) {
  const [profilesList, unitList] = await Promise.all([api.get('/api/admin/perfiles'), units()]);
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'usr-form' }, 'Crear usuario');
  const form = h('form', { id: 'usr-form', class: 'form-grid' },
    field('Nombres', input({ name: 'nombres', required: true }), { required: true }),
    field('Apellidos', input({ name: 'apellidos', required: true }), { required: true }),
    field('Usuario', input({ name: 'nombre_usuario', required: true, autocomplete: 'off', pattern: '[a-zA-Z0-9_.-]{3,80}' }), { required: true, hint: 'Letras, números, punto o guion.' }),
    field('Correo', input({ name: 'correo', type: 'email' })),
    field('Contraseña inicial', input({ name: 'contrasena', type: 'password', required: true, autocomplete: 'new-password', minlength: 10 }), { required: true, span: true, hint: 'Mínimo 10 caracteres. El usuario debería cambiarla al ingresar.' }),
    field('Perfil', select({ name: 'perfil_id', required: true }, profilesList.map((p) => ({ value: p.id, label: p.nombre })), { placeholder: 'Seleccione' }), { required: true }),
    field('Unidad asignada', select({ name: 'unidad_id', required: true }, unitList.map((u) => ({ value: u.id, label: u.nombre })), { placeholder: 'Seleccione' }), { required: true }));
  const d = drawer({ title: 'Nuevo usuario', body: h('div', { style: { display: 'grid', gap: '18px' } }, form, notice('info', 'Los pastores y ancianos no necesitan usuario: se registran como feligreses y, si corresponde, en Pastores y ancianos.')),
    foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (e) => {
    e.preventDefault(); if (!form.reportValidity()) return;
    const { perfil_id, unidad_id, ...data } = formData(form);
    try {
      await submitForm(form, submit, () => api.post('/api/admin/usuarios', { ...data, perfil_id: Number(perfil_id), unidad_id: Number(unidad_id) }));
      d.close(); toast('Usuario creado'); done();
    } catch { /* mostrado */ }
  });
}

async function profiles(body) {
  clear(body, skeletonTable(3, 3));
  try {
    const rows = await api.get('/api/admin/perfiles');
    const detailBox = h('div', { style: { marginTop: '24px' } });
    clear(body, table({ rows, onRow: (p) => perms(p, detailBox), columns: [
      { label: 'Perfil', render: (p) => h('div', null, h('div', { style: { fontWeight: 500 } }, p.nombre), p.descripcion && h('div', { class: 'muted', style: { fontSize: 'var(--text-xs)' } }, p.descripcion)) },
      { label: 'Estado', render: (p) => (p.nombre === 'ROOT' ? h('span', { class: 'badge info' }, 'Acceso total') : p.archivado_en ? h('span', { class: 'badge baja' }, 'Archivado') : h('span', { class: 'badge ok' }, 'Activo')) },
      { label: h('span', { class: 'sr-only' }, 'Abrir'), class: 'actions', render: () => icon('chevron-right', 'row-chevron') }] }), detailBox);
  } catch (err) { clear(body, errorState(err, () => profiles(body))); }
}

function createProfile(done) {
  const submit = h('button', { class: 'btn btn-primary', type: 'submit', form: 'prof-form' }, 'Crear perfil');
  const form = h('form', { id: 'prof-form', class: 'form-grid' },
    field('Nombre', input({ name: 'nombre', required: true, placeholder: 'Ej. Secretario de iglesia' }), { required: true, span: true }),
    field('Descripción', textarea({ name: 'descripcion', rows: 2 }), { span: true }));
  const d = drawer({ title: 'Nuevo perfil', subtitle: 'Después marque los permisos del perfil módulo por módulo.', body: form,
    foot: [h('button', { class: 'btn', type: 'button', onclick: () => d.close() }, 'Cancelar'), submit] });
  form.addEventListener('submit', async (e) => {
    e.preventDefault(); if (!form.reportValidity()) return;
    try {
      await submitForm(form, submit, () => api.post('/api/admin/perfiles', formData(form)));
      d.close(); toast('Perfil creado', { sub: 'Elíjalo en la lista para asignarle permisos.' }); done();
    } catch { /* mostrado */ }
  });
}

async function perms(p, box) {
  if (p.nombre === 'ROOT') { clear(box, notice('info', 'El perfil ROOT tiene acceso total y no se configura por módulos.')); return; }
  clear(box, h('div', { class: 'skeleton', style: { height: '160px' } }));
  try {
    const data = await api.get(`/api/admin/perfiles/${p.id}/permisos`);
    const modules = data.modulos || [];
    const actions = data.acciones || [];
    const granted = new Set((data.asignados || []).map((x) => `${x.modulo_codigo}|${x.accion}`));
    clear(box, h('section', { class: 'panel' }, h('div', { class: 'panel-head' }, h('h3', null, `Permisos de ${p.nombre}`)),
      h('div', { class: 'panel-pad', style: { paddingBottom: 0 } }, notice('info', 'Registrar o editar feligreses también requiere Catálogos: Ver (países y tipos de documento). Ver iglesias y la estructura requiere Organización: Ver.')),
      modules.length ? h('div', { class: 'panel-pad', style: { overflowX: 'auto' } }, h('table', { class: 'perm-grid' },
        h('thead', null, h('tr', null, h('th', null, 'Módulo'), actions.map((a) => h('th', null, a.nombre)))),
        h('tbody', null, modules.map((m) => h('tr', null, h('td', null, m.nombre), actions.map((a) => h('td', null,
          h('input', { type: 'checkbox', checked: granted.has(`${m.codigo}|${a.codigo}`), 'aria-label': `${m.nombre}: ${a.nombre}`, style: { accentColor: 'var(--denim)' },
            onchange: async (e) => { try { await api.put(`/api/admin/perfiles/${p.id}/permisos/${m.codigo}/${a.codigo}`, { habilitado: e.target.checked, motivo: 'Ajuste desde la interfaz' }); toast('Permiso actualizado'); } catch (err) { e.target.checked = !e.target.checked; toast(err.message, { type: 'error' }); } } }))))))))
        : emptyState({ icon: 'shield', title: 'Sin módulos', text: 'No hay módulos configurados.' })));
  } catch (err) { clear(box, errorState(err)); }
}

async function audit(body) {
  clear(body, skeletonTable(4, 6));
  try {
    const [rows, people, unitList] = await Promise.all([api.get('/api/admin/auditoria', { limite: 200 }), api.all('/api/admin/usuarios').catch(() => []), units()]);
    const who = Object.fromEntries(people.map((u) => [u.id, `${u.nombres || ''} ${u.apellidos || ''}`.trim() || u.nombre_usuario]));
    const nice = (s) => (s ? s.charAt(0) + s.slice(1).toLowerCase().replace(/_/g, ' ') : '—');
    clear(body, table({ rows, columns: [
      { label: 'Cuándo', render: (r) => h('div', null, h('div', null, fmtDate(new Date(`${r.ocurrido_en}Z`))), h('div', { class: 'muted', style: { fontSize: 'var(--text-xs)' } }, `${new Date(`${r.ocurrido_en}Z`).toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' })} · ${relative(r.ocurrido_en)}`)) },
      { label: 'Evento', render: (r) => h('span', { class: 'badge plain' }, nice(r.evento)) },
      { label: 'Registro', render: (r) => `${nice(r.entidad)}${r.registro_clave ? ` #${r.registro_clave}` : ''}` },
      { label: 'Unidad', render: (r) => unitList.find((u) => u.id === r.unidad_id)?.nombre || '—', class: 'hide-sm' },
      { label: 'Usuario', render: (r) => who[r.actor_id] || (r.actor_id ? `#${r.actor_id}` : 'Sistema') },
    ], empty: emptyState({ icon: 'scroll-text', title: 'Sin eventos de auditoría' }), foot: `${rows.length} eventos más recientes` }));
  } catch (err) { clear(body, errorState(err, () => audit(body))); }
}

