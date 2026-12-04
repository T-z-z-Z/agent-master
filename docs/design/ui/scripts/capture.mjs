import { writeFileSync, mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { join } from 'node:path';

const outDir = fileURLToPath(new URL('../screenshots/', import.meta.url));
mkdirSync(outDir, { recursive: true });

const targets = await (await fetch('http://127.0.0.1:9222/json')).json();
const page = targets.find((t) => t.type === 'page');
if (!page) throw new Error('No Chrome page target found');

const ws = new WebSocket(page.webSocketDebuggerUrl);
const pending = new Map();
let seq = 0;

function send(method, params = {}) {
  return new Promise((resolve, reject) => {
    const id = ++seq;
    pending.set(id, { resolve, reject });
    ws.send(JSON.stringify({ id, method, params }));
  });
}

const opened = new Promise((resolve, reject) => {
  ws.onopen = resolve;
  ws.onerror = reject;
});

ws.onmessage = (event) => {
  const msg = JSON.parse(event.data);
  if (msg.id && pending.has(msg.id)) {
    const p = pending.get(msg.id);
    pending.delete(msg.id);
    if (msg.error) p.reject(new Error(JSON.stringify(msg.error)));
    else p.resolve(msg.result);
    return;
  }
  if (msg.method === 'Runtime.exceptionThrown') {
    const d = msg.params.exceptionDetails;
    console.error('  [exception]', d.text, d.exception?.description || '');
  }
  if (msg.method === 'Log.entryAdded' && msg.params.entry.level === 'error') {
    console.error('  [console]', msg.params.entry.text);
  }
};

await opened;
await send('Page.enable');
await send('Runtime.enable');
await send('Log.enable');

const stamp = Date.now();
const base = `http://127.0.0.1:4173/?v=${stamp}#`;

const routes = [
  ['entry', '/', 1440, 900, false, true],
  ['patient-home', '/patient/home', 1440, 900, false, true],
  ['patient-consult', '/patient/consult', 1440, 900, false, true],
  ['patient-result', '/patient/result', 1440, 900, false, true],
  ['patient-history', '/patient/history', 1440, 900, false, true],
  ['patient-health', '/patient/health', 1440, 900, false, true],
  ['patient-archive', '/patient/archive', 1440, 900, false, true],
  ['patient-profile', '/patient/profile', 1440, 900, false, true],
  ['doctor-workbench', '/doctor/workbench', 1440, 900, false, true],
  ['doctor-case', '/doctor/case', 1440, 900, false, true],
  ['doctor-record', '/doctor/record', 1440, 900, false, true],
  ['doctor-settings', '/doctor/settings', 1440, 900, false, true],
  ['admin-dashboard', '/admin/dashboard', 1440, 900, false, true],
  ['admin-users', '/admin/users', 1440, 900, false, true],
  ['admin-knowledge', '/admin/knowledge', 1440, 900, false, true],
  ['admin-monitor', '/admin/monitor', 1440, 900, false, true],
  ['admin-settings', '/admin/settings', 1440, 900, false, true],
  ['patient-home-mobile', '/patient/home', 390, 844, true, false],
  ['patient-consult-mobile', '/patient/consult', 390, 844, true, false]
];

for (const [name, route, width, height, mobile, fullPage] of routes) {
  await send('Emulation.setDeviceMetricsOverride', {
    width,
    height,
    deviceScaleFactor: 1,
    mobile
  });
  await send('Page.navigate', { url: base + route });
  await new Promise((r) => setTimeout(r, 2600));

  const metrics = await send('Page.getLayoutMetrics');
  const content = metrics.cssContentSize || metrics.contentSize;
  const fullHeight = Math.min(Math.ceil(content.height), 5000);
  const shotHeight = fullPage ? fullHeight : height;
  const shot = await send('Page.captureScreenshot', {
    format: 'png',
    fromSurface: true,
    captureBeyondViewport: fullPage,
    clip: { x: 0, y: 0, width: Math.ceil(content.width), height: shotHeight, scale: 1 }
  });
  const file = join(outDir, `${name}.png`);
  writeFileSync(file, Buffer.from(shot.data, 'base64'));
  console.log(`${name.padEnd(24)} ${width}x${shotHeight}`);
}

ws.close();
process.exit(0);
