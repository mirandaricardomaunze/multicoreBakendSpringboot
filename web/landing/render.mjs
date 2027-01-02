/**
 * Public page markup (docs/LANDING_SPEC.md): render(content) returns the whole web/index.html.
 * Pure function: no file system, no network, no imports from the application (src/), so the public page and the
 * application stay decoupled. Run `npm run landing` after changing content.mjs or this file; the harness (LAND-01)
 * fails while web/index.html is out of date.
 */
import { ICONS } from './icons.mjs';

const escape = (text) => String(text).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const icon = (name, cls = 'h-5 w-5') =>
  `<svg aria-hidden="true" class="${cls}" fill="none" viewBox="0 0 24 24" stroke-width="1.6" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" d="${ICONS[name]}"/></svg>`;
const join = (list, fn) => list.map(fn).join('');

const BTN_MAIN = 'inline-flex items-center justify-center gap-2 rounded-xl bg-logo-orange px-5 py-3 text-sm font-semibold text-white shadow-lg shadow-logo-orange/20 transition hover:bg-logo-orange-dark focus:outline-none focus-visible:ring-2 focus-visible:ring-logo-orange focus-visible:ring-offset-2 focus-visible:ring-offset-logo-navy';
const BTN_GHOST = 'inline-flex items-center justify-center gap-2 rounded-xl px-5 py-3 text-sm font-semibold text-white ring-1 ring-white/20 transition hover:bg-white/10 focus:outline-none focus-visible:ring-2 focus-visible:ring-white';
const BTN_FLOAT = 'floating flex h-11 w-11 items-center justify-center rounded-full bg-white/95 text-logo-navy shadow-lg ring-1 ring-slate-200 backdrop-blur transition hover:bg-logo-orange hover:text-white hover:ring-logo-orange focus:outline-none focus-visible:ring-2 focus-visible:ring-logo-orange';
const BTN_SMALL = 'inline-flex items-center justify-center gap-1.5 rounded-xl bg-logo-orange px-4 py-2 text-sm font-semibold text-white transition hover:bg-logo-orange-dark focus:outline-none focus-visible:ring-2 focus-visible:ring-white';
const NAV_LINKS = [['#como-funciona', 'Como funciona'], ['#modulos', 'Módulos'], ['#seguranca', 'Segurança'], ['#perguntas', 'Perguntas']]
  .map(([href, text]) => `<a href="${href}" class="hidden rounded-lg px-3 py-2 text-sm text-slate-300 hover:text-white lg:inline">${text}</a>`).join('');
const EYEBROW = 'text-xs font-bold uppercase tracking-[0.2em] text-logo-orange';
const SWOOSH = '<svg aria-hidden="true" viewBox="40 100 180 60" class="pointer-events-none absolute -right-40 bottom-0 w-[56rem] text-logo-orange opacity-[0.10]"><path d="M44 150 Q152 146 216 106 Q176 168 44 150 Z" fill="currentColor"/></svg>';
const BRAND = '<a href="/" class="flex items-center gap-3"><img src="/logo.svg" alt="" width="40" height="40" class="h-10 w-10 rounded-[10px] ring-1 ring-white/15" /><span class="leading-tight"><span class="block text-[15px] font-extrabold tracking-[0.22em] text-white">MULTICORE</span><span class="block text-xs font-medium text-slate-400">ERP <span class="text-logo-orange">Profissional</span></span></span></a>';
const WHATSAPP_ICON = '<svg aria-hidden="true" class="h-7 w-7" viewBox="0 0 24 24"><path d="M12 3a9 9 0 0 0-7.8 13.5L3 21l4.6-1.2A9 9 0 1 0 12 3z" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"/><path fill="currentColor" d="M9.2 8.3c.2-.4.5-.4.8-.4h.5c.2 0 .4.1.5.4l.6 1.5c.1.2 0 .5-.1.7l-.5.6c.6 1.1 1.5 2 2.6 2.6l.6-.5c.2-.2.5-.2.7-.1l1.5.6c.3.1.4.3.4.5v.5c0 .3 0 .6-.4.8-.6.4-1.4.5-2.1.3-2.4-.7-4.3-2.6-5-5-.2-.7-.1-1.5.3-2.1z"/></svg>';

