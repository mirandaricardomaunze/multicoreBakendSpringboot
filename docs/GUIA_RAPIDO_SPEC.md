# Guia rápido dentro do programa — Especificação e harness

**Data:** 2026-12-20

## Objectivo

Uma loja nova começa sem manual: os primeiros passos estão no próprio programa.

## Regras

| Id | Regra |
|----|-------|
| GR-01 | F1 (e "ajuda", "guia" ou "suporte" na pesquisa Ctrl + K) abre a Ajuda no separador **Guia rápido**; os atalhos de teclado ficam no segundo separador. |
| GR-02 | O guia tem seis cartões: começar o dia no POS, fazer uma venda, M-Pesa e e-Mola, facturas e crédito, outras tarefas do caixa, quando algo corre mal. Frases curtas, com o nome do botão ou a tecla que o utilizador vê. |
| GR-03 | Só se nomeiam teclas que o POS liga e botões que existem; o texto vive em `QuickGuidePanel.SECTIONS`. |
| GR-04 | "Quando algo corre mal" diz o que mandar ao suporte: o que se fazia, a mensagem e uma captura do ecrã. Não tem número de contacto: cada fornecedor dá o seu. |

## Harness

`QuickGuideHarnessTest`: `gr01_helpOpensOnTheQuickGuideWithShortcutsSecond`, `gr02_everyPosKeyInTheGuideIsBound`,
`gr03_everyButtonNamedInTheGuideExists` (cada «rótulo» do guia existe no código do desktop).
