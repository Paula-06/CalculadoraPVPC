const http = require('http');
const fs = require('fs');
const path = require('path');
const { URL } = require('url');

const CONFIG_PATH = path.join(__dirname, 'configuracion.json');

function cargarConfiguracion() {
  try {
    const raw = fs.readFileSync(CONFIG_PATH, 'utf8');
    const cfg = JSON.parse(raw);
    return {
      puerto: Number(cfg.puerto) || 3000,
      esiosToken: typeof cfg.esiosToken === 'string' ? cfg.esiosToken.trim() : '',
    };
  } catch {
    return { puerto: 3000, esiosToken: '' };
  }
}

const config = cargarConfiguracion();
const PORT = Number(process.env.PORT) || config.puerto || 3000;
const PUBLIC_DIR = path.join(__dirname, 'public');
const ESIOS_BASE = 'https://api.esios.ree.es/archives/70/download_json';
// Prioridad: variable de entorno ESIOS_TOKEN > configuracion.json
const ESIOS_TOKEN = (process.env.ESIOS_TOKEN || config.esiosToken || '').trim();

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.csv': 'text/csv; charset=utf-8',
  '.ico': 'image/x-icon',
};

function sendJson(res, status, data) {
  const body = JSON.stringify(data);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
  });
  res.end(body);
}

function safePublicPath(urlPath) {
  const decoded = decodeURIComponent(urlPath.split('?')[0]);
  const relative = decoded === '/' ? '/index.html' : decoded;
  const normalized = path.normalize(relative).replace(/^([.][.][/\\])+/, '');
  const full = path.join(PUBLIC_DIR, normalized);
  if (!full.startsWith(PUBLIC_DIR)) return null;
  return full;
}

async function handlePrices(reqUrl, res) {
  const date = reqUrl.searchParams.get('date');
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date || '')) {
    sendJson(res, 400, { error: 'Parámetro "date" inválido. Usa formato YYYY-MM-DD.' });
    return;
  }

  const esiosUrl = `${ESIOS_BASE}?locale=es&date=${encodeURIComponent(date)}`;
  try {
    const headers = {
      'Accept': 'application/json',
      'User-Agent': 'CalculadoraPVPC-JS/1.0',
    };
    if (ESIOS_TOKEN) {
      headers['x-api-key'] = ESIOS_TOKEN;
      headers['Authorization'] = `Token token="${ESIOS_TOKEN}"`;
    }

    const response = await fetch(esiosUrl, { headers });

    const text = await response.text();
    let data;
    try {
      data = JSON.parse(text);
    } catch {
      sendJson(res, 502, {
        error: 'ESIOS no devolvió JSON válido.',
        status: response.status,
        detalle: text.slice(0, 300),
      });
      return;
    }

    if (!response.ok) {
      sendJson(res, 502, {
        error: `Error al consultar ESIOS (HTTP ${response.status}).`,
        detalle: data,
      });
      return;
    }

    if (!data || !Array.isArray(data.PVPC)) {
      sendJson(res, 502, { error: 'La respuesta de ESIOS no contiene el campo PVPC esperado.', detalle: data });
      return;
    }

    sendJson(res, 200, data);
  } catch (err) {
    sendJson(res, 502, {
      error: 'No se pudo conectar con ESIOS. Comprueba tu conexión a internet.',
      detalle: err.message,
    });
  }
}

const server = http.createServer(async (req, res) => {
  const reqUrl = new URL(req.url, `http://${req.headers.host || 'localhost'}`);

  if (req.method === 'GET' && reqUrl.pathname === '/api/precios') {
    await handlePrices(reqUrl, res);
    return;
  }

  if (req.method !== 'GET' && req.method !== 'HEAD') {
    sendJson(res, 405, { error: 'Método no permitido.' });
    return;
  }

  const filePath = safePublicPath(reqUrl.pathname);
  if (!filePath) {
    sendJson(res, 403, { error: 'Ruta no permitida.' });
    return;
  }

  fs.readFile(filePath, (err, content) => {
    if (err) {
      if (err.code === 'ENOENT') {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
        res.end('No encontrado');
      } else {
        res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
        res.end('Error interno');
      }
      return;
    }

    const ext = path.extname(filePath).toLowerCase();
    res.writeHead(200, { 'Content-Type': MIME[ext] || 'application/octet-stream' });
    if (req.method === 'HEAD') res.end();
    else res.end(content);
  });
});

server.listen(PORT, () => {
  console.log(`Calculadora PVPC (ESIOS) disponible en http://localhost:${PORT}`);
  console.log('Abre esa URL en el navegador. Pulsa Ctrl+C para detener.');
  console.log(ESIOS_TOKEN ? 'Token ESIOS: configurado desde configuracion.json.' : 'Token ESIOS: no configurado (se intentará sin token).');
});