const card = ({ icon: name, title, text }, dark = false) => dark
  ? `<div class="card-3d rounded-2xl bg-white/[0.04] p-6 ring-1 ring-white/10"><span class="flex h-11 w-11 items-center justify-center rounded-xl bg-logo-orange/15 text-logo-orange ring-1 ring-logo-orange/30">${icon(name)}</span><h3 class="mt-4 font-semibold text-white">${escape(title)}</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-400">${escape(text)}</p></div>`
  : `<div class="card-3d rounded-2xl border border-slate-200 bg-white p-6 hover:shadow-xl"><span class="flex h-11 w-11 items-center justify-center rounded-xl bg-logo-orange/10 text-logo-orange">${icon(name)}</span><h3 class="mt-4 font-semibold text-logo-navy">${escape(title)}</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-600">${escape(text)}</p></div>`;

const photo = ({ photo: name, alt, title, text }) =>
  `<figure class="photo-3d group relative overflow-hidden rounded-2xl bg-slate-200"><img src="/landing/photo-${name}.webp" width="1100" height="733" loading="lazy" alt="${escape(alt)}" class="aspect-[4/3] h-full w-full object-cover transition duration-700 group-hover:scale-105 sm:aspect-[3/4]" /><figcaption class="absolute inset-x-0 bottom-0 bg-gradient-to-t from-logo-ink/95 via-logo-ink/60 to-transparent p-5 pt-16 text-white"><span class="text-xs font-bold uppercase tracking-[0.18em] text-logo-orange">${escape(title)}</span><span class="mt-1 block text-sm leading-relaxed text-slate-200">${escape(text)}</span></figcaption></figure>`;

const pain = ({ before, after }) =>
  `<li class="card-3d rounded-2xl border border-slate-200 bg-white p-6 hover:shadow-xl"><p class="flex gap-3 text-sm leading-relaxed text-slate-500"><span class="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-rose-100 text-rose-600">${icon('close', 'h-3.5 w-3.5')}</span><span class="line-through decoration-rose-300">${escape(before)}</span></p><p class="mt-4 flex gap-3 border-t border-slate-100 pt-4 text-sm font-medium leading-relaxed text-logo-navy"><span class="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-emerald-100 text-emerald-600">${icon('check', 'h-3.5 w-3.5')}</span>${escape(after)}</p></li>`;

const flowTarget = ({ icon: name, title, text }, i) =>
  `<li class="flow-target relative flex items-center gap-4 rounded-2xl bg-white/[0.05] p-4 ring-1 ring-white/10" style="--i:${i}"><span class="flow-wire" aria-hidden="true"></span><span class="flow-icon flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-logo-orange/15 text-logo-orange ring-1 ring-logo-orange/30">${icon(name)}</span><span><span class="block font-semibold text-white">${escape(title)}</span><span class="block text-sm text-slate-400">${escape(text)}</span></span><span class="flow-done ml-auto flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-emerald-500 text-white">${icon('check', 'h-3.5 w-3.5')}</span></li>`;

const question = ({ q, a }) =>
  `<details class="group rounded-2xl border border-slate-200 bg-white px-5 open:shadow-lg"><summary class="flex cursor-pointer list-none items-center justify-between gap-4 py-5 font-semibold text-logo-navy">${escape(q)}<span class="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-slate-100 text-slate-500 transition group-open:rotate-180 group-open:bg-logo-orange group-open:text-white">${icon('down', 'h-4 w-4')}</span></summary><p class="pb-5 text-sm leading-relaxed text-slate-600">${escape(a)}</p></details>`;

const marqueeList = (sectors, hidden) =>
  `<ul class="marquee-track flex shrink-0 items-center gap-3 pr-3"${hidden ? ' aria-hidden="true"' : ''}>${join(sectors, (s) => `<li class="flex items-center gap-2 whitespace-nowrap rounded-full bg-white/[0.06] px-4 py-2 text-sm text-slate-200 ring-1 ring-white/10"><span class="h-1.5 w-1.5 rounded-full bg-logo-orange"></span>${escape(s)}</li>`)}</ul>`;

