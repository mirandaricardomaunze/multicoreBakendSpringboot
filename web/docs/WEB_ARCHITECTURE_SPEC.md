# Spec — Arquitectura do manager-web (camadas, desacoplamento, DRY, SRP)

Equivalente web de `manager/docs/CLEAN_ARCHITECTURE_RULES_SPEC.md` e `MODULE_DECOUPLING_SPEC.md`.
Verificado por `npm run harness` (ver [WEB_HARNESS.md](WEB_HARNESS.md)); o `npm run build` falha se uma regra for violada.

## §1 Princípio

A web é um **cliente equivalente ao desktop** (ver `../CONVENTIONS.md`). Cada módulo de páginas é uma ilha:
conhece as camadas partilhadas, nunca outro módulo. O que dois módulos precisam vive **uma vez** numa camada partilhada.

## §2 Camadas e dependências permitidas — ARQ-01, ARQ-02

```
pages/<módulo>/        ecrãs de um card do desktop            → components, hooks, lib, api, auth, contracts, layout
components/domain/     widgets de negócio usados por ≥2 módulos (inventário, suporte, monitorização, loja online)
components/sector/     selectores e pickers dos módulos sectoriais
components/ui/         kit de apresentação, sem negócio         → só lib e layout/modules
hooks/                 estado de sessão e acesso a dados        → lib, api, auth, contracts
api/                   um ficheiro por *ApiClient.java          → auth, contracts, lib
lib/                   funções puras (formatos, números, período, enums) → lib, contracts
```

- **ARQ-01** `pages/A` nunca importa `pages/B` (nem `../B/…` nem `@/pages/B/…`). Se for preciso nos dois, sobe para
  `components/domain`, `hooks` ou `lib`.
- **ARQ-02** cada camada só importa o que a tabela permite. O kit de UI não conhece API, sessão nem páginas.

## §3 Fontes únicas — DRY-01

| Responsabilidade | Fonte única | Nunca redefinir |
|---|---|---|
| Empresa e papel do utilizador (SignedInUser) | `hooks/useAccess.ts` | `useCompanyId`, `useIsAdmin`, `useIsManager`, `useIsSeller` |
| Leitura de números com vírgula/ponto | `lib/number.ts` | `toNum`, `toNumOr0`, `round2`, `uuid` |
| Período dos filtros (TableFilter.periodCombo) | `lib/period.ts` | `PERIOD_OPTIONS`, `inPeriod`, `periodRange` |
| Barra de filtros, abas, diálogos, menu de acções, tabela | `components/ui/*` | `FilterBar`, `Tabs`, `Modal`, `ActionMenu`, `DataTable` |
| Menu flutuante (posição, fecho por Esc/scroll/clique fora) | `components/ui/popover.tsx` | lógica de portal/posicionamento noutro sítio |

Um ficheiro `shared` de um módulo pode **reexportar** uma fonte única (`export { useIsManager } from '@/hooks/useAccess'`),
nunca reimplementá-la.

## §4 Uma responsabilidade por ficheiro — SRP-01

O kit `components/ui/` está dividido por responsabilidade; `index.tsx` só reexporta:

| Ficheiro | Responsabilidade |
|---|---|
| `tokens.ts` | tons semânticos e módulo actual |
| `button.tsx` | botão canónico |
| `fields.tsx` | campos e largura responsiva |
| `filters.tsx` | barra de filtros e selector de período |
| `layout.tsx` | Card, PageHeader, Section, FormGrid, DetailList, Kbd, Logo |
| `tabs.tsx` | abas com excesso em "Mais" |
| `status.tsx` | badges de estado e KPIs |
| `feedback.tsx` | carregar, vazio, erro, aviso, `toastWarning` |
| `table.tsx` | DataTable e Pager |
| `dialogs.tsx` | Modal, ConfirmDialog, ReasonDialog |
| `menu.tsx` | ActionMenu e SelectionBar |
| `popover.tsx` | menu flutuante partilhado |

Nenhum ficheiro do kit passa de **300 linhas**; quando passar, divide-se por responsabilidade.

## §5 Como acrescentar

- **Nova ajuda usada por dois módulos** → `lib/` (pura) ou `hooks/` (estado) ou `components/domain/` (widget). Nunca copiar.
- **Novo componente visual** → no ficheiro do kit da sua responsabilidade (ou ficheiro novo + linha no `index.tsx`).
- **Nova regra** → secção neste spec + regra em `scripts/harness/rules.mjs` com o mesmo ID (as da página pública em
  `scripts/harness/landingRules.mjs`).
- **Mudança na página pública** → ver §6: editar `landing/`, nunca `index.html`.

