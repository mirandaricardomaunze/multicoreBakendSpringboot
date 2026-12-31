# Spec — Entrada de stock por caixas (cadastro/reposição)

> Permitir dar entrada de mercadoria **por nº de caixas** (mais unidades soltas), convertendo para
> unidades, sem alterar a unidade interna de stock nem as camadas de faturação/POS/guia/reserva.
> Toca apenas o [StockPanel](../src/main/java/mz/multicore/erp/gui/StockPanel.java) (apresentação/entrada).

**Última actualização:** 2026-07-01

## Problema

A loja compra e arruma mercadoria **às caixas** (ex.: 1 caixa de refresco = 24 unidades), mas o
sistema só aceitava a entrada de stock **em unidades** — o operador tinha de calcular à mão
`caixas × unidades`. Já existia a coluna **"Qtd Caixas"** no inventário (visualização) e o campo
**"Unidades por Caixa"** no cadastro do produto, mas faltava o caminho de **entrada por caixas**.

## Decisão

- **A unidade interna de stock é a UNIDADE.** Movimentos, reservas, faturação, guia de remessa e POS
  continuam **em unidades** — nada disso muda. A "caixa" é apenas uma **camada de entrada e de
  visualização** (conversão), nunca a unidade persistida.
- `Product.unitsPerBox` é o total derivado de `packagesPerBox × unitsPerPackage`.
  `Qtd Caixas = stock ÷ unitsPerBox`
  (visualização, já existente).
- Nos diálogos de **entrada de stock** (stock inicial após cadastro **e** "Adicionar Lote/Validade",
  que são o mesmo método `createBatchEntryDialog`), o operador introduz:
  - **Nº de Caixas** (inteiro ≥ 0),
  - **Unidades soltas** (≥ 0),
  - vendo as **unidades por caixa** do produto seleccionado e o **Total (unidades)** calculado em
    tempo real: `total = caixas × unitsPerBox + soltas`.
- A quantidade gravada no movimento de stock é o **total em unidades** — o resto do sistema não nota
  diferença. Validação: `total > 0`.
- O **Total (unidades)** recalcula quando muda o produto (e portanto `unitsPerBox`), o nº de caixas
  ou as unidades soltas.

## Venda ao grosso (faturação)

A loja também vende **caixas fechadas** a revendedores. Na **faturação** (não no POS, que é retalho
rápido à unidade) a linha ganhou um campo opcional **"Caixas"**: ao indicar o nº de caixas com um
produto seleccionado, a **Qtd (unidades)** preenche-se automaticamente = `caixas × unitsPerBox`. A
entrada directa em unidades continua a funcionar (campo "Caixas" vazio). **O cálculo de dinheiro é
sempre por unidade** — a caixa é só um multiplicador de conveniência; nada muda no `LineCalculator`
nem no IVA. O POS mantém-se por unidade (não é tocado).

## Não-objetivos

- Não alterar Services (faturação/POS/guia/reserva/inventário) nem DTOs — só a UI de entrada.
- Não converter o stock interno para caixas nem guardar caixas como unidade. A caixa é derivada.
- Não tocar na recepção de compras (`ComprasPanel`) nesta iteração — fica em unidades por agora.
- Não permitir caixas fracionadas (nº de caixas é inteiro; fracções entram como unidades soltas).

## 6. Entrada como no PHC: caixas, embalagens e unidades (decisão do responsável, 2026-12-31)

Substitui "caixas + soltas" acima onde houver diferença.

1. **Campos, iguais em todos os ecrãs que dão entrada de stock (web e desktop):** Caixas, Embalagens por caixa,
   Unidades por embalagem, Quantidade por caixa (calculada), Embalagens soltas, Unidades soltas e Total de unidades
   (calculado). As soltas servem para uma caixa incompleta e são opcionais.
2. **Regra única:** quantidade por caixa = embalagens por caixa × unidades por embalagem, nunca escrita à mão.
   Total = caixas × quantidade por caixa + embalagens soltas × unidades por embalagem + unidades soltas. As embalagens
   soltas são menos que uma caixa e as unidades soltas menos que uma embalagem; a composição e o total são maiores que
   zero. O servidor valida e calcula (`PackagingComposition`, `PackagingQuantity`); o ecrã só mostra a conta.
3. **Ficha do artigo:** os campos da composição vêm preenchidos do artigo. Mudá-los na entrada actualiza a ficha, só
   para quem pode alterar artigos (`products.update`); sem essa permissão a entrada com outra composição é recusada e o
   stock não muda. A mudança fica na auditoria (`PRODUCT_PACKAGING_UPDATE`).
4. **Stock em unidades:** o movimento guarda o total de unidades, como antes.
5. **Etapas:** (1) introdução de stock — `POST /api/inventory/movements/packaged`; (2) compras: linhas da encomenda,
   recepção e factura de compra; (3) transferências. A contagem física e a medição a granel ficam em unidades; as vendas
   não mudam.

| ID | Critério | Teste |
|----|----------|-------|
| CX-01 | Total e quantidade por caixa calculados pelo servidor; cada nível validado | `PackagedStockEntryHttpScenarioTest` |
| CX-02 | A composição escrita fica na ficha; sem `products.update` é recusada sem mexer no stock | `PackagedStockEntryHttpScenarioTest` |
| CX-UI-01 | Web: a introdução de stock usa `PackagingQuantityFields` e o endpoint por caixas; linhas de encomenda e factura de compra e transferências usam `PackageQuantityInput` (os mesmos campos, composição só de leitura); a conferência da recepção usa `PackagingCountCell` | `web/scripts/harness/rules.mjs` |
| CX-UI-02 | Desktop: a introdução de stock usa `PackagingEntryPanel` e o endpoint por caixas; compras e transferências lêem a composição em `ProductPackaging` e a conferência da recepção mostra as caixas (`PackagingBreakdown`) | `PackagedStockEntryUiHarnessTest` |

### 6.1 Compras e transferências (etapas 2 e 3)

- **Linhas da encomenda de compra, factura de compra e transferências (web):** os mesmos campos do ponto 1 da §6, com a
  composição tirada da ficha e só de leitura (a ficha muda-se na ficha ou na introdução de stock). O total em unidades
  continua a poder ser escrito e é desdobrado em caixas, embalagens e unidades.
- **Conferência da recepção:** na web, "A receber (boas)" escreve-se em caixas, embalagens soltas e unidades soltas, com
  o total em unidades por baixo e a composição junto ao produto; no desktop a célula mostra o total e as caixas
  ("749,00 · 10 cx · 2 emb · 5 un"). Danificado e falta definitiva ficam em unidades.
- **Desktop:** a encomenda de compra deixou de perder a composição (passava a N × 1); compras e transferências lêem a
  ficha num só sítio (`ProductPackaging`), também nas fichas antigas.
- O servidor de compras e transferências continua a receber unidades: as quantidades destes ecrãs não mexem na ficha.
