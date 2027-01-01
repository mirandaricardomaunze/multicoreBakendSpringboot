/**
 * Agente de browser do manager-web — navega no sistema como um utilizador e verifica cada ecrã.
 *
 *   npm run agent                       # desktop 1366 px, tema claro, todos os módulos e abas
 *   npm run agent -- --mobile           # também 390 px
 *   npm run agent -- --dark             # também tema escuro
 *   npm run agent -- --viewports=tablet,mobile  # escolher larguras (desktop, tablet, mobile, short = 980×535)
 *   npm run agent -- --only=stock,hr    # só alguns módulos
 *
 * Requer o backend (8080) e o `npm run dev` (5173) a correr. Utilizador: AGENT_USER / AGENT_PASSWORD
 * (por omissão a conta de demonstração do ambiente de desenvolvimento).
 *
 * Por cada módulo e aba: captura de ecrã, erros da consola, pedidos HTTP falhados (≥ 400), ecrãs de erro
 * da aplicação, transbordo horizontal da página e KPIs com valor cortado. Resultado em
 * `screenshots/<data>/` — `index.html` (galeria) e `report.json`. Sai com 1 se encontrar problemas.
 * Os testes de operações (criar, emitir, aprovar) estão em `flows.mjs` (`npm run agent:flows`).
 */
import { mkdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { cli, launch, login, problemCollector, ROOT, setTheme, sleep, stampNow, writeGallery } from './browser.mjs';

const { flag, opt } = cli();
const BASE = opt('base') ?? process.env.AGENT_BASE ?? 'http://localhost:5173/app';

/** Módulos (cards) lidos do registo de módulos — a mesma fonte que o menu usa. */
const MODULES = [...readFileSync(join(ROOT, 'src/layout/modules.tsx'), 'utf8').matchAll(/^\s*(?:[a-z_-]+|'[a-z_-]+'): \{ card: '([a-z_-]+)'/gm)].map((m) => m[1]);
const only = opt('only')?.split(',');
const cards = only ? MODULES.filter((c) => only.includes(c)) : MODULES.filter((c) => c !== 'pos'); // POS abre o turno de caixa: só com --only=pos
const ALL_VIEWPORTS = { desktop: { name: 'desktop', width: 1366, height: 900 }, tablet: { name: 'tablet', width: 820, height: 1180 }, mobile: { name: 'mobile', width: 390, height: 844 },
  // Small laptop window from the 2026-12-25 test report: columns off screen and tables starting low show up here.
  short: { name: 'short', width: 980, height: 535 } };
const VIEWPORTS = (opt('viewports')?.split(',') ?? ['desktop', ...(flag('mobile') ? ['mobile'] : [])]).map((v) => ALL_VIEWPORTS[v]).filter(Boolean);
const THEMES = ['light', ...(flag('dark') ? ['dark'] : [])];

const stamp = stampNow();
const USER = process.env.AGENT_USER ?? 'admin';
const OUT = join(ROOT, 'screenshots', USER === 'admin' ? stamp : `${stamp}-${USER}`);
mkdirSync(OUT, { recursive: true });

/** Verificações do ecrã visível (corre dentro da página). */
const INSPECT = `(() => {
  const issues = [];
  const doc = document.documentElement;
  if (doc.scrollWidth > doc.clientWidth + 2) issues.push('página transborda na horizontal (' + doc.scrollWidth + ' > ' + doc.clientWidth + ' px)');
  const text = document.body.innerText;
  for (const t of ['Não foi possível concluir', 'Página não encontrada', 'Something went wrong']) if (text.includes(t)) issues.push('ecrã de erro: "' + t + '"');
  // Columns past the right edge of the page (WEB_UI_CONSISTENCY_SPEC §5: secondary columns use wideOnly).
  const main = document.querySelector('main');
  const edge = main ? main.getBoundingClientRect().right : innerWidth;
  document.querySelectorAll('main table').forEach((t) => {
    // Editing grids wide by design (12 months) scroll sideways with the first column fixed (spec §5).
    if (!t.offsetParent || t.hasAttribute('data-wide-grid')) return;
    const out = [...t.querySelectorAll('thead th')].filter((th) => th.offsetParent && th.getBoundingClientRect().right > edge + 2).map((th) => th.textContent.trim() || '(sem título)');
    if (out.length) issues.push('tabela com colunas fora do ecrã: ' + out.join(', '));
  });
  document.querySelectorAll('.card .tabular').forEach((el) => {
    if (el.scrollWidth > el.clientWidth + 1 && getComputedStyle(el).textOverflow === 'ellipsis') issues.push('valor cortado: "' + el.textContent.trim().slice(0, 40) + '"');
  });
  // Buttons and fields past the edge of the page, outside a sideways scroller (tabs, wide tables): spec §5.
  const name = (el) => (el.getAttribute('aria-label') || el.title || el.textContent || el.placeholder || el.tagName).trim().slice(0, 30);
  const scrolls = (el) => { for (let p = el.parentElement; p && p !== main; p = p.parentElement) { const o = getComputedStyle(p).overflowX; if (o === 'auto' || o === 'scroll' || o === 'hidden') return true; } return false; };
  const left = main ? main.getBoundingClientRect().left : 0;
  const outside = [...document.querySelectorAll('main button, main .field')].filter((el) => {
    if (!el.offsetParent || el.closest('table, [role=tablist], [role=menu], [data-wide-grid]')) return false;
    const r = el.getBoundingClientRect();
    return (r.right > edge + 2 || r.left < left - 2) && !scrolls(el);
  }).map(name);
  if (outside.length) issues.push('controlos fora do ecrã: ' + [...new Set(outside)].slice(0, 4).join(', '));
  // Buttons, selects and inputs side by side in one bar share one height (spec §5): no big and small mixed.
  const uneven = [];
  document.querySelectorAll('main :is(.flex-wrap, .form-flow, .grid)').forEach((bar) => {
    if (!bar.offsetParent || bar.closest('table, [role=menu], [role=dialog]')) return;
    const ctrls = [...bar.children].map((c) => c.matches('button, .field') ? c : c.querySelector(':scope > .field')).filter((c) => c && c.offsetParent && !c.matches('textarea'));
    const rows = new Map();
    for (const c of ctrls) { const r = c.getBoundingClientRect(); const k = Math.round(r.bottom); (rows.get(k) ?? rows.set(k, []).get(k)).push(c); }
    for (const row of rows.values()) {
      const hs = row.map((c) => Math.round(c.getBoundingClientRect().height));
      if (Math.max(...hs) - Math.min(...hs) > 2) uneven.push(row.map(name).join(' / '));
    }
  });
  if (uneven.length) issues.push('alturas diferentes na mesma linha: ' + uneven.slice(0, 2).join(' | '));
  return issues;
})()`;

const collector = problemCollector();
const report = [];
let page;

async function check(label, file) {
  await page.settle();
  const current = collector.current;
  current.issues.push(...(await page.evaluate(INSPECT).catch((e) => [`inspecção falhou: ${e.message}`])));
  await page.shoot(file);
  const r = { screen: label, file, ...current };
  report.push(r);
  const n = r.issues.length + r.console.length + r.http.length;
  console.log(`${n ? '✗' : '✓'} ${label}${n ? `  — ${[...r.issues, ...r.http, ...r.console].slice(0, 3).join(' | ')}` : ''}`);
}

try {
  page = await launch({ outDir: OUT, onEvent: collector.onEvent });
  const session = await login(page, { base: BASE, user: USER, password: process.env.AGENT_PASSWORD ?? 'admin' });
  console.log(`Login: ${session.label}`);
  if (!session.ok) throw new Error('login falhou');

  // Percorre o menu que ESTE utilizador vê (o perfil decide os módulos); --only força uma lista.
  if (!only) {
    await page.setViewport(ALL_VIEWPORTS.desktop);
    await page.navigate(`${BASE}/`);
    // The app is served under a base path (/app): strip it so the first segment is the module card.
    const basePath = new URL(BASE).pathname.replace(/\/$/, '');
    const menu = await page.evaluate(`[...new Set([...document.querySelectorAll('aside a[href]')].map((a) => new URL(a.href).pathname.slice(${JSON.stringify(basePath)}.length).split('/')[1]).filter(Boolean))]`).catch(() => []);
    if (menu.length) cards.splice(0, cards.length, ...menu.filter((c) => MODULES.includes(c) && c !== 'pos'));
    console.log(`Menu do utilizador: ${cards.length} módulos`);
  }

  for (const vp of VIEWPORTS) for (const theme of THEMES) {
    await page.setViewport(vp);
    await setTheme(page, theme);
    console.log(`\n── ${vp.name} ${vp.width}px · tema ${theme} ──`);
    for (const card of cards) {
      collector.begin();
      await page.send('Page.navigate', { url: `${BASE}/${card}` });
      await sleep(800);
      const prefix = `${vp.name}-${theme}-${card}`;
      // Abas visíveis + abas escondidas no "Mais" (lidas abrindo o menu).
      await check(`${vp.name}/${theme} ${card}`, `${prefix}.png`);
      const tabs = await page.evaluate(`[...document.querySelectorAll('main [role=tablist]')].slice(0, 1).flatMap((tl) => [...tl.querySelectorAll('[role=tab]')].map((b) => b.textContent.trim()))`).catch(() => []);
      const hidden = await page.evaluate(`(async () => {
        const more = document.querySelector('main [role=tablist] [aria-haspopup=menu]'); if (!more) return [];
        // O menu fecha em resize/scroll (a captura redimensiona o ecrã): tenta até 3 vezes.
        let items = [];
        for (let a = 0; a < 3 && !items.length; a++) {
          await new Promise((r) => setTimeout(r, 250 + 250 * a));
          if (!document.querySelector('[role=menu]')) more.click();
          await new Promise((r) => setTimeout(r, 300 + 200 * a));
          items = [...document.querySelectorAll('[role=menu] [role=menuitem]')].map((b) => b.textContent.trim());
        }
        document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true })); window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
        return items;
      })()`).catch(() => []);
      const all = [...tabs.slice(1), ...hidden];
      for (const [i, name] of all.entries()) {
        collector.begin();
        // Clica na aba (visível ou dentro do "Mais"); até 3 tentativas, porque o menu abre de forma assíncrona.
        let ok = false;
        for (let attempt = 0; attempt < 3 && !ok; attempt++) {
          ok = await page.evaluate(`(async () => {
            const want = ${JSON.stringify(name)};
            const wait = (ms) => new Promise((r) => setTimeout(r, ms));
            let b = [...document.querySelectorAll('main [role=tablist] [role=tab]')].find((x) => x.textContent.trim() === want);
            if (!b) {
              if (document.querySelector('[role=menu]')) window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
              await wait(150);
              const more = document.querySelector('main [role=tablist] [aria-haspopup=menu]'); if (!more) return false;
              more.click(); await wait(${400 + 300 * attempt});
              b = [...document.querySelectorAll('[role=menu] [role=menuitem]')].find((x) => x.textContent.trim() === want);
            }
            if (!b) return false; b.click(); return true;
          })()`).catch(() => false);
        }
        if (!ok) collector.current.issues.push(`aba "${name}" não encontrada`);
        await check(`${vp.name}/${theme} ${card} › ${name.replace(/\d+$/, '').trim()}`, `${prefix}-tab${i + 1}.png`);
      }
    }
  }
} catch (e) {
  console.error(`\nAgente interrompido: ${e.message}`);
  report.push({ screen: 'agente', file: null, issues: [e.message], console: [], http: [] });
} finally {
  page?.close();
}

const { total, bad, gallery } = writeGallery(OUT, `Agente de browser — ${stamp}`, report);
console.log(`\n${total} ecrãs verificados, ${bad} com problemas.\nGaleria: ${gallery}`);
process.exit(bad ? 1 : 0);
