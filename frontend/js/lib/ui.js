// Componentes de interfaz reutilizables: toasts, panel lateral, diálogos,
// menús, selector con búsqueda, tablas, estados vacíos y de carga.
import { h, icon, clear, debounce } from './dom.js';

// ---------- Toasts ----------
const toastRoot = () => document.querySelector('.toasts') || document.body.appendChild(h('div', { class: 'toasts', role: 'status', 'aria-live': 'polite' }));
export function toast(message, { type = 'ok', sub, timeout = 4200 } = {}) {
  const el = h('div', { class: `toast ${type}` },
    icon(type === 'error' ? 'circle-alert' : type === 'info' ? 'info' : 'circle-check'),
    h('div', null, h('div', null, message), sub && h('div', { class: 't-sub' }, sub)));
  toastRoot().append(el);
  const close = () => { el.classList.add('leaving'); setTimeout(() => el.remove(), 400); };
  setTimeout(close, timeout);
  el.addEventListener('click', close);
}
export const toastError = (err) => toast(err?.message || 'Ocurrió un error inesperado.', { type: 'error', timeout: 6000 });

// ---------- Foco atrapado para superposiciones ----------
function trapFocus(container, onEscape) {
  const handler = (e) => {
    if (e.key === 'Escape') { e.stopPropagation(); onEscape(); return; }
    if (e.key !== 'Tab') return;
    const items = [...container.querySelectorAll('a[href],button:not([disabled]),input:not([disabled]),select:not([disabled]),textarea:not([disabled]),[tabindex]:not([tabindex="-1"])')].filter((x) => x.offsetParent !== null);
    if (!items.length) return;
    const first = items[0], last = items[items.length - 1];
    if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
    else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
  };
  container.addEventListener('keydown', handler);
}

// ---------- Panel lateral (formularios) ----------
// open({ title, subtitle, body, foot, wide }) → { close, el, body }
export function drawer({ title, subtitle, body, foot, wide = false, onClose }) {
  const previous = document.activeElement;
  const overlay = h('div', { class: 'overlay' });
  const bodyEl = h('div', { class: 'drawer-body' }, body);
  const el = h('aside', { class: `drawer ${wide ? 'wide' : ''}`, role: 'dialog', 'aria-modal': 'true', 'aria-label': title },
    h('header', { class: 'drawer-head' },
      h('div', null, h('h2', null, title), subtitle && h('p', null, subtitle)),
      h('button', { class: 'btn btn-ghost btn-icon btn-sm', 'aria-label': 'Cerrar', onclick: () => close() }, icon('x'))),
    bodyEl,
    foot && h('footer', { class: 'drawer-foot' }, foot));
  let closed = false;
  function close() {
    if (closed) return; closed = true;
    overlay.classList.remove('open'); el.classList.remove('open');
    setTimeout(() => { overlay.remove(); el.remove(); }, 380);
    previous?.focus?.();
    onClose?.();
  }
  overlay.addEventListener('click', close);
  trapFocus(el, close);
  document.body.append(overlay, el);
  requestAnimationFrame(() => requestAnimationFrame(() => {
    overlay.classList.add('open'); el.classList.add('open');
    (el.querySelector('[autofocus]') || el.querySelector('.drawer-body input, .drawer-body select, .drawer-body textarea') || el)?.focus?.({ preventScroll: true });
  }));
  return { close, el, body: bodyEl };
}

// ---------- Diálogo de confirmación (opcionalmente con campos) ----------
export function confirmDialog({ title, message, confirmText = 'Confirmar', danger = false, fields, onConfirm }) {
  return new Promise((resolve) => {
    const previous = document.activeElement;
    const overlay = h('div', { class: 'overlay top' });
    const form = h('form', { novalidate: true });
    const errorBox = h('div', { class: 'notice danger', hidden: true });
    const confirmBtn = h('button', { class: `btn ${danger ? 'btn-danger' : 'btn-primary'}`, type: 'submit' }, confirmText);
    const el = h('div', { class: 'dialog', role: 'alertdialog', 'aria-modal': 'true', 'aria-label': title },
      form);
    form.append(
      h('h2', null, title),
      message && h('p', null, message),
      (fields || errorBox) && h('div', { class: 'body' }, fields, errorBox),
      h('div', { class: 'foot' },
        h('button', { class: 'btn', type: 'button', onclick: () => done(false) }, 'Cancelar'),
        confirmBtn));
    function done(value) {
      overlay.classList.remove('open'); el.classList.remove('open');
      setTimeout(() => { overlay.remove(); el.remove(); }, 200);
      previous?.focus?.();
      resolve(value);
    }
    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      if (!onConfirm) return done(true);
      errorBox.hidden = true;
      confirmBtn.setAttribute('aria-busy', 'true');
      try { const r = await onConfirm(form); done(r ?? true); }
      catch (err) { errorBox.hidden = false; clear(errorBox, icon('circle-alert'), h('div', null, err.message)); }
      finally { confirmBtn.removeAttribute('aria-busy'); }
    });
    overlay.addEventListener('click', () => done(false));
    trapFocus(el, () => done(false));
    document.body.append(overlay, el);
    requestAnimationFrame(() => requestAnimationFrame(() => {
      overlay.classList.add('open'); el.classList.add('open');
      (el.querySelector('input,select,textarea') || confirmBtn).focus();
    }));
  });
}

