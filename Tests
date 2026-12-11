
// Revisión automática de la app Oro: errores de JavaScript, desbordes de pantalla y textos diminutos.
// Uso: node tests/qa.mjs   (necesita: npm i --no-save playwright && npx playwright install chromium)
import { chromium } from 'playwright';
import fs from 'fs';
import path from 'path';

const FILE = 'file://' + path.resolve('www/index.html');
const OUT = 'qa-shots'; fs.mkdirSync(OUT, { recursive: true });
const fallos = [], avisos = [];
const browser = await chromium.launch(process.env.CHROME_PATH ? { executablePath: process.env.CHROME_PATH } : {});

// Revisa desbordes y textos diminutos dentro de una zona de la pantalla
function medir(zona) {
  const W = innerWidth, out = [], peq = new Set();
  if (document.documentElement.scrollWidth > W + 1) out.push('la página se desborda horizontalmente (' + document.documentElement.scrollWidth + 'px)');
  document.querySelectorAll(zona + ' *').forEach(el => {
    const cs = getComputedStyle(el); if (cs.display === 'none' || cs.visibility === 'hidden') return;
    const b = el.getBoundingClientRect(); if (!b.width || !b.height) return;
    if (el.closest('[style*="overflow"],.tape2,.ivch,.tkr,.ticker,.nwTabs,.nwSub,.nwVid,.seg,.tblw,.ivrng,.cpp,svg')) return;
    if (b.right > W + 2 && cs.position !== 'fixed') out.push('elemento fuera de pantalla: <' + el.tagName.toLowerCase() + ' class="' + el.className + '">');
    if (!el.classList.contains('cur') && el.childNodes.length && [...el.childNodes].some(n => n.nodeType === 3 && n.nodeValue.trim()) && parseFloat(cs.fontSize) < 11) peq.add(el.tagName.toLowerCase() + '.' + String(el.className).split(' ')[0] + ' (' + cs.fontSize + ')');
  });
  return { out: [...new Set(out)].slice(0, 8), peq: [...peq].slice(0, 8) };
}

async function revisar(nombre, viewport, tema) {
  const page = await browser.newPage({ viewport, deviceScaleFactor: 2, hasTouch: true });
  page.on('pageerror', e => fallos.push(`[${nombre}] Error JS: ${e.message}`));
  page.on('console', m => { if (m.type() === 'error' && !/net::|Failed to load resource|ERR_/.test(m.text())) fallos.push(`[${nombre}] Consola: ${m.text()}`); });
  await page.route('**/*', r => r.request().url().startsWith('file:') ? r.continue() : r.abort());
  await page.goto(FILE); await page.waitForTimeout(1200);
  if (tema) await page.evaluate(t => { S.set.th = t.th; S.set.tema = t.modo; aplicaTema(); }, tema);
  const paginas = await page.evaluate(() => [...PAGES, 'tasa']);
  for (const p of paginas) {
    await page.evaluate(p => go(p, { top: true }), p); await page.waitForTimeout(450);
    const r = await page.evaluate(medir, '.page.on');
    r.out.forEach(x => fallos.push(`[${nombre} · ${p}] ${x}`));
    r.peq.forEach(x => avisos.push(`[${nombre} · ${p}] texto menor de 11px: ${x}`));
    await page.screenshot({ path: `${OUT}/${nombre}-${p}.png`, fullPage: true });
  }
  // Interacciones clave
  try {
    await page.evaluate(() => go('mercado', { top: true })); await page.waitForTimeout(300);
    const fila = await page.$('.ivr'); if (fila) { await fila.click(); await page.waitForTimeout(300); }
    await page.evaluate(() => { cpFSKey = 'mk'; abrirSheet('cpFS'); cpFSDibujar(); }); await page.waitForTimeout(400);
    await page.screenshot({ path: `${OUT}/${nombre}-grafica-ampliada.png` });
    await page.evaluate(() => cerrar('cpFS'));
    for (const t of ['ult', 'ana', 'eco', 'vid']) { await page.evaluate(t => { go('noticias'); nwT = t; cargarNoticias(false); }, t); await page.waitForTimeout(250); }
  } catch (e) { fallos.push(`[${nombre}] Interacción falló: ${e.message}`); }
  // Pantallas nuevas: XRF, mostrador, lote con fotos, ajustes, recibo
  const pantallas = [
    ['xrf', '.page.on', () => { go('calc', { top: true }); document.querySelector('#calcSeg [data-c="xrf"]').click(); $('xPeso').value = '48.2'; $('xAu').value = '93.41'; $('xAg').value = '4.2'; $('xCu').value = '2.05'; $('xOt').value = '0.34'; calcXrf(); }],
    ['mostrador', '#mos', () => { mosAbrir(); $('mosPeso').value = '12.5'; mosPintar(); }, () => mosCerrar()],
    ['lote', '#ovLot', () => { if (!S.movs.some(m => m.id === 77)) { S.movs.push({ id: 77, tipo: 'compra', cat: 'mina', fecha: hoy(), desc: 'Prueba QA', cont: 'Juan Pérez', peso: 48.2, pur: 93, mer: 5, fino: 42.59, monto: 255000, tasa: 60.4, spot: 3700, pago: 'Efectivo', ncf: '', notas: '' }); asignarCodigos(); save(); } go('registro', { top: true }); abrirLote(77); }, () => cerrar('ovLot')],
    ['recibo', '#ovAcc', () => compartirRecibo(77), () => cerrar('ovAcc')],
    ['ajustes', '#ovAj', () => document.getElementById('btnAjustes').click(), () => cerrar('ovAj')],
    ['rendimiento', '.page.on', () => { go('inicio', { top: true }); document.getElementById('rdCard').scrollIntoView(); }]
  ];
  for (const [p, zona, abrir, cerrarFn] of pantallas) {
    try {
      await page.evaluate(abrir); await page.waitForTimeout(500);
      const r = await page.evaluate(medir, zona);
      r.out.forEach(x => fallos.push(`[${nombre} · ${p}] ${x}`));
      r.peq.forEach(x => avisos.push(`[${nombre} · ${p}] texto menor de 11px: ${x}`));
      await page.screenshot({ path: `${OUT}/${nombre}-${p}.png` });
      if (cerrarFn) { await page.evaluate(cerrarFn); await page.waitForTimeout(300); }
    } catch (e) { fallos.push(`[${nombre} · ${p}] no se pudo abrir: ${e.message}`); }
  }
  await page.close();
}

await revisar('telefono-azul', { width: 390, height: 860 }, { th: 'azul', modo: 'dark' });
await revisar('telefono-claro', { width: 390, height: 860 }, { th: 'azul', modo: 'light' });
await revisar('telefono-pequeno', { width: 340, height: 700 }, null);
await revisar('horizontal', { width: 860, height: 400 }, null);
await browser.close();

const md = ['## Revisión automática de la app Oro', '', fallos.length ? `### ❌ ${fallos.length} fallo(s)` : '### ✅ Sin fallos', ...fallos.map(f => '- ' + f), '', avisos.length ? `### ⚠️ ${avisos.length} aviso(s)` : '', ...avisos.map(a => '- ' + a)].join('\n');
console.log(md);
if (process.env.GITHUB_STEP_SUMMARY) fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, md + '\n');
fs.writeFileSync(`${OUT}/reporte.md`, md);
process.exit(fallos.length ? 1 : 0);
