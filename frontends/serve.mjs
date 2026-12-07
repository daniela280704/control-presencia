/**
 * Servidor estático ligero (cero dependencias externas) para ejecutar
 * las 3 aplicaciones frontend en puertos independientes (3001, 3002, 3003).
 *
 * Uso:
 *   node frontends/serve.mjs                  -> Arranca las 3 apps (3001, 3002, 3003)
 *   node frontends/serve.mjs fichaje 3001     -> Arranca solo la app de fichaje
 *   node frontends/serve.mjs consulta 3002    -> Arranca solo la app de consulta
 *   node frontends/serve.mjs horarios 3003    -> Arranca solo la app de horarios
 */
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const sharedDir = path.join(__dirname, 'shared');

const APPS = {
  fichaje: { dir: path.join(__dirname, 'frontend-fichaje'), defaultPort: 3001, label: 'Registro de Asistencia' },
  consulta: { dir: path.join(__dirname, 'frontend-consulta'), defaultPort: 3002, label: 'Consulta e Incidencias' },
  horarios: { dir: path.join(__dirname, 'frontend-horarios'), defaultPort: 3003, label: 'Definición de Horarios' }
};

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.mjs': 'application/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.ico': 'image/x-icon'
};

function startAppServer(name, appDir, port, label) {
  const server = http.createServer((req, res) => {
    const cleanUrl = (req.url || '/').split('?')[0];
    let filePath;

    if (cleanUrl.startsWith('/shared/')) {
      const rel = cleanUrl.slice('/shared/'.length);
      filePath = path.resolve(sharedDir, rel);
      if (!filePath.startsWith(sharedDir)) {
        res.writeHead(403);
        res.end('Forbidden');
        return;
      }
    } else {
      const rel = cleanUrl === '/' ? 'index.html' : cleanUrl.replace(/^\/+/, '');
      filePath = path.resolve(appDir, rel);
      if (!filePath.startsWith(appDir)) {
        res.writeHead(403);
        res.end('Forbidden');
        return;
      }
    }

    fs.readFile(filePath, (err, content) => {
      if (err) {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
        res.end('Not Found: ' + cleanUrl);
        return;
      }
      const ext = path.extname(filePath).toLowerCase();
      res.writeHead(200, {
        'Content-Type': MIME_TYPES[ext] || 'application/octet-stream',
        'Cache-Control': 'no-cache'
      });
      res.end(content);
    });
  });

  server.listen(port, () => {
    console.log(`  [${name.toUpperCase()}] ${label.padEnd(26)} -> http://localhost:${port}`);
  });
}

const [, , targetApp, customPort] = process.argv;

console.log('===================================================================');
console.log('  Control de Presencia - Servidores Frontend Independientes');
console.log('===================================================================');

if (targetApp && APPS[targetApp]) {
  const app = APPS[targetApp];
  const port = customPort ? Number(customPort) : app.defaultPort;
  startAppServer(targetApp, app.dir, port, app.label);
} else {
  for (const [name, cfg] of Object.entries(APPS)) {
    startAppServer(name, cfg.dir, cfg.defaultPort, cfg.label);
  }
}