// ---------- Menú desplegable anclado ----------
export function openMenu(anchor, items, { align = 'right' } = {}) {
  document.querySelectorAll('.menu').forEach((m) => m.remove());
  const menu = h('div', { class: 'menu', role: 'menu' });
  for (const item of items) {
    if (item === '-') { menu.append(h('div', { class: 'menu-sep' })); continue; }
    if (item.label && !item.onSelect) { menu.append(h('div', { class: 'menu-label' }, item.label)); continue; }
    menu.append(h('button', {
      class: `menu-item ${item.danger ? 'danger' : ''}`, role: item.checked !== undefined ? 'menuitemradio' : 'menuitem',
      'aria-checked': item.checked !== undefined ? String(!!item.checked) : null, disabled: item.disabled,
      onclick: () => { close(); item.onSelect(); },
    }, item.icon && icon(item.icon), h('span', null, item.text), item.checked && h('span', { class: 'check-mark' }, icon('check'))));
  }
  document.body.append(menu);
  const r = anchor.getBoundingClientRect();
  const w = menu.offsetWidth;
  const top = Math.min(r.bottom + 6, window.innerHeight - menu.offsetHeight - 8);
  const left = align === 'right' ? Math.max(8, r.right - w) : Math.min(r.left, window.innerWidth - w - 8);
  Object.assign(menu.style, { top: `${top}px`, left: `${left}px` });
  menu.style.setProperty('--origin', `${align === 'right' ? 'top right' : 'top left'}`);
  requestAnimationFrame(() => menu.classList.add('open'));
  menu.querySelector('.menu-item')?.focus();
  const onDoc = (e) => { if (!menu.contains(e.target) && e.target !== anchor && !anchor.contains(e.target)) close(); };
  const onKey = (e) => {
    if (e.key === 'Escape') { close(); anchor.focus(); }
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      const list = [...menu.querySelectorAll('.menu-item:not([disabled])')];
      const i = list.indexOf(document.activeElement);
      list[(i + (e.key === 'ArrowDown' ? 1 : -1) + list.length) % list.length]?.focus();
    }
  };
  setTimeout(() => document.addEventListener('pointerdown', onDoc), 0);
  document.addEventListener('keydown', onKey);
  function close() {
    document.removeEventListener('pointerdown', onDoc); document.removeEventListener('keydown', onKey);
    menu.classList.remove('open'); setTimeout(() => menu.remove(), 150);
  }
  return close;
}

