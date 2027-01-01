/**
 * Agente de operações do manager-web — faz, como um utilizador, as operações principais de ponta a ponta
 * (preenche formulários, clica nos botões, lê os avisos) contra o backend real.
 *
 *   npm run agent:flows                       # todas as operações, desktop 1366 px
 *   npm run agent:flows -- --only=cliente,fatura
 *   npm run agent:flows -- --mobile           # as mesmas operações a 390 px
 *
 * ATENÇÃO: grava dados reais na base de dados ligada (clientes, produtos, faturas, recibos, aprovações).
 * Usar só em ambientes de desenvolvimento/teste. Os registos criados levam o prefixo "Agente Teste".
 *
 * Cada operação: passos com captura de ecrã, pedidos de escrita à API (método, URL, estado), erros da
 * consola e respostas ≥ 400. Resultado em `screenshots/<data>-operacoes/`. Sai com 1 se alguma falhar.
 */
import { mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { cli, launch, login, problemCollector, ROOT, sleep, stampNow, writeGallery } from './browser.mjs';
import { HELPERS, TOAST_SPY } from './ui-helpers.mjs';

const { flag, opt } = cli();
const BASE = opt('base') ?? process.env.AGENT_BASE ?? 'http://localhost:5173/app';
const VIEWPORT = flag('mobile') ? { name: 'mobile', width: 390, height: 844 } : { name: 'desktop', width: 1366, height: 900 };
const stamp = stampNow();
const OUT = join(ROOT, 'screenshots', `${stamp}-operacoes`);
mkdirSync(OUT, { recursive: true });

/* ───────── utilitários dentro da página (procuram como um utilizador: pelo texto e pela etiqueta) ───────── */
const collector = problemCollector();
const writes = []; // pedidos de escrita à API do passo actual
function trackWrites(m) {
  if (m.method === 'Network.requestWillBeSent' && m.params.request.url.includes('/api/') && m.params.request.method !== 'GET' && !m.params.request.url.includes('/auth/')) {
    writes.push({ id: m.params.requestId, method: m.params.request.method, url: m.params.request.url.replace(/^https?:\/\/[^/]+/, ''), status: null });
  }
  if (m.method === 'Network.responseReceived') {
    const w = writes.find((x) => x.id === m.params.requestId); if (w) w.status = m.params.response.status;
    const { url, status, mimeType } = m.params.response;
    if (mimeType === 'application/pdf') pdfs.push(`${status} ${url.replace(/^https?:\/\/[^/]+/, '')}`);
  }
}
const pdfs = []; // PDFs recebidos (impressões)

let page;
const report = [];
const ctx = {}; // dados partilhados entre operações (cliente criado, faturas emitidas…)
const ui = (code) => page.evaluate(`(async () => { ${HELPERS}\n${code} })()`);
const go = async (path) => { await page.send('Page.navigate', { url: `${BASE}${path}` }); await sleep(600); await page.settle(); };

/** Corpo JSON da última resposta de escrita cujo URL satisfaz `re`. */
async function responseOf(re) {
  const w = [...writes].reverse().find((x) => re.test(x.url) && x.status && x.status < 400);
  if (!w) return null;
  try { const { body } = await page.send('Network.getResponseBody', { requestId: w.id }); return JSON.parse(body); } catch { return null; }
}

let seq = 0;
async function flow(id, title, fn) {
  if (opt('only') && !opt('only').split(',').includes(id)) return;
  collector.begin(); writes.length = 0; pdfs.length = 0;
  const notes = [];
  const t0 = Date.now();
  try { await fn((n) => notes.push(n)); } catch (e) { collector.current.issues.push(e.message.split('\n')[0]); }
  // Mensagem do servidor de cada escrita recusada (o que o utilizador devia ler no aviso).
  for (const w of writes.filter((x) => x.status >= 400)) {
    try { const { body } = await page.send('Network.getResponseBody', { requestId: w.id }); const j = JSON.parse(body); notes.push(`resposta ${w.status}: ${j.message ?? j.error ?? body.slice(0, 160)}`); } catch { /* sem corpo */ }
  }
  const seen = await page.evaluate('window.__toasts || []').catch(() => []);
  if (seen.length) notes.push(`avisos mostrados: ${seen.join(' | ')}`);
  await page.settle(3000).catch(() => {});
  const file = `${String(++seq).padStart(2, '0')}-${id}.png`;
  await page.shoot(file).catch(() => {});
  const api = writes.map((w) => `${w.method} ${w.url} → ${w.status ?? 'sem resposta'}`);
  const r = { screen: `${title}`, file, notes: [...notes, ...api, `${((Date.now() - t0) / 1000).toFixed(1)} s`], ...collector.current };
  report.push(r);
  const bad = r.issues.length + r.console.length + r.http.length;
  console.log(`${bad ? '✗' : '✓'} ${title}`);
  for (const n of r.notes) console.log(`    · ${n}`);
  for (const p of [...r.issues, ...r.http, ...r.console]) console.log(`    ✗ ${p}`);
}

/** NUIT válido (9 dígitos, controlo módulo 11 — as mesmas regras do formulário). */
function nuit() {
  const d = Array.from({ length: 8 }, (_, i) => (i === 0 ? 1 + Math.floor(Math.random() * 8) : Math.floor(Math.random() * 10)));
  const s = d.reduce((a, x, i) => a + x * (9 - i), 0) % 11;
  return d.join('') + (s < 2 ? 0 : 11 - s);
}

/** GET à API com a sessão do browser; `{company}` no caminho passa a ser a empresa activa. */
async function apiGet(path) {
  return ui(`const st = JSON.parse(sessionStorage.getItem('multicore-web-session')).state;
    const r = await fetch(${JSON.stringify(path)}.replace('{company}', st.activeCompanyId), { headers: { Authorization: 'Bearer ' + st.token, 'X-Company-Id': String(st.activeCompanyId) } });
    return r.ok ? r.json() : null;`);
}

/** Acrescenta uma linha de artigo no editor de linhas (faturas, cotações). */
async function addLine({ product, qty, discount }) {
  await ui(`
    await click('Adicionar linha');
    const sel = await until(() => [...document.querySelectorAll('main select')].filter(vis).reverse().find((s) => [...s.options].some((o) => o.text.startsWith('Seleccionar produto'))), 'linha de produto');
    pick(sel, ${JSON.stringify(product)}); await wait(200);
    const nums = [...sel.closest('tr').querySelectorAll('input[type=number]')];
    setValue(nums[0], ${JSON.stringify(String(qty))});
    ${discount ? `setValue(nums[1], ${JSON.stringify(String(discount))});` : ''}
    await wait(200);`);
}

/** Selecciona uma linha da tabela e carrega num botão da barra de selecção (ou do menu Acções). */
async function onRow(text, action) { await ui(`const r = await row(${JSON.stringify(text)}); if (r.getAttribute('aria-selected') !== 'true') r.click(); await wait(300); await click(${JSON.stringify(action)});`); }

/** Conta de caixa (11…) a debitar e de proveitos (7…) a creditar: as primeiras contas de movimento do plano. */
async function accountPair() {
  const codes = ((await apiGet('/api/accounting/accounts')) ?? []).map((a) => String(a.code));
  const leaf = (re) => codes.filter((c) => re.test(c) && !codes.some((x) => x !== c && x.startsWith(c))).sort()[0];
  const debit = leaf(/^11/), credit = leaf(/^7/);
  if (!debit || !credit) throw new Error('o plano de contas não tem contas de caixa (11…) e de proveitos (7…)');
  return { debit, credit };
}

/** Recusa que o teste provoca de propósito (regra de negócio): deixa de contar como problema; falha se não houve. */
function expectRefusal(re) {
  const i = collector.current.http.findIndex((x) => re.test(x));
  if (i < 0) throw new Error(`o servidor devia ter recusado o pedido ${re}`);
  collector.current.http.splice(i, 1);
}

/** Emite uma cotação (1 linha) no editor "Nova Cotação". Devolve a cotação criada. */
async function issueQuotation({ client, product, qty }, note) {
  await go('/comercial?tab=cotacoes');
  await ui(`await click('Nova Cotação'); await until(() => button('Guardar Cotação'), 'editor da cotação');`);
  await ui(`await choose('Cliente', ${JSON.stringify(client)}); await choose('Armazém');`);
  await addLine({ product, qty });
  await ui(`await click('Guardar Cotação');`);
  note(await ui(`return await toast(/Cotação .+ guardada/);`));
  const quo = await responseOf(/quotation/i);
  if (!quo?.quotationNumber) throw new Error('a resposta da API não trouxe o número da cotação');
  return quo;
}

/** Preenche e emite uma fatura no editor "Nova Fatura" (1 linha). Devolve a fatura criada. */
async function issueInvoice({ client, product, qty, discount }) {
  await go('/comercial?tab=faturacao');
  await ui(`await click('Nova Fatura'); await until(() => button('Emitir Fatura'), 'editor da fatura');`);
  await ui(`await choose('Cliente', ${JSON.stringify(client)});`);
  await ui(`await choose('Armazém de Expedição');`);
  await addLine({ product, qty, discount });
  await ui(`await click('Emitir Fatura');`);
  // Issued at once, or waiting for an approver (discount above 10%, seller above the limit): no number then.
  const msg = await ui(`return await toast(/^Fatura.* emitida|aguarda (a )?aprovação/);`);
  const inv = await responseOf(/invoice/i);
  return { msg, inv };
}

try {
  page = await launch({ outDir: OUT, onEvent: (m) => { collector.onEvent(m); trackWrites(m); } });
  await page.setViewport(VIEWPORT);
  await page.send('Page.addScriptToEvaluateOnNewDocument', { source: TOAST_SPY });
  const session = await login(page, { base: BASE, user: process.env.AGENT_USER ?? 'admin', password: process.env.AGENT_PASSWORD ?? 'admin' });
  console.log(`Login: ${session.label} · ${VIEWPORT.name} ${VIEWPORT.width}px\n`);
  if (!session.ok) throw new Error('login falhou');
  const tag = stamp.slice(5).replace(/-/g, '');

  await flow('cliente', 'Clientes › Novo Cliente', async (note) => {
    ctx.client = `Agente Teste ${tag}`;
    await go('/clientes');
    await ui(`await click('Novo Cliente');`);
    await ui(`await fill('Nome', ${JSON.stringify(ctx.client)}); await fill('NUIT / NIF', '${nuit()}'); await fill('Email', 'agente.teste@example.com'); await fill('Endereço', 'Av. de Teste 1, Maputo');`);
    await ui(`await click('Guardar');`);
    note(await ui(`return await toast(/Cliente .+ criado/);`));
    await ui(`await search(${JSON.stringify(ctx.client)}); await row(${JSON.stringify(ctx.client)});`);
    note('aparece na lista de clientes');
  });

  await flow('produto', 'Stock › Registar Produto', async (note) => {
    const sku = ctx.sku = `AGT-${tag}`;
    await go('/stock');
    await ui(`await click('Registar Produto'); await until(() => document.querySelector('[role=dialog]'), 'formulário do produto');`);
    await ui(`
      await fill('SKU / Código (único)', '${sku}');
      await fill('Nome do Produto', '${ctx.product = `Agente Teste Produto ${tag}`}');
      await choose('Taxa de IVA');
      await fill('Preço de Venda sem IVA (MT, por caixa)', '125,50');
      await fill('Preço de Compra (MT)', '90');
      await fill('Embalagens por Caixa', '1');
      await fill('Unidades por Embalagem', '1');`);
    await ui(`await click('Registar Produto');`);
    note(await ui(`return await toast(/Produto .+ registado/);`));
    // Sem stock ainda não aparece nos níveis: confirma-se onde o utilizador o vai usar — a lista de artigos da fatura.
    await go('/comercial?tab=faturacao');
    await ui(`await click('Nova Fatura'); await click('Adicionar linha');
      await until(() => [...document.querySelectorAll('main select')].some((s) => [...s.options].some((o) => o.text.includes('Agente Teste Produto ${tag}'))), 'produto na lista de artigos da fatura');`);
    note('disponível na lista de artigos da Nova Fatura');
  });

  await flow('fatura', 'Vendas › Nova Fatura', async (note) => {
    const { msg, inv } = await issueInvoice({ client: ctx.client ?? 'Tech Solutions', product: 'Arroz Agulha', qty: 1 });
    note(msg);
    ctx.invoice = inv;
    if (!inv?.invoiceNumber) throw new Error('a resposta da API não trouxe o número da fatura');
    await go('/comercial?tab=faturacao');
    await ui(`await row(${JSON.stringify(inv.invoiceNumber)});`);
    note(`${inv.invoiceNumber} aparece na lista (${inv.status})`);
  });

  await flow('recibo', 'Vendas › Liquidar fatura (Recibo)', async (note) => {
    const number = ctx.invoice?.invoiceNumber;
    if (!number) throw new Error('sem fatura do passo anterior');
    await go('/comercial?tab=faturacao');
    await ui(`(await row(${JSON.stringify(number)})).click(); await wait(300);`);
    await ui(`await click('Liquidar (RC)'); await until(() => button('Receber'), 'diálogo de recebimento');`);
    await ui(`await click('Receber');`);
    note(await ui(`return await toast(/Recibo emitido|liquidada/);`));
    await go('/comercial?tab=faturacao');
    const status = await ui(`const r = await row(${JSON.stringify(number)}); return norm(r.textContent);`);
    if (!/Pago/.test(status)) throw new Error(`a fatura ${number} não ficou "Pago" (${status.slice(0, 120)})`);
    note(`${number} ficou "Pago"`);
  });

  await flow('pdf', 'Vendas › Imprimir fatura em PDF', async (note) => {
    const number = ctx.invoice?.invoiceNumber;
    if (!number) throw new Error('sem fatura do passo anterior');
    await go('/comercial?tab=faturacao');
    await ui(`(await row(${JSON.stringify(number)})).click(); await wait(300);
      await click('Imprimir PDF'); await click('Folha A4 Oficial (4 Vias)');`);
    for (let k = 0; k < 40 && !pdfs.length; k++) await sleep(250);
    if (!pdfs.length) throw new Error('nenhum PDF recebido do servidor');
    note(`PDF recebido: ${pdfs[0]}`);
  });

  await flow('devolucao', 'Vendas › Devolução de venda (nota de crédito)', async (note) => {
    const number = ctx.invoice?.invoiceNumber;
    if (!number) throw new Error('sem fatura do passo anterior');
    await go('/comercial?tab=faturacao');
    await ui(`(await row(${JSON.stringify(number)})).click(); await wait(300);
      await click('Devolução');
      const q = await until(() => [...document.querySelectorAll('[role=dialog] input[type=number]')].find(enabled), 'quantidade a devolver');
      setValue(q, '1'); await wait(200);
      await click('Processar Devolução');`);
    note(await ui(`return await toast(/crédito|devolu/i);`));
  });

  await flow('aprovacao', 'Aprovações › Fatura com desconto acima de 10%', async (note) => {
    const { msg, inv } = await issueInvoice({ client: ctx.client ?? 'Tech Solutions', product: 'Arroz Agulha', qty: 1, discount: 15 });
    note(msg);
    if (!inv?.id) throw new Error('a resposta da API não trouxe a fatura');
    await go('/approvals');
    const r = `Fatura #${inv.id}`;
    await ui(`await search(${JSON.stringify(r)}); await rowAction(${JSON.stringify(r)}, 'Decidir');`);
    await ui(`await click('Aprovar Documento'); await click('Aprovar Agora');`);
    note(await ui(`return await toast(/aprovação aceite/);`));
    // O número só é atribuído na aprovação: lê-se a fatura pela API e procura-se na lista.
    const after = ((await apiGet('/api/comercial/invoices?companyId={company}')) ?? []).find((i) => i.id === inv.id);
    if (!after?.invoiceNumber) throw new Error('a fatura aprovada não tem número');
    await go('/comercial?tab=faturacao');
    const status = await ui(`const x = await row(${JSON.stringify(after.invoiceNumber)}); return norm(x.textContent);`);
    if (/Aprovação de desconto/.test(status)) throw new Error(`${after.invoiceNumber} continua a aguardar aprovação`);
    note(`${after.invoiceNumber} aparece na lista como aprovada (${after.status})`);
  });

  await flow('compra', 'Compras › Encomenda a fornecedor e recepção em stock', async (note) => {
    const product = ctx.product ?? 'Arroz Agulha';
    await go('/compras?tab=encomendas');
    await ui(`await click('Nova Encomenda'); await until(() => button('Emitir Encomenda'), 'editor da encomenda');`);
    await ui(`
      await choose('Fornecedor'); await choose('Armazém de destino');
      const sel = await until(() => { const s = document.querySelector('[role=dialog] select[aria-label="Produto"]'); return s && s.options.length > 1 && s; }, 'lista de produtos');
      pick(sel, ${JSON.stringify(product)}); await wait(250);
      await fill('Qtd', '10'); await fill('Preço unit. (compra)', '90');
      await click('Adicionar'); await click('Emitir Encomenda');`);
    note(await ui(`return await toast(/Encomenda .+ criada/);`));
    const order = await responseOf(/purchase|compra/i);
    if (!order?.orderNumber) throw new Error('a resposta da API não trouxe o número da encomenda');
    await ui(`await rowAction(${JSON.stringify(order.orderNumber)}, 'Receber'); await click('Receber encomenda');`);
    note(await ui(`return await toast(/Encomenda recebida/);`));
    await go('/stock');
    const line = await ui(`await search(${JSON.stringify(product)}); const r = await row(${JSON.stringify(product)}); return norm(r.textContent);`);
    note(`stock: ${line.slice(0, 110)}`);
  });

  await flow('cotacao', 'Vendas › Cotação → Encomenda → Fatura', async (note) => {
    const quo = await issueQuotation({ client: ctx.client ?? 'Tech Solutions', product: 'Arroz Agulha', qty: 2 }, note);
    await go('/comercial?tab=cotacoes');
    await onRow(quo.quotationNumber, 'Aceite pelo cliente');
    note(await ui(`return await toast(/aceite/);`));
    await onRow(quo.quotationNumber, 'Converter em Encomenda');
    await ui(`await click('Converter em Encomenda');`);
    note(await ui(`return await toast(/convertida na encomenda/);`));
    const order = await responseOf(/convert/i);
    if (!order?.id) throw new Error('a resposta da API não trouxe a encomenda');
    // Leva a encomenda até à fatura pelos passos que o estado pedir (aprovação, separação, faturação).
    await go('/comercial?tab=pedidos');
    for (let step = 0; step < 4; step++) {
      const o = await apiGet(`/api/comercial/orders/${order.id}`);
      if (['BILLED', 'INVOICED'].includes(o?.status)) break;
      await ui(`await search(${JSON.stringify(order.orderNumber)});`);
      if (o.status === 'PENDING_APPROVAL') {
        await onRow(order.orderNumber, 'Faturar Encomenda');
        await ui(`await fill('Justificação da aprovação', 'Agente Teste'); await click('Aprovar Encomenda');`);
        note(await ui(`return await toast(/aprovada e libertada/);`));
      } else if (['PENDING', 'AWAITING_SEPARATION', 'IN_SEPARATION'].includes(o.status) && o.kind !== 'FORMAL_ORDER') {
        await onRow(order.orderNumber, 'Marcar como separado');
        await ui(`await click('Concluir separação');`);
        note(await ui(`return await toast(/separação .+ concluída/);`));
      } else {
        await onRow(order.orderNumber, 'Faturar Encomenda');
        await ui(`await click('Faturar');`);
        note(await ui(`return await toast(/faturada · fatura/);`));
        await ui(`if (await until(() => button('Emitir Guia'), 'oferta de guia', 3000).catch(() => null)) await click('Cancelar');`);
      }
      await page.settle();
    }
    const done = await apiGet(`/api/comercial/orders/${order.id}`);
    if (!['BILLED', 'INVOICED'].includes(done?.status)) throw new Error(`a encomenda ${order.orderNumber} ficou em ${done?.status}`);
    note(`${order.orderNumber} faturada (${done.status})`);
  });

  await flow('transferencia', 'Stock › Transferência entre armazéns (guia até à recepção)', async (note) => {
    const product = ctx.product ?? 'Arroz Agulha';
    await go('/stock?tab=transferencias');
    await ui(`await click('Nova Transferência'); await until(() => button('Guardar Rascunho'), 'editor da transferência');`);
    await ui(`
      const o = await until(() => { const f = field('Armazém de Origem'); return f && f.options.length > 2 && f; }, 'dois armazéns');
      const ws = [...o.options].filter((x) => x.value);
      setValue(o, ws[0].value); await wait(150); setValue(field('Armazém de Destino'), ws[1].value); await wait(150);
      await fill('Motorista', 'Agente Teste'); await fill('Matrícula', 'AGT-001-MC');
      const sel = await until(() => { const s = document.querySelector('[role=dialog] select[aria-label="Produto"]'); return s && s.options.length > 1 && s; }, 'lista de produtos');
      pick(sel, ${JSON.stringify(product)}); await wait(250);
      await fill('Qtd (un)', '2'); await click('Adicionar'); await click('Guardar Rascunho');`);
    note(await ui(`return await toast(/Rascunho .+ guardado/);`));
    const t = await responseOf(/transfers/i);
    if (!t?.transferNumber) throw new Error('a resposta da API não trouxe o número da guia');
    const n = JSON.stringify(t.transferNumber);
    const step = async (action, confirm, re) => {
      await ui(`await rowAction(${n}, ${JSON.stringify(action)}); ${confirm ? `await click(${JSON.stringify(confirm)});` : ''}`);
      note(await ui(`return await toast(${re});`));
      await page.settle();
    };
    await step('Submeter', 'Submeter Guia', '/submetida/');
    await step('Concluir', 'Concluir Separação', '/Separação .+ concluída/');
    await step('Aprovar', 'Aprovar Guia', '/aprovada/');
    await ui(`if (await until(() => button('Cancelar') && document.querySelector('[role=dialog]'), 'pergunta de impressão', 3000).catch(() => null)) await click('Cancelar');`);
    const now = await apiGet(`/api/inventory/transfers/${t.id}`);
    if (now?.status === 'IN_TRANSIT') await step('Receber', 'Confirmar Recepção', '/recep|recebid/i');
    const end = await apiGet(`/api/inventory/transfers/${t.id}`);
    if (!['APPROVED', 'RECEIVED', 'RECEIVED_WITH_DISCREPANCY'].includes(end?.status)) throw new Error(`a guia ${t.transferNumber} ficou em ${end?.status}`);
    note(`${t.transferNumber}: ${t.originWarehouseName} → ${t.destinationWarehouseName}, estado final ${end.status}`);
  });

  await flow('inventario', 'Stock › Inventário físico (contar e acertar)', async (note) => {
    await go('/stock?tab=inventario');
    // Só pode haver uma sessão aberta por armazém: cancela as que um teste anterior deixou abertas (nunca as de outros).
    const leftovers = ((await apiGet('/api/inventory/physical-counting')) ?? [])
      .filter((x) => ['DRAFT', 'IN_PROGRESS'].includes(x.status) && (x.description ?? '').startsWith('Agente Teste'));
    for (const x of leftovers) {
      await ui(`setValue(await until(() => field('Sessão de inventário'), 'lista de sessões'), '${x.id}'); await wait(600);
        await click('Cancelar Sessão'); await click('Cancelar Sessão');`);
      note(await ui(`return await toast(/Sessão cancelada/);`));
      await page.settle();
    }
    await ui(`await click('Nova Sessão'); await fill('Descrição', 'Agente Teste ${tag}'); await click('Abrir Sessão');`);
    note(await ui(`return await toast(/Sessão .+ aberta/);`));
    const sess = await responseOf(/physical-counting/i);
    if (!sess?.id) throw new Error('a resposta da API não trouxe a sessão');
    await page.settle();
    await ui(`await click('Iniciar Contagem');`);
    note(await ui(`return await toast(/Contagem de inventário iniciada/);`));
    await page.settle();
    // Conta um artigo com uma unidade a mais do que o esperado: gera um acerto (sobra) e só esse artigo muda.
    const full = await apiGet(`/api/inventory/physical-counting/${sess.id}`);
    const item = (full?.items ?? []).find((i) => i.productCode === ctx.sku) ?? (full?.items ?? [])[0];
    if (!item) throw new Error('a sessão não tem artigos para contar');
    const counted = Number(item.expectedQuantity ?? 0) + 1;
    await ui(`await fill('Código de Barras / SKU', ${JSON.stringify(item.productCode)}); await fill('Quantidade', '${counted}'); await click('Registar');`);
    await page.settle();
    await ui(`await click('Fechar e Acertar'); await until(() => button('Fechar e Acertar') && document.querySelector('[role=dialog]'), 'pré-visualização do fecho');
      await wait(800); await click('Fechar e Acertar');`);
    note(await ui(`return await toast(/Inventário fechado/);`));
    note(`${sess.inventoryNumber}: ${item.productName} esperado ${item.expectedQuantity}, contado ${counted}`);
    // O acerto também é um movimento: o inventário aparece na vista unificada de Movimentos.
    await go('/comercial?tab=movimentos');
    const line = await ui(`return norm((await row(${JSON.stringify(sess.inventoryNumber)})).textContent);`);
    if (!/Inventário/.test(line)) throw new Error(`${sess.inventoryNumber} aparece em Movimentos sem o tipo "Inventário": ${line.slice(0, 120)}`);
    note(`em Movimentos: ${line.slice(0, 140)}`);
  });

  await flow('lancamento', 'Contabilidade › Lançamento manual no Diário', async (note) => {
    const { debit, credit } = await accountPair();
    const desc = `Agente Teste lançamento ${tag}`;
    await go('/contabilidade?tab=diario');
    await ui(`await click('Novo Lançamento'); await fill('Descrição', ${JSON.stringify(desc)});
      await fill('Conta a debitar', '${debit}'); await fill('Conta a creditar', '${credit}'); await fill('Valor (MT)', '150,25'); await click('Guardar');`);
    note(await ui(`return await toast(/Lançamento registado/);`));
    await page.settle();
    await ui(`await row(${JSON.stringify(desc)});`);
    note(`débito ${debit} / crédito ${credit} de 150,25 MT aparece no Diário`);
  });

  await flow('notadebito', 'Vendas › Nota de débito (emitir e aprovar)', async (note) => {
    const invoice = ctx.invoice?.invoiceNumber;
    await go('/comercial?tab=notas-debito');
    await ui(`await click('Emitir Nota'); await until(() => button('Emitir') && document.querySelector('[role=dialog]'), 'formulário da nota');
      ${invoice ? `await choose('Fatura', ${JSON.stringify(invoice)});` : `await choose('Fatura');`}
      await fill('Descrição', 'Agente Teste ${tag}');
      const dlg = scope();
      const text = await until(() => [...dlg.querySelectorAll('tbody input:not([type=number])')].find(enabled), 'linha da nota');
      setValue(text, 'Agente Teste frete');
      const nums = [...text.closest('tr').querySelectorAll('input[type=number]')];
      setValue(nums[0], '200'); setValue(nums[1], '16'); await wait(200);
      await click('Emitir');`);
    note(await ui(`return await toast(/Nota .+ emitida/);`));
    const n = await responseOf(/debit-notes/i);
    if (!n?.noteNumber) throw new Error('a resposta da API não trouxe o número da nota');
    await page.settle();
    await onRow(n.noteNumber, 'Aprovar');
    await ui(`await click('Aprovar');`);
    note(await ui(`return await toast(/aprovada/);`));
    note(`${n.noteNumber} sobre ${invoice ?? 'a primeira fatura'}: total ${n.totalAmount} MT`);
  });

  await flow('periodo', 'Contabilidade › Fechar mês (bloqueia lançamentos) e reabrir', async (note) => {
    // O mês mais antigo ainda aberto dos 12 da lista (nunca o corrente) — reaberto no fim, aconteça o que acontecer.
    const periods = (await apiGet('/api/accounting/periods')) ?? [];
    const now = new Date();
    let target = null;
    for (let i = 11; i >= 1 && !target; i--) {
      const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
      const y = d.getFullYear(), m = d.getMonth() + 1;
      if (!periods.some((p) => p.year === y && p.month === m && p.closed)) target = { y, m };
    }
    if (!target) throw new Error('não há nenhum mês anterior aberto para testar');
    const mm = String(target.m).padStart(2, '0');
    const label = `${mm}/${target.y}`;
    const pickMonth = `(await until(() => [...document.querySelectorAll('main tbody tr')].filter(vis).find((tr) => norm(tr.cells[0]?.textContent) === '${label}'), 'mês ${label}')).click(); await wait(300);`;
    await go('/contabilidade?tab=periodos');
    await ui(`${pickMonth} await click('Fechar Mês'); await click('Fechar Mês');`);
    note(await ui(`return await toast(/Mês .+ fechado/);`));
    try {
      const { debit, credit } = await accountPair();
      await go('/contabilidade?tab=diario');
      await ui(`await click('Novo Lançamento'); await fill('Data', '${target.y}-${mm}-15'); await fill('Descrição', 'Agente Teste mês fechado ${tag}');
        await fill('Conta a debitar', '${debit}'); await fill('Conta a creditar', '${credit}'); await fill('Valor (MT)', '10'); await click('Guardar');`);
      const refusal = await ui(`return await toast(/.+/);`);
      if (/Lançamento registado/.test(refusal)) throw new Error(`o lançamento com data de ${label} foi aceite com o mês fechado`);
      expectRefusal(/\/api\/accounting\/journal/);
      note(`lançamento em ${label} recusado: ${refusal}`);
      await ui(`await click('Cancelar');`);
    } finally {
      await go('/contabilidade?tab=periodos');
      await ui(`${pickMonth} await click('Reabrir');
        setValue(await until(() => [...scope().querySelectorAll('textarea')].find(vis), 'motivo'), 'Agente Teste: reabertura depois do teste de fecho');
        await click('Reabrir');`);
      note(await ui(`return await toast(/Mês .+ reaberto/);`));
    }
  });

  await flow('salario', 'RH › Recibo de salário (gerar, aprovar e pagar)', async (note) => {
    // Escolhe um colaborador e um mês de 2027 ainda sem recibo, para o teste poder repetir-se.
    const employees = ((await apiGet('/api/hr/employees')) ?? []).filter((e) => !e.status || e.status === 'ACTIVE');
    const slips = (await apiGet('/api/hr/payslips')) ?? [];
    let pick = null;
    for (const e of employees) for (let m = 1; m <= 12 && !pick; m++) if (!slips.some((p) => p.employeeId === e.id && p.year === 2027 && p.month === m)) pick = { e, m };
    if (!pick) throw new Error('não há colaborador/mês livre em 2027');
    await go('/hr?tab=payslips');
    await ui(`await click('Gerar recibo');
      const s = await until(() => { const f = field('Colaborador'); return f && f.options.length > 1 && f; }, 'lista de colaboradores');
      setValue(s, '${pick.e.id}'); await wait(150); await fill('Ano', '2027'); await fill('Mês', '${pick.m}');
      await fill('Observações', 'Agente Teste'); await click('Gerar');`);
    note(await ui(`return await toast(/Recibo .+ gerado/);`));
    const slip = await responseOf(/payslips/i);
    if (!slip?.payslipNumber) throw new Error('a resposta da API não trouxe o recibo');
    const n = JSON.stringify(slip.payslipNumber);
    await page.settle();
    if (slip.status === 'DRAFT') {
      await ui(`await rowAction(${n}, 'Aprovar recibo'); await click('Aprovar');`);
      note(await ui(`return await toast(/aprovado/);`));
      await page.settle();
    }
    await ui(`await rowAction(${n}, 'Marcar pago'); await click('Pagar');`);
    note(await ui(`return await toast(/marcado como pago/);`));
    note(`${slip.payslipNumber} — ${pick.e.name}, ${String(pick.m).padStart(2, '0')}/2027, líquido ${slip.netPay}`);
  });

  await flow('ferias', 'Área pessoal › Pedido de férias (colaborador) e aprovação em RH', async (note) => {
    // Conta de colaborador da demonstração (DemoEnterpriseDataSeeder): só vê a área pessoal.
    const employee = { user: process.env.AGENT_EMPLOYEE_USER ?? 'maria', password: process.env.AGENT_EMPLOYEE_PASSWORD ?? 'password' };
    // Cada execução reserva 3 dias do saldo anual (22): o ano roda (2028–2037) para o colaborador de teste não esgotar o saldo.
    const minute = Math.floor(Date.now() / 60000);
    const start = new Date(Date.UTC(2028 + (minute % 10), 0, 4) + (Math.floor(minute / 10) % 300) * 86400000);
    const iso = (d) => d.toISOString().slice(0, 10);
    const end = new Date(start.getTime() + 2 * 86400000);
    const shown = iso(start).split('-').reverse().join('/');
    try {
      const s = await login(page, { base: BASE, user: employee.user, password: employee.password });
      if (!s.ok) throw new Error(`login do colaborador "${employee.user}" falhou`);
      note(`como colaborador: ${s.label}`);
      await go('/meu-perfil?tab=vacations');
      await ui(`await click('Pedir férias'); await fill('Data de início', '${iso(start)}'); await fill('Data de fim', '${iso(end)}');
        await fill('Observações', 'Agente Teste'); await click('Enviar pedido');`);
      note(await ui(`return await toast(/férias enviado/);`));
      await go('/meu-perfil?tab=vacations');
      await ui(`await row('${shown}');`);
      note(`o pedido de ${shown} aparece nas férias do colaborador`);
    } finally {
      // Volta sempre à conta de gestão para as operações seguintes.
      await login(page, { base: BASE, user: process.env.AGENT_USER ?? 'admin', password: process.env.AGENT_PASSWORD ?? 'admin' });
    }
    await go('/hr?tab=vacations');
    await ui(`await rowAction('${shown}', 'Aprovar'); await click('Aprovar');`);
    note(await ui(`return await toast(/férias aprovado/);`));
  });

  await flow('pos', 'POS › Abrir caixa, vender e fechar caixa', async (note) => {
    await go('/pos');
    // Só fecha no fim o caixa que o próprio teste abriu (não mexe num turno que já estava aberto).
    const opened = await ui(`
      await until(() => button('Abrir Caixa') || button('Fechar Caixa (F12)'), 'estado do caixa');
      if (!button('Abrir Caixa')) return false;
      await click('Abrir Caixa'); await fill('Saldo de Abertura (MT)', '0'); await click('Abrir Caixa');
      return true;`);
    if (opened) note(await ui(`return await toast(/Sessão de caixa aberta/);`));
    else note('o caixa já estava aberto — o teste não o fecha');
    await page.settle();
    await ui(`const b = await until(() => [...document.querySelectorAll('main button[title^="Adicionar Arroz Agulha"]')].find(enabled), 'artigo no catálogo'); b.click(); await wait(400);`);
    await ui(`await click('Finalizar Venda (F10)'); await wait(400);
      if (button('Continuar')) { await fill('Introduza o nome do cliente', 'Agente Teste'); await click('Continuar'); }
      await click('Exacto'); await click('Confirmar Pagamento');`);
    const sale = await ui(`return await toast(/Venda concluída/);`);
    note(sale);
    await ui(`if (await until(() => button('Imprimir'), 'pergunta de impressão', 3000).catch(() => null)) await click('Cancelar');`);
    if (opened) {
      const total = (sale.match(/([\d .]+,\d{2}) MT/) ?? [])[1]?.replace(/[ .]/g, '') ?? '0';
      await ui(`await click('Fechar Caixa (F12)'); await click('Introdução Directa de Montante Global');
        await fill('Montante Total Contado (MT)', '${total}'); await click('Confirmar Fecho de Caixa');`);
      note(await ui(`return await toast(/fechada com/);`));
      await ui(`await click('Fechar Janela');`);
    }
  });
  await flow('vendedor', 'Utilizadores › Conta de vendedor (primeiro login) e cotação com esse perfil', async (note) => {
    // A demonstração não traz vendedor: o teste cria-o (uma só vez) pelo ecrã de utilizadores e vende com ele.
    // Senha inicial (dada pelo administrador) e definitiva (escolhida no primeiro login, que obriga a trocá-la).
    const seller = { user: process.env.AGENT_SELLER_USER ?? 'agente.vendedor', initial: 'Inicial#2026', password: process.env.AGENT_SELLER_PASSWORD ?? 'Vendedor#2026' };
    const users = (await apiGet('/api/users')) ?? [];
    if (!users.some((u) => u.username === seller.user)) {
      await go('/config?tab=utilizadores');
      await ui(`await click('Novo Utilizador'); await fill('Nome de Utilizador (Username)', ${JSON.stringify(seller.user)});
        await fill('Nome Completo / Operador', 'Agente Teste Vendedor'); await fill('Senha Inicial', ${JSON.stringify(seller.initial)});
        await fill('Perfil de Acesso (Role)', 'SELLER'); await click('Guardar');`);
      note(await ui(`return await toast(/Utilizador criado/);`));
    } else note(`a conta ${seller.user} já existia`);
    try {
      let s = null, current = null;
      for (const pw of [seller.password, seller.initial]) {
        s = await login(page, { base: BASE, user: seller.user, password: pw });
        if (s.ok || s.passwordChange) { current = pw; break; }
        await sleep(300); expectRefusal(/\/api\/auth\/login/); // senha errada de propósito: a outra das duas
      }
      if (s.passwordChange) {
        // Primeiro login pelo ecrã real: entrar, trocar a senha, entrar na aplicação.
        const next = current === seller.password ? seller.initial : seller.password;
        await page.evaluate(`sessionStorage.clear()`);
        await go('/login');
        await ui(`await fill('Utilizador', ${JSON.stringify(seller.user)}); await fill('Palavra-passe', ${JSON.stringify(current)}); await click('Entrar');
          await fill('Nova palavra-passe', ${JSON.stringify(next)}); await fill('Confirmar nova palavra-passe', ${JSON.stringify(next)}); await click('Guardar e entrar');
          await until(() => document.querySelector('aside a[href]'), 'entrada na aplicação depois da troca de senha', 15000);`);
        note(`primeiro login: senha trocada no ecrã de login`);
        s = await login(page, { base: BASE, user: seller.user, password: next });
      }
      if (!s.ok) throw new Error(`login do vendedor "${seller.user}" falhou: ${s.label}`);
      note(`como vendedor: ${s.label}`);
      // Since 2026-12-31 a seller also invoices (a big invoice waits for approval: flow "vendedor-operacoes").
      const quo = await issueQuotation({ client: ctx.client ?? 'Tech Solutions', product: 'Arroz Agulha', qty: 1 }, note);
      await go('/comercial?tab=faturacao');
      if (!(await ui(`return !!button('Nova Fatura');`))) throw new Error('o vendedor não vê "Nova Fatura"');
      note(`${quo.quotationNumber} emitida pelo vendedor; "Nova Fatura" visível`);
    } finally {
      await login(page, { base: BASE, user: process.env.AGENT_USER ?? 'admin', password: process.env.AGENT_PASSWORD ?? 'admin' });
    }
  });

  // Decision 2027-01-01: each company sets its approval limits; only the administrator changes them.
  await flow('limites', 'Configurações › Limites de Aprovação (Administrador)', async (note) => {
    await go('/config?tab=aprovacoes');
    await ui(`await fill('Aprovação automática até (MT)', '2000'); await fill('Gestor aprova até (MT)', '1000'); await wait(200);`);
    if (await ui(`return !!button('Guardar');`)) throw new Error('"Guardar" activo com o limite do Gestor abaixo do automático');
    note('limite do Gestor abaixo do automático: "Guardar" bloqueado, com o motivo no campo');
    await ui(`await fill('Aprovação automática até (MT)', '1000'); await fill('Gestor aprova até (MT)', '5000'); await click('Guardar');`);
    note(await ui(`return await toast(/Limites de aprovação guardados/);`));
    const l = await apiGet('/api/approvals/limits');
    if (Number(l?.autoApproveLimit) !== 1000 || Number(l?.managerLimit) !== 5000 || !l?.companyDefined) throw new Error(`limites gravados: ${JSON.stringify(l)}`);
    note('limites da empresa: automática até 1 000 MT, Gestor até 5 000 MT');
    ctx.autoApproveLimit = 1000;
  });

  // Decision 2026-12-31: a seller invoices, issues delivery guides and creates transfers; a manager decides.
  await flow('vendedor-operacoes', 'Vendedor › Fatura (com aprovação acima do limite), guia e transferência', async (note) => {
    const seller = { user: process.env.AGENT_SELLER_USER ?? 'agente.vendedor', password: process.env.AGENT_SELLER_PASSWORD ?? 'Vendedor#2026' };
    const product = 'Arroz Agulha';
    // A seller may not read the limits (403): the administrator's value, read before signing in as the seller.
    const limit = ctx.autoApproveLimit ?? Number((await apiGet('/api/approvals/limits'))?.autoApproveLimit ?? 50000);
    try {
      const s = await login(page, { base: BASE, user: seller.user, password: seller.password });
      if (!s.ok) throw new Error(`login do vendedor "${seller.user}" falhou: ${s.label}`);
      note(`como vendedor: ${s.label}`);
      const client = (await apiGet('/api/comercial/clients'))?.find((c) => c.taxId !== '000000000')?.name;
      const price = Number((await apiGet('/api/comercial/products'))?.find((p) => p.name.startsWith(product))?.unitPrice);
      if (!client || !price) throw new Error('sem cliente ou sem preço do artigo de teste');

      const small = await issueInvoice({ client, product, qty: 1 });
      if (small.inv?.status !== 'APPROVED' || !small.inv?.invoiceNumber) throw new Error(`fatura pequena ficou ${small.inv?.status}`);
      note(`fatura pequena: ${small.msg}`);

      const qty = Math.ceil((limit * 1.1) / (price * 1.16));
      await go('/comercial?tab=faturacao');
      await ui(`await click('Nova Fatura'); await until(() => button('Emitir Fatura'), 'editor da fatura');`);
      await ui(`await choose('Cliente', ${JSON.stringify(client)}); await choose('Armazém de Expedição');`);
      await addLine({ product, qty });
      await ui(`await click('Emitir Fatura');`);
      note(await ui(`return await toast(/aguarda aprovação/);`));
      const big = await responseOf(/invoice/i);
      if (big?.status !== 'PENDING_APPROVAL' || big?.invoiceNumber) throw new Error(`fatura acima do limite ficou ${big?.status} ${big?.invoiceNumber ?? ''}`);
      note(`fatura de ${qty} un. acima de ${limit} MT: Pendente de aprovação, sem número`);

      await go('/comercial?tab=guias');
      await ui(`await click('Nova guia avulsa'); await choose('Cliente', ${JSON.stringify(client)}); await choose('Armazém de saída');
        await fill('Responsável', 'Agente Teste'); await fill('Viatura / Matrícula', 'AGT-002-MC');
        await click('Adicionar produto');
        const r = await until(() => [...document.querySelectorAll('[role=dialog] tbody tr')].find((x) => x.textContent.includes(${JSON.stringify(product)})), 'artigo na pesquisa');
        r.click(); await wait(200); await click('Adicionar 1'); await wait(300); await click('Criar guia');`);
      note(await ui(`return await toast(/criada e submetida para aprovação/);`));
      const guide = await responseOf(/delivery-guides/i);
      if (guide?.status !== 'PENDING_APPROVAL') throw new Error(`guia ficou ${guide?.status}`);
      await page.settle();
      const guideButtons = await ui(`const r = await row(${JSON.stringify(guide.guideNumber)}); r.click(); await wait(300);
        return ['Aprovar', 'Rejeitar', 'Cancelar', 'Agendar entrega'].filter((b) => button(b));`);
      if (guideButtons.length) throw new Error(`o vendedor vê na guia: ${guideButtons.join(', ')}`);
      note(`${guide.guideNumber} pendente de aprovação; sem Aprovar, Rejeitar, Cancelar nem entrega para o vendedor`);

      await go('/stock?tab=transferencias');
      await ui(`await click('Nova Transferência'); await until(() => button('Guardar Rascunho'), 'editor da transferência');
        const o = await until(() => { const f = field('Armazém de Origem'); return f && f.options.length > 2 && f; }, 'dois armazéns');
        const ws = [...o.options].filter((x) => x.value);
        setValue(o, ws[0].value); await wait(150); setValue(field('Armazém de Destino'), ws[1].value); await wait(150);
        await fill('Motorista', 'Agente Teste'); await fill('Matrícula', 'AGT-003-MC');
        const sel = await until(() => { const s = document.querySelector('[role=dialog] select[aria-label="Produto"]'); return s && s.options.length > 1 && s; }, 'lista de produtos');
        pick(sel, ${JSON.stringify(product)}); await wait(250);
        await fill('Qtd (un)', '1'); await click('Adicionar'); await click('Guardar Rascunho');`);
      note(await ui(`return await toast(/Rascunho .+ guardado/);`));
      const t = await responseOf(/transfers/i);
      if (!t?.transferNumber) throw new Error('a resposta da API não trouxe o número da guia de transferência');
      await page.settle();
      await ui(`await rowAction(${JSON.stringify(t.transferNumber)}, 'Submeter'); await click('Submeter Guia');`);
      note(await ui(`return await toast(/submetida/);`));
      await page.settle();
      const transferButtons = await ui(`const r = await row(${JSON.stringify(t.transferNumber)});
        return ['Aprovar', 'Concluir', 'Receber'].filter((b) => [...r.querySelectorAll('button')].some((x) => x.textContent.trim() === b));`);
      if (transferButtons.length) throw new Error(`o vendedor vê na transferência: ${transferButtons.join(', ')}`);
      const now = await apiGet(`/api/inventory/transfers/${t.id}`);
      note(`${t.transferNumber} submetida (${now?.status}); sem Aprovar, Concluir nem Receber para o vendedor`);
    } finally {
      await login(page, { base: BASE, user: process.env.AGENT_USER ?? 'admin', password: process.env.AGENT_PASSWORD ?? 'admin' });
    }
  });

  // Decision 2027-01-01: only a manager discounts an order; the seller sells at the list price.
  await flow('vendedor-desconto', 'Vendedor › Encomenda sem desconto; o Gestor dá o desconto', async (note) => {
    const seller = { user: process.env.AGENT_SELLER_USER ?? 'agente.vendedor', password: process.env.AGENT_SELLER_PASSWORD ?? 'Vendedor#2026' };
    const admin = { user: process.env.AGENT_USER ?? 'admin', password: process.env.AGENT_PASSWORD ?? 'admin' };
    const product = 'Arroz Agulha';
    const discountCell = `const sel = [...document.querySelectorAll('main select')].filter(vis).find((s) => s.selectedOptions[0]?.text.includes(${JSON.stringify(product)}));
      return [...sel.closest('tr').querySelectorAll('input[type=number]')][1];`;
    let order;
    try {
      const s = await login(page, { base: BASE, user: seller.user, password: seller.password });
      if (!s.ok) throw new Error(`login do vendedor "${seller.user}" falhou: ${s.label}`);
      note(`como vendedor: ${s.label}`);
      const client = (await apiGet('/api/comercial/clients'))?.find((c) => c.taxId !== '000000000')?.name;
      await go('/comercial?tab=pedidos');
      await ui(`await click('Novo Pedido de Cliente'); await until(() => button('Guardar encomenda'), 'editor da encomenda');
        await choose('Tipo de encomenda', 'Encomenda'); await choose('Cliente', ${JSON.stringify(client)}); await choose('Armazém');`);
      await addLine({ product, qty: 2 });
      const cell = await ui(`const d = (() => { ${discountCell} })(); return { disabled: d.disabled, title: d.title, value: d.value };`);
      if (!cell.disabled) throw new Error('o vendedor consegue escrever no campo "Desc. %" da encomenda');
      note(`campo "Desc. %" só de leitura (${cell.value}%), com a dica "${cell.title}"`);
      await ui(`await click('Guardar encomenda');`);
      note(await ui(`return await toast(/Encomenda|Pedido/);`));
      order = await responseOf(/orders/i);
      if (!order?.id || Number(order.lines?.[0]?.discountPercentage) !== 0) throw new Error(`encomenda gravada: ${JSON.stringify(order?.lines?.[0])}`);
      note(`${order.orderNumber} gravada sem desconto, ${order.statusLabel}`);

      // The screen is not the only guard: the same request with a discount, sent straight to the API, is refused.
      const forged = await ui(`const st = JSON.parse(sessionStorage.getItem('multicore-web-session')).state;
        const line = ${JSON.stringify(order.lines[0])};
        const r = await fetch('/api/comercial/orders', { method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + st.token, 'X-Company-Id': String(st.activeCompanyId) },
          body: JSON.stringify({ clientId: ${order.clientId}, companyId: st.activeCompanyId, warehouseId: ${order.warehouseId}, kind: 'FORMAL_ORDER',
            lines: [{ productId: line.productId, quantity: 1, taxRate: line.taxRate, discountPercentage: 5 }] }) });
        return { status: r.status, text: await r.text() };`);
      if (forged.status !== 400 || !/Só um Gestor pode dar desconto/.test(forged.text)) throw new Error(`pedido directo com desconto: ${forged.status} ${forged.text.slice(0, 160)}`);
      await page.settle(); expectRefusal(/\/api\/comercial\/orders/);
      note('pedido directo à API com 5% de desconto: recusado (400) com "Só um Gestor pode dar desconto numa encomenda"');
    } finally {
      await login(page, { base: BASE, user: admin.user, password: admin.password });
    }

    await go('/comercial?tab=pedidos');
    await ui(`const r = await row(${JSON.stringify(order.orderNumber)}); r.click(); await wait(300); await click('Editar / Consultar');
      await until(() => button('Guardar alterações'), 'editor da encomenda (Gestor)');`);
    const enabled = await ui(`const d = (() => { ${discountCell} })(); if (d.disabled) return false; setValue(d, '5'); await wait(200); return true;`);
    if (!enabled) throw new Error('o Gestor não consegue dar desconto na encomenda');
    await ui(`await click('Guardar alterações');`);
    note(await ui(`return await toast(/Encomenda|Pedido|actualizad|guardad/);`));
    const after = await apiGet(`/api/comercial/orders/${order.id}`);
    if (Number(after?.lines?.[0]?.discountPercentage) !== 5) throw new Error(`desconto depois do Gestor: ${after?.lines?.[0]?.discountPercentage}`);
    note(`o Gestor deu 5% em ${order.orderNumber}: total ${order.totalAmount} → ${after.totalAmount} MT`);
  });

  await flow('limites-repor', 'Configurações › Limites de Aprovação: repor os de base', async (note) => {
    await go('/config?tab=aprovacoes');
    await ui(`await click('Repor limites de base'); await click('Guardar');`);
    note(await ui(`return await toast(/Limites de aprovação guardados/);`));
  });
} catch (e) {
  console.error(`\nAgente interrompido: ${e.message}`);
  report.push({ screen: 'agente', file: null, issues: [e.message], console: [], http: [] });
} finally {
  page?.close();
}

const { total, bad, gallery } = writeGallery(OUT, `Operações — ${stamp}`, report);
console.log(`\n${total} operações testadas, ${bad} com problemas.\nGaleria: ${gallery}`);
process.exit(bad ? 1 : 0);
