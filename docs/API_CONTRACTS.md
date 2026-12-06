# Contratos API — Multicore ERP

Estado: **canónico**  
Âmbito: fronteiras HTTP entre o backend e os seus clientes  
Última revisão: 2026-10-10

Este documento define o padrão dos endpoints REST. O desktop comunica exclusivamente com o
backend por HTTP/HTTPS e nunca chama Services ou Repositories do backend.

## URL e versionamento

Padrao actual:

```text
/api/<modulo>/<recurso>
```

Exemplos:

```text
/api/comercial/products
/api/inventory/transfers
/api/pos/checkout
/api/hr/employees
```

Transferências de stock com rascunho editável:

```text
POST /api/inventory/transfers
PUT  /api/inventory/transfers/{id}
POST /api/inventory/transfers/{id}/submit
POST /api/inventory/transfers/{id}/approve
POST /api/inventory/transfers/{id}/reject
POST /api/inventory/transfers/{id}/cancel
POST /api/inventory/transfers/{id}/receive
GET  /api/inventory/transfers/in-transit
```

`PUT` recebe `UpdateStockTransferRequest` com `version`; apenas `DRAFT` é editável. Submeter
bloqueia o conteúdo; a aprovação movimenta stock (se `requiresReceipt=false`, move de imediato de origem para destino; se `requiresReceipt=true`, retira da origem e coloca em `IN_TRANSIT`, sendo necessária a chamada a `POST /{id}/receive` pelo armazém de destino para creditar o stock final).

Se houver quebra futura de contrato publico, introduzir versionamento explicito:

```text
/api/v2/<modulo>/<recurso>
```

## Controllers

Controllers fazem apenas:

- Receber request.
- Aplicar `@Valid`.
- Delegar para Service.
- Devolver DTO ou status HTTP.

Controllers nao fazem:

- Regra de negocio.
- Query.
- Calculo fiscal.
- Transaccao.
- Conversao complexa.
- Acesso a Repository.

## DTOs

- DTOs vivem em `modules/<dominio>/dto`.
- Usar `record`.
- Input: `CreateXxxRequest`, `UpdateXxxRequest`, `SaveXxxRequest` ou nome especifico do caso de uso.
- Output: `XxxDTO`.
- DTO de input usa Bean Validation.
- DTO de output nao expoe campos sensiveis, hashes, entidades ou detalhes internos de auditoria.
- Os records de `/api/auth/**` vivem em `contracts` (`AuthDTOs`); backend e desktop usam os
  mesmos tipos sem alterar o formato JSON existente.

Exemplo:

```java
public record CreateProductRequest(
    @NotBlank @Size(max = 32) String sku,
    @NotBlank @Size(max = 200) String name,
    @NotNull @Positive BigDecimal unitPrice
) {}
```

## Status HTTP

| Caso | Status |
|------|--------|
| Criacao com sucesso | `201 Created` |
| Leitura/listagem | `200 OK` |
| Actualização com representação no corpo | `200 OK` |
| Actualização sem corpo | `204 No Content` |
| Anulação com representação no corpo | `200 OK` |
| Remoção lógica sem corpo | `204 No Content` |
| Validacao sintactica | `400 Bad Request` |
| Regra de negócio geral | `400 Bad Request` |
| Conflito de estado ou versão optimista | `409 Conflict` |
| Sem autenticacao | `401 Unauthorized` |
| Sem permissao | `403 Forbidden` |
| Não encontrado | `404 Not Found` |

## Autorizacao e sessoes

- Credenciais invalidas no login devolvem uma mensagem uniforme, independentemente de o nome
  de utilizador existir, estar inactivo ou ter senha errada.
- Os pedidos de tenant revalidam utilizador, associacao, empresa activa e assinatura.
- Repor uma senha revoga todas as sessoes da conta.
- `/api/monitoring/**` requer `ADMIN` da empresa indicada em `X-Company-Id` ou `SUPERADMIN`
  sem empresa. `ADMIN` recebe apenas dados da propria empresa; incidentes globais e teste de
  email exigem `SUPERADMIN`.
- Em `/api/pos/mobile-payment/**`, `companyId` omitido usa a empresa autenticada em
  `X-Company-Id`. Um valor explicito diferente e recusado. A consulta de transaccoes filtra
  pelo ID e pela empresa antes de devolver o estado ou concluir uma simulacao.
- Extractos de cliente/fornecedor e lembretes de cobrança filtram o ID do registo pela empresa
  autenticada, inclusive nas emissões PDF. IDs de outra empresa devolvem erro de negócio sem dados.
- `POST /api/comercial/statements/customer/email` só confirma sucesso após envio SMTP, ou em
  simulação explicitamente activada fora do perfil `prod`. SMTP ausente ou com falha devolve
  erro de negócio (`400`), sem confirmação de entrega.

Detalhes e casos de regressao: [SECURITY_ATTACK_SURFACE_REMEDIATION_SPEC.md](SECURITY_ATTACK_SURFACE_REMEDIATION_SPEC.md).

## Erros

Erros devem ser uniformes e accionaveis:

```json
{
  "timestamp": "2026-06-01T17:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Quantidade da linha deve ser positiva.",
  "path": "/api/purchases"
}
```

Mensagens:

- Em portugues de Mocambique.
- Sem stack trace.
- Sem nomes tecnicos como `NullPointerException`.
- Sem expor SQL, token, password ou path interno.

## Paginacao e filtros

Para listagens grandes, preferir:

```text
GET /api/<modulo>/<recurso>?page=0&size=50&sort=createdAt,desc
```

Filtros devem ter nomes estaveis e em ingles:

```text
?status=OPEN&fromDate=2026-01-01&toDate=2026-01-31
```

## Compatibilidade com desktop

Como o Swing usa clientes HTTP:

- Nao devolver HTML.
- Nao depender de sessao de servidor para dados de negocio.
- Contratos devem ser previsiveis para `RestClient` ou `WebClient`.
- Mudanças de DTO devem preservar compatibilidade com pelo menos a versão desktop anterior.
- Operacoes atomicas devem existir como endpoints de caso de uso, nao como sequencia fragil de chamadas UI.

## Contratos específicos implementados

As secções seguintes registam extensões relevantes do contrato. A regra de negócio completa vive
na SPEC indicada, evitando transformar este documento num histórico de implementação.

### Catálogo POS paginado

- `GET /api/comercial/products/pos-catalog/page?query=&availableOnly=false&page=0&size=36`
  devolve `PageResponse<POSCatalogItemDTO>`.
- `GET /api/comercial/products/pos-catalog/by-barcode?barcode=...` devolve um item com produto e
  disponibilidade, permitindo ao scanner operar fora da página visível.

### Editor de encomendas

- `PUT /api/comercial/orders/{id}` actualiza cliente, armazém, destino e linhas de uma encomenda
  ainda editável. Recebe `UpdateOrderRequest` com a versão optimista e devolve `OrderDTO`.
- `OrderDTO` inclui `warehouseId`, `warehouseName` e `version`, preservando os construtores
  retrocompatíveis usados pelos clientes anteriores.
- Número e tipo da encomenda não são editáveis. Estados fechados são recusados pelo Service.
- Ver `docs/ORDER_EDITOR_SPEC.md`.

### Guia de remessa avulsa

- `POST /api/comercial/delivery-guides/standalone` cria uma guia sem encomenda, com cliente,
  armazém, dados de transporte e linhas explícitas.
- A criação devolve `201 Created`, não movimenta stock e deixa a guia em `PENDING_APPROVAL`.
- `POST /api/comercial/delivery-guides/{id}/approve` consome stock por FEFO; rejeitar ou cancelar
  uma guia pendente não movimenta stock.
- Ver [STANDALONE_DELIVERY_GUIDE_SPEC.md](STANDALONE_DELIVERY_GUIDE_SPEC.md).

### Editores de documentos pré-emissão

- `PUT /api/comercial/quotations/{id}` actualiza integralmente uma cotação em `DRAFT`.
  Recebe `UpdateQuotationRequest`, incluindo `version`, e devolve `QuotationDTO` com a nova versão.
- `PUT /api/purchases/orders/{id}` actualiza integralmente uma encomenda a fornecedor em
  `ORDERED`, desde que nenhuma linha tenha quantidade recebida. Recebe
  `UpdatePurchaseOrderRequest`, incluindo `version`, e devolve `PurchaseOrderDTO`.
- Os dois endpoints recalculam impostos e totais no Service, validam o tenant e recusam versões
  desactualizadas. Número, data de emissão e estado nunca são alterados pelo cliente.
- Ver `docs/EDITABLE_DOCUMENT_EDITORS_SPEC.md`.

### Saúde ocupacional

- `GET /api/hr/occupational-health/employee/{id}/summary` — resumo não clínico do último exame.
  Restrito a gestor/admin **e ao próprio trabalhador**: a aptidão é dado de saúde.
- `GET /api/hr/occupational-health/employee/{id}` — histórico clínico, restrito a gestor/admin.
  Cada consulta grava `OCCUPATIONAL_HEALTH_ACCESS` na auditoria.
- `GET /api/hr/occupational-health/expiring` — últimos exames a renovar em até 60 dias ou vencidos.
- `GET /api/hr/occupational-health/missing` — trabalhadores no activo sem exame de aptidão nenhum.
- `GET /api/hr/occupational-health/providers` — prestadores activos do cadastro de fornecedores.
- `GET /api/hr/occupational-health/costs?from=&to=` — custo dos exames no intervalo, por prestador.
- `POST /api/hr/occupational-health` — regista exame/renovação sem alterar o histórico anterior.
  Recusa texto com estado serológico e recusa número de factura sem valor.
- `POST /api/hr/occupational-health/{id}/pay` — paga o exame à clínica por saída de tesouraria.
  Encargo do empregador; pagar duas vezes é recusado. Ver
  [CONFORMIDADE_LEGAL_MZ_SPEC.md](CONFORMIDADE_LEGAL_MZ_SPEC.md).

### Inventário físico por armazém

- `POST /api/inventory/physical-counting` exige `warehouseId` em
  `CreateInventorySessionRequest`. O armazém deve estar activo e pertencer à empresa autenticada.
- `InventorySessionDTO` inclui `warehouseId`. Os construtores anteriores dos records permanecem
  disponíveis para os clientes já compilados; novos pedidos sem armazém são recusados.
- `POST /api/inventory/physical-counting/{id}/count` aceita apenas `itemId` da própria sessão.
- Antes do fecho de uma contagem cega, os campos de quantidade esperada, diferença e impacto
  financeiro são projectados como zero; `blindCounting` identifica que esses valores estão ocultos.
  Após `CLOSED`, o DTO devolve os valores reais.
- O fecho ajusta apenas os itens contados no armazém indicado. Uma contagem explícita de zero
  é distinta de uma linha não contada.