// ---------- Selector con búsqueda ----------
// picker({ name, placeholder, search: async (term) => [{ value, label, sub, disabled, reason, data }], onChange, value })
export function picker({ name, placeholder = 'Buscar…', search, onChange, initial, required }) {
  const hidden = h('input', { type: 'hidden', name, value: initial?.value ?? '' });
  const input = h('input', { class: 'input', type: 'text', placeholder, autocomplete: 'off', role: 'combobox', 'aria-expanded': 'false', 'aria-autocomplete': 'list', required });
  const list = h('div', { class: 'picker-list', role: 'listbox' });
  const searchBox = h('div', { class: 'input-group' }, icon('search'), input);
  const chosenBox = h('div', { class: 'chosen', hidden: true });
  const wrap = h('div', { class: 'picker' }, hidden, searchBox, chosenBox, list);
  let options = [], active = -1;

  function choose(opt) {
    hidden.value = opt ? opt.value : '';
    if (opt) {
      clear(chosenBox, opt.lead || null, h('div', { class: 'grow' }, h('div', null, opt.label), opt.sub && h('div', { class: 'sub' }, opt.sub)),
        h('button', { type: 'button', class: 'btn btn-ghost btn-sm', onclick: () => { choose(null); input.focus(); } }, 'Cambiar'));
      chosenBox.hidden = false; searchBox.hidden = true; closeList();
    } else { chosenBox.hidden = true; searchBox.hidden = false; input.value = ''; }
    onChange?.(opt);
  }
  function closeList() { wrap.classList.remove('open'); input.setAttribute('aria-expanded', 'false'); }
  function render() {
    clear(list, options.length ? options.map((opt, i) => h('div', {
      class: 'picker-opt', role: 'option', 'aria-selected': String(i === active), 'aria-disabled': String(!!opt.disabled),
      onmousedown: (e) => { e.preventDefault(); if (!opt.disabled) choose(opt); },
    }, opt.lead || null, h('div', { class: 'grow' }, h('div', null, opt.label), (opt.sub || opt.reason) && h('div', { class: 'sub' }, opt.disabled ? opt.reason : opt.sub)), opt.trail || null))
      : h('div', { class: 'picker-empty' }, input.value ? 'Sin resultados para esa búsqueda.' : 'Escriba para buscar.'));
  }
  const run = debounce(async () => {
    try { options = await search(input.value.trim()); } catch { options = []; }
    active = options.findIndex((o) => !o.disabled); render();
    wrap.classList.add('open'); input.setAttribute('aria-expanded', 'true');
  }, 180);
  input.addEventListener('input', run);
  input.addEventListener('focus', run);
  input.addEventListener('blur', () => setTimeout(closeList, 120));
  input.addEventListener('keydown', (e) => {
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault(); if (!options.length) return;
      const step = e.key === 'ArrowDown' ? 1 : -1;
      for (let n = 0; n < options.length; n++) { active = (active + step + options.length) % options.length; if (!options[active].disabled) break; }
      render();
    } else if (e.key === 'Enter') {
      e.preventDefault(); if (options[active] && !options[active].disabled) choose(options[active]);
    } else if (e.key === 'Escape' && wrap.classList.contains('open')) { e.stopPropagation(); closeList(); }
  });
  if (initial) choose(initial);
  wrap.setValue = choose;
  wrap.input = input;
  return wrap;
}

// ---------- Campos de formulario ----------
export function field(label, control, { hint, required, span, id } = {}) {
  const cid = id || control.id || `f-${Math.random().toString(36).slice(2, 8)}`;
  const target = control.matches?.('input,select,textarea') ? control : control.querySelector?.('input:not([type=hidden]),select,textarea');
  if (target && !target.id) target.id = cid;
  return h('div', { class: `field ${span ? 'span-2' : ''}` },
    h('label', { for: target?.id || cid, class: required ? 'req' : '' }, label),
    control,
    hint && h('div', { class: 'hint' }, hint));
}
export const input = (attrs = {}) => h('input', { class: 'input', type: 'text', ...attrs });
export const textarea = (attrs = {}) => h('textarea', { class: 'textarea', ...attrs });
export function select(attrs = {}, options = [], { placeholder } = {}) {
  const el = h('select', { class: 'select', ...attrs });
  if (placeholder !== undefined) el.append(h('option', { value: '' }, placeholder));
  for (const o of options) el.append(h('option', { value: o.value, selected: String(o.value) === String(attrs.value ?? '') }, o.label));
  return el;
}
export function segmented(name, options, value, onChange) {
  const hiddenInput = h('input', { type: 'hidden', name, value });
  const group = h('div', { class: 'segmented', role: 'group' }, hiddenInput);
  for (const o of options) {
    group.append(h('button', { type: 'button', 'aria-pressed': String(o.value === value), onclick: (e) => {
      group.querySelectorAll('button').forEach((b) => b.setAttribute('aria-pressed', 'false'));
      e.currentTarget.setAttribute('aria-pressed', 'true'); hiddenInput.value = o.value; onChange?.(o.value);
    } }, o.label));
  }
  return group;
}

// ---------- Botón con estado de carga ----------
export async function busy(button, fn) {
  button.setAttribute('aria-busy', 'true'); button.disabled = true;
  try { return await fn(); } finally { button.removeAttribute('aria-busy'); button.disabled = false; }
}

