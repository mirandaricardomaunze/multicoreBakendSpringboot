# Harness — manager-web

Equivalente web dos `*HarnessTest` do manager (`backend/src/test/java/.../architecture`).

## Correr
```bash
npm run harness   # só as regras
npm run check     # type-check + regras
npm run build     # type-check + regras + build (falha se alguma regra falhar)
```

## Critérios de verificação

| ID | Regra | Spec |
|---|---|---|
| ARQ-01 | módulos de páginas não se importam entre si | WEB_ARCHITECTURE_SPEC §2 |
| ARQ-02 | cada camada só importa das camadas permitidas | WEB_ARCHITECTURE_SPEC §2 |
| DRY-01 | ajudas canónicas definidas uma só vez | WEB_ARCHITECTURE_SPEC §3 |
| SRP-01 | ficheiros do kit ≤ 300 linhas | WEB_ARCHITECTURE_SPEC §4 |
| UI-01 | abas só com `<Tabs>` | WEB_UI_CONSISTENCY_SPEC §2 |
| UI-02 | sem `window.confirm/alert/prompt` | WEB_UI_CONSISTENCY_SPEC §4 |
| UI-03 | altura canónica dos campos | WEB_UI_CONSISTENCY_SPEC §3 |
| UI-04 | grelhas responsivas | WEB_UI_CONSISTENCY_SPEC §5 |
| UI-05 | campos em linha, nunca empilhados | WEB_UI_CONSISTENCY_SPEC §3 |
| UI-06 | sem emojis | WEB_UI_CONSISTENCY_SPEC §6 |
| UI-07 | `<PageHeader>` em cada página | WEB_UI_CONSISTENCY_SPEC §1 |
| UI-09 | acção principal da linha à vista (`SelectionBar primary`) | WEB_UI_CONSISTENCY_SPEC §4 |
| UI-10 | avisos no canto inferior esquerdo | WEB_UI_CONSISTENCY_SPEC §12 |
| UI-11 | tabela + detalhe: escolher uma linha mostra o detalhe (`useRevealDetail`) | WEB_UI_CONSISTENCY_SPEC §5 |
| SD-UI-01 | aprovar e rejeitar inactivos, com a explicação, para quem criou o documento | WEB_UI_CONSISTENCY_SPEC §4 |
| PC-UI-01 | perfis: matriz área × acção vinda do servidor, só do Administrador, com a origem e as diferenças | `docs/PERMISSOES_PROFISSIONAIS_SPEC.md` §5.6 |
| NET-01 | gravações sem rede respondem com erro | WEB_ARCHITECTURE_SPEC §7 |
| MENU-01 | menus abertos ao deslocar o próprio menu | WEB_ARCHITECTURE_SPEC §8 |
| LAND-01 | `index.html` gerado de `landing/` (fonte única) | WEB_ARCHITECTURE_SPEC §6.1 |
| LAND-02 | página pública e aplicação desacopladas | WEB_ARCHITECTURE_SPEC §6.2 |
| LAND-03 | página pública sem formulários nem recursos de terceiros | WEB_ARCHITECTURE_SPEC §6.3 |
| LAND-04 | imagens com `alt`, largura e altura, sem faltas nem sobras | WEB_ARCHITECTURE_SPEC §6.4 |
| LAND-05 | código da página pública em inglês | WEB_ARCHITECTURE_SPEC §6.5 |

## Estrutura
- `scripts/harness/run.mjs` — lê `src/` (e, nas regras LAND, `index.html`, `landing/` e `public/landing/`), corre as regras, imprime ✓/✗ por regra e sai com 1 se houver violações.
- `scripts/harness/rules.mjs` — uma regra por objecto `{ id, spec, title, check }`. Acrescentar uma regra = um objecto novo
  + a secção correspondente no spec.
- Excepção pontual: `harness-allow: <ID> <motivo>` na linha da violação ou na anterior.

## Agente de browser (testes de ponta a ponta)

`npm run agent` abre a aplicação num Chrome/Edge sem janela, entra com a conta de desenvolvimento e navega como um
utilizador: todos os módulos do menu e todas as abas (incluindo as do "Mais"). Requer o backend e o `npm run dev` a correr.

Por cada ecrã verifica:
- erros da consola e excepções JavaScript;
- pedidos `/api` que falham (≥ 400);
- ecrãs de erro da aplicação ("Não foi possível concluir", "Página não encontrada");
- página a transbordar na horizontal;
- KPIs com o valor cortado.

