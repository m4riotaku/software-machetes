// Arranque: inicio de sesión, estructura (barra superior con navegación en
// píldora), enrutador por hash y paleta de búsqueda (Ctrl+K).
import { h, icon, clear, fullName, personAvatar, debounce } from './lib/dom.js';
import { api } from './lib/api.js';
import { store, units, can } from './lib/store.js';
import { toast, openMenu, errorState, emptyState, seal } from './lib/ui.js';

import * as inicio from './views/inicio.js';
import * as feligreses from './views/feligreses.js';
import * as ficha from './views/ficha.js';
import * as nuevo from './views/nuevo-feligres.js';
import * as traslados from './views/traslados.js';
import * as aportes from './views/aportes.js';
import * as mision from './views/mision.js';
import * as organizacion from './views/organizacion.js';
import * as ministros from './views/ministros.js';
import * as elecciones from './views/elecciones.js';
import * as reportes from './views/reportes.js';
import * as admin from './views/admin.js';

const app = document.getElementById('app');

// ---------- Navegación ----------
const PRIMARY = [
  { href: '#/', icon: 'house', label: 'Inicio', match: /^\/$/ },
  { href: '#/feligreses', icon: 'users', label: 'Feligreses', match: /^\/feligreses/, mod: 'FELIGRESES' },
  { href: '#/traslados', icon: 'arrow-right-left', label: 'Traslados', match: /^\/traslados/, badge: 'pending', mod: 'TRASLADOS' },
  { href: '#/aportes', icon: 'hand-coins', label: 'Diezmos', match: /^\/aportes/, mod: 'APORTES' },
  { href: '#/organizacion', icon: 'church', label: 'Iglesias', match: /^\/organizacion/, mod: 'ORGANIZACION' },
  { href: '#/reportes', icon: 'chart-column', label: 'Reportes', match: /^\/reportes/, mod: 'REPORTES' },
];
const MORE = [
  { href: '#/mision', icon: 'footprints', label: 'Actividad misionera', match: /^\/mision/, mod: 'MISION' },
  { href: '#/ministros', icon: 'book-open', label: 'Pastores y ancianos', match: /^\/ministros/, mod: 'CATALOGOS' },
  { href: '#/elecciones', icon: 'vote', label: 'Cargos y elecciones', match: /^\/elecciones/, mod: 'ELECCIONES' },
  { href: '#/admin/usuarios', icon: 'user-cog', label: 'Usuarios y perfiles', match: /^\/admin/, mod: 'ADMIN' },
];
const allowed = (item) => !item.mod || (item.mod === 'ADMIN' ? !!store.user?.administrador_global : can(item.mod));
const ALL_PAGES = [...PRIMARY, ...MORE];

const ROUTES = [
  [/^\/$/, inicio, () => [['Inicio']]],
  [/^\/feligreses$/, feligreses, () => [['Feligreses']]],
  [/^\/feligreses\/nuevo$/, nuevo, () => [['Feligreses', '#/feligreses'], ['Nuevo registro']]],
  [/^\/feligreses\/(?<id>\d+)(?:\/(?<tab>\w+))?$/, ficha, () => [['Feligreses', '#/feligreses'], ['Ficha']]],
  [/^\/traslados$/, traslados, () => [['Traslados']]],
  [/^\/aportes$/, aportes, () => [['Diezmos y aportes']]],
  [/^\/mision$/, mision, () => [['Actividad misionera']]],
  [/^\/organizacion(?:\/(?<id>\d+))?$/, organizacion, () => [['Estructura e iglesias']]],
  [/^\/ministros$/, ministros, () => [['Pastores y ancianos']]],
  [/^\/elecciones(?:\/(?<id>\d+))?$/, elecciones, () => [['Cargos y elecciones']]],
  [/^\/reportes$/, reportes, () => [['Reportes']]],
  [/^\/admin\/(?<tab>usuarios|perfiles|auditoria)$/, admin, () => [['Usuarios y perfiles']]],
];

let shell = null;

