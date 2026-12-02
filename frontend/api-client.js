export class ApiError extends Error {
  constructor(status, payload) {
    super(payload?.mensaje ?? payload?.detail ?? `HTTP ${status}`);
    this.name = "ApiError";
    this.status = status;
    this.codigo = payload?.codigo;
  }
}

export function crearApi(base = "") {
  const origin = base.replace(/\/$/, "");
  let csrf;

  async function obtenerCsrf() {
    const res = await fetch(`${origin}/api/auth/csrf`, { credentials: "include" });
    if (!res.ok) throw new ApiError(res.status);
    csrf = await res.json();
    return csrf;
  }

  async function solicitar(ruta, { method = "GET", data, headers = {}, signal } = {}) {
    const safe = ["GET", "HEAD", "OPTIONS"].includes(method.toUpperCase());
    const requestHeaders = new Headers(headers);
    if (!safe) {
      const token = csrf ?? await obtenerCsrf();
      requestHeaders.set(token.header, token.token);
    }
    const plain = data !== undefined && !(data instanceof FormData) && !(data instanceof URLSearchParams);
    if (plain) requestHeaders.set("Content-Type", "application/json");
    const response = await fetch(`${origin}${ruta}`, {
      method, headers: requestHeaders, credentials: "include", signal,
      body: plain ? JSON.stringify(data) : data,
    });
    if (!response.ok) {
      const body = await response.json().catch(() => null);
      if ([401, 403].includes(response.status)) csrf = undefined;
      throw new ApiError(response.status, body);
    }
    if (response.status === 204) return undefined;
    if (response.headers.get("content-type")?.includes("json")) return response.json();
    return response.blob();
  }

  return {
    solicitar,
    async iniciarSesion(username, password) {
      try {
        await solicitar("/api/auth/login", { method: "POST", data: new URLSearchParams({ username, password }) });
      } finally {
        csrf = undefined;
      }
      return solicitar("/api/auth/yo");
    },
    async cerrarSesion() {
      try {
        await solicitar("/api/auth/logout", { method: "POST" });
      } finally {
        csrf = undefined;
      }
    },
    async importar(tipo, unidadId, archivo) {
      const datos = new FormData();
      datos.set("tipo", tipo);
      datos.set("unidadId", String(unidadId));
      datos.set("archivo", archivo);
      return solicitar("/api/importaciones", { method: "POST", data: datos });
    },
  };
}
