/**
 * Browser sem janela controlado por CDP (Chrome DevTools Protocol) — partilhado pelos agentes
 * `run.mjs` (revisão de ecrãs) e `flows.mjs` (testes de operações).
 *
 * Só arranca o browser, fala CDP, faz login e tira capturas: o que se verifica fica em cada agente.
 */
import { spawn } from 'node:child_process';
import { existsSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

export const ROOT = new URL('../../', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1');
export const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const BROWSERS = [process.env.AGENT_BROWSER, 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  '/usr/bin/google-chrome', '/usr/bin/chromium', '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'].filter(Boolean);

/**
 * Arranca o browser e devolve a sessão CDP.
 * `onEvent(m)` recebe todos os eventos CDP (rede, consola, excepções).
 */
export async function launch({ outDir, onEvent = () => {} }) {
  const browserPath = BROWSERS.find((p) => existsSync(p));
  if (!browserPath) throw new Error('Nenhum Chrome/Edge encontrado (definir AGENT_BROWSER).');
  const port = 9400 + Math.floor(Math.random() * 400);
  const proc = spawn(browserPath, ['--headless=new', `--remote-debugging-port=${port}`, `--user-data-dir=${join(outDir, '.profile')}`, '--no-first-run', '--disable-gpu',
    '--disable-extensions', '--disable-component-extensions-with-background-pages', '--hide-scrollbars', 'about:blank'], { stdio: 'ignore' });

  let ws; let seq = 0; const pending = new Map();
  const inflight = new Set();
  const send = (method, params = {}) => new Promise((res, rej) => { const id = ++seq; pending.set(id, { res, rej }); ws.send(JSON.stringify({ id, method, params })); });
  const evaluate = async (expression) => {
    const r = await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
    if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description ?? r.exceptionDetails.text);
    return r.result.value;
  };

  try {
    let target;
    for (let k = 0; k < 60 && !target; k++) { await sleep(250); try { target = (await (await fetch(`http://127.0.0.1:${port}/json`)).json()).find((t) => t.type === 'page'); } catch { /* a arrancar */ } }
    if (!target) throw new Error('o browser não arrancou');
    ws = new WebSocket(target.webSocketDebuggerUrl);
    await new Promise((r) => ws.addEventListener('open', r));
    ws.addEventListener('message', (e) => {
      const m = JSON.parse(e.data);
      if (m.id && pending.has(m.id)) { const p = pending.get(m.id); pending.delete(m.id); m.error ? p.rej(new Error(m.error.message)) : p.res(m.result); return; }
      if (!m.method) return;
      if (m.method === 'Network.requestWillBeSent' && m.params.request.url.includes('/api/')) inflight.add(m.params.requestId);
      if (m.method === 'Network.loadingFailed' || m.method === 'Network.loadingFinished') inflight.delete(m.params.requestId);
      onEvent(m);
    });
    await send('Page.enable'); await send('Runtime.enable'); await send('Network.enable');
  } catch (e) { proc.kill(); throw e; }

  let viewport = { width: 1366, height: 900 };
  const setViewport = async (vp, height = vp.height) => {
    viewport = vp;
    await send('Emulation.setDeviceMetricsOverride', { width: vp.width, height, deviceScaleFactor: 1, mobile: vp.width < 700 });
  };

  /** Espera a rede acalmar (sem pedidos /api pendentes) e os spinners desaparecerem. */
  const settle = async (max = 8000) => {
    const t0 = Date.now(); let quiet = 0; await sleep(400);
    while (Date.now() - t0 < max) {
      // Also busy while the page is still blank: on a cold dev server the module's chunk takes seconds to compile.
      const busy = await evaluate(`!!document.querySelector('.animate-spin, .animate-pulse') || (document.querySelector('main') && !document.querySelector('main').innerText.trim())`).catch(() => false);
      // Exige 3 leituras calmas seguidas: as páginas lazy só pedem dados depois de o chunk carregar.
      quiet = !busy && inflight.size === 0 ? quiet + 1 : 0;
      if (quiet >= 3) return;
      await sleep(250);
    }
  };

  /** Captura de página inteira (até 3000 px) para `file` dentro de `outDir`. */
  const shoot = async (file) => {
    const h = await evaluate(`Math.min(3000, Math.max(innerHeight, ...[...document.querySelectorAll('main')].map((m) => m.scrollHeight + 120)))`);
    const vp = viewport;
    await setViewport(vp, h);
    await sleep(300);
    const { data } = await send('Page.captureScreenshot', { format: 'png' });
    writeFileSync(join(outDir, file), Buffer.from(data, 'base64'));
    await setViewport(vp);
  };

  const navigate = async (url) => { await send('Page.navigate', { url }); await settle(); };
  const close = () => { try { ws?.close(); } catch { /* */ } proc.kill(); };
  return { send, evaluate, settle, shoot, navigate, setViewport, close };
}

/**
 * Login real pela API (o mesmo pedido do ecrã de entrada) e sessão guardada como a aplicação a guarda.
 * Devolve `{ ok, label }`.
 */
export async function login(page, { base, user, password, theme = 'light' }) {
  await page.send('Page.navigate', { url: `${base}/login` }); await sleep(2500);
  const label = await page.evaluate(`(async () => {
    const res = await fetch('/api/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username: ${JSON.stringify(user)}, password: ${JSON.stringify(password)}, totpCode: null, channel: null }) });
    const r = await res.json().catch(() => ({}));
    if (!r.token) return 'falhou (' + res.status + ')';
    // Sem a troca de senha do primeiro login o servidor recusa tudo (403): quem chama faz a troca pelo ecrã de login.
    if (r.passwordChangeRequired) return 'troca de senha obrigatória';
    const companies = r.companies ?? [];
    // Empresa fixa entre execuções (a ordem da lista do login muda): AGENT_COMPANY_ID ou a de menor id.
    const wanted = ${JSON.stringify(process.env.AGENT_COMPANY_ID ?? '')};
    const company = companies.find((c) => String(c.id) === wanted) ?? [...companies].sort((a, b) => a.id - b.id)[0];
    sessionStorage.setItem('multicore-web-session', JSON.stringify({ state: { token: r.token, expiresAt: r.expiresAt ?? null, username: r.username, displayName: r.displayName ?? r.username, superAdmin: !!r.superAdmin, companies, activeCompanyId: company?.id ?? null }, version: 0 }));
    return 'ok — ' + (r.displayName ?? r.username) + ' · ' + (company?.name ?? 'sem empresa');
  })()`);
  await setTheme(page, theme);
  return { ok: label.startsWith('ok'), label, passwordChange: label === 'troca de senha obrigatória' };
}

export const setTheme = (page, theme) =>
  page.evaluate(`localStorage.setItem('multicore-web-ui', JSON.stringify({ state: { theme: '${theme}', density: 'standard' }, version: 0 }))`);

/** Opções `--nome` e `--nome=valor` da linha de comandos. */
export function cli(argv = process.argv.slice(2)) {
  return {
    flag: (n) => argv.includes(`--${n}`),
    opt: (n) => argv.find((a) => a.startsWith(`--${n}=`))?.split('=')[1],
  };
}

export const stampNow = () => new Date().toISOString().slice(0, 16).replace(/[:T]/g, '-');

/**
 * Relatório comum dos agentes: `report.json` + galeria `index.html`.
 * Cada entrada: `{ screen, file, issues[], console[], http[] }`.
 */
export function writeGallery(outDir, title, report) {
  const problems = (r) => [...r.issues, ...r.http, ...r.console];
  const bad = report.filter((r) => problems(r).length);
  writeFileSync(join(outDir, 'report.json'), JSON.stringify(report, null, 2));
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
  writeFileSync(join(outDir, 'index.html'), `<!doctype html><meta charset="utf-8"><title>${esc(title)}</title>
<style>body{font:14px system-ui;margin:24px;background:#f5f7fb}h1{font-size:18px}.g{display:grid;grid-template-columns:repeat(auto-fill,minmax(340px,1fr));gap:16px}
.c{background:#fff;border:1px solid #e2e8f0;border-radius:10px;overflow:hidden}.c.bad{border-color:#ef4444}.c img{width:100%;display:block;border-bottom:1px solid #e2e8f0;max-height:260px;object-fit:cover;object-position:top}
.c div{padding:8px 10px}.c b{display:block;margin-bottom:4px}.c li{color:#b91c1c;font-size:12px}.c p{margin:4px 0 0;color:#475569;font-size:12px}</style>
<h1>${esc(title)} — ${report.length} ecrãs, ${bad.length} com problemas</h1><div class="g">${report.map((r) => `<div class="c${problems(r).length ? ' bad' : ''}">${r.file ? `<a href="${esc(r.file)}" target="_blank"><img loading="lazy" src="${esc(r.file)}"></a>` : ''}<div><b>${esc(r.screen)}</b>${(r.notes ?? []).map((n) => `<p>${esc(n)}</p>`).join('')}<ul>${problems(r).map((x) => `<li>${esc(x)}</li>`).join('')}</ul></div></div>`).join('')}</div>`);
  return { total: report.length, bad: bad.length, gallery: join(outDir, 'index.html') };
}

/**
 * Recolha de problemas por ecrã: erros da consola/excepções da página e respostas /api ≥ 400.
 * `collector.current` é o ecrã em análise (ou null); `collector.onEvent` vai para `launch`.
 */
export function problemCollector() {
  const c = { current: null };
  c.onEvent = (m) => {
    if (!c.current) return;
    if (m.method === 'Network.responseReceived') {
      const { url, status } = m.params.response;
      if (url.includes('/api/') && status >= 400) c.current.http.push(`${status} ${url.replace(/^https?:\/\/[^/]+/, '')}`);
    }
    if (m.method === 'Runtime.consoleAPICalled' && m.params.type === 'error') c.current.console.push(m.params.args.map((a) => a.value ?? a.description ?? '').join(' ').slice(0, 300));
    // Erros de extensões do próprio browser (ex.: share-modal do Edge) não são da aplicação.
    if (m.method === 'Runtime.exceptionThrown') {
      const d = m.params.exceptionDetails;
      if (!/chrome-extension:\/\//.test(d.exception?.description ?? d.url ?? '')) c.current.console.push((d.exception?.description ?? d.text).split('\n').slice(0, 3).join(' ⏎ '));
    }
  };
  c.begin = () => (c.current = { issues: [], console: [], http: [] });
  return c;
}