Opções: `--mobile` (também 390 px), `--dark` (também tema escuro), `--viewports=desktop,tablet,mobile`, `--only=stock,hr`. O POS só entra com `--only=pos`
(abre o turno de caixa). Credenciais por `AGENT_USER` / `AGENT_PASSWORD`; outro browser por `AGENT_BROWSER`.

Com `AGENT_USER` de outro perfil percorre só o menu que esse utilizador vê (ex.: `AGENT_USER=joao AGENT_PASSWORD=... npm run agent`)
— é assim que se apanham pedidos que o perfil não pode fazer (403).

Resultado em `screenshots/<data>/`: `index.html` (galeria com as capturas, problemas a vermelho) e `report.json`.
Sai com código 1 se encontrar problemas. A pasta `screenshots/` não vai para o git.

### Testes de operações

`npm run agent:forms` abre cada formulário da aplicação (descobre os botões Novo…/Nova… de cada página e separador),
mede os campos (finos < 140px ou esticados > 440px são erro), procura o que sai do ecrã e confere o rodapé; fecha sem gravar.

`npm run agent:flows` faz as operações principais como um utilizador — preenche os formulários pela etiqueta dos campos,
clica nos botões pelo texto (incluindo os menus "Acções" e "⋮") e confirma pelo aviso e pela lista:

| Operação | Verifica |
|---|---|
| `cliente` — Clientes › Novo Cliente | aviso "criado" e o cliente aparece na pesquisa |
| `produto` — Stock › Registar Produto | aviso "registado" e o produto aparece nos artigos da Nova Fatura |
| `fatura` — Vendas › Nova Fatura | aviso com o número e a fatura na lista |
| `recibo` — Liquidar (RC) | aviso "Recibo emitido" e a fatura fica "Pago" |
| `pdf` — Imprimir PDF (A4) | o servidor devolve um PDF |
| `devolucao` — Devolução de venda | nota de crédito emitida (aviso) |
| `aprovacao` — fatura com desconto de 15 % | fica à espera de aprovação; aprovada em Aprovações, sai do estado de espera |
| `compra` — encomenda a fornecedor + Receber | o produto entra no stock do armazém |
| `cotacao` — Cotações › Aceite › Converter em Encomenda › Pedidos | a encomenda passa pelos passos que o estado pedir (aprovação, separação) e fica faturada |
| `transferencia` — Stock › Transferências | rascunho, submeter, concluir separação, aprovar e, se ficar em trânsito, receber |
| `inventario` — Stock › Inventário Físico | abre sessão, conta um artigo (pelo SKU) com +1, fecha e acerta, e confirma que a sessão aparece em Vendas › Movimentos como "Inventário"; cancela antes as sessões "Agente Teste" que um teste anterior deixou abertas |
| `lancamento` — Contabilidade › Diário › Novo Lançamento | débito numa conta de caixa (11…) e crédito numa de proveitos (7…); aparece no Diário |
| `notadebito` — Vendas › Notas de Débito | emite uma nota sobre a fatura do teste (frete 200 MT + IVA) e aprova-a |
| `periodo` — Contabilidade › Períodos | fecha o mês aberto mais antigo da lista, confirma que um lançamento com essa data é recusado e reabre o mês (sempre, mesmo se falhar) |
| `salario` — RH › Recibos de Salário | gera o recibo de um colaborador num mês de 2027 ainda livre, aprova e marca pago |
| `ferias` — Área pessoal + RH › Férias | o colaborador pede férias e vê o pedido; o gestor aprova |
| `pos` — POS | abre o caixa (se estiver fechado), vende, e fecha só o caixa que abriu |
| `vendedor` — Configurações › Utilizadores + login | cria (uma vez) a conta `agente.vendedor`, faz o primeiro login pelo ecrã real com troca de senha obrigatória, emite uma cotação e confirma que "Nova Fatura" não aparece (faturar no back office é de gestão) |

Cada operação regista também os avisos mostrados e a mensagem do servidor de cada pedido recusado.
Contas: `AGENT_USER`/`AGENT_PASSWORD` (gestão) e `AGENT_EMPLOYEE_USER`/`AGENT_EMPLOYEE_PASSWORD` (colaborador, por omissão a conta
de demonstração do `DemoEnterpriseDataSeeder`). Empresa: `AGENT_COMPANY_ID` ou a de menor id.

**Grava dados reais** (prefixo "Agente Teste"): usar só em desenvolvimento/teste. Opções: `--only=cliente,fatura`, `--mobile`.
Também regista os pedidos de escrita à API (método, URL, estado) de cada operação. Resultado em
`screenshots/<data>-operacoes/`. O código comum aos dois agentes (browser, login, capturas, galeria) está em
`scripts/browser-agent/browser.mjs`.

