/**
 * Agente de formulários do manager-web — abre cada formulário da aplicação (botões "Novo…/Nova…" e alguns
 * "Registar/Gerar/Pedir/Emitir" de cada página e separador), mede os campos e tira a captura, em cada largura.
 * Verifica a regra de WEB_UI_CONSISTENCY_SPEC §6: todos os campos com a mesma largura (nem finos nem esticados),
 * nada a sair do ecrã, e o rodapé com "Cancelar" em contorno antes da acção principal.
 * Não guarda nada: fecha cada formulário com Cancelar/Fechar/Voltar.
 *
 *   npm run agent:forms                          # desktop + telemóvel
 *   npm run agent:forms -- --viewports=desktop,tablet,mobile --only=stock,hr
 */
import { mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { cli, launch, login, problemCollector, ROOT, sleep, stampNow, writeGallery } from './browser.mjs';
import { HELPERS, TOAST_SPY } from './ui-helpers.mjs';

const { opt } = cli();
const BASE = opt('base') ?? process.env.AGENT_BASE ?? 'http://localhost:5173/app';
const ALL = { desktop: { name: 'desktop', width: 1366, height: 900 }, tablet: { name: 'tablet', width: 820, height: 1180 }, mobile: { name: 'mobile', width: 390, height: 844 } };
const VIEWPORTS = (opt('viewports')?.split(',') ?? ['desktop', 'mobile']).map((v) => ALL[v]).filter(Boolean);
const ONLY = opt('only')?.split(',');
const stamp = stampNow();
const OUT = join(ROOT, 'screenshots', `${stamp}-formularios`);
mkdirSync(OUT, { recursive: true });

/** Botões que abrem um formulário (nunca os que gravam ou imprimem directamente). */
const OPENER = /^(Novo|Nova) |^(Registar Produto|Registar Compra|Registar Fatura|Registar Quebra|Gerar recibo|Pedir férias|Emitir Nota|Ajuste \/ Inventário)$/;
const SKIP = /^Nova venda POS$/;
/** Limites da regra: a grelha dá ~12rem por campo; abaixo de 140px é fino, acima de 440px (sem field-full) é esticado. */
const MIN_W = 140, MAX_W = 440;

const collector = problemCollector();
let page;
const report = [];
const ui = (code) => page.evaluate(`(async () => { ${HELPERS}\n${code} })()`);
const go = async (url) => { await page.send('Page.navigate', { url }); await sleep(600); await page.settle(); };

/** Mede o formulário aberto (diálogo de cima, ou o editor de página). */
const MEASURE = String.raw`
  const dlg = [...document.querySelectorAll('[role=dialog]')].filter(vis).pop();
  const root = dlg || document.querySelector('main');
  const vw = document.documentElement.clientWidth;
  const isField = (el) => el.matches(':is(input.field, select.field), div:has(> :is(input.field, select.field))')
    && !el.classList.contains('field-full') && !el.querySelector('textarea, table, ul, button:not([aria-label])');
  // Dentro de um contentor com scroll horizontal (tabela larga) não conta: o utilizador desliza.
  const scrolls = (e) => { for (let a = e.parentElement; a && a !== document.body; a = a.parentElement) { const o = getComputedStyle(a).overflowX; if ((o === 'auto' || o === 'scroll') && a.getBoundingClientRect().right <= vw + 1) return true; } return false; };
  const widths = [];
  for (const g of [...root.querySelectorAll('.form-flow')].filter(vis))
    for (const el of g.children) if (vis(el) && isField(el)) widths.push({ w: Math.round(el.getBoundingClientRect().width), label: norm(el.querySelector('label')?.textContent || el.getAttribute('aria-label') || '') });
  const outside = [...root.querySelectorAll('input.field, select.field')].filter((f) => vis(f) && !f.closest('.form-flow, table, [role=toolbar], .search-field') && !f.closest('[class*=grid-cols-2]')).length;
  const overflow = [...root.querySelectorAll('input, select, textarea, button')].filter((e) => vis(e) && e.getBoundingClientRect().right > vw + 1 && !scrolls(e)).map((e) => norm(e.textContent || e.getAttribute('aria-label') || e.name || e.tagName)).slice(0, 3);
  const foot = dlg ? [...dlg.children].pop() : null;
  const footBtns = foot ? [...foot.querySelectorAll(':scope > button, :scope > * > button')].filter(vis).map((b) => ({ t: norm(b.textContent), outline: /border-line|border-hairline|outline/.test(b.className) })) : [];
  // Altura: todos os campos do formulário com a mesma altura (a do kit, --control-h); só o POS tem excepções.
  const ch = parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--control-h')) || 38;
  const heights = [...root.querySelectorAll('input.field, select.field')].filter((e) => vis(e) && !/^(checkbox|radio|file|color|range)$/.test(e.type))
    .map((e) => ({ h: Math.round(e.getBoundingClientRect().height), label: norm(e.closest('div')?.querySelector('label')?.textContent || e.placeholder || e.getAttribute('aria-label') || '') }))
    .filter((x) => Math.abs(x.h - ch) > 1);
  return { dialog: !!dlg, title: norm(dlg?.querySelector('h2')?.textContent || ''), widths, outside, overflow, footBtns, heights };`;

async function closeForm() {
  await ui(`for (const t of ['Cancelar', 'Fechar', 'Voltar']) { const b = button(t); if (b) { b.click(); await wait(300); break; } }
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));`).catch(() => {});
  await sleep(300);
}

try {
  page = await launch({ outDir: OUT, onEvent: collector.onEvent });
  await page.send('Page.addScriptToEvaluateOnNewDocument', { source: TOAST_SPY });
  const session = await login(page, { base: BASE, user: process.env.AGENT_USER ?? 'admin', password: process.env.AGENT_PASSWORD ?? 'admin' });
  console.log(`Login: ${session.label}`);
  if (!session.ok) throw new Error('login falhou');

  // 1) Descoberta (desktop): separadores de cada página do menu e os botões que abrem formulários.
  await page.setViewport(ALL.desktop);
  await go(`${BASE}/`);
  let modules = await ui(`return [...new Set([...document.querySelectorAll('aside a[href]')].map((a) => new URL(a.href).pathname.split('/')[1]).filter(Boolean))];`);
  modules = modules.filter((m) => m !== 'pos' && (!ONLY || ONLY.includes(m)));
  const forms = [];
  for (const m of modules) {
    await go(`${BASE}/${m}`);
    const tabUrls = await ui(`
      const urls = [location.href];
      const tl = document.querySelector('main [role=tablist]');
      if (tl) {
        for (const t of [...tl.querySelectorAll('[role=tab]')].slice(1)) { t.click(); await wait(250); urls.push(location.href); }
        const more = tl.querySelector('[aria-haspopup=menu]');
        if (more) {
          more.click(); await wait(400);
          const names = [...document.querySelectorAll('[role=menu] [role=menuitem]')].map((b) => norm(b.textContent));
          document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
          for (const n of names) {
            await wait(200); more.click(); await wait(400);
            const it = [...document.querySelectorAll('[role=menu] [role=menuitem]')].find((b) => norm(b.textContent) === n);
            if (it) { it.click(); await wait(250); urls.push(location.href); }
          }
        }
      }
      return [...new Set(urls)];`).catch(() => [`${BASE}/${m}`]);
    for (const url of tabUrls) {
      await go(url);
      const labels = await ui(`return [...new Set([...document.querySelectorAll('main button:not([aria-haspopup])')].filter((b) => vis(b) && !b.disabled).map((b) => norm(b.textContent)))];`).catch(() => []);
      for (const label of labels) if (OPENER.test(label) && !SKIP.test(label) && !forms.some((f) => f.label === label && f.module === m)) forms.push({ module: m, url, label });
    }
  }
  console.log(`${forms.length} formulários encontrados em ${modules.length} páginas\n`);

  // 2) Cada formulário em cada largura: abrir, medir, capturar, fechar.
  for (const vp of VIEWPORTS) {
    await page.setViewport(vp);
    console.log(`── ${vp.name} ${vp.width}px ──`);
    for (const [i, f] of forms.entries()) {
      collector.begin();
      const issues = collector.current.issues;
      const notes = [];
      await go(f.url);
      const opened = await ui(`const b = button(${JSON.stringify(f.label)}, document.querySelector('main')); if (!b) return false; b.click(); await wait(700); return true;`).catch(() => false);
      if (!opened) issues.push(`botão "${f.label}" não encontrado`);
      await page.settle(2500).catch(() => {});
      const m = opened ? await ui(MEASURE).catch((e) => ({ error: e.message })) : null;
      if (m?.error) issues.push(m.error);
      if (m && !m.error) {
        const thin = m.widths.filter((x) => x.w < MIN_W), wide = m.widths.filter((x) => x.w > MAX_W);
        if (thin.length) issues.push(`campos finos demais: ${thin.map((x) => `${x.label || '?'} ${x.w}px`).join(', ')}`);
        if (wide.length) issues.push(`campos largos demais: ${wide.map((x) => `${x.label || '?'} ${x.w}px`).join(', ')}`);
        if (m.overflow.length) issues.push(`sai do ecrã: ${m.overflow.join(', ')}`);
        if (m.heights?.length) issues.push(`campos com altura diferente: ${m.heights.slice(0, 4).map((x) => `${x.label || '?'} ${x.h}px`).join(', ')}`);
        const fb = m.footBtns;
        if (m.dialog && fb.length >= 2 && !/^(Cancelar|Fechar)$/.test(fb[0].t)) issues.push(`rodapé começa por "${fb[0].t}" (devia ser Cancelar/Fechar)`);
        const ws = m.widths.map((x) => x.w);
        notes.push(`${m.title || f.label}: ${ws.length} campos${ws.length ? `, ${Math.min(...ws)}–${Math.max(...ws)}px` : ''}${m.outside ? ` · ${m.outside} fora da grelha` : ''}`);
      }
      const file = `${vp.name}-${String(i + 1).padStart(2, '0')}-${f.module}.png`;
      await page.shoot(file).catch(() => {});
      await closeForm();
      const r = { screen: `${vp.name} ${f.module} › ${f.label}`, file, notes, ...collector.current };
      report.push(r);
      const bad = r.issues.length + r.http.length + r.console.length;
      console.log(`${bad ? '✗' : '✓'} ${r.screen}  ${notes.join(' ')}`);
      for (const p of [...r.issues, ...r.http, ...r.console]) console.log(`    ✗ ${p}`);
    }
  }
} catch (e) {
  console.error(`\nAgente interrompido: ${e.message}`);
  report.push({ screen: 'agente', file: null, issues: [e.message], console: [], http: [] });
} finally {
  page?.close();
}

const { total, bad, gallery } = writeGallery(OUT, `Formulários — ${stamp}`, report);
console.log(`\n${total} formulários verificados, ${bad} com problemas.\nGaleria: ${gallery}`);
process.exit(bad ? 1 : 0);
