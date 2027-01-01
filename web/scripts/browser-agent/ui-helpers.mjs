/** Ajudas que correm dentro da página (procurar campos e botões, esperar avisos), partilhadas pelos agentes. */
export const HELPERS = String.raw`
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const vis = (el) => !!el && el.getClientRects().length > 0 && getComputedStyle(el).visibility !== 'hidden';
const norm = (s) => (s || '').replace(/\s+/g, ' ').trim();
/** Avisos à vista e os que já apareceram e desapareceram nesta página (window.__toasts, ver TOAST_SPY). */
const toasts = () => [...new Set([...(window.__toasts || []), ...[...document.querySelectorAll('[role=status], .app-toaster [role=alert]')].map((t) => norm((t.querySelector('[data-toast-message]') || t).textContent))].filter(Boolean))];
/** Diálogo aberto mais acima; senão a página. */
const scope = () => { const d = [...document.querySelectorAll('[role=dialog]')].filter(vis); return d[d.length - 1] || document.querySelector('main') || document; };
async function until(fn, what, ms = 8000) {
  const t = Date.now();
  while (Date.now() - t < ms) { const v = await fn(); if (v) return v; await wait(150); }
  throw new Error('não encontrado: ' + what + (toasts().length ? ' — avisos: ' + toasts().join(' | ') : ''));
}
const enabled = (b) => vis(b) && !b.disabled;
function button(text, root = scope()) {
  const all = [...root.querySelectorAll('button'), ...document.querySelectorAll('[role=menu] [role=menuitem]')].filter(enabled);
  return all.find((b) => norm(b.textContent) === text) || all.find((b) => norm(b.textContent).startsWith(text) || b.getAttribute('aria-label') === text || b.title === text);
}
/** Clica num botão pelo texto; se não estiver à vista, procura-o no menu "Acções". */
async function click(text) {
  let b = await until(() => button(text), 'botão "' + text + '"', 2500).catch(() => null);
  if (!b) {
    const menu = [...scope().querySelectorAll('button[aria-haspopup=menu]')].find((x) => enabled(x) && /^Acç/.test(norm(x.textContent)));
    if (menu) { menu.click(); await wait(400); }
    b = await until(() => button(text), 'botão "' + text + '"', 5000);
  }
  b.click(); await wait(350);
}
function field(label) {
  const ls = [...scope().querySelectorAll('label')].filter(vis);
  const l = ls.find((x) => norm(x.textContent).replace(/\*$/, '').trim() === label) || ls.find((x) => norm(x.textContent).startsWith(label));
  return l && document.getElementById(l.htmlFor);
}
/** Muda o valor como o React espera (setter nativo + eventos). */
function setValue(el, v) {
  const proto = el.tagName === 'SELECT' ? HTMLSelectElement.prototype : el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
  Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, v);
  el.dispatchEvent(new Event('input', { bubbles: true })); el.dispatchEvent(new Event('change', { bubbles: true }));
}
async function fill(label, v) { const el = await until(() => field(label), 'campo "' + label + '"'); setValue(el, String(v)); await wait(80); }
function pick(sel, match) {
  const opts = [...sel.options].filter((o) => o.value);
  const o = match == null ? opts[0] : opts.find((x) => x.text.includes(match));
  if (!o) throw new Error('opção "' + match + '" não existe (há: ' + opts.slice(0, 6).map((x) => x.text).join(', ') + ')');
  setValue(sel, o.value); return o.text;
}
/** Escolhe numa lista pela etiqueta; espera que a opção pedida carregue (as listas vêm da API). */
async function choose(label, match) {
  const el = await until(() => { const f = field(label); return f && (match == null ? f.options.length > 1 : [...f.options].some((o) => o.text.includes(match))) && f; }, 'opção "' + (match ?? 'qualquer') + '" em "' + label + '"', 10000);
  const t = pick(el, match); await wait(150); return t;
}
/** Espera um aviso (toast) que satisfaça a expressão; falha com os avisos que apareceram. */
async function toast(re, ms = 15000) { return until(() => toasts().find((t) => re.test(t)), 'aviso ' + re, ms); }
/** Linha (tabela ou cartão) com o texto, dentro da página. */
async function row(text) {
  return until(() => [...document.querySelectorAll('main tbody tr, main li')].filter(vis).find((r) => r.textContent.includes(text)), 'linha com "' + text + '"', 10000);
}
/** Acção de uma linha: selecciona a linha e escolhe no menu "Acções" da tabela (ou botão que tenha ficado na linha). */
async function rowAction(text, action) {
  const r = await row(text);
  const direct = [...r.querySelectorAll('button')].filter(enabled).find((b) => norm(b.textContent) === action);
  if (direct) { direct.click(); await wait(400); return; }
  if (r.getAttribute('aria-selected') !== 'true') { r.click(); await wait(300); }
  const card = r.closest('.card') || document.querySelector('main');
  // The selected row's main action is promoted to the toolbar (next to "Nova …"), the rest go to "Acções".
  const bar = [...card.querySelectorAll('button')].filter(enabled).find((b) => !r.contains(b) && norm(b.textContent) === action);
  if (bar) { bar.click(); await wait(400); return; }
  const menu = await until(() => [...card.querySelectorAll('button[aria-haspopup=menu]')].find((b) => enabled(b) && /^Acç/.test(norm(b.textContent)))
    || [...document.querySelectorAll('main button[aria-haspopup=menu]')].find((b) => enabled(b) && /^Acç/.test(norm(b.textContent))), 'menu Acções da linha "' + text + '"');
  menu.click(); await wait(400);
  (await until(() => [...document.querySelectorAll('[role=menu] [role=menuitem]')].filter(enabled).find((b) => norm(b.textContent) === action), 'acção "' + action + '"')).click();
  await wait(400);
}
async function search(text) { const el = await until(() => [...document.querySelectorAll('main .search-field input')].find(vis), 'pesquisa'); setValue(el, text); await wait(500); }
`;

/** Guarda cada aviso (toast) que aparece, para não se perder um erro que some antes da verificação. */
export const TOAST_SPY = `window.__toasts = [];
new MutationObserver(() => {
  for (const t of document.querySelectorAll('[role=status], .app-toaster [role=alert]')) {
    // Só a mensagem do aviso (sem o título "Concluído"/"Atenção"…).
    const x = ((t.querySelector('[data-toast-message]') || t).textContent || '').replace(/\\s+/g, ' ').trim();
    if (x && !window.__toasts.includes(x)) window.__toasts.push(x);
  }
}).observe(document, { childList: true, subtree: true, characterData: true });`;

/* ───────── execução ───────── */
