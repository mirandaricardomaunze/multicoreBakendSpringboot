# SPEC — Permissões profissionais: separação de funções, registo de recusas e perfis configuráveis

Status: **canonical** · Decisões do responsável de 2026-12-27
Harness: [PERMISSOES_PROFISSIONAIS_HARNESS.md](PERMISSOES_PROFISSIONAIS_HARNESS.md)
Goals: GOAL-022 (separação de funções), GOAL-023 (registo de recusas), GOAL-024 (perfis configuráveis)

Base: a política por perfil em vigor ([API_ROLE_POLICY_COVERAGE_SPEC.md](API_ROLE_POLICY_COVERAGE_SPEC.md)) e o
Vendedor que só cria (decisão de 2026-12-26). Esta SPEC acrescenta o que falta para o nível de um ERP profissional.

## 1. Regras de engenharia obrigatórias

Valem para todo o código destes goals, no servidor, na web e no desktop. Um critério só fica marcado quando o
gate as confirma.

1. **Perfil de qualidade do projecto:** tudo o que já é obrigatório em
   [CLEAN_ARCHITECTURE_RULES_SPEC.md](CLEAN_ARCHITECTURE_RULES_SPEC.md) (camadas, injecção por construtor, SRP por
   tamanho de ficheiro, sem acoplamento ao Repository de outro módulo, diff-guard). Não se repete aqui.
2. **Responsabilidade única:** cada classe nova tem uma razão para mudar. A regra de negócio fica numa classe pura
   (sem Spring, sem HTTP, sem JPA), testável sozinha; o Service orquestra; o Controller só traduz HTTP. Classes novas
   de autorização com no máximo 150 linhas.
3. **Sem acoplamento entre módulos:** um módulo não chama o Service interno de outro para efeitos secundários.
   Efeitos secundários (auditar uma recusa, registar uma aprovação) passam por eventos de domínio
   (`architecture.events`) ou por uma interface (porta) do módulo dono. A decisão de autorização vive num só sítio:
   `architecture.security` e, a partir do GOAL-024, `modules.authorization`.
4. **SOLID:** aberto à extensão (acrescentar um documento aprovável ou uma permissão nova não altera a regra);
   substituição (as implementações de uma porta são intercambiáveis nos testes); interfaces pequenas; dependência
   de abstracções nas fronteiras entre módulos.
5. **Clean code e nomenclatura internacional:** identificadores, pacotes, classes, métodos, chaves de permissão,
   códigos de erro, ids e nomes de ficheiros de código em inglês, segundo as convenções Java/TypeScript
   (`PascalCase` para tipos, `camelCase` para membros, `UPPER_SNAKE_CASE` para constantes, chaves de permissão
   `domain.action`, por exemplo `quotations.approve`). Comentários de código em inglês. Só o texto que o
   utilizador vê fica em PT-MZ (ortografia anterior a 1990). Nomes que dizem a intenção, funções curtas, sem
   números mágicos, sem código morto nem comentado.
6. **Teste primeiro:** cada critério começa com o teste que falha e reproduz a regra; só depois a implementação.
7. **Paridade web e desktop:** cada regra visível tem um critério na web e outro no desktop. O ecrã nunca decide
   permissões: só não oferece o que o servidor recusaria, e mostra a mensagem do servidor tal como vem.

## 2. Execução

- O trabalho corre no **Ralph Loop** ([RALPH_LOOP_SPEC.md](RALPH_LOOP_SPEC.md)), um critério por iteração, pela
  ordem dos goals: domínio puro, depois HTTP, depois web e desktop.
- Em sessões interactivas, os critérios de ecrã da web e do desktop podem correr em paralelo com agentes
  separados (**forks**), cada um com ficheiros próprios, nunca os mesmos.
- O gate corre o perfil de qualidade, os testes do goal e, quando o goal tem evidência em `web/`, o `tsc` e o
  harness da web.
- Alterações no desktop levam a subida de versão e a publicação do instalador (DEPLOY_VPS_SPEC), feitas pelo
  responsável depois do merge.

## 3. Separação de funções (GOAL-022)

Decisão: **quem cria um documento não o aprova; aprova outro Gestor ou um Administrador. O Administrador aprova
sempre**, como já estava decidido no projecto.

1. **Criador real.** Todo o registo criado num pedido autenticado guarda o utilizador que o criou. `SYSTEM` fica
   só para tarefas automáticas (agendamentos, migrações, importações sem utilizador). Os pontos que hoje forçam
   `SYSTEM` num pedido de utilizador passam a gravar o utilizador.
