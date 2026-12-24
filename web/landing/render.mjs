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
const EYEBROW = 'text-xs font-bold uppercase tracking-[0.2em] text-logo-orange';
const SWOOSH = '<svg aria-hidden="true" viewBox="40 100 180 60" class="pointer-events-none absolute -right-40 bottom-0 w-[56rem] text-logo-orange opacity-[0.10]"><path d="M44 150 Q152 146 216 106 Q176 168 44 150 Z" fill="currentColor"/></svg>';
const BRAND = '<a href="/" class="flex items-center gap-3"><img src="/logo.svg" alt="" width="40" height="40" class="h-10 w-10 rounded-[10px] ring-1 ring-white/15" /><span class="leading-tight"><span class="block text-[15px] font-extrabold tracking-[0.22em] text-white">MULTICORE</span><span class="block text-xs font-medium text-slate-400">ERP <span class="text-logo-orange">Profissional</span></span></span></a>';
const WHATSAPP_ICON = '<svg aria-hidden="true" class="h-7 w-7" viewBox="0 0 24 24"><path d="M12 3a9 9 0 0 0-7.8 13.5L3 21l4.6-1.2A9 9 0 1 0 12 3z" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"/><path fill="currentColor" d="M9.2 8.3c.2-.4.5-.4.8-.4h.5c.2 0 .4.1.5.4l.6 1.5c.1.2 0 .5-.1.7l-.5.6c.6 1.1 1.5 2 2.6 2.6l.6-.5c.2-.2.5-.2.7-.1l1.5.6c.3.1.4.3.4.5v.5c0 .3 0 .6-.4.8-.6.4-1.4.5-2.1.3-2.4-.7-4.3-2.6-5-5-.2-.7-.1-1.5.3-2.1z"/></svg>';

const card = ({ icon: name, title, text }, dark = false) => dark
  ? `<div class="card-3d rounded-2xl bg-white/[0.04] p-6 ring-1 ring-white/10"><span class="flex h-11 w-11 items-center justify-center rounded-xl bg-logo-orange/15 text-logo-orange ring-1 ring-logo-orange/30">${icon(name)}</span><h3 class="mt-4 font-semibold text-white">${escape(title)}</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-400">${escape(text)}</p></div>`
  : `<div class="card-3d rounded-2xl border border-slate-200 bg-white p-6 hover:shadow-xl"><span class="flex h-11 w-11 items-center justify-center rounded-xl bg-logo-orange/10 text-logo-orange">${icon(name)}</span><h3 class="mt-4 font-semibold text-logo-navy">${escape(title)}</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-600">${escape(text)}</p></div>`;

const photo = ({ photo: name, alt, title, text }) =>
  `<figure class="photo-3d group relative overflow-hidden rounded-2xl bg-slate-200"><img src="/landing/photo-${name}.webp" width="1100" height="733" loading="lazy" alt="${escape(alt)}" class="aspect-[4/3] h-full w-full object-cover transition duration-700 group-hover:scale-105 sm:aspect-[3/4]" /><figcaption class="absolute inset-x-0 bottom-0 bg-gradient-to-t from-logo-ink/95 via-logo-ink/60 to-transparent p-5 pt-16 text-white"><span class="text-xs font-bold uppercase tracking-[0.18em] text-logo-orange">${escape(title)}</span><span class="mt-1 block text-sm leading-relaxed text-slate-200">${escape(text)}</span></figcaption></figure>`;

