# Sessão expirada no desktop — Especificação e harness

**Última actualização:** 2026-12-04

## Problema

A sessão no servidor dura 8 horas (`AuthSessionService.SESSION_LIFETIME`). Passado esse tempo, o servidor responde
401 a todos os pedidos. Até agora, o desktop mostrava "Não foi possível carregar… O servidor recusou o pedido." em
todos os módulos e não dizia o que fazer. A revisão ao vivo de 2026-12-04 encontrou a janela assim depois de uma noite
aberta. Numa loja que deixa o computador ligado, isto acontecia todas as manhãs.

## Decisões

- Um 401 num pedido com sessão significa que a sessão terminou (expirou ou foi revogada). Não é "pedido recusado".
- A camada HTTP (`DesktopApiClient`) avisa `SessionExpiry` **uma vez por token**. Vários painéis actualizam ao mesmo
  tempo, e sem isto apareciam vários avisos.
- O `DesktopLauncher` mostra "Sessão terminada": "Por segurança, a sessão termina ao fim de 8 horas. Entre novamente
  para continuar." Depois fecha a janela e volta ao ecrã de entrada, pelo mesmo caminho do logout forçado por
  assinatura.
- O pedido que falhou devolve "A sua sessão terminou. Entre novamente para continuar.", nunca "O servidor recusou o
  pedido.".
- Um 401 sem sessão (o próprio login) mantém a mensagem do servidor e não força nada.
- O servidor não muda: a duração da sessão é uma regra de segurança (`docs/SEGURANCA_CONTAS_E_SEGREDOS_SPEC.md`).

## Harness

| Id | Cenário | Espera-se | Teste |
|----|---------|-----------|-------|
| SE-01 | 401 num pedido com sessão | Excepção com código 401 e a mensagem de sessão terminada | `DesktopApiClientTest.unauthorizedWithSession_reportsExpiryOnce_andExplains` |
| SE-02 | Vários 401 com o mesmo token | Um só aviso ao launcher | idem |
| SE-03 | 401 no login, sem sessão | Mensagem do servidor, nenhum aviso | `DesktopApiClientTest.unauthorizedWithoutSession_keepsServerMessage` |