2. **Regra.** Ao aprovar (ou recusar uma aprovação), se o aprovador é o criador e não é Administrador, o pedido é
   recusado com 403: "Sem permissão. Não pode aprovar um documento que criou. Peça a outro Gestor ou a um
   Administrador." Documentos antigos com criador `SYSTEM` ou vazio podem ser aprovados por qualquer Gestor.
3. **Documentos abrangidos:** encomendas de cliente (aprovar e recusar), notas de crédito, notas de débito, guias
   de entrega, transferências de stock, quebras de stock, medições de granel, aprovações genéricas (compras),
   recibos de salário, prémios de desempenho, devoluções de IRPS e documentos do assistente de IA. Um documento
   aprovável novo entra na regra sem a alterar (implementa a mesma porta).
   - Na fila de aprovações, um tipo que não expõe o documento (despesas, faturas, crédito e, no futuro, compras) usa
     o criador do pedido, que nasce com o documento. Hoje nenhuma compra passa pela fila.
   - A devolução de IRPS é calculada a partir de um recibo de salário: conta o criador desse recibo.
   - Prémios e documentos do assistente de IA continuam a ser decididos só pelo Administrador, incluindo os que ele
     próprio criou.
4. **Registo.** A auditoria de cada aprovação grava quem criou e quem aprovou.
5. **Operações que criam e aprovam no mesmo passo** (decisão do responsável, 2026-12-27):
   - **Ficam pendentes** para outro Gestor ou um Administrador: a nota de crédito do assistente de devolução de
     faturas criada por um Gestor (a opção "Aprovação Imediata" deixa de aprovar para o Gestor) e a quebra de stock
     acima de 2.500 MT registada por um Gestor.
   - **Continuam num só passo**, com registo na auditoria: a devolução no POS e aplicar ou devolver um sinal, porque
     a nota de crédito é consequência automática da operação. Estes fluxos não passam pela verificação.
   - O Administrador continua a fazer tudo num só passo, e as aprovações automáticas por valor (quebras até
     2.500 MT) ficam como estão.
6. **Ecrã (web e desktop):** quando o utilizador é o criador e não é Administrador, o botão de aprovar aparece
   desactivado com a explicação "Criado por si: tem de ser aprovado por outro Gestor ou por um Administrador."

## 4. Registo de recusas (GOAL-023)

1. Toda a recusa de permissão (política por rota, `PermissionGuard`, pedido para outra empresa, separação de
   funções) fica na auditoria: utilizador, perfil, empresa, método, rota, motivo e IP, com data e hora.
2. Nunca se grava o corpo do pedido, tokens, senhas nem parâmetros com dados pessoais. Da rota grava-se o modelo com os
   números internos (`/api/comercial/invoices/57`), anos e meses; qualquer outro valor escrito no endereço fica só com o
   nome (`/api/users/{username}/role`, `/api/pos/vouchers/{code}`). Uma rota que não existe fica como `/api/**`.
3. A mesma recusa (utilizador, método e rota) repetida dentro de 1 minuto conta uma vez, com o número de
   repetições, para não encher a auditoria. O minuto conta da primeira recusa. Como a auditoria não se altera depois
   de gravada, a entrada é escrita quando o minuto acaba (ou ao encerrar o servidor), com a hora da primeira recusa.
   A mesma rota recusada em empresas diferentes dá uma entrada em cada empresa. Conta a rota tal como fica gravada: dois
   códigos de vale diferentes no mesmo minuto são a mesma recusa.
4. O registo não atrasa nem altera a resposta: a recusa publica um evento, e o módulo de auditoria grava-o.
5. **Ecrã (web e desktop):** na Auditoria, o filtro "Recusas de permissão" mostra estas entradas, só ao
   Administrador. No servidor, `GET /api/audit/permission-denials` (paginado, com pesquisa) devolve só as recusas e
   responde 403 aos outros perfis. O Gestor continua a consultar a auditoria geral, mas sem as recusas, nem nos
   resultados nem nos totais; o Administrador vê-as também na auditoria geral.
6. Fora de âmbito: alertas automáticos por excesso de recusas (decisão futura do responsável).

## 5. Perfis configuráveis (GOAL-024)

Decisões por omissão desta SPEC (o responsável pode alterá-las antes de o goal começar):

1. **Permissão = área × acção.** Acções: ver, criar, alterar, cancelar ou anular, aprovar, exportar, e ver custos.
   O catálogo de permissões está no código (`PermissionCatalog`), com chaves em inglês (`orders.approve`).