const brand = (sub = 'Iglesia Adventista del Séptimo Día') => h('a', { class: 'brand-inline', href: '#/' },
  h('span', { class: 'logo-mark' }),
  h('span', { class: 'wordmark' }, h('strong', null, 'Feligresía'), h('small', null, sub)));

// ---------- Inicio de sesión ----------
function renderLogin(reason) {
  document.title = 'Ingresar · IMSSDARM';
  const user = h('input', { name: 'username', autocomplete: 'username', placeholder: 'Usuario', 'aria-label': 'Usuario', required: true, autofocus: true });
  const pass = h('input', { name: 'password', type: 'password', autocomplete: 'current-password', placeholder: 'Contraseña', 'aria-label': 'Contraseña', required: true });
  const submit = h('button', { class: 'btn btn-primary', type: 'submit' }, h('span', null, 'Ingresar'), h('span', { class: 'arrow-dot' }, icon('arrow-right', 'icon-sm')));
  const status = h('div', { class: 'login-status' }, reason && h('div', { class: 'notice info' }, icon('info'), h('div', null, reason)));
  const server = h('span', { class: 'chip' }, h('span', { class: 'dot pendiente' }), 'Conectando con el servidor…');

  const form = h('form', { class: 'login-form', onsubmit: async (e) => {
    e.preventDefault();
    clear(status);
    submit.setAttribute('aria-busy', 'true');
    try {
      await api.login(user.value.trim(), pass.value);
      await boot();
    } catch (err) {
      const msg = err.status === 401 || err.status === 400 ? 'Usuario o contraseña incorrectos.' : err.message;
      clear(status, h('div', { class: 'notice danger' }, icon('circle-alert'), h('div', null, msg)));
      pass.select();
    } finally { submit.removeAttribute('aria-busy'); }
  } },
    h('label', { class: 'lf-field' }, icon('user-round'), user),
    h('span', { class: 'lf-sep' }),
    h('label', { class: 'lf-field' }, icon('lock-keyhole'), pass),
    submit);

  api.health().then((ok) => clear(server,
    h('span', { class: `dot ${ok ? 'live' : 'baja'}` }),
    ok ? 'Servidor en línea' : 'Servidor sin conexión'));

  clear(app, h('main', { class: 'login' },
    h('header', { class: 'login-top' }, brand('IMSSDARM · Perú'), server),
    h('section', { class: 'login-hero' },
      h('h1', null, 'Cada nombre,', h('em', null, 'una historia de fe.')),
      h('p', { class: 'lead' }, 'Feligreses, bautismos, traslados y diezmos de la Iglesia Adventista del Séptimo Día, ordenados en un solo registro.'),
      form, status),
    h('section', { class: 'login-stage', 'aria-hidden': 'true' },
      h('div', { class: 'float-card fc-1 tilt-l' }, h('div', { class: 'fc-icon clay' }, icon('book-open-text')),
        h('h3', null, 'Del aula al bautismo.'), h('p', null, 'Todo feligrés empieza en la Escuela Sabática.')),
      h('div', { class: 'float-card fc-2 tilt-r' }, h('div', { class: 'fc-icon denim' }, icon('arrow-right-left')),
        h('h3', null, 'Traslados con historia.'), h('p', null, 'Quién, cuándo y por qué, de iglesia a iglesia.')),
      h('div', { class: 'float-card fc-3' }, h('div', { class: 'fc-icon teal' }, icon('hand-coins')),
        h('h3', null, 'Diezmos del mes.'), h('p', null, 'Con constancia para cada feligrés.')),
      seal(),
      h('figure', { class: 'login-photo', style: { margin: 0 } },
        h('img', { src: 'assets/iglesia.webp', alt: 'Templo de la Iglesia Adventista del Séptimo Día', loading: 'eager', decoding: 'async' })))));
  user.focus();
}

