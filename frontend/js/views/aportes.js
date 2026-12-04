// Diezmos y aportes. El secretario registra a fin de mes, en lote, lo que
// cada feligrés entregó; luego emite la constancia (boleta) de cada aporte.
import { h, icon, clear, fullName, fmtDate, fmtMoney, today, formData } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { activeChurchOptions, catalog, store, searchMembers, churchesInScope } from '../lib/store.js';
import { pageHead, tabs, table, skeletonTable, emptyState, errorState, picker, select, input, field, toast, toastError, confirmDialog, openMenu, notice, busy } from '../lib/ui.js';
import { issueDocument } from './ficha.js';

export async function render(ctx) {
  const { page } = ctx;
  let current = 'lote';
  const tabsBox = h('div');
  const body = h('div');
  clear(page,
    pageHead({ title: 'Diezmos *y aportes*', sub: 'Registre los aportes del mes por iglesia. Cada aporte genera una constancia sencilla para el feligrés; no es un comprobante tributario.' }),
    tabsBox, body);
  const paint = () => {
    clear(tabsBox, tabs([{ id: 'lote', label: 'Registrar lote', icon: 'list-plus' }, { id: 'historial', label: 'Aportes registrados', icon: 'receipt-text' }], current, (id) => { current = id; paint(); }));
    (current === 'lote' ? batch : history)(body, ctx);
  };
  paint();
}

