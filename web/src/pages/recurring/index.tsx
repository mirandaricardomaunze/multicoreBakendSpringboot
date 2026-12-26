/**
 * Avenças & Contratos — equivalente web do RecurringContractsPanel do desktop
 * (+ RecurringContractFormDialog, RecurringAutoBillingToggle, RecurringContractsOperationsCoordinator).
 */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiOutlineArrowPath, HiOutlineBanknotes, HiOutlineClock, HiOutlineDocumentText, HiOutlineExclamationCircle, HiOutlinePlus, HiOutlineCog6Tooth, HiOutlineBolt,
} from 'react-icons/hi2';
import {
  Badge, Button, Checkbox, ConfirmDialog, DataTable, ErrorState, FormGrid, Input, KpiCard, KpiGrid, Modal, PageHeader, SearchInput, Select, type Column, type Tone,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSession } from '@/auth/session';
import { recurringApi } from '@/api/modules/recurring';
import { customersApi } from '@/api/modules/customers';
import { BillingFrequencyValues } from '@/contracts/generated';
import type { BatchBillingResultDTO, BillingFrequency, ContractStatus, CreateRecurringContractRequest, RecurringContractDTO } from '@/contracts/generated';
import { fmtDate, fmtDateTime, fmtMoney, today } from '@/lib/format';

/** BillingFrequency.label() */
const FREQ_LABELS: Record<BillingFrequency, string> = { MONTHLY: 'Mensal', QUARTERLY: 'Trimestral', BIANNUAL: 'Semestral', ANNUAL: 'Anual' };
const STATUS: Record<ContractStatus, { label: string; tone: Tone }> = {
  ACTIVE: { label: 'Activo', tone: 'green' }, SUSPENDED: { label: 'Suspenso', tone: 'amber' },
  EXPIRED: { label: 'Expirado', tone: 'slate' }, CANCELLED: { label: 'Cancelado', tone: 'red' },
};
/** ContractStatus.nextStatuses(): suspension can be undone; expired and cancelled are final (renew instead). */
const NEXT_STATUSES: Record<ContractStatus, ContractStatus[]> = {
  ACTIVE: ['SUSPENDED', 'CANCELLED'], SUSPENDED: ['ACTIVE', 'CANCELLED'], EXPIRED: [], CANCELLED: [],
};

