# Spec — Consistência de UI do manager-web

Transposição para a web de `manager/docs/UI_DESIGN_SYSTEM.md`, `UI_CONSISTENCIA_PROFISSIONAL_SPEC.md`,
`UI_TABELAS_UX_SPEC.md` e `UI_UNIFORMITY_AND_ACTION_PLACEMENT_SPEC.md`. Todas as páginas têm o mesmo desenho porque
usam os mesmos componentes do kit (`@/components/ui`). Regras com ID são verificadas pelo harness.

## §1 Página
- **UI-07** Cada página de topo (`pages/<card>/index.tsx`) abre com `<PageHeader>` (badge com a cor do módulo).
- Separadores do desktop → `<Tabs>` + `useTab()`.

## §2 Abas — UI-01
- Só `<Tabs>`. As abas que não cabem na linha passam para **"Mais ▾"** (com contagem); a aba activa fica sempre visível.
- Nunca `role="tab"` feito à mão.

## §3 Filtros e campos em linha — UI-03, UI-05
- Pesquisa (`SearchInput`): cresce para o espaço livre da linha até o texto de ajuda caber, sem empurrar os botões para
  outra linha; sem espaço, o texto termina em "…" e aparece completo na dica (2027-01-02).
- Dinheiro (`fmtMoney`): espaço inseparável antes da moeda, para o "MT" nunca ficar sozinho na linha de baixo. O valor de
  um `KpiCard` encolhe com o cartão até 12 px (`lib/fitText.ts`) antes de passar para outra linha (2027-01-02).
- Filtros de uma lista: `<FilterBar actions={…}>` — pesquisa, selects e datas **na mesma linha**, acções à direita;
  quebra para a linha seguinte quando não cabe.
- Formulários: **uma só grelha** — `<FormGrid>` (ou `.form-flow`, que é a mesma regra e o corpo de todos os modais).
  Colunas de largura igual (mín. 12rem) que se ajustam ao espaço: uma no telemóvel, duas no tablet, três a cinco no
  desktop — todos os campos com a mesma largura, nem esticados nem estreitos. Áreas de texto, tabelas, avisos, pickers
  e grupos ocupam a linha inteira; um campo pede a linha inteira com `containerClassName="field-full"`. Larguras fixas
  (`w-24`, `sm:w-64`…) não valem dentro do formulário. Um botão dentro do formulário ("Adicionar") fica numa célula,
  alinhado com a base dos campos. (2027-01-02) Uma lista com nomes compridos (mais de 17 letras: fornecedor, armazém,
  conta) ocupa sozinha duas colunas, ou a linha inteira no telemóvel — é o `Select` que decide. Um grupo de campos
  (`<div className="form-flow">` dentro do formulário) usa as colunas do formulário. As linhas têm a altura do
  conteúdo: num diálogo cheio nada se desenha por cima da tabela.
- **UI-08** Campos nunca numa grelha de colunas feita à mão (`grid sm:grid-cols-2…`) nem com `col-span` próprio.
- Rodapé dos modais: `Cancelar`/`Fechar` em contorno primeiro, a acção principal no fim (primária; `success` para
  aprovar/pagar/receber; `danger` para destruir). Verificado pelo agente de formulários.
- **UI-05** Dois ou mais campos seguidos nunca ficam empilhados num `<div>` sem `flex`/`grid`/`form-flow`.
- Numa linha (`flex`), um campo sem largura explícita usa a largura do conteúdo (nunca 100%) — regra global em `src/index.css`;
  no telemóvel os campos de uma linha que quebra dividem-na por igual (dois por linha).
- Larguras fixas (`w-40`, `w-64`…) valem a partir de `sm`; no telemóvel o kit faz o campo crescer (dois por linha).
- **UI-03** Altura canónica dos campos (`h-control`, segue a densidade). Nunca `h-8/h-9/h-10` em `Input/Select/SearchInput`.
- Período: sempre `PERIOD_OPTIONS` de `lib/period` (mesmas opções em todos os ecrãs).

