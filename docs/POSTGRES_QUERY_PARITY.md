# Paridade das consultas com PostgreSQL

## Problema

O desenvolvimento e quase todos os testes correm em H2, e a produção corre em PostgreSQL. Uma consulta pode
funcionar em H2 e falhar em produção com erro 500. Aconteceu no teste de 25/12/2026: a lista de atribuições
de Qualidade & HST (`GET /api/quality/assignments`) dava 500, e o ecrã mostrava "Sem registos.".

Causa: `(:search IS NULL OR LOWER(x) LIKE LOWER(CONCAT('%', :search, '%')))`. Sem pesquisa, o parâmetro
nulo chega ao PostgreSQL como `bytea`, e `lower(bytea)` não existe. Em H2 funciona.

## Regras

| ID | Regra | Teste |
|----|-------|-------|
| PQ-01 | As pesquisas de Qualidade (atribuições e equipamentos) correm em PostgreSQL com e sem texto, com filtros e com página cheia (que obriga à consulta de contagem) | `PostgresQueryParityHarnessTest` (corre no `scripts/verify-backup-restore.ps1`, job `postgres-parity` do CI) |
| PQ-02 | Nenhuma consulta de repositório testa um parâmetro de texto com `IS NULL` e lhe aplica `LOWER`, `UPPER`, `CONCAT` ou `LIKE`. "Sem filtro" passa como `''` em minúsculas e compara-se com `:param = ''`, como em `AuditLogRepository` | `NullableTextQueryHarnessTest` (todos os builds, sem PostgreSQL) |

Uma consulta paginada com `JOIN FETCH` declara um `countQuery` sem `FETCH`.

## Ecrã

Uma leitura que falha no servidor (5xx) ou sem ligação mostra um aviso ("Não foi possível carregar estes
dados."), um por consulta, em `web/src/api/queryFailures.ts`. As respostas 4xx ficam com a página, porque
uma recusa pode ser esperada (perfil sem acesso, registo inexistente).