## §6 Página pública — LAND-01 a LAND-05

A raiz do domínio (`/`) é a página de apresentação; a aplicação fica em `/app/` (`docs/DEPLOY_VPS_SPEC.md`). É uma
**camada isolada**: não conhece a aplicação e a aplicação não a conhece.

```
landing/content.mjs        conteúdo: textos, contactos, módulos, frases do título (só dados, sem HTML)
landing/icons.mjs          caminhos dos ícones
landing/render.mjs         render(content) → index.html (função pura, sem ficheiros nem rede)
scripts/build-landing.mjs  escreve index.html                       npm run landing
index.html                 GERADO — nunca editar à mão
src/landing/main.ts        liga o comportamento aos elementos
src/landing/typewriter.ts  máquina de escrever do título
src/landing/scrollButtons.ts  botões flutuantes de subir e descer
src/landing/attention.ts   barra fixa ao descer, luz do título que segue o rato, sequência «Uma venda. Tudo actualizado.»
src/landing/reveal.ts      cards que aparecem um a um ao descer a página
src/landing/testimonials.ts  slides dos depoimentos (secção ausente enquanto `testimonials` estiver vazio)
src/landing/landing.css    estilos, com Tailwind próprio (tailwind.landing.config.js)
public/landing/*.webp      capturas do sistema e fotografias (Pexels, licença gratuita para uso comercial)
```

- **§6.1 LAND-01 — fonte única.** Mudar o conteúdo em `landing/content.mjs` (ou o HTML em `render.mjs`) e correr
  `npm run landing`. O harness falha enquanto `index.html` for diferente do que `render(CONTENT)` produz.
- **§6.2 LAND-02 — desacoplamento.** `src/landing/` só importa de `src/landing/`; `landing/` só de `landing/`; nenhum
  ficheiro da aplicação importa a página pública. O CSS da página não carrega o da aplicação, nem o contrário.
- **§6.3 LAND-03 — segurança.** Sem `<form>`, `<iframe>`, `<object>` nem `<embed>`. Scripts, estilos e imagens só do
  próprio site; o único script é `/src/landing/main.ts`. Links externos só `https://wa.me/`, `tel:` e `mailto:`,
  com `rel="noopener noreferrer"` quando abrem noutra janela. No script: sem `fetch`, `XMLHttpRequest`, `WebSocket`,
  `eval`, `innerHTML` nem `document.write`. Sem o script a página continua completa (título com a primeira frase,
  WhatsApp como link); os botões de subir e descer só aparecem com ele.
- **§6.4 LAND-04 — imagens.** Cada `<img>` com `alt`, `width` e `height`; cada imagem usada existe em
  `public/landing/` e cada ficheiro dessa pasta é usado.
- **§6.5 LAND-05 — idioma.** O que não se vê é em inglês: classes, ids, atributos `data-*`, nomes de ficheiros,
  funções, variáveis e comentários. O que se vê ou se ouve (textos, `alt`, `aria-label`, `title`, âncoras do URL como
  `#modulos`) é em português de Moçambique.
- **§6.6 Conteúdo verdadeiro.** Só funcionalidades que existem hoje em produção; sem clientes, testemunhos ou números
  inventados. Os pagamentos móveis (M-Pesa, e-Mola) ficam de fora até estarem activos.
- **§6.7 Movimento.** Animações só em CSS ou no `main.ts`; com `prefers-reduced-motion` não há animações. Cada efeito
  é opcional: sem o script a página mostra o mesmo conteúdo, parado e todo visível (a sequência «Como funciona»
  aparece já completa e a faixa de sectores fica estática).

## §7 Gravações sem rede — NET-01

Uma gravação (mutação) corre sempre, mesmo sem rede: `fetch` falha, `http.ts` devolve o erro "servidor inacessível" e
`useAction` mostra-o num aviso; o botão volta a ficar activo. Por omissão o React Query pausa as mutações sem rede, e o
botão ficava a rodar sem sucesso nem erro (relatório de testes de 2026-12-25, Quebras). Por isso o `QueryClient` de
`main.tsx` define `mutations: { networkMode: 'always' }` e nenhum ficheiro usa `networkMode` `'online'` ou `'offlineFirst'`.

## §8 Menus flutuantes e deslocação — MENU-01

Um menu flutuante (`popover.tsx`, usado por Acções e separadores) nunca é mais alto do que o espaço disponível; o resto
desloca-se dentro do menu. Deslocar o próprio menu mantém-no aberto; só a deslocação da página, que move o botão de
origem, o fecha. Antes, qualquer scroll fechava o menu e, numa janela baixa, não se chegava às últimas opções
(relatório de testes de 2026-12-25, Cotações e Encomendas).
