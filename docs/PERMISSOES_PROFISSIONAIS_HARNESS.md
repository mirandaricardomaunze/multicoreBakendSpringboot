# HARNESS-PP-001: Permissões profissionais

> Cenários que provam [PERMISSOES_PROFISSIONAIS_SPEC.md](PERMISSOES_PROFISSIONAIS_SPEC.md). Um ID por regra
> verificável; o teste é escrito antes da implementação e tem de falhar no código anterior.

## Regras de engenharia (todos os goals)

| ID | Garantia | Teste |
|---|---|---|
| PP-ENG-01 | Perfil de qualidade do projecto verde (camadas, SRP, desacoplamento, diff-guard) | `CleanArchitectureHarnessTest`, `ModuleDecouplingHarnessTest`, `MultiModuleArchitectureHarnessTest` |
| PP-ENG-02 | Classes novas de autorização: ≤ 150 linhas, nomes em inglês, regra pura sem Spring/HTTP/JPA. Inclui as classes de recusa em qualquer pacote (nome com `Denial`/`Denied` ou uso do `PermissionDeniedEvent`). Em `modules/authorization/model`, tudo o que não é `@Entity` é a regra dos perfis: também não conhece as entidades nem outros módulos | `PermissionEngineeringHarnessTest` |
| PP-ENG-03 | Efeitos secundários da autorização só por eventos ou portas; nenhum módulo chama o Service interno de outro para isso. Quem aplica a separação de funções só conhece a porta `AuditTrail` e regista cada aprovação com `recordApproval`. Nas recusas, só a segurança publica o `PermissionDeniedEvent`, a auditoria ouve-o, e as classes de recusa dos dois lados só partilham esse evento. Nos perfis, só `architecture.security` e `modules.authorization` decidem pelo perfil do utilizador do pedido: os módulos perguntam ao `PermissionGuard` e só lêem o perfil para o gravar num histórico ou o dizer numa mensagem; do módulo de autorização só conhecem os DTO, `CompanyRoleLookup`, `CompanyRoleUsage`, `CompanyRoleRules` e `LastAdministratorRule`, e esse módulo só conhece a empresa (`Company`, `CompanyLookup`) e a porta `AuditTrail` | `PermissionEngineeringHarnessTest`, `PermissionGuardTest` |
| PP-ENG-04 | Comentários de código em inglês: nenhum em português no Java (servidor, contratos, desktop); na web os 348 antigos estão congelados e o total só pode diminuir. Cada linha é também avaliada sozinha, para uma frase em português não se esconder num comentário em inglês. O SQL e as listas `authorization/*.txt` não são lidos pelo teste: vêem-se na revisão | `CodeCommentLanguageHarnessTest` (CCL-01, CCL-02, CCL-03) |
| PP-ENG-05 | Web: tipos verificados e harness da web verde | `web/scripts/harness/rules.mjs` (gate: `tsc -b` + `npm run harness`) |

## Separação de funções (GOAL-022)

| ID | Garantia | Teste |
|---|---|---|
| SD-01 | Registo criado num pedido autenticado guarda o utilizador real; `SYSTEM` só sem utilizador | `CreatorStampTest` |
| SD-02 | Regra pura: criador que não é Administrador não aprova; Administrador aprova sempre; criador `SYSTEM`/vazio é aprovável | `SegregationOfDutiesRulesTest` |
| SD-03 | Encomendas de cliente: aprovar e recusar respeitam SD-02 com 403 e a mensagem da SPEC §3.2, no ecrã de encomendas e na fila de aprovações | `SegregationOfDutiesHttpScenarioTest` |
| SD-04 | Notas de crédito, notas de débito e guias de entrega respeitam SD-02 ao aprovar e ao rejeitar; a nota do assistente de devolução criada por um Gestor fica pendente; a devolução no POS e os sinais continuam num só passo (SPEC §3.5) | `SegregationOfDutiesHttpScenarioTest` |
| SD-05 | Transferências, quebras de stock e medições de granel respeitam SD-02 ao aprovar e ao rejeitar, também na fila de aprovações; a quebra acima de 2.500 MT de um Gestor fica pendente sem abater stock; até 2.500 MT ou do Administrador continua num só passo (SPEC §3.5) | `SegregationOfDutiesHttpScenarioTest` |
| SD-06 | Aprovações genéricas (qualquer tipo da fila, pelo criador do pedido), recibos de salário, prémios, devoluções de IRPS (pelo criador do recibo de origem) e documentos de IA respeitam SD-02; prémios e documentos de IA continuam só do Administrador, que também decide os seus | `SegregationOfDutiesHttpScenarioTest` |
| SD-07 | Um documento aprovável novo entra na regra só por implementar a porta (sem mudar a regra) | `SegregationOfDutiesRulesTest` |
| SD-08 | A auditoria de cada aprovação grava criador e aprovador ("Criado por X, aprovado por Y."), também na fila de aprovações e nas operações num só passo; criador `SYSTEM` ou vazio aparece como "Criador não registado" | `SegregationOfDutiesHttpScenarioTest` |
| SD-UI-01 | Web: botão de aprovar (e de rejeitar, que o servidor também recusa) desactivado com a explicação quando o utilizador é o criador e não é Administrador; o servidor envia o criador de cada documento, também na fila de aprovações | `web/scripts/harness/rules.mjs` (regra SD-UI-01), `SegregationOfDutiesHttpScenarioTest` |
| SD-UI-02 | Desktop: o mesmo comportamento que SD-UI-01, com a explicação na dica do botão ou da acção do menu e à vista nos diálogos; todos os ecrãs com "Aprovar"/"Rejeitar" usam `SelfApprovalGuard` ou `SignedInUser.selfApprovalReason` (férias ficam de fora, SPEC §3.3) | `SegregationOfDutiesUiHarnessTest` |