export default function RecurringPage() {
  const list = useApi(['recurring', 'contracts'], recurringApi.listContracts);
  const [q, setQ] = useState('');
  const [freq, setFreq] = useState('');
  const [status, setStatus] = useState('');
  const [creating, setCreating] = useState(false);
  const [renewing, setRenewing] = useState<RecurringContractDTO | null>(null);
  const [managing, setManaging] = useState<RecurringContractDTO | null>(null);
  const [batchConfirm, setBatchConfirm] = useState(false);
  const [batchResult, setBatchResult] = useState<BatchBillingResultDTO | null>(null);

  const contracts = useMemo(() => list.data ?? [], [list.data]);
  const kpis = useMemo(() => {
    const t = today();
    let active = 0, due = 0, inactive = 0, total = 0;
    for (const c of contracts) {
      if (c.status === 'ACTIVE') {
        active++;
        total += c.fixedAmount ?? 0;
        if (c.nextBillingDate && c.nextBillingDate <= t) due++;
      } else inactive++;
    }
    return { active, due, inactive, total };
  }, [contracts]);

  const rows = useMemo(() => {
    const term = q.trim().toLowerCase();
    return contracts.filter((c) => (!freq || c.frequency === freq) && (!status || (c.status ?? 'ACTIVE') === status)
      && (!term || [c.contractNumber, c.customerName, c.customerNuit, c.description].some((v) => v?.toLowerCase().includes(term))));
  }, [contracts, q, freq, status]);

  const batch = useAction(() => recurringApi.runBatchBilling(today()), {
    success: (r) => `Faturação em lote concluída: ${r.contractsProcessed} contratos processados, ${r.invoicesGenerated} faturas emitidas (${fmtMoney(r.totalBilledAmount ?? 0)}).`,
    invalidate: [['recurring']],
    onSuccess: (r) => { setBatchConfirm(false); setBatchResult(r); },
  });

  const columns: Column<RecurringContractDTO>[] = [
    { key: 'contractNumber', header: 'Nº Contrato', render: (c) => <span className="font-medium">{c.contractNumber}</span> },
    { key: 'customerName', header: 'Cliente', render: (c) => c.customerName ?? `Cliente #${c.customerId}` },
    { key: 'customerNuit', header: 'NUIT', wideOnly: true, render: (c) => c.customerNuit ?? '—' },
    { key: 'description', header: 'Serviço / Descrição', wideOnly: true, className: 'max-w-full sm:w-[220px] truncate' },
    { key: 'frequency', header: 'Frequência', render: (c) => (c.frequency ? FREQ_LABELS[c.frequency] : '—') },
    { key: 'billingDayOfMonth', header: 'Dia Emissão', wideOnly: true, render: (c) => `Dia ${c.billingDayOfMonth}` },
    { key: 'fixedAmount', header: 'Valor Fixo', align: 'right', render: (c) => (c.fixedAmount != null ? fmtMoney(c.fixedAmount) : '—') },
    { key: 'startDate', header: 'Início', wideOnly: true, render: (c) => fmtDate(c.startDate) },
    { key: 'nextBillingDate', header: 'Próx. Faturação', render: (c) => fmtDate(c.nextBillingDate) },
    { key: 'lastBilledDate', header: 'Última Emissão', wideOnly: true, render: (c) => (c.lastBilledDate ? fmtDate(c.lastBilledDate) : 'Nunca') },
    { key: 'autoRenew', header: 'Renovação', render: (c) => (c.autoRenew ? 'Sim' : 'Não') },
    { key: 'status', header: 'Estado', render: (c) => { const s = STATUS[c.status ?? 'ACTIVE']; return <Badge tone={s.tone}>{s.label}</Badge>; } },
    { key: 'actions', header: '', align: 'right', sortable: false, render: (c) => <Button size="xs" variant="outline" icon={<HiOutlineCog6Tooth />} onClick={() => setManaging(c)}>Gerir</Button> },
  ];

  return (
    <>
      <PageHeader title="Avenças & Contratos" subtitle="Gestão de avenças e faturação periódica" icon={<HiOutlineDocumentText />}
        actions={
          <>
            <Button variant="primary" icon={<HiOutlineBolt />} onClick={() => setBatchConfirm(true)}>Faturar Avenças</Button>
            <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setCreating(true)}>Novo Contrato</Button>
          </>
        } />
      <KpiGrid>
        <KpiCard label="Avenças Activas" value={`${kpis.active} Contratos`} hint="Contratos em vigor" icon={<HiOutlineDocumentText />} tone="blue" />
        <KpiCard label="Receita Recorrente Fixa" value={fmtMoney(kpis.total)} hint="Valor periódico acumulado" icon={<HiOutlineBanknotes />} tone="green" />
        <KpiCard label="A Faturar Este Mês" value={`${kpis.due} A Faturar`} hint="Contratos prontos para emissão" icon={<HiOutlineClock />} tone="amber" />
        <KpiCard label="Suspensos / Expirados" value={`${kpis.inactive} Inactivos`} hint="Necessitam de renovação" icon={<HiOutlineExclamationCircle />} tone="red" />
      </KpiGrid>

      {batchResult && (batchResult.errors?.length ?? 0) > 0 && (
        <div className="mb-4 rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-300">
          <div className="flex items-start justify-between gap-2">
            <span><strong>Avisos de faturação:</strong> {batchResult.errors!.join('; ')}</span>
            <Button size="xs" variant="ghost" onClick={() => setBatchResult(null)}>Fechar</Button>
          </div>
        </div>
      )}

      {list.error ? <ErrorState error={list.error} onRetry={() => list.refetch()} /> : (
        <DataTable columns={columns} rows={rows} loading={list.isLoading} search={false} onRowClick={setManaging}
          toolbar={
            <>
              <SearchInput value={q} onChange={setQ} placeholder="Pesquisar por contrato, cliente, NUIT ou serviço..." className="w-80" />
              <Select value={freq} onChange={(e) => setFreq(e.target.value)} className="w-44"
                options={[{ value: '', label: 'Todas as Frequências' }, ...BillingFrequencyValues.map((f) => ({ value: f, label: FREQ_LABELS[f] }))]} />
              <Select value={status} onChange={(e) => setStatus(e.target.value)} className="w-40"
                options={[{ value: '', label: 'Todos os estados' }, ...(['ACTIVE', 'SUSPENDED', 'EXPIRED', 'CANCELLED'] as ContractStatus[]).map((s) => ({ value: s, label: STATUS[s].label }))]} />
              <Button variant="outline" size="sm" icon={<HiOutlineArrowPath />} onClick={() => list.refetch()}>Actualizar</Button>
            </>
          } />
      )}
      <AutoBillingToggle />

      {creating && <ContractFormDialog onClose={() => setCreating(false)} />}
      {renewing && <ContractFormDialog key={renewing.id ?? 0} from={renewing} onClose={() => setRenewing(null)} />}
      {managing && <ManageStatusDialog key={managing.id ?? 0} contract={managing} onClose={() => setManaging(null)}
        onRenew={() => { setRenewing(managing); setManaging(null); }} />}
      <ConfirmDialog open={batchConfirm} onClose={() => setBatchConfirm(false)} loading={batch.isPending} tone="primary"
        title="Faturação Recorrente em Lote" confirmLabel="Processar Ciclo"
        message="Deseja processar o ciclo de faturação de todas as avenças activas vencidas até hoje? Serão emitidas faturas comerciais e os contratos serão actualizados automaticamente."
        onConfirm={() => batch.mutate()} />
    </>
  );
}

