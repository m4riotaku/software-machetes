// Estado compartido y cachés de catálogos (se consultan una vez por sesión).
import { api } from './api.js';
import { h, fullName, personAvatar, CONDICION } from './dom.js';

export const store = {
  user: null,
  scope: null,          // { id, nombre, nivel } unidad activa para listas y reportes
  cache: new Map(),
};

export async function cached(key, loader) {
  if (!store.cache.has(key)) store.cache.set(key, loader().catch((e) => { store.cache.delete(key); throw e; }));
  return store.cache.get(key);
}
export const invalidate = (...keys) => keys.forEach((k) => store.cache.delete(k));

// Permisos del usuario (vienen en /api/auth/yo). El administrador global puede todo.
export function can(modulo, accion = 'VER') {
  const u = store.user;
  if (!u) return false;
  if (u.administrador_global) return true;
  return (u.permisos || []).some((p) => p.modulo_codigo === modulo && p.accion === accion);
}

// Sin permiso de Organización el backend responde 403 a /api/unidades: en ese
// caso se trabaja con las unidades asignadas al usuario.
export const units = () => cached('units', () => api.all('/api/unidades', {}, { max: Infinity }).catch((err) => {
  if (err.status !== 403) throw err;
  return (store.user?.asignaciones || []).map((a) => ({ id: a.unidad_id, nombre: a.unidad, nivel: null, padre_id: null }));
}));
export const churches = () => cached('churches', () => api.all('/api/iglesias', {}, { max: Infinity }).catch(async (err) => {
  if (err.status !== 403) throw err;
  return (await units()).map((u) => ({ ...u, activa: 1 }));
}));
export const catalog = (name) => cached(`cat:${name}`, () => api.all(`/api/catalogos/${name}`, {}, { offset: true }));
export const ministers = () => cached('ministers', () => api.all('/api/catalogos/ministros', {}, { offset: true }));
export const positions = () => cached('positions', () => api.all('/api/catalogos/cargos', {}, { offset: true }));

export async function unitName(id) {
  const list = await units();
  return list.find((u) => u.id === Number(id))?.nombre || '—';
}

// Ids de la unidad activa y todo lo que depende de ella. El backend filtra
// "unidadId" por coincidencia exacta, así que las listas por ámbito se piden
// sin ese filtro (el backend ya limita a lo que el usuario puede ver) y se
// recortan aquí a la rama elegida.
export async function scopeIds() {
  const us = await units();
  if (!store.scope) return null;
  const ids = new Set([store.scope.id]);
  let grew = true;
  while (grew) { grew = false; for (const u of us) if (u.padre_id && ids.has(u.padre_id) && !ids.has(u.id)) { ids.add(u.id); grew = true; } }
  return ids;
}
export async function inScope(rows, key) {
  const ids = await scopeIds();
  return ids ? rows.filter((r) => ids.has(r[key])) : rows;
}

// Iglesias visibles dentro de la unidad activa
export async function churchesInScope() {
  const [all, us] = await Promise.all([churches(), units()]);
  if (!store.scope || store.scope.nivel === 5) return store.scope?.nivel === 5 ? all.filter((c) => c.id === store.scope.id) : all;
  const ids = new Set([store.scope.id]);
  let grew = true;
  while (grew) { grew = false; for (const u of us) if (u.padre_id && ids.has(u.padre_id) && !ids.has(u.id)) { ids.add(u.id); grew = true; } }
  return all.filter((c) => ids.has(c.id));
}

export const activeChurchOptions = async () => (await churchesInScope()).filter((c) => c.activa !== 0 && !c.fecha_baja)
  .map((c) => ({ value: c.id, label: c.nombre }));

// Búsqueda de feligreses para los selectores
export async function searchMembers(term, { iglesiaId, filter } = {}) {
  const rows = await api.get('/api/feligreses', { buscar: term || undefined, iglesiaId, limite: 20 });
  return rows.map((r) => {
    const verdict = filter ? filter(r) : null;
    return {
      value: r.id, label: fullName(r), data: r,
      sub: `${r.tipo_documento} ${r.numero_documento} · ${r.iglesia} · ${CONDICION[r.condicion]?.label || ''}${r.situacion === 'BAJA' ? ' · De baja' : ''}`,
      lead: personAvatar(r), disabled: !!verdict, reason: verdict,
    };
  });
}

// Historial de cargos de un feligrés (el backend no tiene endpoint propio: se arma desde las elecciones)
export async function officialsOf(member) {
  const elections = await api.all('/api/elecciones').catch(() => []);
  const details = await Promise.all(elections.map((e) => api.get(`/api/elecciones/${e.id}`).catch(() => null)));
  const unitsList = await units();
  const out = [];
  for (const e of details.filter(Boolean)) for (const o of e.oficiales || []) if (o.feligres_id === member.id) {
    out.push({ id: o.id, cargo: o.cargo, unidad: unitsList.find((u) => u.id === e.unidad_id)?.nombre || '—', fecha_inicio: o.fecha_inicio, fecha_hasta: e.fecha_hasta, fecha_cese: o.fecha_cese, motivo_cese: o.motivo_cese });
  }
  return out.sort((a, b) => String(b.fecha_inicio).localeCompare(String(a.fecha_inicio)));
}

export const ministerLabel = (m) => `${m.nombres} ${m.apellidos}`;
export const FUNCION = { PASTOR: 'Pastor', ANCIANO: 'Anciano', PASTOR_INVITADO: 'Pastor invitado' };
export const ORIGEN = { INTERNO: 'Interno', EXTERNO: 'Externo' };

export const link = (href, ...children) => h('a', { href }, ...children);