2. **Perfis de base:** Funcionário, Vendedor, Gestor e Administrador passam a ser perfis de base com exactamente as
   permissões de hoje. A matriz actual de `ApiRolePolicyTest` continua a passar sem alterações (sem regressões).
   - Conta o acesso efectivo: onde o serviço é mais exigente do que a rota (pedidos de suporte, aprovação de prémios e
     de documentos de IA, crédito a clientes), vale o serviço.
   - O que qualquer utilizador faz por si (recibos e férias próprios, contagem física, licença) não é uma permissão.
   - Operações só do Administrador dentro de uma área que o Gestor altera (reabrir um mês fechado, trancar o stock)
     mantêm a guarda própria e não se ligam por perfil.
3. **Perfis da empresa:** o Administrador cria perfis próprios a partir de um perfil de base e liga ou desliga
   permissões. Os perfis de base não se editam. O Administrador tem sempre todas as permissões, e cada empresa
   mantém pelo menos um Administrador activo.
   - Só o Administrador consulta e gere os perfis. O nome (até 60 caracteres) não se repete na empresa nem usa o de um
     perfil de base, sem distinguir maiúsculas.
   - O perfil de origem não muda depois de criado. O perfil grava todas as suas permissões, e não as diferenças: uma
     permissão que o perfil de base ganhe mais tarde não passa sozinha para os perfis da empresa.
   - O último Administrador activo não perde o perfil, o acesso nem a conta, por nenhum caminho, incluindo a
     administração da plataforma. Um Administrador com a conta inactiva não conta.
4. **Aplicação:** o servidor decide pela permissão do perfil do utilizador na empresa. A visibilidade de custos e
   o crédito a clientes passam a ser permissões (`costs.view`, `clients.grantCredit`).
   - Os perfis de base continuam a seguir a política actual. Para um perfil da empresa, cada rota tem a sua permissão em
     `authorization/route-permissions.txt`; uma rota que falte nessa lista é recusada.
   - O perfil é lido em cada pedido: uma permissão desligada deixa de valer no pedido seguinte, sem novo login.
   - Durante o pedido, os serviços tratam o utilizador como o perfil de base mais baixo que tem essa permissão. Assim, a
     permissão abre a sua operação e nada mais. Enquanto não houver permissão própria para isso, no POS um perfil da
     empresa pede autorização para dar desconto e só opera a sua sessão, como o Vendedor.
   - `costs.view` decide quem recebe o preço de compra dos produtos e os custos das validades, da desmancha e dos planos
     de produção. Sem ela, esses valores vão vazios e alterar um produto mantém o preço de compra gravado, mesmo que o
     pedido traga outro. Os ecrãs em que o custo faz parte da própria operação (compras, quebras e contagens de stock,
     fichas e ordens de produção, relatórios) continuam a depender só da permissão da sua área.
   - `clients.grantCredit` decide quem define o limite de crédito e o prazo de pagamento. Sem ela, um cliente novo fica a
     pronto pagamento com limite zero, e na ficha de um cliente existente altera-se tudo menos esses dois valores; um
     pedido que os mude é recusado com 403.
   - O que é de todos (recibos e férias próprios, contagem física) continua aberto; sem a permissão da área, só se vê e
     se trata do que é próprio.
   - Um perfil da empresa nunca é Administrador, mesmo com todas as permissões: não aprova o que criou, não gere
     utilizadores nem perfis, e não faz as operações reservadas (reabrir um mês, trancar o stock, alterar as tabelas de
     imposto dos salários, reimprimir documentos controlados).
   - Autorizar com PIN ou senha o pedido de outra pessoa continua a ser só de quem tem o perfil de base Gestor ou
     Administrador.
5. **Auditoria:** criar, alterar ou apagar um perfil, e mudar o perfil de um utilizador, ficam registados.
   - Ficam o autor, a empresa, o nome do perfil e as permissões ligadas e desligadas: em relação ao perfil de base ao criar
     e ao apagar, e em relação ao que estava gravado ao alterar. Gravar sem mudar nada não deixa registo. Uma alteração que
     não cabe numa entrada reparte-se por várias.
   - Na mudança de perfil de um utilizador ficam o anterior e o novo, na auditoria da empresa em causa; um perfil da
     empresa aparece pelo nome. Conceder de novo o acesso a quem já o tem é uma mudança de perfil: também fica registado e
     termina as sessões abertas.
   - Só o Administrador apaga um perfil, e só depois de nenhum utilizador o ter, contando os inactivos: ninguém muda de
     acesso sem o Administrador lhe escolher outro perfil.