## Registo de recusas (GOAL-023)

| ID | Garantia | Teste |
|---|---|---|
| AR-01 | Recusa por rota (incluindo plataforma, monitorização e portal), `PermissionGuard`, outra empresa (cabeçalho, endereço, corpo ou documento) e separação de funções publica exactamente um `PermissionDeniedEvent`; pedidos aceites e outros erros não publicam nada; um ouvinte que falha não chega a quem fez o pedido | `PermissionDenialEventTest` |
| AR-02 | O módulo de auditoria grava (acção `PERMISSION_DENIED`) utilizador, perfil, empresa, método, rota, motivo, IP e hora da primeira recusa, com o número de repetições; uma entrada que falhe não perde as outras e ao encerrar gravam-se as contagens abertas | `PermissionDenialAuditHttpScenarioTest` |
| AR-03 | Nunca grava corpo, tokens, senhas nem parâmetros com dados pessoais; da rota ficam o modelo e os números internos, sem nomes de utilizador, códigos nem texto de rotas que não existem | `PermissionDenialAuditHttpScenarioTest` |
| AR-04 | A mesma recusa (utilizador, empresa, método e rota) repetida em 1 minuto conta uma vez com o número de repetições; a entrada só é entregue com a contagem fechada, e a regra entrega também as contagens abertas quando o servidor encerra | `PermissionDenialDeduplicationTest` |
| AR-05 | O registo não muda o estado, o código nem a mensagem da resposta recusada, mesmo que falhe: recusa pela rota, por outra empresa, pela plataforma e decidida no serviço (403 pelo perfil, 400 por documento de outra empresa) | `PermissionDenialAuditHttpScenarioTest` |
| AR-06 | Só o Administrador consulta as recusas (`GET /api/audit/permission-denials`, da empresa activa, com pesquisa); na auditoria geral (lista, páginas com totais e histórico de um registo) o Gestor vê tudo menos as recusas | `ApiRolePolicyTest`, `PermissionDenialAuditHttpScenarioTest` |
| AR-UI-01 | Web: filtro "Recusas de permissão" na Auditoria (Configurações → Log de Auditoria Geral), que usa `GET /api/audit/permission-denials` e só aparece ao Administrador | `web/scripts/harness/rules.mjs` (regra AR-UI-01) |
| AR-UI-02 | Desktop: o mesmo filtro que AR-UI-01 (Configurações → Log de Auditoria Geral), pela mesma rota e com a pesquisa escrita; o Gestor não o vê e nunca pede as recusas; uma resposta atrasada da vista anterior é ignorada | `PermissionDenialAuditUiHarnessTest` |

## Perfis configuráveis (GOAL-024)