async function batch(body) {
  const [churchOpts, concepts, methods, currencies] = await Promise.all([activeChurchOptions(), catalog('conceptos-aporte'), catalog('metodos-aporte'), catalog('monedas')]);
  const church = select({ name: 'iglesia', required: true, value: store.scope?.nivel === 5 ? store.scope.id : (churchOpts[0]?.value ?? '') }, churchOpts);
  const date = input({ type: 'date', value: today(), max: today(), required: true });
  const currency = select({ value: 'PEN' }, currencies.map((c) => ({ value: c.codigo_iso3, label: `${c.codigo_iso3} · ${c.nombre}` })));
  const lines = h('div', { class: 'batch-lines' });
  const totalEl = h('strong', null, fmtMoney(0));
  const countEl = h('span');
  const save = h('button', { class: 'btn btn-primary', type: 'button' }, icon('save'), 'Guardar lote');
  const resultBox = h('div');

  const conceptOpts = concepts.map((c) => ({ value: c.codigo, label: c.nombre }));
  const methodOpts = methods.map((m) => ({ value: m.codigo, label: m.nombre }));

  function addLine(focus = true) {
    const row = h('div', { class: 'batch-row' });
    row.key = crypto.randomUUID?.() || String(Math.random()).slice(2);
    const who = picker({ name: 'feligres', placeholder: 'Buscar feligrés por nombre o DNI', search: (term) => searchMembers(term, { filter: (r) => (r.situacion === 'BAJA' ? 'De baja: no puede aportar' : null) }), onChange: (opt) => { if (opt) amount.focus(); recompute(); } });
    const concept = select({ 'aria-label': 'Concepto', value: 'DIEZMO' }, conceptOpts);
    const method = select({ 'aria-label': 'Método', value: 'EFECTIVO' }, methodOpts);
    const amount = input({ type: 'number', min: '0.01', step: '0.01', placeholder: '0.00', inputmode: 'decimal', 'aria-label': 'Monto', class: 'input num', style: { textAlign: 'right' } });
    const status = h('span', { class: 'muted', style: { fontSize: 'var(--text-xs)' } });
    const remove = h('button', { class: 'btn btn-ghost btn-icon btn-sm', type: 'button', 'aria-label': 'Quitar línea', onclick: () => { row.remove(); if (!lines.children.length) addLine(); recompute(); } }, icon('x'));
    amount.addEventListener('input', recompute);
    amount.addEventListener('keydown', (e) => { if (e.key === 'Enter') { e.preventDefault(); if (row === lines.lastElementChild) addLine(); else row.nextElementSibling.querySelector('input.input')?.focus(); } });
    row.parts = { who, concept, method, amount, status };
    row.append(who, concept, method, amount, status, remove);
    lines.append(row);
    if (focus) who.input.focus();
    recompute();
  }

  function recompute() {
    let total = 0, n = 0;
    for (const row of lines.children) {
      const v = Number(row.parts.amount.value);
      if (v > 0) { total += v; n++; }
    }
    totalEl.textContent = fmtMoney(total, currency.value);
    countEl.textContent = `${n} aporte${n === 1 ? '' : 's'}`;
  }
  currency.addEventListener('change', recompute);

  save.addEventListener('click', () => busy(save, async () => {
    clear(resultBox);
    const pending = [...lines.children].filter((r) => !r.saved);
    const ready = pending.filter((r) => r.querySelector('input[name=feligres]').value && Number(r.parts.amount.value) > 0);
    if (!church.value) { toastError({ message: 'Seleccione la iglesia receptora.' }); return; }
    if (!ready.length) { toastError({ message: 'Agregue al menos un aporte con feligrés y monto.' }); return; }
    let ok = 0; const failed = [];
    for (const row of ready) {
      const p = row.parts;
      try {
        const saved = await api.post('/api/aportes', {
          feligres_id: Number(row.querySelector('input[name=feligres]').value), iglesia_receptora_id: Number(church.value),
          concepto: p.concept.value, metodo_codigo: p.method.value, monto: p.amount.value, moneda: currency.value, fecha_aporte: date.value,
        }, { 'Idempotency-Key': row.key });
        row.saved = saved; ok++;
        row.style.opacity = '0.6';
        row.querySelectorAll('input,select,button').forEach((x) => { x.disabled = true; });
        clear(p.status, h('span', { class: 'badge ok' }, 'Guardado'));
      } catch (err) { failed.push(err.message); clear(p.status, h('span', { class: 'badge danger', title: err.message }, 'Error')); }
    }
    if (ok) toast(`${ok} aporte${ok === 1 ? '' : 's'} registrado${ok === 1 ? '' : 's'}`, { sub: `Fecha ${fmtDate(date.value)}` });
    clear(resultBox, failed.length
      ? notice('danger', `${failed.length === 1 ? '1 línea no se guardó' : `${failed.length} líneas no se guardaron`}: ${[...new Set(failed)].join(' ')} Corrija y vuelva a guardar; las ya guardadas no se duplican.`)
      : notice('ok', h('span', null, 'Lote guardado. ', h('button', { class: 'btn btn-sm', style: { marginLeft: '8px' }, onclick: () => { lines.replaceChildren(); addLine(); clear(resultBox); } }, 'Empezar otro lote'))));
  }));

  clear(body,
    h('div', { class: 'form-grid cols-3', style: { marginBottom: '20px' } },
      field('Iglesia receptora', church, { required: true }), field('Fecha de los aportes', date, { required: true, hint: 'Suele registrarse a fin de mes.' }), field('Moneda', currency)),
    h('div', { class: 'batch-row batch-head' }, h('span', null, 'Feligrés'), h('span', null, 'Concepto'), h('span', null, 'Método'), h('span', { style: { textAlign: 'right' } }, 'Monto'), h('span'), h('span')),
    lines,
    h('button', { class: 'btn btn-ghost btn-sm', type: 'button', style: { marginTop: '10px' }, onclick: () => addLine() }, icon('plus', 'icon-sm'), 'Agregar línea', h('kbd', { style: { marginLeft: '6px' } }, 'Enter')),
    h('div', { class: 'batch-total' }, countEl, h('span', null, 'Total ', totalEl)),
    h('div', { style: { display: 'flex', justifyContent: 'flex-end', marginTop: '16px' } }, save),
    h('div', { style: { marginTop: '16px' } }, resultBox));
  addLine(false);
}