6. **Ecrã (web e desktop):** em Configurações → Utilizadores & Permissões → Perfis, a matriz área × acção, com o
   perfil de base de origem e as diferenças assinaladas.
   - Rotas, todas só do Administrador e nunca ligadas por perfil: `GET /api/company-roles` (perfis de base e da empresa),
     `POST` para criar, `PUT` e `DELETE /api/company-roles/{id}` para alterar e apagar, e `GET /api/company-roles/matrix`
     (áreas, acções e os seus textos). Os ecrãs desenham a matriz com essa resposta, sem cópia própria do catálogo.
     Atribuir um perfil continua em `PATCH /api/users/{username}/company-role`.
   - A matriz diz que áreas são só do Administrador (`administratorOnly`: utilizadores e perfis). Num perfil da empresa,
     o ecrã mostra-as sem caixas e não as conta nas diferenças, porque ligá-las não abre nada.
   - Os perfis de base abrem só para consulta. Ao criar, escolher outro perfil de origem repõe as permissões dele.
   - `GET /api/users` diz o perfil da empresa de cada utilizador (`companyRoleId`, vazio num perfil de base). O perfil
     da empresa escolhe-se ao editar o utilizador; gravar sem mudar o perfil não o altera nem termina as sessões.

## 6. Decidido sem goal na fila

- **Desconto no POS:** o Vendedor não dá desconto sem a autorização de um Gestor (como hoje).
- **Encomenda do Vendedor (2026-12-31):** a encomenda formal criada por quem não pode aprovar encomendas
  (`orders.approve`), como o Vendedor, fica sempre "Pendente de aprovação" até um Gestor decidir, seja qual for o valor;
  as regras de valor do motor de aprovações já não a aprovam sozinhas. O pedido de separação (`PICKING_REQUEST`) continua
  sem aprovação: só reserva stock, e a sua fatura (depois da separação) é emitida por um Gestor (`orders.update`).
- **Fatura, guias e transferências do Vendedor (2026-12-31):** o Vendedor factura (`invoices.create`: fatura directa,
  encomenda aprovada, guia aprovada, cotação), emite guias de remessa (`deliveryGuides.create`) e cria e submete
  transferências entre armazéns (`stockTransfers.create`). Os controlos:
  - **Fatura de valor alto:** quem não pode aprovar faturas (`invoices.approve`, só Gestor e Administrador) emite sem
    aprovação até ao limite automático da empresa (total com IVA). Acima disso a fatura fica "Pendente de aprovação",
    sem número FT e sem saída de stock, até um Gestor (até ao limite do Gestor) ou o Administrador (acima) a aprovar;
    ao aprovar recebe o número e o stock sai (`InvoiceApprovalHold`, `InvoiceApprovalCallback`).
  - **Guia de remessa:** nasce sempre "Pendente de aprovação"; aprovar, rejeitar, cancelar e registar a entrega são do
    Gestor.
  - **Transferência:** a submissão abre um pedido de aprovação para o Gestor; o stock só se move quando um Gestor a
    aprova. Editar, concluir a separação, aprovar, rejeitar, cancelar e receber são do Gestor.
  - O Vendedor continua sem anular faturas, sem notas de crédito ou débito, sem recibos, sem compras e sem mexer no
    stock directamente (entradas, ajustes, movimentos). No ecrã vê as Guias e, em Stock, só os Níveis e as
    Transferências.
- **Desconto nas encomendas (2027-01-01):** só o Gestor dá desconto numa encomenda ou pedido; o vendedor regista-a ao
  preço de tabela ("Só um Gestor pode dar desconto numa encomenda."). Teste: `onlyAManagerDiscountsAnOrder`.
- **Limites de aprovação por empresa (2027-01-01):** o limite automático e o do Gestor do motor de aprovações são da
  empresa (`approval_limits`, V192; Configurações › Limites de Aprovação, na web e no desktop). Sem limites gravados
  valem os de base: 50 000 MT e 250 000 MT. Valem para as encomendas e para as faturas de quem não pode aprovar faturas.
  O Gestor consulta-os; só o Administrador os altera (`PUT /api/approvals/limits`), para que ninguém suba o limite do
  que aprova. O limite do Gestor nunca é inferior ao automático; cada alteração fica na auditoria
  (`APPROVAL_LIMITS_UPDATE`). Teste: `theAdministratorSetsTheApprovalLimitsThatASellersInvoiceFollows`,
  `ApprovalLimitsPanelTest`.
  Teste: `SellerPermissionsHttpScenarioTest` (`aSellersOrderWaitsForAManager`, `aSellerInvoicesAndABigInvoiceWaitsForApproval`,
  `aSellerIssuesAGuideThatAManagerApproves`, `aSellersTransferWaitsForAManager`, `aSellerNeverApprovesOrMovesStockDirectly`).