const tick = (text) =>
  `<li class="flex gap-3"><span class="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-logo-orange/15 text-logo-orange">${icon('check', 'h-3.5 w-3.5')}</span>${escape(text)}</li>`;

const SLIDE_BUTTON = 'flex h-11 w-11 items-center justify-center rounded-full bg-white text-logo-navy shadow ring-1 ring-slate-200 transition hover:bg-logo-orange hover:text-white focus:outline-none focus-visible:ring-2 focus-visible:ring-logo-orange';
const slide = ({ quote, name, role, company }, i, list) =>
  `<li class="w-full shrink-0 snap-center px-1 py-2" aria-label="Depoimento ${i + 1} de ${list.length}"><figure class="mx-auto flex h-full max-w-3xl flex-col justify-center rounded-3xl border border-slate-200 bg-white px-6 py-10 text-center shadow-sm sm:px-12"><span aria-hidden="true" class="text-6xl font-bold leading-[0.6] text-logo-orange">“</span><blockquote class="mt-2 text-lg leading-relaxed text-slate-700 sm:text-xl">${escape(quote)}</blockquote><figcaption class="mt-6"><span class="block font-semibold text-logo-navy">${escape(name)}</span><span class="block text-sm text-slate-500">${escape([role, company].filter(Boolean).join(', '))}</span></figcaption></figure></li>`;
/** Customer testimonials in slides. Nothing is rendered while the list is empty: only real ones are published (spec §6.6). */
const testimonialsSection = (list) => !list.length ? '' : `
      <section id="depoimentos" class="scroll-mt-16 border-t border-slate-200 bg-slate-50">
        <div class="mx-auto max-w-6xl px-5 py-20 sm:px-8">
          <div class="text-center">
            <p class="text-xs font-bold uppercase tracking-[0.2em] text-logo-orange">Depoimentos</p>
            <h2 class="mt-3 text-3xl font-bold tracking-tight text-logo-navy">O que dizem os nossos clientes.</h2>
          </div>
          <div class="reveal mt-10">
            <ul class="slides flex snap-x snap-mandatory overflow-x-auto" tabindex="0" aria-label="Depoimentos de clientes">${list.map(slide).join('')}</ul>
            <div hidden class="slide-controls mt-6 flex items-center justify-center gap-4">
              <button type="button" aria-label="Depoimento anterior" class="slide-previous ${SLIDE_BUTTON}">${icon('down', 'h-5 w-5 rotate-90')}</button>
              <div class="flex items-center">${list.map((_, i) => `<button type="button" aria-label="Ver depoimento ${i + 1}" class="slide-dot"></button>`).join('')}</div>
              <button type="button" aria-label="Depoimento seguinte" class="slide-next ${SLIDE_BUTTON}">${icon('down', 'h-5 w-5 -rotate-90')}</button>
            </div>
          </div>
        </div>
      </section>
`;

