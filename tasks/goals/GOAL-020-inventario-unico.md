---
id: GOAL-020
title: "Um só inventário físico, com a diferença calculada logo para o gestor"
status: DONE
priority: HIGH
spec: docs/INVENTARIO_CONTAGEM_FISICA_SPEC.md
harness: docs/INVENTARIO_CONTAGEM_FISICA_HARNESS.md
verify: ["InventoryCountingVisibilityTest", "PhysicalInventoryCountEntryTest", "PhysicalInventoryUnificationHarnessTest", "PhysicalInventoryHarnessTest", "UiPrecisionHarnessTest", "DesktopThinContextTest"]
blockedBy: []
---

# Objectivo

O Stock passa a ter um só "Inventário Físico". O gestor vê a diferença e o valor em dinheiro a mudar logo
que escreve o contado; quem conta não vê a quantidade do sistema (regra no servidor). Valores com vírgula
deixam de ser ignorados. Regras em `docs/INVENTARIO_CONTAGEM_FISICA_SPEC.md` §4 (responsável, 2026-11-29).

## Critérios de aceitação

- [x] ICF-07 — servidor esconde esperado/diferença/impacto a quem não é gestor até ao fecho — `InventoryCountingVisibilityTest`
- [x] ICF-08 — abertura sem caixa de contagem cega — `InventoryCountingVisibilityTest`
- [x] ICF-09 — contado com vírgula ou ponto, inválido avisado — `PhysicalInventoryCountEntryTest`
- [x] ICF-10 — diferença, impacto e KPIs actualizam logo para o gestor — `PhysicalInventoryCountEntryTest`
- [x] ICF-11 — contador nunca vê o sistema antes do fecho — `PhysicalInventoryCountEntryTest`
- [x] ICF-12 — confirmação "Guardado" e frase de ajuda no ecrã — `PhysicalInventoryCountEntryTest`
- [x] ICF-UI-01 — só o separador; folha de contagem no separador — `PhysicalInventoryUnificationHarnessTest`

## Fora de âmbito

- Apagar dados ou endpoints das contagens antigas; mudar a reconciliação ao fechar (ICF-05).

## Perguntas em aberto

(Vazio. A IA escreve aqui quando precisa de decisão humana e passa o goal a BLOCKED.)

## Registo de progresso

<!-- uma linha por iteração: data · critério · resultado -->
- 2026-11-29 · ICF-07 · `InventoryCountingQueryService.toDTO` aplica `InventoryCountingVisibility`: quem não é ADMIN/MANAGER recebe esperado, diferença, impacto e totais em dinheiro vazios (sessão marcada `blindCounting=true`) até `CLOSED`; gestores sempre; o dossiê PDF mostra `***`. `InventoryCountingVisibilityTest` 4/4 verde. Nota p/ ICF-11: os KPIs Sobras/Faltas do desktop ainda formatam o null ("null MT") para quem conta.
- 2026-11-29 · ICF-08 · Diálogo de abertura sem a caixa "Activar Contagem Cega" (o desktop envia `false`); o servidor deixa de gravar `blindCounting` do pedido (campo mantido no contrato só por compatibilidade com desktops antigos, já que `fail-on-unknown-properties=true`) e a coluna fica ignorada. `InventoryCountingVisibilityTest` 6/6 verde.
- 2026-11-29 · ICF-09 · `PhysicalInventoryCountParser` aceita vírgula ou ponto (até 3 casas) e rejeita vazio/texto/negativo/mais casas com aviso PT-MZ; a coluna "Contado" (`PhysicalInventoryCountEditHandler`) avisa, repõe o anterior e não envia; o campo "Qtd" fica marcado e não envia. Causa raiz do "ignorado": a tabela era ligada antes de existirem o botão Registar e o campo de bipagem (NPE engolido) — agora liga depois da barra. `PhysicalInventoryCountEntryTest` 6/6 verde.
- 2026-11-29 · ICF-10 · Ao aceitar um contado na tabela, `PhysicalInventoryCountPreview` recalcula logo a diferença, o impacto e os KPIs (contados, sobras, faltas, variação) e a resposta do servidor confirma; em erro a linha e os KPIs voltam ao anterior com a mensagem. Só calcula o que o servidor enviou (a quem conta, esperado/totais continuam vazios). Tabela e KPIs passam ao formato do projecto (`PhysicalInventoryFormat`, `1.460,00`; KPIs vazios mostram `***` em vez de "null MT"). Fora de âmbito: o campo Bipar/Registar ainda espera pela resposta do servidor (painel no limite de 240 linhas). `PhysicalInventoryCountEntryTest` 10/10 verde.
- 2026-11-30 · ICF-11 · Corrigida a falha do gate: com a sessão oculta (`blindCounting` e não `CLOSED`) os KPIs Sobras/Faltas mostram `***` mesmo que o servidor envie valores, a tabela usa a mesma regra (`PhysicalInventoryViewCoordinator.hidesSystemValues`) e a espreitadela passa a ler o Impacto da coluna certa (antes lia o custo unitário). Depois do fecho todos vêem o resultado. `PhysicalInventoryCountEntryTest` 14/14 verde; gate completo verde.
- 2026-11-30 · ICF-12 · `PhysicalInventorySaveFeedback`: frase fixa "As contagens guardam-se sozinhas. No fim, use Ciclo da Sessão › Fecho & Acerto…" entre os KPIs e o card da tabela; por baixo da tabela (sobre a paginação) um `InlineFeedbackPanel` mostra "Guardado" com o produto/código, o contado e a hora após cada gravação aceite (Enter na tabela ou Registar) e "Não guardado" com a mensagem em erro, fechando sozinho após alguns segundos. O card mantém a tabela no centro (harness do painel intacto); painel em 240 linhas. `PhysicalInventoryCountEntryTest` 18/18 verde, harnesses do painel e `DesktopThinContextTest` verdes.
- 2026-11-30 · ICF-UI-01 · Saíram do Stock o item "Inventário Físico" do menu Mais acções e o diálogo `StockInventoryCountActions` (ficheiro removido; `/api/inventory-counts` e os dados antigos ficam no servidor). O separador passa a ter o menu "Imprimir" com "Dossiê PDF" e "Folha de Contagem" (`PhysicalInventoryCountSheetAction`: escolha de todos os armazéns ou um, reutiliza `renderCountSheet` e abre o modal de impressão). `PhysicalInventoryUnificationHarnessTest` 5/5 verde; suite do desktop e `DesktopThinContextTest` verdes.
