// Utilidades de DOM y formato. Sin dependencias salvo lucide (global).

export function h(tag, attrs, ...children) {
  const el = tag instanceof Node ? tag : document.createElement(tag);
  if (attrs && (typeof attrs !== 'object' || attrs instanceof Node || Array.isArray(attrs))) {
    children.unshift(attrs);
    attrs = null;
  }
  for (const [key, value] of Object.entries(attrs || {})) {
    if (value === undefined || value === null || value === false) continue;
    if (key === 'class') el.className = value;
    else if (key === 'style' && typeof value === 'object') Object.assign(el.style, value);
    else if (key.startsWith('on') && typeof value === 'function') el.addEventListener(key.slice(2).toLowerCase(), value);
    else if (key === 'dataset') Object.assign(el.dataset, value);
    else if (key in el && typeof value !== 'string') el[key] = value;
    else el.setAttribute(key, value === true ? '' : value);
  }
  append(el, children);
  return el;
}

function append(el, children) {
  for (const child of children.flat(Infinity)) {
    if (child === null || child === undefined || child === false) continue;
    el.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }
}

export const frag = (...children) => { const f = document.createDocumentFragment(); append(f, children); return f; };

export function clear(el, ...children) { el.replaceChildren(); append(el, children); return el; }

const pascal = (name) => name.replace(/(^|-)(\w)/g, (_, __, c) => c.toUpperCase());

export function icon(name, cls = '') {
  const node = window.lucide?.icons?.[pascal(name)];
  if (!node) return h('span', { class: `icon ${cls}`, 'aria-hidden': 'true' });
  const svg = window.lucide.createElement(node);
  svg.setAttribute('class', `icon ${cls}`.trim());
  svg.setAttribute('aria-hidden', 'true');
  return svg;
}

// ---------- Formato ----------
const MONTHS = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic'];
const MONTHS_LONG = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];

export function parseDate(value) {
  if (!value) return null;
  if (value instanceof Date) return value;
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(value);
  return m ? new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3])) : new Date(value);
}
export function fmtDate(value, long = false) {
  const d = parseDate(value);
  if (!d || Number.isNaN(d.getTime())) return '—';
  return long ? `${d.getDate()} de ${MONTHS_LONG[d.getMonth()]} de ${d.getFullYear()}`
              : `${String(d.getDate()).padStart(2, '0')} ${MONTHS[d.getMonth()]} ${d.getFullYear()}`;
}
export const fmtMonth = (value) => { const d = parseDate(value); return d ? `${MONTHS_LONG[d.getMonth()]} ${d.getFullYear()}` : '—'; };
export function fmtMoney(amount, currency = 'PEN') {
  const n = Number(amount || 0);
  try { return new Intl.NumberFormat('es-PE', { style: 'currency', currency }).format(n); }
  catch { return `${currency} ${n.toFixed(2)}`; }
}
export const fmtNumber = (n) => new Intl.NumberFormat('es-PE').format(Number(n || 0));
export const today = () => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`; };
export function age(birth) {
  const d = parseDate(birth); if (!d) return null;
  const now = new Date(); let years = now.getFullYear() - d.getFullYear();
  if (now < new Date(now.getFullYear(), d.getMonth(), d.getDate())) years--;
  return years;
}
export function relative(value) {
  const d = parseDate(value); if (!d) return '';
  const days = Math.round((Date.now() - d.getTime()) / 86400000);
  if (days <= 0) return 'hoy';
  if (days === 1) return 'ayer';
  if (days < 30) return `hace ${days} días`;
  if (days < 365) return `hace ${Math.round(days / 30)} meses`;
  const y = Math.round(days / 365); return `hace ${y} año${y > 1 ? 's' : ''}`;
}

export const fullName = (p) => [p?.nombres, p?.apellido_paterno, p?.apellido_materno].filter(Boolean).join(' ') || [p?.nombres, p?.apellidos].filter(Boolean).join(' ');
export function initials(p) {
  const a = (p?.nombres || '').trim()[0] || '';
  const b = (p?.apellido_paterno || p?.apellidos || '').trim()[0] || '';
  return (a + b).toUpperCase() || '·';
}

export const CONDICION = {
  BAUTIZADO: { label: 'Bautizado', cls: 'bautizado' },
  ESCUELA_SABATICA: { label: 'Escuela Sabática', cls: 'escuela' },
};
export const SITUACION = {
  ALTA: { label: 'En alta', cls: '' },
  BAJA: { label: 'De baja', cls: 'baja' },
};
export const NIVEL = { 1: 'División', 2: 'Unión', 3: 'Misión / Zona', 4: 'Distrito misionero', 5: 'Iglesia' };
export const NIVEL_PLURAL = { 2: 'Uniones', 3: 'Misiones y zonas', 4: 'Distritos misioneros', 5: 'Iglesias' };
export const NIVEL_NUEVO = { 2: 'Nueva unión', 3: 'Nueva misión o zona', 4: 'Nuevo distrito misionero', 5: 'Nueva iglesia' };
export const NIVEL_ART = { 2: 'la primera unión', 3: 'la primera misión o zona', 4: 'el primer distrito misionero', 5: 'la primera iglesia' };

export function badge(text, cls = '') { return h('span', { class: `badge ${cls}` }, text); }
export const conditionBadge = (c) => badge(CONDICION[c]?.label || c, CONDICION[c]?.cls);
export const situationBadge = (s) => badge(SITUACION[s]?.label || s, SITUACION[s]?.cls);

export function personAvatar(p, size = '') {
  const cls = p?.situacion === 'BAJA' ? 'baja' : CONDICION[p?.condicion]?.cls || '';
  return h('span', { class: `avatar ${size} ${cls}`, 'aria-hidden': 'true' }, initials(p));
}

export function debounce(fn, ms = 200) {
  let t; return (...args) => { clearTimeout(t); t = setTimeout(() => fn(...args), ms); };
}

export function formData(form) {
  const out = {};
  for (const el of form.elements) {
    if (!el.name || el.disabled) continue;
    if (el.type === 'checkbox') out[el.name] = el.checked;
    else if (el.type === 'radio') { if (el.checked) out[el.name] = el.value; }
    else out[el.name] = el.value.trim() === '' ? null : el.value.trim();
  }
  return out;
}