/** RecurringAutoBillingToggle — só gestor/administrador pode alterar. */
function AutoBillingToggle() {
  const canEdit = useSession((s) => {
    const role = s.companies.find((c) => c.id === s.activeCompanyId)?.role;
    return s.superAdmin || role === 'ADMIN' || role === 'MANAGER';
  });
  const q = useApi(['recurring', 'auto-billing'], recurringApi.getAutoBilling);
  const set = useAction((on: boolean) => recurringApi.setAutoBilling(on), {
    success: (r) => (r.enabled ? 'Facturação automática ligada.' : 'Facturação automática desligada.'),
    invalidate: [['recurring', 'auto-billing']],
  });
  const s = q.data;
  const last = !s?.lastRunAt ? 'ainda não correu' : `última: ${fmtDateTime(s.lastRunAt)} — ${s.lastRunSummary ?? ''}`;
  return (
    <div className="mt-3 flex flex-wrap items-center gap-3 rounded-lg border border-hairline bg-surface px-4 py-2 text-sm">
      <Checkbox label="Facturação automática" checked={!!s?.enabled} disabled={!canEdit || !s || set.isPending} onChange={(v) => set.mutate(v)} />
      <span className="text-muted">
        {q.error ? 'Não foi possível ler a facturação automática.' : !s ? 'A carregar…' : s.enabled ? `${s.scheduleLabel ?? ''} · ${last}` : `Desligada · ${last}`}
      </span>
    </div>
  );
}

/** Renewing starts the day after the old contract's end, or today when it ended earlier or had no end. */
function renewalStart(from: RecurringContractDTO) {
  if (!from.endDate) return today();
  const next = new Date(`${from.endDate}T00:00:00`);
  next.setDate(next.getDate() + 1);
  const iso = `${next.getFullYear()}-${String(next.getMonth() + 1).padStart(2, '0')}-${String(next.getDate()).padStart(2, '0')}`;
  return iso > today() ? iso : today();
}