## 7. Visibilidade do Vendedor (GOAL-025)

Decisão do responsável de 2026-12-27: **o Vendedor vê só os documentos que criou; o Gestor e o Administrador vêem
tudo.** Pormenores por omissão desta SPEC (o responsável pode alterá-los antes de o goal começar):

1. **Documentos abrangidos:** cotações, encomendas de cliente, vendas do POS e faturas (listas, pesquisa, detalhe,
   impressão e PDF, exportações). O recibo (RC) segue a sua fatura: o Vendedor só imprime o recibo das faturas que vê
   (decisão do responsável, 2026-12-31).
2. **Dono:** o criador real gravado no documento (SPEC §3.1). Documentos antigos com criador `SYSTEM` ou vazio não
   aparecem ao Vendedor.
3. **Pedido directo a um documento de outro:** responde como se não existisse ("Documento não encontrado."), para
   não revelar documentos alheios.
4. **Totais e painel do Vendedor:** contam só os documentos dele.
   - **Resumo das vendas do POS** (número, total e comparação com o período anterior): só as vendas que ele criou, para
     bater com a lista do histórico.
   - **Caixas:** o Vendedor vê as caixas em que foi operador: as que abriu, as que opera agora e as que recebeu ou
     entregou numa passagem de turno. As outras não aparecem na lista de sessões, na caixa aberta nem no histórico de
     fechos; o relatório Z (ecrã e PDF), os movimentos, as passagens de turno e o estado de impressão do Z respondem como
     os de uma caixa que não existe.
   - **Relatório Z de uma caixa partilhada:** mostra a caixa inteira, incluindo o que o colega vendeu nela, porque a
     gaveta é uma só e o esperado tem de bater com o contado. É a única excepção à regra dos totais.
   - **Painel:** "Vendas na sessão" e "Atendimentos" contam só as vendas do POS que ele criou desde a abertura da caixa,
     mesmo que a tenha recebido de um colega a meio do dia. O número vem do servidor; o ecrã não o calcula a partir do Z.
     "Encomendas pendentes" e "Cotações abertas" já vêm das listas filtradas.
   - **Obras de cliente:** a obra continua visível, mas o número de encomendas, os totais e as linhas do extracto contam só
     as encomendas dele. A fatura de uma encomenda dele só aparece, com o valor e a dívida, se também for dele (§7.2).
     A obra de uma encomenda de outro responde como a de uma encomenda sem obra. As regras da obra (por exemplo, não
     mudar de cliente quando já tem encomendas) continuam a contar todas.
   - **Não mudam:** os sinais (`/api/advances`), que são recibos e ficam fora do âmbito, e o aviso do sino das encomendas
     da loja online, pedido para os perfis de vendas em LOJA_ONLINE_SPEC §3.5.
5. **Perfis da empresa (§5):** um perfil criado a partir do Vendedor segue a mesma regra; a permissão
   `documents.viewAll` dá-lhe a visão completa.
   - No catálogo é a área "Documentos de venda", com a única acção "Ver os de todos": não abre nenhum ecrã, só alarga o que
     as cotações, encomendas, vendas do POS e faturas mostram. É a única área sem a acção "ver". O Gestor e o
     Administrador têm-na de base; o Vendedor não.
   - Conta a permissão gravada no perfil, qualquer que seja o perfil de origem. Pela regra de §5.3, um perfil da empresa
     criado antes desta permissão não a recebe sozinho: o Administrador liga-a na matriz.
   - Vale também para as acções: sem `documents.viewAll`, anular, receber, criar prestações, emitir nota de crédito ou
     de débito, devolver, transferir ou ligar a uma obra o documento de outro responde como um que não existe. As
     devoluções no POS e os sinais seguem os seus próprios fluxos.
6. **Um só sítio:** a regra é aplicada no servidor, numa classe pura (`OwnDocumentsScope`) usada pelas consultas;
   a web e o desktop não filtram nada sozinhos, só mostram o que o servidor devolve.
7. **Ecrã (web e desktop):** o Vendedor vê na lista o aviso "A mostrar só os documentos criados por si."

