// Inicio: portada con la foto del templo, saludo y el pulso de la unidad
// activa (feligresía, traslados por resolver y diezmos del mes).
import { h, icon, clear, fmtNumber, fmtMoney, fmtDate, relative, today, NIVEL } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { store, can, inScope } from '../lib/store.js';
import { emptyState, seal } from '../lib/ui.js';

// El conteo de feligresía se guarda por unidad y día durante la sesión: al
// volver a Inicio no se repite la consulta. Un fallo no se guarda.
const memo = new Map();
function cached(key, load) {
  if (!memo.has(key)) memo.set(key, load().catch((e) => { memo.delete(key); throw e; }));
  return memo.get(key);
}

function greeting() {
  const hr = new Date().getHours();
  return hr < 12 ? 'Buenos días' : hr < 19 ? 'Buenas tardes' : 'Buenas noches';
}

export async function render({ page, isCurrent }) {
  const now = new Date();
  const monthStart = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-01`;
  const unidad = store.scope?.id;
  const name = (store.user?.nombres || '').split(' ')[0];

  clear(page,
    h('section', { class: 'home-hero' },
      h('div', { class: 'greet' },
        h('div', null,
          h('h1', null, `${greeting()},`, h('em', null, `${name || 'hermano'}.`)),
          h('p', { class: 'lead' }, `Así está ${store.scope?.nombre || 'su unidad'} al ${fmtDate(today(), true)}: feligresía, traslados por resolver y diezmos del mes.`)),
        h('div', { class: 'quick' },
          can('FELIGRESES', 'CREAR') && h('a', { class: 'btn btn-primary btn-lg', href: '#/feligreses/nuevo' }, h('span', null, 'Registrar feligrés'), h('span', { class: 'arrow-dot' }, icon('arrow-right', 'icon-sm'))),
          can('APORTES') && h('a', { class: 'btn btn-lg', href: '#/aportes' }, icon('hand-coins'), 'Diezmos del mes'),
          can('TRASLADOS') && h('a', { class: 'btn btn-lg btn-ghost', href: '#/traslados' }, icon('arrow-right-left'), 'Traslados'))),
      h('figure', { class: 'home-photo', style: { margin: 0 } },
        h('img', { src: 'assets/iglesia.webp', alt: 'Templo de la Iglesia Adventista del Séptimo Día', decoding: 'async' }),
        seal(),
        h('div', { class: 'float-card scope-card' }, h('span', { class: 'logo-mark' }),
          h('div', null, h('small', null, NIVEL[store.scope?.nivel] || 'Unidad activa'), h('strong', null, store.scope?.nombre || '—'))))),
    h('div', { class: 'stat-strip', id: 'stats' }, [0, 1, 2, 3].map(() => h('div', { class: 'stat' }, h('span', { class: 'skeleton', style: { width: '50%' } }), h('span', { class: 'skeleton', style: { width: '30%', height: '40px', marginTop: '6px' } })))),
    h('div', { id: 'split' }));

  // Cada bloque se pide solo si el perfil tiene el módulo. Sin Reportes, los
  // totales se cuentan desde la lista de feligreses que el usuario sí puede ver.
  const byMembers = async () => {
    const rows = await inScope(await api.all('/api/feligreses'), 'iglesia_id');
    const acc = {};
    for (const r of rows) { const k = `${r.condicion}|${r.situacion}`; acc[k] ||= { condicion: r.condicion, situacion: r.situacion, total: 0 }; acc[k].total += 1; }
    return { filas: Object.values(acc) };
  };
  // Los bloques se pintan a medida que llegan: el conteo nacional puede tardar
  // varios segundos con un millón de feligreses y no debe frenar lo demás.
  const condicionP = cached(`condicion:${unidad}:${today()}`, () => (can('REPORTES') ? api.get('/api/reportes/CONDICION', { unidad_id: unidad }) : can('FELIGRESES') ? byMembers() : Promise.resolve({ filas: [] })))
    .catch(() => ({ filas: [] }));
  const [pendientes, aportesMes] = await Promise.all([
    can('TRASLADOS') ? api.all('/api/traslados', { estado: 'PENDIENTE' }).catch(() => []) : Promise.resolve(null),
    can('REPORTES') ? api.get('/api/reportes/APORTES', { unidad_id: unidad, desde: monthStart, hasta: today(), limite: 200 }).catch(() => ({ filas: [] })) : Promise.resolve(null),
  ]);
  if (!isCurrent()) return;
  paintPanels(pendientes, aportesMes);
  const condicion = await condicionP;
  if (!isCurrent()) return;

  const count = (c, s) => condicion.filas.filter((r) => (!c || r.condicion === c) && (!s || r.situacion === s)).reduce((a, r) => a + Number(r.total), 0);
  const alta = count(null, 'ALTA');
  const baut = count('BAUTIZADO', 'ALTA');
  const esc = count('ESCUELA_SABATICA', 'ALTA');
  const baja = count(null, 'BAJA');

  clear(page.querySelector('#stats'),
    stat('Feligreses en alta', fmtNumber(alta), `${fmtNumber(baja)} de baja en el historial`),
    stat(h('span', null, h('span', { class: 'dot bautizado' }), ' Bautizados'), fmtNumber(baut), alta ? `${Math.round((baut / alta) * 100)} % de la feligresía activa` : 'Sin feligreses activos aún'),
    stat(h('span', null, h('span', { class: 'dot escuela' }), ' Escuela Sabática'), fmtNumber(esc), 'Preparándose para el bautismo'),
    pendientes && stat(h('span', null, h('span', { class: 'dot pendiente' }), ' Traslados por resolver'), fmtNumber(pendientes.length), pendientes.length ? 'Esperan respuesta del destino' : 'Todo al día'));

  if (alta) {
    page.querySelector('#split').append(h('div', { style: { marginTop: '14px' } },
      h('div', { class: 'split-bar', role: 'img', 'aria-label': `${baut} bautizados y ${esc} en Escuela Sabática` },
        h('span', { style: { width: `${(baut / alta) * 100}%`, background: 'var(--accent)' } }),
        h('span', { style: { width: `${(esc / alta) * 100}%`, background: 'var(--ochre)', animationDelay: '80ms' } }))));
  }

  function paintPanels(pendientes, aportesMes) {
    const byChurch = {};
    let monthTotal = 0;
    for (const r of aportesMes?.filas || []) {
      byChurch[r.iglesia] ||= { iglesia: r.iglesia, total: 0, operaciones: 0 };
      if (r.moneda === 'PEN') { byChurch[r.iglesia].total += Number(r.total); monthTotal += Number(r.total); }
      byChurch[r.iglesia].operaciones += Number(r.operaciones);
    }
    const churchesRows = Object.values(byChurch).sort((a, b) => b.total - a.total);
    const month = now.toLocaleDateString('es-PE', { month: 'long' });

    if (!pendientes && !aportesMes) return;
    page.append(h('div', { class: pendientes && aportesMes ? 'grid-2 section' : 'section' },
      pendientes && h('section', { class: 'panel' },
        h('div', { class: 'panel-head' }, h('h3', null, 'Traslados por resolver'), h('div', { class: 'right' }, h('a', { class: 'btn btn-ghost btn-sm', href: '#/traslados' }, 'Ver todos', icon('arrow-right', 'icon-sm')))),
        pendientes.length ? h('div', { class: 'list' }, pendientes.slice(-6).reverse().map((t) => h('a', { class: 'list-row', href: '#/traslados' },
          h('span', { class: 'avatar' }, icon('arrow-right-left', 'icon-sm')),
          h('div', { class: 'grow' },
            h('div', { class: 'title' }, `${t.iglesia_origen} → ${t.iglesia_destino}`),
            h('div', { class: 'sub' }, `${t.tipo === 'MASIVO' ? 'Traslado masivo' : 'Traslado individual'} · solicitado ${relative(t.solicitado_en)}`)),
          h('span', { class: 'badge pendiente' }, 'Pendiente'))))
          : emptyState({ icon: 'circle-check', title: 'Sin traslados pendientes', text: 'Cuando una iglesia solicite trasladar feligreses aparecerán aquí.' })),
      aportesMes && h('section', { class: 'panel' },
        h('div', { class: 'panel-head' }, h('h3', null, `Diezmos y ofrendas de ${month}`), h('div', { class: 'right' }, h('a', { class: 'btn btn-ghost btn-sm', href: '#/aportes' }, 'Registrar', icon('arrow-right', 'icon-sm')))),
        churchesRows.length ? h('div', { class: 'panel-pad' },
          h('div', { class: 'num serif', style: { fontSize: '52px', lineHeight: 1, letterSpacing: '-0.02em' } }, fmtMoney(monthTotal)),
          h('div', { class: 'muted', style: { fontSize: 'var(--text-sm)', margin: '8px 0 20px' } }, 'Registrado en soles este mes'),
          h('div', { class: 'bars' }, churchesRows.slice(0, 6).map((r) => h('div', { class: 'bar-row' },
            h('span', { style: { overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' } }, r.iglesia),
            h('div', { class: 'track' }, h('div', { class: 'fill', style: { width: `${churchesRows[0].total ? (r.total / churchesRows[0].total) * 100 : 0}%` } })),
            h('span', { class: 'v' }, fmtMoney(r.total).replace('S/', '').trim())))))
          : emptyState({ icon: 'hand-coins', title: 'Aún no hay aportes este mes', text: 'Los diezmos se registran en lote a fin de mes.' }))));
  }
}

function stat(label, value, foot) {
  return h('div', { class: 'stat' }, h('div', { class: 'label' }, label), h('div', { class: 'value' }, value), h('div', { class: 'foot' }, foot));
}
