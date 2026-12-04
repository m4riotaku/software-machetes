// Registro de un nuevo feligrés. Entra siempre como Escuela Sabática.
// Los nombres se normalizan (espacios y mayúsculas) antes de guardar, y se
// avisa si el documento ya existe para evitar duplicados.
import { h, icon, clear, today, age, formData, fullName } from '../lib/dom.js';
import { api } from '../lib/api.js';
import { activeChurchOptions, catalog, store, invalidate } from '../lib/store.js';
import { pageHead, field, input, select, notice, submitForm, toast } from '../lib/ui.js';

const LOWER = new Set(['de', 'del', 'la', 'las', 'los', 'y', 'e']);
export function normalizeName(value) {
  return (value || '').replace(/\s+/g, ' ').trim().toLowerCase()
    .split(' ').map((w, i) => (i > 0 && LOWER.has(w) ? w : w.charAt(0).toUpperCase() + w.slice(1))).join(' ');
}

export async function render({ page, isCurrent }) {
  const [churchOpts, countries, docTypes, dniLookup] = await Promise.all([activeChurchOptions(), catalog('paises'), catalog('tipos-identificacion'),
    api.get('/api/identidad/dni').then((r) => !!r.habilitado).catch(() => false)]);
  if (!isCurrent()) return;
  const countryOpts = countries.map((c) => ({ value: c.codigo_iso2, label: c.nombre }));
  const defaultChurch = store.scope?.nivel === 5 ? store.scope.id : (churchOpts.length === 1 ? churchOpts[0].value : '');

  const minorBox = h('section', { class: 'section', hidden: true },
    h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Apoderado'), h('span', { class: 'muted' }, 'Obligatorio para menores de edad')),
    h('div', { class: 'form-grid' },
      field('Nombre completo del apoderado', input({ name: 'apoderado_nombre', autocomplete: 'off' }), { required: true }),
      field('Documento del apoderado', input({ name: 'apoderado_documento', inputmode: 'numeric' }), { required: true })));
  const minorFlag = h('input', { type: 'hidden', name: 'menor_al_registro', value: 'false' });
  const ageHint = h('div', { class: 'hint' });
  const birth = input({ name: 'fecha_nacimiento', type: 'date', max: today() });
  birth.addEventListener('change', () => {
    const years = age(birth.value);
    const minor = years !== null && years < 18;
    minorBox.hidden = !minor; minorFlag.value = String(minor);
    ageHint.textContent = years === null ? '' : `${years} año${years === 1 ? '' : 's'}${minor ? ' · menor de edad' : ''}`;
    minorBox.querySelectorAll('input').forEach((i) => { i.required = minor; });
  });
  const birthField = field('Fecha de nacimiento', birth); birthField.append(ageHint);

  const nameInputs = ['nombres', 'apellido_paterno', 'apellido_materno'].map((n) => {
    const el = input({ name: n, autocomplete: 'off', required: n !== 'apellido_materno' });
    el.addEventListener('blur', () => { el.value = normalizeName(el.value); });
    return el;
  });

  const docNumber = input({ name: 'numero_documento', required: true, autocomplete: 'off', style: { textTransform: 'uppercase' } });
  const dupBox = h('div');
  docNumber.addEventListener('blur', async () => {
    clear(dupBox);
    const value = docNumber.value.trim();
    if (value.length < 6) return;
    try {
      const found = (await api.get('/api/feligreses', { buscar: value, limite: 3 })).filter((r) => r.numero_documento === value.toUpperCase());
      if (found.length) clear(dupBox, notice('warn', h('span', null, 'Ya existe ', h('a', { href: `#/feligreses/${found[0].id}` }, fullName(found[0])), ` en ${found[0].iglesia} con este documento. Si se mudó, use un traslado en lugar de registrarlo de nuevo.`), 'Posible duplicado.'));
    } catch { /* sin verificación */ }
  });

  // Autocompletar desde RENIEC (solo DNI peruano). Los datos quedan editables
  // y no se pisa lo que el secretario ya escribió a mano.
  const docType = select({ name: 'tipo_documento', required: true, value: 'DNI' }, docTypes.map((t) => ({ value: t.codigo, label: t.nombre })));
  const lookupHint = h('div', { class: 'hint', 'aria-live': 'polite' }, dniLookup ? 'Con un DNI de 8 dígitos completamos los nombres desde RENIEC.' : '');
  const autoFilled = new Set();
  let lastLookup = '';
  async function lookup() {
    const value = docNumber.value.trim();
    if (!dniLookup || docType.value !== 'DNI' || !/^\d{8}$/.test(value) || value === lastLookup) return;
    lastLookup = value;
    lookupHint.textContent = 'Consultando RENIEC…';
    try {
      const r = await api.get(`/api/identidad/dni/${value}`);
      if (docNumber.value.trim() !== value) return;
      const values = [r.nombres, r.apellido_paterno, r.apellido_materno];
      nameInputs.forEach((el, i) => {
        if (!values[i] || (el.value.trim() && !autoFilled.has(el))) return;
        el.value = normalizeName(values[i]); autoFilled.add(el);
        el.addEventListener('input', () => autoFilled.delete(el), { once: true });
      });
      lookupHint.textContent = 'Nombres completados desde RENIEC. Revíselos antes de guardar.';
    } catch (err) {
      lookupHint.textContent = err.status === 404 ? 'No se encontró ese DNI en RENIEC. Complete los nombres a mano.'
        : 'No se pudo consultar RENIEC ahora. Complete los nombres a mano.';
    }
  }
  docNumber.addEventListener('input', () => { if (docNumber.value.trim().length === 8) lookup(); });
  docNumber.addEventListener('blur', lookup);
  docType.addEventListener('change', () => { lastLookup = ''; lookup(); });
  const numberField = field('Número', docNumber, { required: true }); numberField.append(lookupHint);

  const submit = h('button', { class: 'btn btn-primary', type: 'submit' }, icon('check'), 'Registrar feligrés');
  const form = h('form', { novalidate: false },
    h('section', null,
      h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Documento de identidad')),
      h('div', { class: 'form-grid cols-3' },
        field('Tipo', docType, { required: true }),
        numberField,
        field('País emisor', select({ name: 'pais_documento_codigo', required: true, value: 'PE' }, countryOpts), { required: true })),
      dupBox),
    h('section', { class: 'section' },
      h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Datos personales')),
      h('div', { class: 'form-grid' },
        field('Nombres', nameInputs[0], { required: true }),
        field('Apellido paterno', nameInputs[1], { required: true }),
        field('Apellido materno', nameInputs[2]),
        birthField,
        field('País de origen', select({ name: 'pais_origen_codigo', required: true, value: 'PE' }, countryOpts), { required: true }))),
    h('section', { class: 'section' },
      h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Contacto')),
      h('div', { class: 'form-grid' },
        field('Teléfono', input({ name: 'telefono', type: 'tel', autocomplete: 'off' })),
        field('Correo electrónico', input({ name: 'correo', type: 'email', autocomplete: 'off' })),
        field('Dirección', input({ name: 'direccion', autocomplete: 'off' }), { span: true }))),
    minorBox, minorFlag,
    h('section', { class: 'section' },
      h('div', { class: 'section-head' }, h('h2', { class: 'section-title' }, 'Ingreso a la iglesia')),
      h('div', { class: 'form-grid' },
        field('Iglesia', select({ name: 'iglesia_id', required: true, value: defaultChurch }, churchOpts, { placeholder: 'Seleccione la iglesia' }), { required: true }),
        field('Fecha de ingreso', input({ name: 'fecha_ingreso', type: 'date', required: true, value: today(), max: today() }), { required: true })),
      h('div', { style: { marginTop: '16px' } }, notice('info', 'Se registrará con condición Escuela Sabática. Cuando sea bautizado, registre el bautismo desde su ficha: no se crea un registro nuevo.'))),
    h('div', { style: { display: 'flex', gap: '8px', justifyContent: 'flex-end', marginTop: '32px', paddingTop: '20px', borderTop: '1px solid var(--line)' } },
      h('a', { class: 'btn', href: '#/feligreses' }, 'Cancelar'), submit));

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!form.reportValidity()) return;
    const data = formData(form);
    data.menor_al_registro = data.menor_al_registro === 'true';
    for (const k of ['nombres', 'apellido_paterno', 'apellido_materno']) if (data[k]) data[k] = normalizeName(data[k]);
    if (data.numero_documento) data.numero_documento = data.numero_documento.toUpperCase();
    data.iglesia_id = Number(data.iglesia_id);
    if (!data.menor_al_registro) { delete data.apoderado_nombre; delete data.apoderado_documento; }
    try {
      const res = await submitForm(form, submit, () => api.post('/api/feligreses', data));
      invalidate('members');
      toast(`${data.nombres} ${data.apellido_paterno} fue registrado`, { sub: 'Condición: Escuela Sabática' });
      location.hash = `#/feligreses/${res.id}`;
    } catch { /* el error se muestra en el formulario */ }
  });

  clear(page,
    pageHead({ title: 'Nuevo *feligrés*', sub: 'Complete los datos generales. El currículum, la familia y los estudios se agregan después desde la ficha.' }),
    form);
  page.classList.add('narrow');
  nameInputs[0].focus();
}