| ID | Garantia | Teste |
|---|---|---|
| PC-01 | Catálogo de permissões área × acção com chaves `domain.action` em inglês, únicas; cada área só tem as acções que suporta (sempre `view`); "ver custos" é a área `costs` (`costs.view`) e dar crédito só existe em clientes; uma chave desconhecida não dá permissão nenhuma | `PermissionCatalogTest` |
| PC-02 | Perfis de base com exactamente as permissões de hoje: cada permissão do catálogo tem um pedido de referência (`authorization/permission-requests.txt`), que é uma rota real, e a resposta da política actual é igual à do perfil; uma permissão nova sem pedido falha; a matriz actual passa sem alterações | `ApiRolePolicyTest`, `BuiltInRolePermissionsTest`, `ApiRolePolicyEndpointCoverageHarnessTest` |
| PC-03 | Perfil da empresa criado a partir de um perfil de base, com as permissões dele ou as escolhidas; os perfis de base aparecem na lista sem id e não se alteram; nome único por empresa; um perfil de outra empresa não se vê nem se altera; só o Administrador gere perfis; uma permissão desconhecida é recusada | `CompanyRoleServiceTest` |
| PC-04 | O Administrador tem todas as permissões, mesmo que exista um perfil reduzido criado a partir dele; mudar o perfil, conceder de novo o acesso com outro perfil, retirar o acesso ou desactivar a conta, na empresa ou na plataforma, nunca deixa a empresa sem um Administrador activo; um Administrador inactivo não conta | `CompanyRoleServiceTest` |
| PC-05 | O servidor decide pela permissão do perfil do utilizador na empresa: uma permissão ligada abre só a sua operação e uma desligada fecha-a no pedido seguinte; cada rota da empresa tem a sua permissão, igual à política dos perfis de base; um perfil da empresa nunca é Administrador (não aprova o que criou, não gere utilizadores, não faz operações reservadas); só o Administrador o atribui, só dentro da empresa, e nunca ao último Administrador; a `V191` não muda o acesso de ninguém | `ConfigurableRoleHttpScenarioTest`, `RoutePermissionCoverageHarnessTest`, `RoutePermissionTest`, `CompanyRoleMigrationTest` |
| PC-06 | `costs.view` e `clients.grantCredit` substituem as verificações fixas de Gestor, sem mudar os perfis de base: ligadas a um perfil criado a partir do Vendedor, mostram os custos e deixam dar crédito; desligadas num criado a partir do Gestor, escondem os custos, mantêm o preço de compra gravado ao alterar um produto e recusam mudar o limite ou o prazo de um cliente | `ConfigurableRoleHttpScenarioTest` |
| PC-07 | Criar, alterar e apagar perfis fica auditado com quem o fez e as permissões que mudaram, sem perder nenhuma área numa alteração grande; gravar sem mudar nada não deixa registo; mudar o perfil de um utilizador, também ao conceder de novo o acesso, grava o anterior e o novo pelo nome, na empresa em causa; um perfil atribuído não se apaga, e a recusa não deixa registo | `ConfigurableRoleHttpScenarioTest`, `CompanyRoleServiceTest` |
| PC-08 | Rotas novas (`/api/company-roles`: listar, criar, alterar, apagar e a matriz do catálogo) classificadas na política e reservadas ao Administrador: os outros perfis de base e um perfil da empresa com todas as permissões recebem 403; a matriz devolvida é o catálogo completo | `ApiRolePolicyEndpointCoverageHarnessTest`, `ApiRolePolicyTest`, `RoutePermissionCoverageHarnessTest`, `CompanyRoleHttpScenarioTest` |
| PC-09 | Migração compatível com PostgreSQL: sem sintaxe de outro dialecto; a `V190` aceita todos os perfis de base com o catálogo completo, recusa um perfil de base desconhecido e um nome repetido na empresa, e pode correr outra vez sem perder perfis. A comparação com as entidades num PostgreSQL real só corre no guião `scripts/verify-backup-restore.ps1` e no job `postgres-parity` do CI (por confirmar para a `V190` e a `V191`) | `MigrationPostgresDialectHarnessTest`, `CompanyRoleMigrationTest`, `PostgresSchemaParityHarnessTest` |
| PC-UI-01 | Web: matriz área × acção em Configurações → Utilizadores & Permissões → Perfis, só do Administrador, desenhada com a resposta do servidor (nenhuma permissão escrita no ecrã), com o perfil de origem e as diferenças assinaladas; o perfil da empresa vê-se e escolhe-se no utilizador; o servidor envia o perfil da empresa de cada utilizador e as áreas só do Administrador, que são exactamente as que não abrem nenhuma rota | `web/scripts/harness/rules.mjs` (regra PC-UI-01), `CompanyRoleHttpScenarioTest`, `RoutePermissionCoverageHarnessTest` |
| PC-UI-02 | Desktop: a mesma matriz que PC-UI-01, na aba Perfis, desenhada com a resposta do servidor (nenhuma permissão escrita no ecrã), com o perfil de origem e as diferenças assinaladas por cor, sinal e dica; os perfis de base só se consultam; quem não é Administrador não pede os perfis; o perfil da empresa vê-se e escolhe-se no utilizador, e gravar só o nome não toca no perfil | `ConfigurableRolesUiHarnessTest` |

## Visibilidade do Vendedor (GOAL-025)

| ID | Garantia | Teste |
|---|---|---|
| VS-01 | Regra pura: o Vendedor vê só os documentos que criou; Gestor, Administrador e `documents.viewAll` vêem tudo; criador `SYSTEM` ou vazio não é do Vendedor | `OwnDocumentsScopeTest` |
| VS-02 | Cotações e encomendas: listas, pesquisa e detalhe só com os documentos do Vendedor; o de outro responde "Documento não encontrado." | `SellerVisibilityHttpScenarioTest` |
| VS-03 | Vendas do POS e faturas: o mesmo que VS-02 | `SellerVisibilityHttpScenarioTest` |
| VS-04 | Impressão, PDF e exportações respeitam VS-02 e VS-03 | `SellerVisibilityHttpScenarioTest` |
| VS-05 | Totais e painel do Vendedor contam só os documentos dele | `SellerVisibilityHttpScenarioTest` |
| VS-06 | Perfil da empresa derivado do Vendedor segue a regra; `documents.viewAll` dá a visão completa | `SellerVisibilityHttpScenarioTest` |
| VS-UI-01 | Web: aviso "A mostrar só os documentos criados por si." nas listas do Vendedor; nenhum filtro de dono feito no ecrã | `web/scripts/harness/rules.mjs` |
| VS-UI-02 | Desktop: o mesmo que VS-UI-01 | `SellerVisibilityUiHarnessTest` |