/** New contract; with {@code from}, a renewal filled in from an expired or cancelled one (a new contract, new number). */
function ContractFormDialog({ onClose, from }: { onClose: () => void; from?: RecurringContractDTO }) {
  const clients = useApi(['customers', 'list'], customersApi.getClients);
  const [number, setNumber] = useState('');
  const [customerId, setCustomerId] = useState(from?.customerId ? String(from.customerId) : '');
  const [description, setDescription] = useState(from?.description ?? '');
  const [frequency, setFrequency] = useState<BillingFrequency>(from?.frequency ?? 'MONTHLY');
  const [day, setDay] = useState(from?.billingDayOfMonth ?? 1);
  const [amount, setAmount] = useState(from?.fixedAmount != null ? String(from.fixedAmount) : '');
  const [start, setStart] = useState(from ? renewalStart(from) : today());
  const [end, setEnd] = useState('');
  const [autoRenew, setAutoRenew] = useState(from?.autoRenew ?? true);
  const [errors, setErrors] = useState<Record<string, string>>({});

  const create = useAction((req: CreateRecurringContractRequest) => recurringApi.createContract(req), {
    success: from ? `Contrato ${from.contractNumber} renovado num contrato novo.` : 'Novo contrato de faturação recorrente registado.',
    invalidate: [['recurring']], onSuccess: onClose,
  });

  const submit = () => {
    const e: Record<string, string> = {};
    if (!number.trim()) e.number = 'O número do contrato é obrigatório.';
    if (!customerId) e.customer = 'Seleccione o cliente.';
    if (!description.trim()) e.description = 'A descrição do serviço/avença é obrigatória.';
    const value = Number(amount.trim().replace(',', '.'));
    if (!amount.trim() || !Number.isFinite(value)) e.amount = 'Valor fixo inválido.';
    else if (value <= 0) e.amount = 'O valor fixo deve ser positivo.';
    if (!start) e.start = 'Data de início inválida.';
    if (end && start && end < start) e.end = 'A data de término não pode ser anterior à data de início.';
    setErrors(e);
    if (Object.keys(e).length) { toast.error('Corrija os campos assinalados.'); return; }
    create.mutate({
      contractNumber: number.trim(), customerId: Number(customerId), description: description.trim(), frequency,
      billingDayOfMonth: day, fixedAmount: value, startDate: start, endDate: end || null, autoRenew,
    });
  };

  return (
    <Modal open onClose={onClose} title={from ? `Renovar Contrato ${from.contractNumber}` : 'Registar Novo Contrato Recorrente'}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={create.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-sm text-muted">{from
          ? `Contrato novo com as condições de ${from.contractNumber}; confirme o número, as datas e o valor. O contrato anterior fica como está, no histórico.`
          : 'Adicionar contrato de avença com faturação periódica.'}</p>
        <Input label="Nº do Contrato" required value={number} onChange={(e) => setNumber(e.target.value)} error={errors.number} />
        <Select label="Cliente" required value={customerId} onChange={(e) => setCustomerId(e.target.value)} error={errors.customer} disabled={clients.isLoading}
          placeholder={clients.isLoading ? 'A carregar clientes…' : 'Seleccione o cliente'}
          options={(clients.data ?? []).map((c) => ({ value: c.id!, label: `${c.name}${c.taxId ? ` (NUIT: ${c.taxId})` : ''} · #${c.id}` }))} />
        <Input label="Descrição do Serviço" required value={description} onChange={(e) => setDescription(e.target.value)} error={errors.description} />
        <FormGrid>
          <Select label="Periodicidade" required value={frequency} onChange={(e) => setFrequency(e.target.value as BillingFrequency)}
            options={BillingFrequencyValues.map((f) => ({ value: f, label: FREQ_LABELS[f] }))} />
          <Select label="Dia de Cobrança (1-31)" required value={day} onChange={(e) => setDay(Number(e.target.value))}
            options={Array.from({ length: 31 }, (_, i) => ({ value: i + 1, label: `Dia ${i + 1}` }))} />
        </FormGrid>
        <Input label="Valor Fixo sem IVA (MT)" required inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} error={errors.amount} />
        <FormGrid>
          <Input label="Data de Início" required type="date" value={start} onChange={(e) => setStart(e.target.value)} error={errors.start} />
          <Input label="Data de Término (Opcional)" type="date" value={end} onChange={(e) => setEnd(e.target.value)} error={errors.end} />
        </FormGrid>
        <Checkbox label="Renovação Automática do Contrato" checked={autoRenew} onChange={setAutoRenew} />
      </div>
    </Modal>
  );
}