## §4 Acções
- **Nunca acções dentro das linhas** (nem botões, nem "⋮"). Em todas as tabelas: clica-se na linha para a seleccionar
  (fica realçada; clicar de novo tira a selecção) e as acções estão no menu **"Acções ▾"** da barra da tabela, com
  "Seleccionada: …" no topo e "Ver detalhes" em primeiro. Duplo clique na linha = Ver detalhes.
- É automático no `DataTable`: a coluna `actions` continua a declarar os botões da linha, mas a tabela leva-os para o
  menu (também desembrulha `ActionMenu`/`RowMenu`). Só fica na linha uma coluna com controlos que não são botões
  (interruptor, campo de quantidade).
- Páginas que gerem a sua selecção (`selectedKey`) com `<SelectionBar inline>` / `<ActionMenu>` próprios mantêm-nos.
- **UI-09** A acção principal da linha (Faturar, Liquidar, Aprovar, Converter) vai em `<SelectionBar primary={…}>`:
  com uma linha seleccionada a que se aplica, fica à vista como botão ao lado de "Acções ▾"; senão fica no menu,
  inactiva. Continua fora das linhas (2026-12-25: quase tudo obrigava a abrir o menu). Nas tabelas sem selecção
  própria é automático: o primeiro botão `primary`/`success` activo da coluna de acções da linha seleccionada (Pagar,
  Receber, Encomendar, Faturar) fica à vista ao lado de "Acções ▾" e sai do menu.
- **SD-UI-01** Uma acção que o utilizador não pode fazer por uma razão que ele deve conhecer leva `disabledReason`: o
  `Button` fica inactivo com a razão como dica, e no menu "Acções" a razão aparece por baixo do texto. Aprovar e
  rejeitar usam sempre `disabledReason={selfApproval(criador)}` (`useSelfApproval`, `hooks/useAccess.ts`), porque quem
  criou o documento não o decide (`docs/PERMISSOES_PROFISSIONAIS_SPEC.md` §3.6). `disabled` fica para "não se aplica"
  (nada seleccionado, outro estado) e, nesse caso, a razão não aparece.
- Destrutivas a vermelho com verbo explícito; confirmação com `ConfirmDialog`/`ReasonDialog`.
- **UI-02** Nunca `window.confirm/alert/prompt`.

## §5 Responsividade
- **UI-04** Grelhas com várias colunas têm sempre prefixo de breakpoint (`grid-cols-1 sm:grid-cols-2`).
- Tabelas largas: número, cliente, estado e total ficam sempre à vista; as colunas secundárias (impressões, origem,
  negócio, tipo…) levam `wideOnly` e só aparecem quando a tabela inteira cabe no cartão (a tabela mede-se: `components/ui/tableFit.ts`,
  segue o espaço real deixado pelo menu lateral, 2026-12-26), para não haver colunas fora do ecrã; continuam
  na ficha "Ver detalhes". Se mesmo sem as colunas secundárias a tabela não couber (tablet), passa à lista de cartões
  do telemóvel, com todos os campos à vista; volta a tabela quando o cartão tiver a largura que ela precisava (2026-12-27). O agente de browser acusa colunas fora do ecrã (`npm run agent -- --viewports=short`,
  janela de 980×535).
- Cabeçalho e indicadores compactos: `PageHeader` baixo (sem subtítulo abaixo de 700 px de altura) e `KpiGrid` numa só
  linha a partir de 768 px, para a tabela ou o formulário começarem alto num ecrã baixo.
- Tabelas: lista de cartões abaixo de `md` (título + estado no topo do cartão; outra coluna sobe com `mobileBadge`, sai com `hideOnMobile`); tabelas cruas dentro de `overflow-x-auto`.
- Grelhas de edição largas por natureza (orçamento com 12 meses): `data-wide-grid` na `<table>`, dentro de
  `overflow-x-auto`, com a primeira coluna fixa (`sticky left-0`) para não perder a linha ao deslizar; o agente de
  browser não as conta como colunas fora do ecrã (2026-12-26).
