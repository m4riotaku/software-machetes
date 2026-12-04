// Cliente del backend Spring (sesión + CSRF).

export class ApiError extends Error {
  constructor(status, message, code) { super(message); this.status = status; this.code = code; }
}

const state = { csrf: null };

async function csrf(force = false) {
  if (state.csrf && !force) return state.csrf;
  const res = await fetch('/api/auth/csrf', { credentials: 'include' });
  if (!res.ok) throw new ApiError(res.status, 'No se pudo iniciar la sesión segura.');
  state.csrf = await res.json();
  return state.csrf;
}

async function parseError(res) {
  let body = null;
  try { body = await res.json(); } catch { /* sin cuerpo */ }
  const message = body?.mensaje || body?.detail || body?.message ||
    ({ 400: 'Revise los datos enviados.', 401: 'Su sesión terminó. Vuelva a ingresar.', 403: 'No tiene permiso para esta acción.',
       404: 'No se encontró el registro.', 409: 'El registro cambió o entra en conflicto. Actualice e intente de nuevo.' }[res.status]
      || 'El servidor no pudo completar la operación.');
  return new ApiError(res.status, message, body?.codigo);
}

async function request(method, path, body, extraHeaders = {}) {
  const headers = { Accept: 'application/json', ...extraHeaders };
  if (method !== 'GET') {
    const t = await csrf();
    headers[t.header] = t.token;
  }
  let payload;
  if (body instanceof FormData || body instanceof URLSearchParams) payload = body;
  else if (body !== undefined) { headers['Content-Type'] = 'application/json'; payload = JSON.stringify(body); }

  let res;
  try {
    res = await fetch(path, { method, headers, body: payload, credentials: 'include' });
  } catch {
    throw new ApiError(0, 'No hay conexión con el servidor. Verifique que el backend esté en ejecución.');
  }
  if (res.status === 403 && method !== 'GET' && !request.retried) {
    // El token CSRF pudo rotar: se pide uno nuevo y se reintenta una sola vez.
    await csrf(true);
    request.retried = true;
    try { return await request(method, path, body, extraHeaders); } finally { request.retried = false; }
  }
  if (res.status === 401 && !path.startsWith('/api/auth/login')) window.dispatchEvent(new CustomEvent('session-expired'));
  if (!res.ok) throw await parseError(res);
  if (res.status === 204) return null;
  const type = res.headers.get('Content-Type') || '';
  return type.includes('json') ? res.json() : res.blob();
}

const qs = (params = {}) => {
  const entries = Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== '');
  return entries.length ? '?' + new URLSearchParams(entries).toString() : '';
};

export const api = {
  get: (path, params) => request('GET', path + qs(params)),
  post: (path, body, headers) => request('POST', path, body ?? {}, headers),
  patch: (path, body) => request('PATCH', path, body),
  put: (path, body) => request('PUT', path, body),

  // Recorre todas las páginas. El backend limita "limite" a 200 y pagina con
  // cursor ("despues" = último id) en orden ascendente; los catálogos usan "offset".
  async all(path, params = {}, { max = 5000, offset = false } = {}) {
    const out = [];
    let cursor = 0;
    for (;;) {
      const page = await request('GET', path + qs({ ...params, limite: 200, ...(offset ? { offset: cursor } : { despues: cursor || undefined }) }));
      out.push(...page);
      if (page.length < 200 || out.length >= max) return out;
      cursor = offset ? out.length : page[page.length - 1].id;
    }
  },

  async health() {
    try { const r = await fetch('/api/salud', { credentials: 'include' }); return r.ok; }
    catch { return false; }
  },

  async login(username, password) {
    const t = await csrf(true);
    const form = new URLSearchParams({ username, password });
    let res;
    try {
      res = await fetch('/api/auth/login', { method: 'POST', body: form, credentials: 'include', headers: { [t.header]: t.token } });
    } catch { throw new ApiError(0, 'No hay conexión con el servidor.'); }
    if (!res.ok) throw await parseError(res);
    await csrf(true); // Spring rota el token tras autenticar
    return true;
  },

  async logout() {
    try { await request('POST', '/api/auth/logout'); } catch { /* se ignora */ }
    state.csrf = null;
  },

  me: () => request('GET', '/api/auth/yo'),

  async download(path, filename) {
    const blob = await request('GET', path);
    const url = URL.createObjectURL(blob);
    const a = Object.assign(document.createElement('a'), { href: url, download: filename || 'archivo' });
    document.body.append(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 2000);
  },
};
