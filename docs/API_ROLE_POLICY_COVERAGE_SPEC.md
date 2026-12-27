# SPEC — Cobertura Integral da Política de Permissões HTTP

## Problema

Testes por exemplos confirmavam as permissões principais, mas não provavam que todos os mappings
Spring tinham uma decisão na `ApiRolePolicy`. Um novo controller podia depender do fallback genérico
de gestor e escapar à revisão da matriz.

## Decisão

- `ApiRolePolicy.isExplicitlyClassified(method, uri)` identifica se a rota pertence a uma área
  conscientemente registada.
- Rotas desconhecidas deixam de herdar acesso genérico de `MANAGER` e são negadas por omissão.
- `ApiRolePolicyEndpointCoverageHarnessTest` obtém todos os mappings dos `@RestController` através do
  `RequestMappingHandlerMapping` e falha quando qualquer rota `/api/**` não está classificada.
- A classificação não substitui as regras finas por método, sufixo, ownership ou guardas do Service.

## Fluxo para novos endpoints

1. Criar o endpoint e executar o harness.
2. Classificar conscientemente a área na `ApiRolePolicy`.
3. Definir os perfis permitidos e acrescentar testes positivos e negativos quando a operação for sensível.
4. Actualizar a matriz canónica se a autorização funcional tiver mudado.

## Critérios de aceitação

1. Todos os endpoints `/api/**` actuais possuem classificação explícita.
2. Uma rota fictícia desconhecida é negada a `MANAGER`.
3. O harness apresenta método e path de cada mapping esquecido.
4. `ApiRolePolicyTest`, `SecurityApiIntegrationTest` e `MultiModuleArchitectureHarnessTest` passam.

## Vendedor: cria, não altera (decisão do responsável, 2026-12-26)

- O Vendedor (SELLER) lê as suas áreas e só escreve o que `SellerWritePolicy` lista: vender no POS (o seu caixa, a
  venda, o pagamento; desconto só com autorização de um Gestor), criar cotações e convertê-las em encomenda, criar
  encomendas (ficam por aprovar), registar clientes novos, guias de levantamento e o self-service pessoal (férias,
  contagem de inventário, licença, suporte). Nunca altera, apaga, cancela, anula nem aprova: qualquer outra escrita é
  recusada, mesmo que a área a deixe ler. Os módulos sectoriais (talho, validades, plano de produção, consignação,
  vasilhame, báscula, obras, agenda de encomendas) e o CRM ficam só de consulta para o Vendedor.
- Uma recusa é **403** com a mensagem "Sem permissão. O seu perfil não pode <acção>. Peça a um Gestor ou
  Administrador." (ou "a um Administrador" quando nem o Gestor pode). Vale para as recusas por rota
  (`PermissionDenialMessage`) e para as do serviço (`PermissionGuard` → `PermissionDeniedException`).
- Os ecrãs não oferecem ao Vendedor o que o servidor lhe recusa: na web `useCanChangeRecords()`, no desktop
  `SignedInUser.canChangeRecords()` e `RoleVisibility.changeOnly(...)`; nos módulos sectoriais do desktop
  `SellerReadOnly` esconde as acções e as colunas de custo e mostra "Consulta: o seu perfil não altera dados neste
  módulo."
- Para vender, o Vendedor lê as contas de pagamento do POS em `GET /api/pos/payment-accounts` (só nome e tipo, sem
  número nem saldo); `/api/finance` continua só da gestão. Lê também as vendas do POS e os totais do dia
  (`GET /api/comercial/pos-sales/**`, sem custos).
- O Vendedor regista clientes novos, mas não lhes dá crédito: um pedido com limite de crédito ou prazo de pagamento
  é recusado com 403, e o cliente fica a pronto pagamento com limite zero (nulo seria crédito sem limite). O crédito
  é definido depois por um Gestor ou Administrador.
- Renovar e pagar a subscrição da empresa é só do Administrador; todos continuam a consultá-la.
- Exportar uma listagem em PDF é permitido ao Vendedor (imprime as linhas que já vê no ecrã).
- O preço de compra e os custos (artigos, lotes e totais de validades, produções do plano, contagem de inventário,
  desmanchas do talho) não são
  enviados a quem não é Gestor ou Administrador.
- Testes: `ApiRolePolicyTest.seller_createsSalesDocumentsButNeverChangesOrCancels`, `SellerPermissionsHttpScenarioTest`.
