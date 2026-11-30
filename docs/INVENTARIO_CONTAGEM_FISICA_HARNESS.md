# HARNESS-ICF-001: Matriz de Testes e Conformidade do Inventário Físico

> Cenários que provam [INVENTARIO_CONTAGEM_FISICA_SPEC.md](INVENTARIO_CONTAGEM_FISICA_SPEC.md).

## Matriz de Conformidade

| ID | Requisito | Critério de Aceitação |
|---|---|---|
| **ICF-01** | Criação de Sessão | Nova sessão inicia no estado `DRAFT` com numeração `INV-YYYY/N` e itens carregados do catálogo de produtos. |
| **ICF-02** | Contagem Cega | Em modo `blindCounting = true`, os DTOs para operadores não expõem a quantidade esperada nem a variação até à conclusão. |
| **ICF-03** | Registo por Código de Barras | Scanner de código de barras localiza o produto e incrementa ou define a quantidade contada com precisão de 3 casas decimais. |
| **ICF-04** | Apuramento Financeiro | Cálculo correto de `totalSurplusValue`, `totalDeficitValue` e `netFinancialImpact` com base no custo médio/histórico do produto. |
| **ICF-05** | Reconciliação de Stock | Ao fechar a sessão (`CLOSED`), os stocks dos produtos são atualizados exatamente para as quantidades contadas e são registados movimentos `INVENTARIO_AJUSTE`. |
| **ICF-06** | Dossiê PDF A4 | Emissão limpa do PDF em A4 com cabeçalho da empresa, tabela de divergências e termo de responsabilidade. |
| **ICF-07** | UI Swing Responsiva | Painel `PhysicalInventoryPanel` responsivo, em conformidade com o tema escuro (`UIHelper`), com atalhos de barra de pesquisa e tamanho $\le 1000$ linhas. |

## Um só inventário e diferença à vista do gestor (GOAL-020, SPEC §4)

| ID | Garantia | Teste |
|---|---|---|
| ICF-07 | Servidor: perfis que não são ADMIN/MANAGER recebem esperado, diferença e impacto vazios enquanto a sessão não está `CLOSED`; ADMIN/MANAGER recebem sempre; depois de `CLOSED` todos recebem; o dossiê PDF segue a regra (§4.2) | `InventoryCountingVisibilityTest` (`icf07_*`) |
| ICF-08 | Abertura de sessão sem a caixa de contagem cega; `blind_counting` deixa de decidir (§4.2) | `InventoryCountingVisibilityTest` (`icf08_*`) |
| ICF-09 | Contado aceita vírgula ou ponto até 3 casas; negativo/inválido mostra aviso e não envia; nunca ignorado em silêncio (§4.3) | `PhysicalInventoryCountEntryTest` (`icf09_*`) |
| ICF-10 | Gestor: diferença e impacto da linha e KPIs actualizam logo ao aceitar o valor; erro do servidor repõe o valor anterior; formato numérico do projecto (§4.3) | `PhysicalInventoryCountEntryTest` (`icf10_*`) · `UiPrecisionHarnessTest` |
| ICF-11 | Contador: o separador nunca mostra esperado, diferença nem impacto antes do fecho (§4.2) | `PhysicalInventoryCountEntryTest` (`icf11_*`) |
| ICF-12 | Cada contado aceite mostra "Guardado" (erro mostra "Não guardado" e a mensagem); frase de ajuda fixa sobre gravação automática e Fecho & Acerto (§4.4) | `PhysicalInventoryCountEntryTest` (`icf12_*`) |
| ICF-UI-01 | Só o separador "Inventário Físico": botão e diálogo antigos removidos do Stock; folha de contagem para imprimir no separador com escolha de armazém (§4.1); a folha está no menu "Imprimir" do separador (`PhysicalInventoryCountSheetAction`) | `PhysicalInventoryUnificationHarnessTest` (`icfUi01_*`) · `DesktopThinContextTest` |