- `FilterBar` no telemóvel: grelha de duas colunas; pesquisa e campos de texto ocupam a linha inteira.
- Telemóvel, linhas de botões e campos (2027-01-01): botões e menus com texto dividem a linha por igual com os campos
  (dois por linha, ou a linha toda quando o texto é longo); um grupo de botões ocupa a linha inteira e quebra; nenhum
  botão passa da largura do ecrã (texto longo termina em "…"). Nas barras das tabelas e da `FilterBar` os botões
  mantêm o texto; só os cabeçalhos da página, dos cartões e das secções ficam só com ícones. O agente de browser
  acusa controlos fora do ecrã e alturas diferentes na mesma linha.
- **UI-14** Campo de data sempre com rótulo: sem ele, o Android mostra-o vazio (células de grelhas de edição à parte).
- Diálogos: folha inferior no telemóvel, botões sempre visíveis no rodapé.
- Barra de cobrança do POS ("Finalizar Venda"): abaixo de `lg` o catálogo fica por cima do carrinho, por isso a barra
  é `fixed` no fundo do ecrã (não `sticky`: presa ao cartão do carrinho, saía do ecrã ao ver o catálogo) e mostra o
  total; um espaço `lg:hidden` no fim da página deixa ver o carrinho por cima dela. A partir de `lg` faz parte da
  coluna do carrinho (2026-12-26).
- Venda do POS a partir de `lg`: o ecrã tem a altura da janela e só deslizam a lista de produtos e a lista do carrinho;
  totais, "Venda a Crédito" e "Finalizar Venda" ficam sempre à vista (a mesma regra do desktop,
  `docs/POS_LAYOUT_RESPONSIVO_SPEC.md`). O POS não mostra a StatusBar. O preço do produto nunca parte a moeda para a
  linha de baixo (2027-01-02).
- **UI-11** Tabela e detalhe do registo escolhido lado a lado só a partir de `xl`: abaixo disso o detalhe fica por
  baixo da tabela e, numa janela baixa, fora de vista. A grelha leva o `ref` de `useRevealDetail(selectedId)`
  (`components/ui/reveal.ts`): ao escolher uma linha, o detalhe desliza para a vista quando começa abaixo do ecrã
  (Talho, Consignação, Levantamentos, Listas de preços, Variantes, Agenda de encomendas, Subscrições, Obras;
  2026-12-26). Vale para as duas formas da grelha: colunas medidas (`xl:grid-cols-[…]`) e metades (`xl:grid-cols-2`).

## §6 Texto e ícones
- Textos em PT-MZ (ortografia pré-1990: Acção, Actualizar, Seleccione). Códigos de enum traduzidos por `lib/enumLabels`.
- **UI-06** Sem emojis em nenhum ficheiro da aplicação — ícones `react-icons/hi2`; avisos com `toastWarning()` (§12).
- Ícones responsivos: o ícone de um botão acompanha o tamanho da letra do botão (1.1em). Nas barras de acções
  (`.btn-collapse`: cabeçalho da página, cabeçalho dos cartões e secções, acções da `FilterBar`), abaixo de 640px os
  botões com ícone e texto ficam só com o ícone; o texto continua para leitores de ecrã e como dica (`title`).
- **UI-12** Todo o botão com texto tem ícone (2026-12-27). Sem `icon`, o `Button` usa o ícone da acção que a primeira
  palavra do texto nomeia (`components/ui/buttonIcons.tsx`, o mesmo vocabulário do desktop `ButtonIconDefaults`);
  `icon={null}` tira-o. Um texto literal que começa por uma palavra fora do vocabulário precisa de `icon` explícito
  ou de entrar no vocabulário. Excepções: valores e escolhas, não acções ("Hoje", "+1", "Tudo", "Exacto").
- Tamanhos iguais no telemóvel e tablet: abaixo de 1024px (ou em ecrã táctil) os botões `xs` ganham a altura dos
  campos (`--control-h`), para botões, selects e inputs de uma barra ficarem do mesmo tamanho; `DateRangeFields`
  divide a linha em partes iguais no telemóvel.