// ---------- Tablas ----------
// table({ columns: [{ label, render(row), class }], rows, onRow, empty })
export function table({ columns, rows, onRow, empty, foot }) {
  if (!rows.length) return empty || emptyState({ icon: 'inbox', title: 'Sin registros', text: 'Todavía no hay información para mostrar.' });
  const tbody = h('tbody');
  for (const row of rows) {
    const tr = h('tr', onRow ? { class: 'clickable', tabindex: '0', onclick: () => onRow(row), onkeydown: (e) => { if (e.key === 'Enter') onRow(row); } } : null,
      columns.map((c) => h('td', { class: c.class || '' }, c.render ? c.render(row) : row[c.key] ?? '—')));
    tbody.append(tr);
  }
  return h('div', { class: 'table-wrap' },
    h('table', { class: 'data' },
      h('thead', null, h('tr', null, columns.map((c) => h('th', { class: c.class || '', scope: 'col' }, c.label)))),
      tbody),
    foot && h('div', { class: 'table-foot' }, foot));
}
export function skeletonTable(cols = 5, rows = 6) {
  return h('div', { class: 'table-wrap', 'aria-busy': 'true' },
    h('table', { class: 'data' },
      h('thead', null, h('tr', null, Array.from({ length: cols }, () => h('th', null, h('span', { class: 'skeleton', style: { width: '60px' } }))))),
      h('tbody', null, Array.from({ length: rows }, (_, r) => h('tr', null, Array.from({ length: cols }, (_, c) => h('td', null, h('span', { class: 'skeleton', style: { width: `${40 + ((r * 7 + c * 13) % 50)}%` } }))))))));
}

export function emptyState({ icon: name = 'inbox', title, text, action }) {
  return h('div', { class: 'empty' }, h('div', { class: 'empty-icon' }, icon(name, 'icon-lg')), h('h3', null, title), text && h('p', null, text), action);
}
export function errorState(err, retry) {
  return emptyState({ icon: 'cloud-off', title: 'No se pudo cargar', text: err?.message || 'Intente nuevamente.',
    action: retry && h('button', { class: 'btn', onclick: retry }, icon('rotate-cw'), 'Reintentar') });
}

// Título editorial: el texto entre *asteriscos* se compone en cursiva.
export function display(text, tag = 'h1', cls = 'page-title') {
  if (typeof text !== 'string') return h(tag, { class: cls }, text);
  return h(tag, { class: cls }, text.split(/(\*[^*]+\*)/).filter(Boolean).map((part) => part.startsWith('*') ? h('em', null, part.slice(1, -1)) : part));
}

export function pageHead({ title, sub, actions }) {
  return h('header', { class: 'page-head' },
    h('div', { class: 'titles' }, display(title), sub && h('p', { class: 'page-sub' }, sub)),
    actions && h('div', { class: 'page-actions' }, actions));
}

export function tabs(items, current, onSelect) {
  return h('div', { class: 'tabs', role: 'tablist' }, items.map((t) => h('button', {
    class: 'tab', role: 'tab', 'aria-selected': String(t.id === current), onclick: () => onSelect(t.id),
  }, t.icon && icon(t.icon), t.label, t.count !== undefined && h('span', { class: 'count' }, t.count))));
}

export function notice(type, content, title) {
  return h('div', { class: `notice ${type}` }, icon(type === 'danger' ? 'circle-alert' : type === 'warn' ? 'triangle-alert' : type === 'ok' ? 'circle-check' : 'info'),
    h('div', null, title && h('strong', null, title, ' '), content));
}

// Envía un formulario mostrando errores dentro del propio formulario.
export async function submitForm(form, button, fn) {
  form.querySelector('.form-error')?.remove();
  try { return await busy(button, fn); }
  catch (err) {
    const box = h('div', { class: 'notice danger form-error' }, icon('circle-alert'), h('div', null, err.message));
    form.prepend(box); box.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    throw err;
  }
}

// Sello circular: "Iglesia Adventista del Séptimo Día" alrededor del símbolo.
export function seal(text = 'Iglesia Adventista · del Séptimo Día · ') {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', '0 0 120 120');
  svg.setAttribute('aria-hidden', 'true');
  const id = `seal-${Math.random().toString(36).slice(2, 7)}`;
  svg.innerHTML = `<defs><path id="${id}" d="M60,60 m-46,0 a46,46 0 1,1 92,0 a46,46 0 1,1 -92,0"/></defs>
    <text><textPath href="#${id}" textLength="286">${text.toUpperCase()}</textPath></text>`;
  return h('div', { class: 'seal' }, svg, h('span', { class: 'logo-mark' }));
}
