# Tarefa actual

Estado: **estabilização para produção** · Actualizado em: 2026-12-15
Histórico: [até 2026-12-15](archive/current-history-through-2026-12-15.md) (inclui as decisões 27 a 64) ·
[até 2026-10-31](archive/current-history-through-2026-10-31.md) ·
[até 2026-10-10](archive/current-history-through-2026-10-10.md)

Só trabalho activo, bloqueios e decisões abertas. Fases fechadas vão para `tasks/archive/`.
O grafo de entrega é `tasks/graph.yaml` (`docs/DELIVERY_GRAPH_SPEC.md`, `DeliveryGraphHarnessTest`).

## Trabalho activo

- **Sectores de actividade** (`docs/SECTORES_ACTIVIDADE_SPEC.md`): SA-C01..C18 e C21 feitos (F1-F6),
  incluindo entregas com agenda e prova (GOAL-017) e levantamento sem internet (GOAL-018); a tabela
  da SPEC ainda mostra SA-C08 e SA-C20 como parciais. Por fazer: verticais restauração, oficina/salão e
  farmácia (SA-C22..24, esta só após parecer jurídico). Falta revisão visual no desktop.
- **Registo de empresas** (`docs/EMPRESA_CADASTRO_PROFISSIONAL_SPEC.md`): CP-50..54 verdes ao vivo em 2026-12-16.
  A empresa nova nasce com as taxas de IVA e o armazém "Loja" (regra 6b da SPEC); avaliação mostra estado "Activa" (mantido).
- **Documentos comerciais** (`docs/COMERCIAL_DOCUMENTOS_AUDITORIA_SPEC.md`): decisões em aberto.
  Alteração de encomendas já no armazém feita em 2026-12-05 (V185, `docs/ORDER_EDITOR_SPEC.md`).
- **Comentários em inglês** (`docs/CODE_COMMENT_LANGUAGE_SPEC.md`): migração do legado por domínio.
- **POS antes do piloto** (`docs/POS_PRE_PILOTO_SPEC.md`): falta M-Pesa/e-Mola. Balança
  (`docs/BALANCA_SERIE_SPEC.md`) e gaveta (`docs/GAVETA_DINHEIRO_SPEC.md`) feitas, por validar na loja.
- **Segurança** (`docs/SEGURANCA_CONTAS_E_SEGREDOS_SPEC.md`): no VPS, correr `scripts/validar-producao.sh`
  antes de receber dados reais.

## Bloqueios antes de produção (externos)

- XSD oficial da AT-MZ para o SAF-T (`docs/FISCAL_SAFT_VALIDACAO_SPEC.md`).
- Homologação jurídica da conformidade legal e do contrato de licença.
- Hardware da loja: validar a balança real, gaveta, credenciais do operador móvel.
- Carga repetida no hardware final (`docs/CARGA_POSTGRES_SPEC.md`). Medido: 40 postos + 8 gestores
  dão p95 de 2,5 s com 1 vCPU; acima de ~20 postos activos subir para 2 vCPU.
- Aceitação assinada de `docs/GUIA_ACEITACAO_LOJA.md` numa loja piloto.

## Produção

- Cada push à `main` com CI verde actualiza o VPS e corre o smoke (`docs/DEPLOY_VPS_SPEC.md`).
- `validate-production` após cada deploy e às 08:00; backup nocturno cifrado e envio para o R2 às 00:30 UTC.
- Instalador por Release + workflow `publish-installer`.

## Regras permanentes

- O backend é headless e o único que conhece JPA, Flyway e a base de dados; o desktop só conhece
  `contracts`, clientes HTTP e integrações locais. DTOs HTTP compatíveis com o desktop anterior.
- Módulos desacoplados por `<Agregado>Lookup` (`docs/MODULE_DECOUPLING_SPEC.md`).
- UI segue `docs/UI_DESIGN_SYSTEM.md`, `AGENTS.md` e os SPECs de UI com harness (decisões 37 a 63 no histórico).
- Mensagens em português de Moçambique, ortografia anterior ao Acordo (`docs/ORTOGRAFIA_SPEC.md`).
- Regras fiscais, contabilísticas, de stock, POS, caixa ou salários não documentadas: perguntar antes.

## Próximos passos

- Uma dívida técnica por fase, com SPEC quando muda contrato, fluxo ou decisão duradoura.
- Testes dirigidos da área alterada e `mvn clean compile` antes de concluir.

## Arranque no Windows

Regra em `.agents/rules/startup_procedure.md` e `AGENTS.md`: encerrar `javaw` antigos, confirmar
`http://localhost:8080/actuator/health` `UP`, iniciar o desktop com `scripts/run_gui.bat`
(`-Djava.awt.headless=false -Dspring.profiles.active=desktop`).