## §7 Cartões de indicadores (KpiCard, pedido do dono 2027-01-01)
- Cada cartão tem a cor da sua métrica: fundo suave (gradiente da cor para a superfície), ícone em bloco sólido da cor
  com ícone branco, rótulo e faixa lateral na mesma cor; no tema escuro o fundo é a cor a 12%. Um alerta com valor
  (vermelho, âmbar, laranja) ganha ainda um contorno da cor. Substitui, na web, a faixa cinzenta fora dos alertas
  (KFC-08 do desktop).
- Altura para os dados caberem inteiros: mínimo 84 px (painel 104 px); rótulo e dica até duas linhas, valor nunca
  cortado (passa à linha seguinte). No telemóvel o ícone fica por cima do texto, para o valor ter a largura toda.

## §8 Detalhes de um registo
- "Ver detalhes" (menu Acções ou duplo clique) abre a **ficha de detalhes** — a da página, quando ela tem a sua
  (cliente, colaborador), senão a ficha genérica: título (a primeira coluna que não seja o ID), estado em destaque, todos os campos numa grelha de
  etiquetas (1/2/3 colunas conforme o espaço do diálogo; um valor nunca se parte ao meio) e as acções da linha no rodapé, com nome (até 3 à vista, mais num menu
  "Acções"). No telemóvel a ficha abre como folha inferior.
- Documentos acrescentam artigos e totais com `details={…}` de `components/domain/documentDetails` (faturas, notas
  de crédito/débito, cotações, compras, encomendas a fornecedor, transferências) — `DocumentLines` (tabela no ecrã
  largo, cartões no telemóvel) e `DetailTotals` (total e saldo em destaque).
- Tabelas de edição (`dense`) e as que não fazem sentido abrir (`details={false}`) não têm ficha.

## §10 Linhas de documentos
- O mesmo artigo nunca fica em duas linhas: ao adicioná-lo outra vez (pesquisa, código de barras, botão Adicionar ou
  escolha no select de uma linha) a quantidade da linha existente é somada e aparece o aviso "… já estava na lista:
  quantidade actualizada para N". Uma só função: `addOrMergeLine` de `components/domain/lines`.
- Faturas de compra: só se juntam linhas do mesmo artigo com o mesmo lote, validade e série (lotes diferentes ficam
  separados). Linhas com preço fixo (vindas de cotação) não se juntam.

## §11 Guia rápido (ajuda integrada)
- `/ajuda` — ícone "?" no topo e "Guia rápido" no fim do menu, em todos os perfis. Mostra as regras comuns e só os
  módulos do perfil (mesma regra do menu: `useMenuModules`); imprime numa folha.
- O texto está em `pages/ajuda/content.ts` com os nomes exactos dos botões: ao mudar um botão ou um fluxo, actualizar
  o guia no mesmo trabalho.

## §12 Avisos (toasts)
- Um só desenho (`components/ui/toaster.tsx`, montado uma vez em `main.tsx`): ícone e cor pelo tipo, título
  (Concluído · Não foi possível concluir · Atenção · Informação), mensagem, botão Fechar e barra do tempo que falta
  (pára com o rato por cima). **UI-10** Canto inferior esquerdo, acima da barra de estado: os botões ficam sempre à
  direita (topo da página, rodapé dos diálogos de pagamento e fecho de caixa) e os avisos não os tapam (2026-12-25);
  no telemóvel ocupa a largura do ecrã e fica acima do rodapé dos diálogos (2027-01-02).
- Nas páginas: `toast.success(…)`, `toast.error(…)`, `toast(…)` (informação) e `toastWarning(…)`. Nunca `icon:` nem
  estilos próprios — o aspecto vem do kit. Erros ficam 7 s, avisos 6 s, informação 5 s, sucesso 4 s.
- Todo o aviso desaparece sozinho (excepto "A processar…", que a página fecha) ou pelo botão Fechar. Num ecrã táctil,
  tocar no aviso fecha-o, e o tempo continua depois de qualquer toque (o toque simula a entrada do rato, mas nunca a
  saída). O `<Toaster>` e o `useToaster()` usam as mesmas `TOAST_OPTIONS`: cada um marca os seus temporizadores.
