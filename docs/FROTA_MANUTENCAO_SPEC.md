# Frota — Manutenção (decisão 2026-12-04)

## Regras

1. **Plano de revisão por viatura**: a cada X km e/ou a cada Y dias (os dois vazios = sem plano).
2. **Registo de manutenção**: viatura, tipo (Revisão, Reparação, Pneus, Outro), data (não futura), quilómetros,
   oficina, trabalho feito e custo. Quilómetros acima dos actuais actualizam o odómetro da viatura.
3. **Só a Revisão reinicia a contagem**: passa a ser a última revisão (data e km) se for igual ou mais recente.
4. **Alerta**: "Revisão a chegar" quando faltam 500 km ou 15 dias ou menos; "Revisão vencida" quando passou
   (km ou data). Sem revisão anterior, os dias contam da data de registo da viatura e os km de zero.
5. **Contabilidade**, como o combustível: D 6222 Conservação e reparação da frota / C Caixa, na data da manutenção,
   uma vez por registo (`FleetMaintenancePostingHandler`, `JournalSource.FLEET_MAINTENANCE`). Custo zero não lança.
   As empresas com plano de contas recebem a conta 6222 pela V184.
6. Registar e definir o plano exige gestor ou administrador; fica na auditoria (`FLEET_MAINTENANCE`,
   `FLEET_SERVICE_PLAN`).

## Endpoints (`/api/fleet`)

| Método | Caminho | Para quê |
|---|---|---|
| POST | `/maintenance` | registar manutenção |
| GET | `/maintenance?vehicleId=` | histórico (empresa ou viatura) |
| GET | `/maintenance/service-status` | estado de cada viatura face ao plano, mais urgente primeiro |
| PUT | `/vehicles/{id}/service-plan` | definir o plano |

## Desktop

Frota › botão **Manutenção**: separador Revisões (estado, "Plano de Revisão") e Histórico; "Registar Manutenção".

## Harness

| ID | Teste |
|---|---|
| FM-01 revisão reinicia contagem, odómetro e evento | `FleetMaintenanceServiceTest.serviceRestartsTheCount_movesTheOdometer_andAsksForThePosting` |
| FM-02 reparação não reinicia; data futura recusada | `FleetMaintenanceServiceTest.repairDoesNotRestartTheServiceCount_andFutureDatesAreRefused` |
| FM-03 alertas por km e por dias | `FleetMaintenanceServiceTest.serviceStatusByKmAndByDays` |
| FM-04 lançamento 6222 / Caixa | `FleetMaintenanceServiceTest.postingIsFleetExpenseAgainstCash` |
