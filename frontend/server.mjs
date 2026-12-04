// Servidor local de desarrollo, sin dependencias:
//   node server.mjs            → http://localhost:5173
// Sirve el frontend y reenvía /api/* al backend Spring (mismo origen, así la
// cookie de sesión y el token CSRF funcionan sin configurar CORS).
//   PORT=5173  BACKEND=http://localhost:8080   (o bien: node server.mjs --backend=http://localhost:8081)
import { createServer, request as httpRequest } from 'node:http';
import { readFile, stat } from 'node:fs/promises';
import { extname, join, normalize, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = resolve(fileURLToPath(new URL('.', import.meta.url)));
const PORT = Number(process.env.PORT || 5173);
const arg = (name) => process.argv.find((x) => x.startsWith(`--${name}=`))?.split('=').slice(1).join('=');
const BACKEND = new URL(arg('backend') || process.env.BACKEND || 'http://localhost:8080');
const TYPES = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.mjs': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png', '.webp': 'image/webp', '.jpg': 'image/jpeg', '.ico': 'image/x-icon', '.json': 'application/json', '.woff2': 'font/woff2' };

function proxy(req, res) {
  // Para el backend la petición es del mismo origen: sin esto Spring la rechaza
  // con "Invalid CORS request" (el navegador envía Origin: localhost:5173).
  const headers = { ...req.headers, host: BACKEND.host };
  if (headers.origin) headers.origin = BACKEND.origin;
  if (headers.referer) headers.referer = BACKEND.origin + new URL(headers.referer).pathname;
  const upstream = httpRequest({ hostname: BACKEND.hostname, port: BACKEND.port || 80, path: req.url, method: req.method, headers }, (up) => {
    // En local se sirve por http: se quita "Secure" para que el navegador guarde la cookie.
    const headers = { ...up.headers };
    if (headers['set-cookie']) headers['set-cookie'] = headers['set-cookie'].map((c) => c.replace(/;\s*Secure/gi, ''));
    res.writeHead(up.statusCode, headers);
    up.pipe(res);
  });
  upstream.on('error', () => { res.writeHead(502, { 'Content-Type': 'application/json' }); res.end(JSON.stringify({ codigo: 'BACKEND_NO_DISPONIBLE', mensaje: 'El backend no está en ejecución.' })); });
  req.pipe(upstream);
}

async function serveStatic(req, res) {
  const path = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  let file = normalize(join(ROOT, path));
  if (!file.startsWith(ROOT) || file.endsWith('server.mjs')) { res.writeHead(403); res.end(); return; }
  try { if ((await stat(file)).isDirectory()) file = join(file, 'index.html'); }
  catch { file = join(ROOT, 'index.html'); }
  try {
    const body = await readFile(file);
    res.writeHead(200, { 'Content-Type': TYPES[extname(file)] || 'application/octet-stream', 'Cache-Control': 'no-cache' });
    res.end(body);
  } catch { res.writeHead(404); res.end('No encontrado'); }
}

createServer((req, res) => (req.url.startsWith('/api/') ? proxy(req, res) : serveStatic(req, res)))
  .listen(PORT, () => console.log(`IMSSDARM frontend → http://localhost:${PORT}  (API → ${BACKEND.origin})`));
