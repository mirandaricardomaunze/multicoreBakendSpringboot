# Diálogos: um só desenho e mensagens próprias — Especificação e harness

**Última actualização:** 2026-12-06

## Decisão (responsável, 2026-12-06)

Todos os diálogos da aplicação têm o mesmo desenho e mensagens próprias: cada diálogo diz, por baixo do título, o
que faz e sobre que registo; cada mensagem de resultado diz o que aconteceu a que registo.

## Levantamento

- 182 formulários (`ModernFormDialog`) e 26 diálogos com `DialogChrome` já partilhavam a moldura. Os 6 diálogos de
  detalhe (Cliente, Fornecedor, Encomenda, "Ver detalhes", Acerca) tinham cabeçalho próprio, com o ícone solto e sem
  linha, avatar com iniciais e rodapé sem divisória.
- 23 formulários não tinham subtítulo (ou tinham-no vazio).
- 222 mensagens de sucesso: muitas já nomeavam o documento, mas 44 diziam "com sucesso", várias acabavam em "!" e
  outras eram vagas ("Utilizador criado.", "Tabela eliminada.").
- Ficam com desenho próprio, por natureza: a pesquisa global (Ctrl+K), o indicador de progresso e o Painel Executivo
  (tema próprio, `docs/SALA_DE_REUNIOES_TV_SPEC.md` §7).

## Regras

| Id | Regra |
|----|-------|
| DG-01 | Os diálogos de detalhe usam o cabeçalho comum (ícone em caixa, título, subtítulo, linha) com o estado à direita, e o rodapé comum (linha, botões à direita, verde em último). Pessoas e empresas levam ícone, não iniciais. |
| DG-02 | Todo o formulário tem subtítulo próprio: uma frase que diz o que faz e sobre que registo ("Anular a fatura FT-2026/1 de Consumidor Final"). |
| DG-03 | Toda a mensagem de resultado diz o que aconteceu a que registo, com número, nome ou valor ("Fatura FT-2026/1 anulada.", "Movimento de caixa de 500,00 MT registado."). Sem "com sucesso" nem pontos de exclamação. Valores em pt-MZ (`DisplayNumbers`). |

## Harness

`DialogMessagesHarnessTest`: `dg01_detailDialogsUseTheSharedHeader`, `dg02_everyFormDialogHasItsOwnSubtitle`,
`dg03_resultMessagesArePlainAndSpecific`. Continuam em vigor `DialogChromeHarnessTest` e `DialogButtonsHarnessTest`.