const tick = (text) =>
  `<li class="flex gap-3"><span class="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-logo-orange/15 text-logo-orange">${icon('check', 'h-3.5 w-3.5')}</span>${escape(text)}</li>`;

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
    <header class="relative overflow-hidden bg-gradient-to-br from-logo-navy to-logo-ink text-white">
      <div aria-hidden="true" class="dots pointer-events-none absolute inset-0 opacity-[0.05]"></div>
      <div aria-hidden="true" class="pointer-events-none absolute -bottom-64 -right-40 h-[40rem] w-[40rem] rounded-full bg-logo-orange/15 blur-3xl"></div>
      ${SWOOSH}
      <nav class="relative mx-auto flex max-w-6xl items-center justify-between px-5 py-5 sm:px-8" aria-label="Principal">
        ${BRAND}
        <div class="flex items-center gap-1 sm:gap-2">
          <a href="#modulos" class="hidden rounded-lg px-3 py-2 text-sm text-slate-300 hover:text-white md:inline">Módulos</a>
          <a href="#seguranca" class="hidden rounded-lg px-3 py-2 text-sm text-slate-300 hover:text-white md:inline">Segurança</a>
          <a href="#contacto" class="hidden rounded-lg px-3 py-2 text-sm text-slate-300 hover:text-white md:inline">Contacto</a>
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

    <main>
      <section id="modulos" class="mx-auto max-w-6xl scroll-mt-6 px-5 py-20 sm:px-8">
        <p class="${EYEBROW}">Módulos</p>
        <h2 class="mt-3 max-w-2xl text-3xl font-bold tracking-tight text-logo-navy">Do balcão à contabilidade, tudo ligado.</h2>
        <p class="mt-3 max-w-2xl text-slate-600">Uma venda no caixa actualiza o stock, a tesouraria e a contabilidade. Sem folhas de cálculo paralelas nem dados repetidos.</p>
        <div class="reveal mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          ${join(content.modules, (m) => card(m))}
        </div>
        <div class="mt-10 rounded-2xl bg-slate-50 p-6 ring-1 ring-slate-200">
          <h3 class="font-semibold text-logo-navy">Módulos para o seu sector</h3>
          <ul class="mt-4 flex flex-wrap gap-2">${join(content.sectors, (s) => `<li class="rounded-full bg-white px-3 py-1.5 text-sm text-slate-700 ring-1 ring-slate-200">${escape(s)}</li>`)}</ul>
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
        <div class="reveal mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          ${join(content.people, photo)}
        </div>
      </section>

      <section class="border-y border-slate-200 bg-slate-50">
        <div class="mx-auto grid max-w-6xl gap-10 px-5 py-20 sm:px-8 lg:grid-cols-2">
          <div>
            <p class="${EYEBROW}">Na loja e fora dela</p>
            <h2 class="mt-3 text-3xl font-bold tracking-tight text-logo-navy">Trabalhe onde estiver.</h2>
            <p class="mt-3 text-slate-600">Os mesmos dados no programa da loja e no navegador. O que se vende no balcão aparece de imediato na gestão.</p>
          </div>
          <div class="grid gap-5 sm:grid-cols-2">
            <div class="rounded-2xl bg-white p-6 ring-1 ring-slate-200"><span class="flex h-11 w-11 items-center justify-center rounded-xl bg-logo-navy text-white">${icon('desktop')}</span><h3 class="mt-4 font-semibold text-logo-navy">Programa da loja</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-600">Para o balcão, em Windows: caixa, impressora de talões, gaveta e leitor de código de barras.</p></div>
            <div class="rounded-2xl bg-white p-6 ring-1 ring-slate-200"><span class="flex h-11 w-11 items-center justify-center rounded-xl bg-logo-navy text-white">${icon('globe')}</span><h3 class="mt-4 font-semibold text-logo-navy">No navegador</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-600">Gestão, relatórios e aprovações em qualquer computador ou telemóvel, sem instalar nada.</p></div>
          </div>
        </div>
      </section>

      <section id="seguranca" class="relative scroll-mt-6 overflow-hidden bg-gradient-to-br from-logo-navy to-logo-ink text-white">
        <div aria-hidden="true" class="dots pointer-events-none absolute inset-0 opacity-[0.04]"></div>
        <div class="relative mx-auto max-w-6xl px-5 py-20 sm:px-8">
          <p class="${EYEBROW}">Segurança</p>
          <h2 class="mt-3 max-w-2xl text-3xl font-bold tracking-tight">Os dados da sua empresa, protegidos.</h2>
          <div class="reveal mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-5">
            ${join(content.security, (s) => card(s, true))}
          </div>
        </div>
      </section>

      <section class="mx-auto max-w-6xl px-5 py-20 sm:px-8">
        <p class="${EYEBROW}">Como começar</p>
        <h2 class="mt-3 text-3xl font-bold tracking-tight text-logo-navy">Três passos.</h2>
        <ol class="reveal mt-10 grid gap-5 md:grid-cols-3">
          ${join(content.steps, (s, i) => `<li class="rounded-2xl border border-slate-200 p-6"><span class="flex h-9 w-9 items-center justify-center rounded-full bg-logo-orange text-sm font-bold text-white">${i + 1}</span><h3 class="mt-4 font-semibold text-logo-navy">${escape(s.title)}</h3><p class="mt-1.5 text-sm leading-relaxed text-slate-600">${escape(s.text)}</p></li>`)}
        </ol>
      </section>

      <section id="contacto" class="scroll-mt-6 px-5 pb-20 sm:px-8">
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
          </div>
        </div>
      </section>
    </main>

    <footer class="border-t border-slate-200">
      <div class="mx-auto flex max-w-6xl flex-col items-center justify-between gap-3 px-5 py-8 text-sm text-slate-500 sm:flex-row sm:px-8">
        <span>© Multicore ERP · Fotografias: Pexels</span>
        <a href="/app/" class="font-medium text-logo-navy hover:text-logo-orange">Entrar no sistema</a>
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