// ---------- Estructura principal ----------
function navLink(item, extra = {}) {
  const a = h('a', { class: 'nav-link', href: item.href, dataset: { match: item.match.source }, ...extra }, icon(item.icon), h('span', null, item.label));
  if (item.badge) a.append(h('span', { class: 'count', hidden: true, dataset: { badge: item.badge } }));
  return a;
}

function buildShell() {
  const primary = PRIMARY.filter(allowed);
  const extra = MORE.filter(allowed);
  const more = h('button', { class: 'nav-link', type: 'button', hidden: !extra.length, dataset: { match: extra.map((m) => m.match.source).join('|') || '^$x' }, onclick: () => openMenu(more,
    extra.map((m) => ({ text: m.label, icon: m.icon, onSelect: () => { location.hash = m.href; } })), { align: 'left' }) },
    h('span', null, 'Más'), icon('chevron-down', 'icon-sm'));
  const nav = h('nav', { class: 'pillnav', 'aria-label': 'Principal' }, primary.map((i) => navLink(i)), more);

  const scopeLabel = h('strong');
  const scopeBtn = h('button', { class: 'scope-btn', 'aria-label': 'Cambiar unidad de trabajo', onclick: () => chooseScope(scopeBtn) }, icon('map-pin', 'icon-sm'), scopeLabel, icon('chevrons-up-down', 'icon-sm'));
  const sheetScopeLabel = h('strong');
  const sheetScope = h('button', { class: 'nav-link sheet-scope', type: 'button', onclick: () => chooseScope(sheetScope) }, icon('map-pin'), h('span', null, 'Unidad: '), sheetScopeLabel);
  const sheet = h('nav', { class: 'nav-sheet', 'aria-label': 'Menú' }, ALL_PAGES.filter(allowed).map((i) => navLink(i)), sheetScope);
  const first = (store.user.nombres || '').split(' ')[0] || store.user.nombre_usuario;
  const initials = `${(store.user.nombres || '?')[0]}${(store.user.apellidos || '')[0] || ''}`.toUpperCase();
  const userBtn = h('button', { class: 'user-btn', 'aria-label': 'Cuenta', onclick: () => openMenu(userBtn, [
    { label: `${store.user.nombres || ''} ${store.user.apellidos || ''} · ${store.user.nombre_usuario}` },
    { text: 'Cerrar sesión', icon: 'log-out', onSelect: logout },
  ]) }, h('span', null, first), h('span', { class: 'avatar' }, initials));
  const crumbs = h('div', { class: 'crumbs' });
  const outlet = h('div', { id: 'outlet' });

  const root = h('div', { class: 'shell' },
    h('header', { class: 'topbar' },
      h('button', { class: 'btn btn-ghost btn-icon menu-toggle', 'aria-label': 'Abrir menú', onclick: () => root.classList.toggle('nav-open') }, icon('menu')),
      brand('IMSSDARM'),
      nav,
      h('div', { class: 'topbar-right' },
        h('button', { class: 'search-trigger', onclick: openPalette, 'aria-label': 'Buscar' }, icon('search'), h('span', null, 'Buscar'), h('kbd', null, 'Ctrl K')),
        scopeBtn, userBtn)),
    sheet,
    h('main', { class: 'main-content' }, h('div', { class: 'page crumbs-bar', style: { paddingBottom: 0 } }, crumbs), outlet));
  clear(app, root);
  return { root, outlet, crumbs, scopeLabel, sheetScopeLabel };
}

window.addEventListener('scroll', () => shell?.root.classList.toggle('scrolled', window.scrollY > 4), { passive: true });

function setScope(unit) {
  store.scope = unit;
  sessionStorage.setItem('imssdarm.scope', unit.id);
  shell.scopeLabel.textContent = unit.nombre;
  shell.sheetScopeLabel.textContent = unit.nombre;
}