const STATUS_ACTIONS: Record<ContractStatus, string> = {
  ACTIVE: 'Reactivar Contrato (Em Vigor)', SUSPENDED: 'Suspender Contrato', CANCELLED: 'Cancelar Contrato', EXPIRED: 'Expirado',
};

function ManageStatusDialog({ contract, onClose, onRenew }: { contract: RecurringContractDTO; onClose: () => void; onRenew: () => void }) {
  const current = contract.status ?? 'ACTIVE';
  const options = NEXT_STATUSES[current];
  const [status, setStatus] = useState<ContractStatus | ''>(options[0] ?? '');
  const [billMissed, setBillMissed] = useState(false);
  const reactivating = current === 'SUSPENDED' && status === 'ACTIVE';
  const missed = useApi(['recurring', 'missed-periods', contract.id ?? 0], () => recurringApi.missedPeriods(contract.id!), { enabled: reactivating });
  const periods = missed.data ?? [];
  const update = useAction((s: ContractStatus) => recurringApi.updateStatus(contract.id!, s, reactivating && billMissed), {
    success: status ? `Estado do contrato alterado para ${STATUS[status].label}.` : '', invalidate: [['recurring']], onSuccess: onClose,
  });

  if (options.length === 0) {
    return (
      <Modal open onClose={onClose} title="Gestão do Contrato" size="sm"
        footer={<><Button variant="outline" onClick={onClose}>Fechar</Button>
          <Button icon={<HiOutlineArrowPath />} onClick={onRenew}>Renovar</Button></>}>
        <p className="text-sm text-muted">
          O contrato {contract.contractNumber} está {STATUS[current].label.toLowerCase()} e não pode ser reaberto. Para continuar a
          faturar este cliente, Renovar cria um contrato novo com as mesmas condições.
        </p>
      </Modal>
    );
  }
  return (
    <Modal open onClose={onClose} title="Gestão do Contrato" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={update.isPending} disabled={!status || (reactivating && missed.isLoading)}
          onClick={() => status && update.mutate(status)}>Guardar</Button></>}>
      <div className="space-y-3">
        <p className="text-sm text-muted">Seleccione a acção desejada para o contrato {contract.contractNumber}.</p>
        <Select label="Novo Estado" required value={status} onChange={(e) => setStatus(e.target.value as ContractStatus)}
          options={options.map((s) => ({ value: s, label: STATUS_ACTIONS[s] }))} />
        {status === 'CANCELLED' && (
          <p className="text-sm text-muted">Cancelar é definitivo: o contrato deixa de faturar e não pode ser reaberto (só renovado).</p>
        )}
        {reactivating && (missed.isLoading ? <p className="text-sm text-muted">A verificar os períodos em falta…</p> : periods.length > 0 && (
          <div className="space-y-2 rounded-lg border border-hairline p-3 text-sm">
            <p>Enquanto esteve suspenso, o contrato não faturou {periods.length === 1 ? '1 período' : `${periods.length} períodos`}:{' '}
              {periods.map((d) => fmtDate(d)).join(', ')}.</p>
            <p className="text-muted">Por defeito não são faturados: a faturação recomeça no próximo período.</p>
            <Checkbox label={`Faturar também ${periods.length === 1 ? 'este período' : `estes ${periods.length} períodos`}`}
              checked={billMissed} onChange={setBillMissed} />
          </div>
        ))}
      </div>
    </Modal>
  );
}