- **Sem emojis em lado nenhum** (UI-06 verifica todos os ficheiros de `src/`), nem nos emails do servidor.

## §13 Pedidos ao servidor (feedback e tempo limite)
- Cada botão que grava usa `loading` (gira e fica bloqueado); cada lista usa `loading`/`QueryState` ("A carregar…").
- Indicador global (`components/domain/RequestActivityBar.tsx`, montado em `main.tsx`), alimentado por `api/activity.ts`:
  barra laranja no topo quando há pedido em curso há mais de 400 ms; aos 10 s, "O servidor está a demorar, aguarde…".
- Tempo limite no `api/http.ts`: 30 s; 180 s em cópias de segurança, SAF-T, assistente, PDFs, ficheiros e email
  (`timeoutMs` por pedido quando for preciso). Ao esgotar: 408, sem repetição automática; leitura → "Sem resposta do
  servidor. Verifique a ligação…"; gravação → "A operação pode ter sido registada: confirme na lista antes de a repetir."

## §14 Permissões por perfil (decisão do responsável, 2026-12-26)
- O servidor é a fonte da regra (`ApiRolePolicy` + `SellerWritePolicy`, docs/API_ROLE_POLICY_COVERAGE_SPEC.md); o ecrã
  só não oferece o que seria recusado.
- **Página fora do menu do perfil** (endereço escrito à mão, link antigo): `ModuleRoute` mostra "Sem permissão para
  ver esta página" e o nome do módulo, sem abrir a página. Não há zeros nem "Sem registos" de pedidos recusados.
  Um módulo do menu desligado no perfil de actividade da empresa diz que não está activo.
- **Botões:** o Vendedor só vê as acções de criar que o servidor lhe permite (venda no POS, cotação nova e conversão
  em encomenda, encomenda nova, cliente novo, guia de levantamento); editar, apagar, cancelar, anular, aprovar,
  faturar e movimentos de caixa ficam escondidos (`useCanChangeRecords()` em `hooks/useAccess.ts`). Nos módulos
  sectoriais e no CRM o Vendedor só consulta.
- **Custos:** o servidor não envia o preço de compra nem custos a quem não é Gestor; as colunas de custo não aparecem
  ao Vendedor.
- **Recusa (403):** a mensagem do servidor é mostrada tal como vem: "Sem permissão. O seu perfil não pode <acção>.
  Peça a um Gestor ou Administrador."

## §15 Controlos reutilizáveis — UI-13 (2027-01-01)

Botões, campos, listas e caixas de escolha vêm do kit `components/ui`, nunca de um `<button>`, `<input>`, `<select>` ou
`<textarea>` escrito no ecrã. Assim todos têm o mesmo aspecto, foco, estado desactivado e tamanho, e uma correcção no kit
chega a todos os ecrãs (DRY).

| Necessidade | Componente |
|---|---|
| Acção | `Button` (com `icon`, UI-12) |
| Texto, número, data | `Input` (sem `label` numa célula de tabela: dar `aria-label`) |
| Lista de opções | `Select` |
| Texto longo | `Textarea` |
| Sim/não com texto | `Checkbox`; numa linha de tabela, `RowCheckbox` |
| Uma opção entre poucas (período, vista, filtro, forma de pagamento) | `Segmented` |
| Cartão que se escolhe (perfil, método de pagamento) | `ChoiceTile` |
| Cartão que abre um ecrã (números do painel) | `LinkCard` |
| Escolher um ficheiro | `FileButton` |

Excepções fechadas (desenho único, lista em `RAW_CONTROL_FILES` da regra): a moldura da aplicação (`layout/`), o login, o
assistente de registo de empresa (passos) e a grelha táctil do POS. Um ecrã novo não entra nesta lista: se o kit não tem o
controlo, acrescenta-se ao kit.

## §9 Excepções
Uma excepção tem de ser explícita e justificada na linha anterior:
`{/* harness-allow: UI-04 barra de cobrança do POS: dois botões lado a lado também no telemóvel */}`