async function chooseScope(anchor) {
  const all = await units();
  const assigned = store.user.administrador_global ? all.filter((u) => u.nivel <= 4 && !u.archivado_en)
    : all.filter((u) => store.user.asignaciones?.some((a) => a.unidad_id === u.id));
  const list = assigned.length ? assigned : all.filter((u) => u.nivel === 1);
  openMenu(anchor, [{ label: 'Trabajar dentro de' }, ...list.slice(0, 20).map((u) => ({
    text: u.nombre, icon: u.nivel === 5 ? 'church' : 'building-2', checked: store.scope?.id === u.id,
    onSelect: () => { setScope(u); toast(`Unidad activa: ${u.nombre}`, { type: 'info' }); route(); },
  }))]);
}

async function refreshBadges() {
  if (!can('TRASLADOS')) return;
  try {
    const pending = await api.all('/api/traslados', { estado: 'PENDIENTE' });
    shell.root.querySelectorAll('[data-badge="pending"]').forEach((el) => { el.textContent = pending.length; el.hidden = !pending.length; });
  } catch { /* opcional */ }
}

// ---------- Enrutador ----------
let renderToken = 0;
async function route() {
  if (!shell) return;
  const path = location.hash.replace(/^#/, '').split('?')[0] || '/';
  shell.root.classList.remove('nav-open');
  document.querySelectorAll('.drawer, .dialog, .menu, .overlay:not(.palette-bg)').forEach((el) => el.remove());
  shell.root.querySelectorAll('.nav-link').forEach((a) => {
    if (new RegExp(a.dataset.match).test(path)) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current');
  });

  const found = ROUTES.find(([re]) => re.test(path));
  const token = ++renderToken;
  const page = h('div', { class: 'page route-enter' });
  clear(shell.outlet, page);
  window.scrollTo(0, 0);
  if (!found) { setCrumbs([['Inicio', '#/'], ['No encontrado']]); clear(page, errorState({ message: 'La página que busca no existe.' })); return; }
  const [re, view, crumbs] = found;
  const owner = ALL_PAGES.find((p) => p.match.test(path));
  if (owner && !allowed(owner)) { setCrumbs([['Inicio', '#/'], [owner.label]]); clear(page, emptyState({ icon: 'lock', title: 'Sin acceso a esta sección', text: `Su perfil no incluye el módulo ${owner.label}. Pídale al administrador que le asigne el permiso.`, action: h('a', { class: 'btn', href: '#/' }, 'Volver al inicio') })); return; }
  const params = re.exec(path).groups || {};
  setCrumbs(crumbs());
  try {
    await view.render({ page, params, setCrumbs, isCurrent: () => token === renderToken, refreshBadges });
  } catch (err) {
    if (token === renderToken) clear(page, errorState(err, route));
    console.error(err);
  }
}

function setCrumbs(list) {
  shell.crumbs.parentElement.hidden = list.length < 2;
  clear(shell.crumbs, list.map(([label, href], i) => [i > 0 && icon('chevron-right'), href ? h('a', { href }, label) : h('span', null, label)]));
  document.title = `${list[list.length - 1][0]} · IMSSDARM`;
}

// ---------- Paleta de búsqueda (sin animación: se usa a cada rato) ----------
function openPalette() {
  if (document.querySelector('.palette')) return;
  const previous = document.activeElement;
  const input = h('input', { placeholder: 'Nombre, DNI o una sección…', 'aria-label': 'Buscar', autocomplete: 'off' });
  const list = h('div', { class: 'palette-list', role: 'listbox' });
  const bg = h('div', { class: 'overlay palette-bg', onclick: close });
  const box = h('div', { class: 'palette', role: 'dialog', 'aria-label': 'Búsqueda rápida' },
    h('div', { class: 'palette-input' }, icon('search'), input, h('kbd', null, 'Esc')),
    list,
    h('div', { class: 'palette-foot' }, h('span', null, h('kbd', null, '↑'), ' ', h('kbd', null, '↓'), ' mover'), h('span', null, h('kbd', null, 'Enter'), ' abrir')));
  const pages = ALL_PAGES.concat(can('FELIGRESES', 'CREAR') ? [{ href: '#/feligreses/nuevo', icon: 'user-plus', label: 'Registrar nuevo feligrés' }] : []).filter(allowed);
  let items = [], active = 0;

  function paint(groups) {
    items = groups.flatMap((g) => g.items);
    active = Math.min(active, Math.max(items.length - 1, 0));
    let i = 0;
    clear(list, items.length ? groups.filter((g) => g.items.length).map((g) => [h('div', { class: 'palette-group' }, g.title),
      g.items.map((it) => { const idx = i++; return h('div', { class: 'palette-item', role: 'option', 'aria-selected': String(idx === active), onmousemove: () => { if (active !== idx) { active = idx; paint(groups); } }, onclick: () => go(it) }, it.lead, h('div', { class: 'grow' }, h('div', null, it.label), it.sub && h('div', { class: 'sub' }, it.sub)), idx === active && icon('corner-down-left', 'icon-sm')); })])
      : h('div', { class: 'picker-empty' }, 'Sin coincidencias.'));
    list.querySelector('[aria-selected="true"]')?.scrollIntoView({ block: 'nearest' });
  }
  let lastGroups = [];
  const search = debounce(async () => {
    const term = input.value.trim();
    const norm = (s) => s.toLowerCase().normalize('NFD').replace(/\p{Diacritic}/gu, '');
    const nav = pages.filter((p) => !term || norm(p.label).includes(norm(term))).map((p) => ({ label: p.label, href: p.href, lead: icon(p.icon) }));
    let people = [];
    if (term.length >= 2) {
      try {
        const rows = await api.get('/api/feligreses', { buscar: term, limite: 8 });
        people = rows.map((r) => ({ label: fullName(r), sub: `${r.tipo_documento} ${r.numero_documento} · ${r.iglesia}`, href: `#/feligreses/${r.id}`, lead: personAvatar(r) }));
      } catch { /* sin resultados */ }
    }
    active = 0;
    lastGroups = [{ title: 'Feligreses', items: people }, { title: 'Ir a', items: nav }];
    paint(lastGroups);
  }, 120);
  function go(it) { close(); location.hash = it.href; }
  function close() { bg.remove(); box.remove(); document.removeEventListener('keydown', onKey, true); previous?.focus?.(); }
  function onKey(e) {
    if (e.key === 'Escape') { e.preventDefault(); close(); }
    else if (e.key === 'ArrowDown') { e.preventDefault(); active = (active + 1) % Math.max(items.length, 1); paint(lastGroups); }
    else if (e.key === 'ArrowUp') { e.preventDefault(); active = (active - 1 + items.length) % Math.max(items.length, 1); paint(lastGroups); }
    else if (e.key === 'Enter' && items[active]) { e.preventDefault(); go(items[active]); }
  }
  input.addEventListener('input', search);
  document.addEventListener('keydown', onKey, true);
  document.body.append(bg, box);
  input.focus();
  search();
}

document.addEventListener('keydown', (e) => {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k' && shell) { e.preventDefault(); openPalette(); }
});

async function logout() {
  await api.logout();
  store.user = null; store.cache.clear(); shell = null;
  sessionStorage.removeItem('imssdarm.scope');
  renderLogin();
}

window.addEventListener('session-expired', () => { if (shell) { shell = null; store.cache.clear(); renderLogin('Su sesión terminó por inactividad. Vuelva a ingresar.'); } });
window.addEventListener('hashchange', route);
window.addEventListener('refresh-badges', () => refreshBadges());

async function boot() {
  try { store.user = await api.me(); }
  catch { renderLogin(); return; }
  shell = buildShell();
  const all = await units().catch(() => []);
  const saved = all.find((u) => u.id === Number(sessionStorage.getItem('imssdarm.scope')));
  const first = store.user.asignaciones?.[0]?.unidad_id;
  setScope(saved || all.find((u) => u.id === first) || all.find((u) => u.nivel === 1) || { id: first, nombre: store.user.asignaciones?.[0]?.unidad || 'Mi unidad', nivel: 1 });
  refreshBadges();
  route();
}

boot();