export function render(content) {
  const { contact } = content;
  const whatsapp = `https://wa.me/${contact.whatsapp}?text=${encodeURIComponent(contact.whatsappMessage)}`;
  const phone = `tel:+${contact.phoneDisplay.replace(/\D/g, '')}`;
  const mail = `mailto:${contact.email}?subject=${encodeURIComponent(contact.emailSubject)}`;
  const [firstPhrase] = content.heroPhrases;

  return `<!doctype html>
<html lang="pt-MZ">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title>Multicore ERP | Sistema de gestão empresarial em Moçambique</title>
    <meta name="description" content="Vendas e caixa, facturação, stock, compras, tesouraria, contabilidade e recursos humanos num só sistema, no programa da loja e no navegador. Peça uma demonstração." />
    <meta name="theme-color" content="#101a2e" />
    <link rel="icon" href="/logo.svg" type="image/svg+xml" />
    <link rel="apple-touch-icon" href="/logo-256.png" />
    <meta property="og:type" content="website" />
    <meta property="og:title" content="Multicore ERP | Toda a gestão do seu negócio, num só sistema" />
    <meta property="og:description" content="Vendas, stock, tesouraria, contabilidade e recursos humanos, no programa da loja e no navegador." />
    <meta property="og:image" content="/logo-256.png" />
    <link rel="stylesheet" href="/src/landing/landing.css" />
    <script type="module" src="/src/landing/main.ts"></script>
  </head>
  <body class="bg-white font-sans text-slate-800 antialiased">
    <!-- Generated by web/landing/render.mjs from web/landing/content.mjs (npm run landing): do not edit by hand. -->
    <div aria-hidden="true" class="read-progress fixed inset-x-0 top-0 z-[60] h-1 origin-left bg-gradient-to-r from-logo-orange to-amber-400"></div>
    <div id="sticky-bar" hidden class="sticky-bar fixed inset-x-0 top-0 z-50 border-b border-white/10 bg-logo-navy/95 text-white shadow-lg backdrop-blur-md">
      <div class="mx-auto flex max-w-6xl items-center justify-between gap-3 px-5 py-2.5 sm:px-8">
        ${BRAND}
        <div class="flex items-center gap-1 sm:gap-2">
          ${NAV_LINKS}
          <a href="${whatsapp}" target="_blank" rel="noopener noreferrer" class="${BTN_SMALL}">Demonstração ${icon('arrow', 'h-4 w-4')}</a>
        </div>
      </div>
    </div>
    <header class="relative overflow-hidden bg-gradient-to-br from-logo-navy to-logo-ink text-white">
      <div aria-hidden="true" class="dots pointer-events-none absolute inset-0 opacity-[0.05]"></div>
      <div id="hero-glow" aria-hidden="true" class="hero-glow pointer-events-none absolute inset-0"></div>
      <div aria-hidden="true" class="pointer-events-none absolute -bottom-64 -right-40 h-[40rem] w-[40rem] rounded-full bg-logo-orange/15 blur-3xl"></div>
      ${SWOOSH}
      <nav class="relative mx-auto flex max-w-6xl items-center justify-between px-5 py-5 sm:px-8" aria-label="Principal">
        ${BRAND}
        <div class="flex items-center gap-1 sm:gap-2">
          ${NAV_LINKS}
          <a href="/app/" class="ml-1 inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-sm font-semibold text-white ring-1 ring-white/20 transition hover:bg-white/10">${icon('lock', 'h-4 w-4')} Entrar</a>
        </div>
      </nav>

      <div class="relative mx-auto grid max-w-6xl items-center gap-12 px-5 pb-20 pt-10 sm:px-8 lg:grid-cols-[1.1fr_1fr] lg:pb-28 lg:pt-16">
        <div>
          <p class="flex items-center gap-2 ${EYEBROW}"><span class="h-px w-8 bg-logo-orange"></span> Gestão empresarial em Moçambique</p>
          <h1 class="mt-5 text-4xl font-bold leading-[1.1] tracking-tight sm:text-5xl">Toda a gestão do seu negócio, <span class="sr-only">${escape(firstPhrase)}</span><span aria-hidden="true" class="block min-h-[2.2em] text-logo-orange sm:min-h-[1.1em]"><span data-phrases="${escape(content.heroPhrases.join('|'))}">${escape(firstPhrase)}</span><span class="cursor">|</span></span></h1>
          <p class="mt-5 max-w-xl text-base leading-relaxed text-slate-300 sm:text-lg">Vendas e caixa, facturação, stock, compras, tesouraria, contabilidade e recursos humanos. No programa da loja e no navegador, sempre com os mesmos dados.</p>
          <div class="mt-8 flex flex-col gap-3 sm:flex-row">
            <a href="${whatsapp}" target="_blank" rel="noopener noreferrer" class="${BTN_MAIN}">Peça uma demonstração ${icon('arrow', 'h-4 w-4')}</a>
            <a href="#modulos" class="${BTN_GHOST}">Ver os módulos</a>
          </div>
          <ul class="mt-8 flex flex-wrap gap-x-6 gap-y-2 text-sm text-slate-400">
            ${join(content.heroTicks, (t) => `<li class="flex items-center gap-1.5">${icon('check', 'h-4 w-4 text-logo-orange')} ${escape(t)}</li>`)}
          </ul>
        </div>

        <div class="scene relative mx-auto w-full max-w-xl pb-8 lg:max-w-none lg:pb-0">
          <div class="float">
            <div class="tilted">
              <div class="rounded-t-2xl bg-[#1b2540] p-2 shadow-2xl shadow-black/60 ring-1 ring-white/10">
                <img src="/landing/dashboard.webp" width="1440" height="900" alt="Painel do Multicore ERP com as vendas, o IVA e os produtos mais vendidos do dia" class="rounded-lg" />
              </div>
              <div class="-mx-[4%] h-3 rounded-b-2xl bg-gradient-to-b from-slate-300 to-slate-500"></div>
            </div>
          </div>
          <div class="float-slow absolute -bottom-4 -left-2 w-[27%] sm:-left-6 lg:-bottom-12">
            <div class="phone-tilt rounded-[1.4rem] bg-black p-1.5 shadow-2xl shadow-black/70 ring-1 ring-white/20">
              <img src="/landing/mobile.webp" width="390" height="844" alt="O mesmo painel no telemóvel" class="rounded-[1.1rem]" />
            </div>
          </div>
          <div aria-hidden="true" class="float-slow absolute -right-2 top-6 hidden items-center gap-2 rounded-xl bg-white px-3 py-2 text-xs font-semibold text-logo-navy shadow-xl sm:flex">
            <span class="flex h-6 w-6 items-center justify-center rounded-full bg-emerald-500 text-white">${icon('check', 'h-3.5 w-3.5')}</span> Stock e tesouraria actualizados
          </div>
        </div>
      </div>
    </header>

    <div class="border-y border-white/5 bg-logo-ink py-4">
      <p class="sr-only">Módulos para o seu sector: ${escape(content.sectors.join(', '))}.</p>
      <div aria-hidden="true" class="marquee flex overflow-hidden">${marqueeList(content.sectors, false)}${marqueeList(content.sectors, true)}</div>
    </div>

    <main>
      <section class="mx-auto max-w-6xl px-5 py-20 sm:px-8">
        <div class="reveal max-w-2xl">
          <p class="${EYEBROW}">Reconhece isto?</p>
          <h2 class="mt-3 text-3xl font-bold tracking-tight text-logo-navy sm:text-4xl">O fim do dia não devia ser a fazer contas.</h2>
          <p class="mt-3 text-slate-600">O que muda quando a loja, o stock e as contas trabalham no mesmo sistema.</p>
        </div>
        <ul class="reveal-group mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          ${join(content.pains, pain)}
        </ul>
      </section>

      <section id="como-funciona" class="flow relative scroll-mt-16 overflow-hidden bg-gradient-to-br from-logo-navy to-logo-ink text-white">
        <div aria-hidden="true" class="dots pointer-events-none absolute inset-0 opacity-[0.04]"></div>
        <div class="relative mx-auto grid max-w-6xl items-center gap-12 px-5 py-20 sm:px-8 lg:grid-cols-[1fr_1.15fr]">
          <div>
            <p class="${EYEBROW}">Como funciona</p>
            <h2 class="mt-3 text-3xl font-bold tracking-tight sm:text-4xl">Uma venda. Tudo actualizado.</h2>
            <p class="mt-3 max-w-md text-slate-300">Quando o caixa fecha uma venda, o stock, a tesouraria, a contabilidade e os relatórios ficam em dia no mesmo instante. Ninguém volta a escrever o mesmo número duas vezes.</p>
            <div class="flow-sale mt-8 max-w-sm rounded-2xl bg-white p-5 text-logo-navy shadow-2xl shadow-black/40">
              <div class="flex items-center justify-between text-xs font-bold uppercase tracking-[0.18em] text-logo-orange"><span class="flex items-center gap-2">${icon('cart', 'h-4 w-4')} ${escape(content.flowSale.label)}</span><span class="text-slate-400">Exemplo</span></div>
              <div class="mt-4 flex items-end justify-between gap-4 border-t border-dashed border-slate-200 pt-4"><span class="text-sm text-slate-600">${escape(content.flowSale.item)}</span><span class="text-2xl font-bold tabular-nums">${escape(content.flowSale.total)}</span></div>
              <div class="flow-pay mt-4 flex items-center justify-center gap-2 rounded-xl bg-emerald-500 py-2.5 text-sm font-semibold text-white">${icon('bolt', 'h-4 w-4')} Venda registada</div>
            </div>
          </div>
          <ol class="relative space-y-3">
            ${join(content.flow, flowTarget)}
          </ol>
        </div>
      </section>

      <section id="modulos" class="mx-auto max-w-6xl scroll-mt-16 px-5 py-20 sm:px-8">
        <p class="${EYEBROW}">Módulos</p>
        <h2 class="mt-3 max-w-2xl text-3xl font-bold tracking-tight text-logo-navy">Do balcão à contabilidade, tudo ligado.</h2>
        <p class="mt-3 max-w-2xl text-slate-600">Uma venda no caixa actualiza o stock, a tesouraria e a contabilidade. Sem folhas de cálculo paralelas nem dados repetidos.</p>
        <div class="reveal-group mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          ${join(content.modules, (m) => card(m))}
        </div>
      </section>

      <section class="overflow-hidden bg-gradient-to-b from-white to-slate-50">
        <div class="mx-auto grid max-w-6xl items-center gap-14 px-5 py-20 sm:px-8 lg:grid-cols-[1fr_1.25fr]">
          <div class="reveal">
            <p class="${EYEBROW}">O caixa por dentro</p>
            <h2 class="mt-3 text-3xl font-bold tracking-tight text-logo-navy">Vender no balcão em segundos.</h2>
            <p class="mt-3 text-slate-600">Leia o código de barras, confira o total com IVA e finalize. O stock e a tesouraria ficam actualizados na mesma venda.</p>
            <ul class="mt-6 space-y-3 text-sm text-slate-700">
              ${join(content.posPoints, tick)}
            </ul>
          </div>
          <div class="scene scene-right reveal">
            <div class="float">
              <div class="tilted-right rounded-2xl bg-logo-navy p-2 shadow-2xl shadow-logo-navy/30 ring-1 ring-black/5">
                <img src="/landing/pos-screen.webp" width="1440" height="900" loading="lazy" alt="Ecrã do caixa (POS) com quatro artigos no carrinho e o total com IVA" class="rounded-lg" />
              </div>
              <div class="mx-auto h-10 w-24 bg-gradient-to-b from-slate-400 to-slate-300"></div>
              <div class="mx-auto h-2.5 w-48 rounded-full bg-slate-300"></div>
            </div>
          </div>
        </div>
      </section>

      <section class="mx-auto max-w-6xl px-5 py-20 sm:px-8">
        <div class="reveal max-w-2xl">
          <p class="${EYEBROW}">Para toda a equipa</p>
          <h2 class="mt-3 text-3xl font-bold tracking-tight text-logo-navy">Feito para quem trabalha todos os dias.</h2>
          <p class="mt-3 text-slate-600">Cada pessoa vê o que precisa para o seu trabalho, com o seu perfil e as suas permissões.</p>
        </div>
        <div class="reveal-group mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          ${join(content.people, photo)}
        </div>
      </section>
${testimonialsSection(content.testimonials)}
      <section class="border-y border-slate-200 bg-slate-50">
        <div class="mx-auto grid max-w-6xl gap-10 px-5 py-20 sm:px-8 lg:grid-cols-2">
          <div>
            <p class="${EYEBROW}">Na loja e fora dela</p>
            <h2 class="mt-3 text-3xl font-bold tracking-tight text-logo-navy">Trabalhe onde estiver.</h2>
            <p class="mt-3 text-slate-600">Os mesmos dados no programa da loja e no navegador. O que se vende no balcão aparece de imediato na gestão.</p>
          </div>
          <div class="reveal-group grid gap-5 sm:grid-cols-2">
            <div class="rounded-2xl bg-white p-6 ring-1 ring-slate-200"><span class="flex h-11 w-11 items-center justify-center rounded-xl bg-logo-navy text-white">${icon('desktop')}</span><h3 class="mt-4 font-semibold text-logo-navy">Programa da loja</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-600">Para o balcão, em Windows: caixa, impressora de talões, gaveta e leitor de código de barras.</p></div>
            <div class="rounded-2xl bg-white p-6 ring-1 ring-slate-200"><span class="flex h-11 w-11 items-center justify-center rounded-xl bg-logo-navy text-white">${icon('globe')}</span><h3 class="mt-4 font-semibold text-logo-navy">No navegador</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-600">Gestão, relatórios e aprovações em qualquer computador ou telemóvel, sem instalar nada.</p></div>
          </div>
        </div>
      </section>

      <section id="seguranca" class="relative scroll-mt-16 overflow-hidden bg-gradient-to-br from-logo-navy to-logo-ink text-white">
        <div aria-hidden="true" class="dots pointer-events-none absolute inset-0 opacity-[0.04]"></div>
        <div class="relative mx-auto max-w-6xl px-5 py-20 sm:px-8">
          <p class="${EYEBROW}">Segurança</p>
          <h2 class="mt-3 max-w-2xl text-3xl font-bold tracking-tight">Os dados da sua empresa, protegidos.</h2>
          <div class="reveal-group mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-5">
            ${join(content.security, (s) => card(s, true))}
          </div>
        </div>
      </section>

      <section class="mx-auto max-w-6xl px-5 py-20 sm:px-8">
        <p class="${EYEBROW}">Como começar</p>
        <h2 class="mt-3 text-3xl font-bold tracking-tight text-logo-navy">Três passos.</h2>
        <ol class="reveal-group mt-10 grid gap-5 md:grid-cols-3">
          ${join(content.steps, (s, i) => `<li class="rounded-2xl border border-slate-200 p-6"><span class="flex h-9 w-9 items-center justify-center rounded-full bg-logo-orange text-sm font-bold text-white">${i + 1}</span><h3 class="mt-4 font-semibold text-logo-navy">${escape(s.title)}</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-600">${escape(s.text)}</p></li>`)}
        </ol>
      </section>

      <section id="perguntas" class="scroll-mt-16 border-t border-slate-200 bg-slate-50">
        <div class="mx-auto grid max-w-6xl gap-10 px-5 py-20 sm:px-8 lg:grid-cols-[1fr_1.6fr]">
          <div>
            <p class="${EYEBROW}">Perguntas frequentes</p>
            <h2 class="mt-3 text-3xl font-bold tracking-tight text-logo-navy">O que os negócios nos perguntam.</h2>
            <p class="mt-3 text-slate-600">Tem outra dúvida? Escreva-nos pelo WhatsApp, por telefone ou por email.</p>
            <a href="${whatsapp}" target="_blank" rel="noopener noreferrer" class="mt-6 inline-flex items-center gap-2 text-sm font-semibold text-logo-orange hover:text-logo-orange-dark">${icon('chat', 'h-5 w-5')} Perguntar pelo WhatsApp</a>
          </div>
          <div class="reveal-group space-y-3">
            ${join(content.faq, question)}
          </div>
        </div>
      </section>

      <section id="contacto" class="scroll-mt-16 px-5 py-20 sm:px-8">
        <div class="relative mx-auto max-w-6xl overflow-hidden rounded-3xl bg-gradient-to-br from-logo-navy to-logo-ink px-6 py-14 text-center text-white sm:px-12">
          ${SWOOSH}
          <div class="relative">
            <h2 class="text-3xl font-bold tracking-tight">Veja o Multicore a funcionar no seu negócio.</h2>
            <p class="mx-auto mt-3 max-w-xl text-slate-300">Fale connosco e marcamos uma demonstração.</p>
            <div class="mt-8 flex flex-col items-center justify-center gap-3 sm:flex-row">
              <a href="${whatsapp}" target="_blank" rel="noopener noreferrer" class="${BTN_MAIN}">${icon('chat', 'h-5 w-5')} WhatsApp</a>
              <a href="${phone}" class="${BTN_GHOST}">${icon('phone', 'h-5 w-5')} ${escape(contact.phoneDisplay)}</a>
              <a href="${mail}" class="${BTN_GHOST}">${icon('mail', 'h-5 w-5')} ${escape(contact.email)}</a>
            </div>
            <address class="mt-8 flex items-center justify-center gap-2 text-sm not-italic text-slate-300">${icon('pin', 'h-5 w-5 shrink-0 text-logo-orange')} ${escape(contact.address)}</address>
          </div>
        </div>
      </section>
    </main>

    <footer class="bg-logo-ink text-slate-400">
      <div class="mx-auto grid max-w-6xl gap-10 px-5 py-14 text-sm sm:px-8 md:grid-cols-[1.4fr_1fr_1fr]">
        <div>
          ${BRAND}
          <p class="mt-4 max-w-xs leading-relaxed">Vendas, stock, tesouraria, contabilidade e recursos humanos num só sistema, feito para negócios em Moçambique.</p>
        </div>
        <div>
          <h2 class="text-xs font-bold uppercase tracking-[0.18em] text-white">Produto</h2>
          <ul class="mt-4 space-y-2.5">
            <li><a href="#como-funciona" class="hover:text-white">Como funciona</a></li>
            <li><a href="#modulos" class="hover:text-white">Módulos</a></li>
            <li><a href="#seguranca" class="hover:text-white">Segurança</a></li>
            <li><a href="#perguntas" class="hover:text-white">Perguntas frequentes</a></li>
            <li><a href="/app/" class="hover:text-white">Entrar no sistema</a></li>
          </ul>
        </div>
        <div>
          <h2 class="text-xs font-bold uppercase tracking-[0.18em] text-white">Contacto</h2>
          <ul class="mt-4 space-y-2.5">
            <li><a href="${whatsapp}" target="_blank" rel="noopener noreferrer" class="inline-flex items-center gap-2 hover:text-white">${icon('chat', 'h-4 w-4 text-logo-orange')} WhatsApp</a></li>
            <li><a href="${phone}" class="inline-flex items-center gap-2 hover:text-white">${icon('phone', 'h-4 w-4 text-logo-orange')} ${escape(contact.phoneDisplay)}</a></li>
            <li><a href="${mail}" class="inline-flex items-center gap-2 break-all hover:text-white">${icon('mail', 'h-4 w-4 shrink-0 text-logo-orange')} ${escape(contact.email)}</a></li>
            <li class="flex items-start gap-2">${icon('pin', 'mt-0.5 h-4 w-4 shrink-0 text-logo-orange')} ${escape(contact.address)}</li>
          </ul>
        </div>
      </div>
      <div class="border-t border-white/10">
        <div class="mx-auto flex max-w-6xl flex-col items-center justify-between gap-2 px-5 py-5 text-xs sm:flex-row sm:px-8">
          <span>© Multicore ERP</span>
          <span>Fotografias: Pexels</span>
        </div>
      </div>
    </footer>

    <div class="fixed bottom-4 right-4 z-50 flex flex-col items-center gap-3 sm:bottom-6 sm:right-6">
      <button id="scroll-up" type="button" hidden aria-label="Voltar ao topo" title="Voltar ao topo" class="${BTN_FLOAT}">${icon('up')}</button>
      <button id="scroll-down" type="button" hidden aria-label="Ir para a secção seguinte" title="Secção seguinte" class="${BTN_FLOAT}">${icon('down')}</button>
      <a href="${whatsapp}" target="_blank" rel="noopener noreferrer" aria-label="Fale connosco pelo WhatsApp" class="whatsapp group relative flex h-14 w-14 items-center justify-center rounded-full bg-[#25d366] text-white shadow-xl shadow-black/25 transition hover:scale-105 focus:outline-none focus-visible:ring-2 focus-visible:ring-[#25d366] focus-visible:ring-offset-2">
        ${WHATSAPP_ICON}
        <span class="pointer-events-none absolute right-full mr-3 hidden whitespace-nowrap rounded-lg bg-logo-navy px-3 py-1.5 text-xs font-semibold text-white opacity-0 shadow-lg transition group-hover:opacity-100 sm:block">Fale connosco</span>
      </a>
    </div>
  </body>
</html>
`;
}