// Historial por iglesia y rango de fechas: el backend filtra y trae el nombre
// del feligrés en la misma consulta (una iglesia puede tener miles de aportes).
const LIMITE_HISTORIAL = 2000;
let historyState = null;
async function history(body) {
  const list = await churchesInScope();
  const monthsAgo = (n) => { const d = new Date(); d.setMonth(d.getMonth() - n); return d.toISOString().slice(0, 10); };
  historyState ||= { church: store.scope?.nivel === 5 ? store.scope.id : list[0]?.id, desde: monthsAgo(12), hasta: today() };
  if (!list.some((c) => c.id === Number(historyState.church))) historyState.church = list[0]?.id;
  const st = historyState;
  const church = select({ value: st.church, onchange: () => { st.church = Number(church.value); load(); } }, list.map((c) => ({ value: c.id, label: c.nombre })));
  const from = input({ type: 'date', value: st.desde, max: today(), onchange: () => { st.desde = from.value; load(); } });
  const to = input({ type: 'date', value: st.hasta, max: today(), onchange: () => { st.hasta = to.value; load(); } });
  const results = h('div');
  clear(body, h('div', { class: 'filters', style: { display: 'flex', gap: '10px', flexWrap: 'wrap', marginBottom: '16px', alignItems: 'end' } },
    field('Iglesia', church), field('Desde', from), field('Hasta', to)), results);
  if (!list.length) { clear(results, emptyState({ icon: 'church', title: 'Sin iglesias en esta unidad' })); return; }
  load();

  async function load() {
    clear(results, skeletonTable(6, 8));
    try {
      const rows = await api.all('/api/aportes', { unidadId: st.church, desde: st.desde || undefined, hasta: st.hasta || undefined }, { max: LIMITE_HISTORIAL });
      rows.sort((a, b) => String(b.fecha_aporte).localeCompare(String(a.fecha_aporte)) || b.id - a.id);
      const valid = rows.filter((r) => !r.anulado_en && r.moneda === 'PEN');
      const total = valid.reduce((s, r) => s + Number(r.monto), 0);
      clear(results, table({
        rows,
        columns: [
          { label: 'Fecha', render: (r) => fmtDate(r.fecha_aporte), class: 'num' },
          { label: 'Feligrés', render: (r) => h('a', { href: `#/feligreses/${r.feligres_id}` }, fullName(r)) },
          { label: 'Concepto', render: (r) => h('span', { class: 'badge plain' }, r.concepto === 'DIEZMO' ? 'Diezmo' : r.concepto === 'OFRENDA' ? 'Ofrenda' : r.concepto) },
          { label: 'Método', class: 'hide-sm', render: (r) => (r.metodo_codigo === 'TRANSFERENCIA' ? 'Transferencia' : r.metodo_codigo === 'EFECTIVO' ? 'Efectivo' : '—') },
          { label: 'Monto', class: 'num', render: (r) => h('span', { style: r.anulado_en ? { textDecoration: 'line-through', color: 'var(--ink-3)' } : null }, fmtMoney(r.monto, r.moneda)) },
          { label: h('span', { class: 'sr-only' }, 'Acciones'), class: 'actions', render: (r) => {
            if (r.anulado_en) return h('span', { class: 'badge danger' }, 'Anulado');
            const b = h('button', { class: 'btn btn-ghost btn-sm btn-icon', 'aria-label': 'Acciones', onclick: (e) => { e.stopPropagation(); openMenu(b, [
              { text: 'Emitir constancia', icon: 'file-text', onSelect: () => issueDocument('CONSTANCIA_APORTE', r.id) },
              '-',
              { text: 'Anular aporte', icon: 'ban', danger: true, onSelect: () => confirmDialog({ title: 'Anular aporte', message: `${fmtMoney(r.monto, r.moneda)} del ${fmtDate(r.fecha_aporte)}. El registro se conserva como anulado.`, confirmText: 'Anular', danger: true,
                fields: field('Motivo', input({ name: 'motivo', required: true }), { required: true }),
                onConfirm: async (f) => { const { motivo } = formData(f); if (!motivo) throw new Error('Indique el motivo.'); await api.post(`/api/aportes/${r.id}/anular`, { motivo, version_fila: r.version_fila }); toast('Aporte anulado'); load(); } }) },
            ]); } }, icon('ellipsis'));
            return b;
          } },
        ],
        empty: emptyState({ icon: 'receipt-text', title: 'Sin aportes en este periodo', text: 'Cambie el rango de fechas o registre el lote del mes.' }),
        foot: `${rows.length.toLocaleString('es-PE')} aportes${rows.length >= LIMITE_HISTORIAL ? ` (se muestran los primeros ${LIMITE_HISTORIAL.toLocaleString('es-PE')}: acote las fechas)` : ''} · Total válido en soles: ${fmtMoney(total)}`,
      }));
    } catch (err) { clear(results, errorState(err, load)); }
  }
}
