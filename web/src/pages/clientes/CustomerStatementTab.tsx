/**
 * Conta Corrente & Reconciliação — CustomerStatementPanel + CustomerStatementOperationsCoordinator +
 * SendStatementEmailDialog (envio do extracto por email).
 */
import { useMemo, useState } from 'react';
import {
  HiOutlineArrowPath, HiOutlineBanknotes, HiOutlineClock, HiOutlineDocumentText, HiOutlineExclamationTriangle,
  HiOutlinePaperAirplane, HiOutlinePrinter, HiOutlineScale,
} from 'react-icons/hi2';
import toast from 'react-hot-toast';
import {
  Button, DataTable, EmptyState, ErrorState, Input, KpiCard, Modal, Select, Textarea, type Column, FilterBar,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { openBlob } from '@/api/http';
import { customerStatementsApi, customersApi } from '@/api/modules/customers';
import type { CustomerStatementLineDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney, today } from '@/lib/format';

const ALL_BU = '';
const yearStart = () => today().slice(0, 5) + '01-01';

interface Row extends CustomerStatementLineDTO { _k: number }

export function CustomerStatementTab({ clientId, onClientChange }: { clientId: number | null; onClientChange: (id: number) => void }) {
  const clients = useApi(['customers', 'list'], customersApi.getClients);
  const canChange = useCanChangeRecords();
  const [start, setStart] = useState(yearStart());
  const [end, setEnd] = useState(today());
  const [bu, setBu] = useState(ALL_BU);
  const [emailOpen, setEmailOpen] = useState(false);

  // Como no desktop, sem cliente escolhido usa o primeiro da lista.
  const effectiveId = clientId ?? clients.data?.[0]?.id ?? null;
  const client = clients.data?.find((c) => c.id === effectiveId) ?? null;

  const statement = useApi(['customers', 'statement', effectiveId, start, end],
    () => customerStatementsApi.getCustomerStatement(effectiveId!, start || undefined, end || undefined),
    { enabled: effectiveId != null });
  const st = statement.data;

  const businessUnits = useMemo(() => {
    const set = new Set<string>();
    st?.lines?.forEach((l) => { if (l.businessUnitName?.trim()) set.add(l.businessUnitName); });
    return [...set].sort((a, b) => a.localeCompare(b, 'pt'));
  }, [st]);

  const rows: Row[] = useMemo(() => {
    if (!st) return [];
    const opening: Row = {
      _k: -1, date: st.startDate, documentType: 'TRANS', businessUnitName: '-', documentNumber: 'SALDO-ANT',
      description: 'Saldo Anterior Transmitido', reference: '-', debit: 0, credit: 0, runningBalance: st.openingBalance,
    };
    const lines = (st.lines ?? [])
      .filter((l) => !bu || (l.businessUnitName?.trim() || '-').toLowerCase() === bu.toLowerCase())
      .map((l, i) => ({ ...l, _k: i }));
    return [opening, ...lines];
  }, [st, bu]);

  const pdf = useAction(() => openBlob(customerStatementsApi.getCustomerStatementPdf(effectiveId!, start || undefined, end || undefined)));

  const columns: Column<Row>[] = [
    { key: 'date', header: 'Data', render: (l) => fmtDate(l.date) },
    { key: 'documentType', header: 'Tipo' },
    { key: 'businessUnitName', header: 'Negócio', wideOnly: true, render: (l) => l.businessUnitName?.trim() || '-' },
    { key: 'documentNumber', header: 'Nº Documento' },
    { key: 'description', header: 'Descrição', wideOnly: true, className: 'max-w-full sm:w-[260px] truncate' },
    { key: 'reference', header: 'Referência', wideOnly: true },
    { key: 'debit', header: 'Débito (+)', align: 'right', render: (l) => fmtMoney(l.debit ?? 0) },
    { key: 'credit', header: 'Crédito (-)', align: 'right', render: (l) => fmtMoney(l.credit ?? 0) },
    { key: 'runningBalance', header: 'Saldo Acumulado', align: 'right', render: (l) => <span className="font-semibold">{fmtMoney(l.runningBalance ?? 0)}</span> },
  ];

  if (clients.error) return <ErrorState error={clients.error} onRetry={() => clients.refetch()} />;

  return (
    <>
      <div className="mb-5 grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-5">
        <KpiCard label="Saldo Anterior" value={fmtMoney(st?.openingBalance ?? 0)} hint="Posição inicial" icon={<HiOutlineClock />} tone="slate" />
        <KpiCard label="Total Faturado (+)" value={fmtMoney(st?.totalDebits ?? 0)} hint="Débitos do período" icon={<HiOutlineDocumentText />} tone="blue" />
        <KpiCard label="Total Liquidado (-)" value={fmtMoney(st?.totalCredits ?? 0)} hint="Créditos/Recibos" icon={<HiOutlineBanknotes />} tone="green" />
        <KpiCard label="Saldo em Aberto" value={fmtMoney(st?.closingBalance ?? 0)} hint="Posição actual" icon={<HiOutlineScale />} tone="amber" />
        <KpiCard label="Total Vencido em Mora" value={fmtMoney(st?.overdueAmount ?? 0)} hint="Valores em atraso" icon={<HiOutlineExclamationTriangle />} tone="red" />
      </div>

      <FilterBar className="mb-3">
        <Select label="Cliente" containerClassName="w-80" value={effectiveId ?? ''} disabled={clients.isLoading}
          onChange={(e) => { setBu(ALL_BU); onClientChange(Number(e.target.value)); }}
          options={(clients.data ?? []).map((c) => ({ value: c.id!, label: `${c.name}${c.taxId?.trim() ? ` (NUIT: ${c.taxId})` : ''}` }))} />
        <Select label="Negócio" containerClassName="w-48" value={bu} onChange={(e) => setBu(e.target.value)}
          options={[{ value: ALL_BU, label: 'Todos os negócios' }, ...businessUnits.map((b) => ({ value: b, label: b }))]} />
        <Input label="Início" type="date" value={start} onChange={(e) => setStart(e.target.value)} containerClassName="w-40" />
        <Input label="Fim" type="date" value={end} onChange={(e) => setEnd(e.target.value)} containerClassName="w-40" />
        <div className="ml-auto flex flex-wrap gap-2">
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => statement.refetch()} disabled={effectiveId == null}>Actualizar</Button>
          <Button icon={<HiOutlinePrinter />} loading={pdf.isPending} disabled={effectiveId == null} onClick={() => pdf.mutate()}>Imprimir Extrato (PDF)</Button>
          {canChange && <Button variant="secondary" icon={<HiOutlinePaperAirplane />} disabled={effectiveId == null} onClick={() => setEmailOpen(true)}>Enviar por Email</Button>}
        </div>
      </FilterBar>

      {effectiveId == null && !clients.isLoading ? (
        <EmptyState title="Sem clientes" description="Registe um cliente para consultar a conta corrente." />
      ) : statement.error ? (
        <ErrorState error={statement.error} onRetry={() => statement.refetch()} />
      ) : (
        <DataTable columns={columns} rows={rows} loading={statement.isLoading || clients.isLoading} rowKey={(r) => r._k}
          searchPlaceholder="Pesquisar movimentos…" />
      )}

      {emailOpen && client && (
        <SendStatementEmailDialog clientId={client.id!} clientName={client.name ?? ''} defaultEmail={st?.email ?? client.email ?? ''}
          startDate={start} endDate={end} onClose={() => setEmailOpen(false)} />
      )}
    </>
  );
}

function SendStatementEmailDialog({ clientId, clientName, defaultEmail, startDate, endDate, onClose }: {
  clientId: number; clientName: string; defaultEmail: string; startDate: string; endDate: string; onClose: () => void;
}) {
  const [email, setEmail] = useState(defaultEmail);
  const [subject, setSubject] = useState(`Extrato de Conta Corrente - ${clientName || 'MULTICORE ERP'}`);
  const [note, setNote] = useState('Exmo.(a) Cliente,\nSegue em anexo o extrato actualizado da sua conta corrente para reconciliação e conferência.');
  const [error, setError] = useState<string>();

  const send = useAction(
    () => customerStatementsApi.sendCustomerStatementEmail({
      clientId, recipientEmail: email.trim(), subject, messageNote: note, startDate: startDate || null, endDate: endDate || null,
    }),
    {
      onSuccess: (r) => {
        if (r?.success) { toast.success(r.message || 'Extrato enviado.'); onClose(); }
        else toast.error(r?.message || 'Não foi possível enviar o extrato.');
      },
    },
  );

  const submit = () => {
    const e = email.trim();
    if (!e || !e.includes('@')) { setError('Por favor, introduza um endereço de correio electrónico válido.'); return; }
    setError(undefined);
    send.mutate();
  };

  return (
    <Modal open onClose={onClose} title="Enviar Extrato por Email"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button icon={<HiOutlinePaperAirplane />} loading={send.isPending} onClick={submit}>Enviar Extrato</Button></>}>
      <div className="form-flow">
        <p className="text-sm text-muted">Despacho oficial do documento em PDF para a caixa de correio do cliente.</p>
        <Input label="Email do Destinatário" required type="email" value={email} onChange={(e) => setEmail(e.target.value)} error={error} autoFocus />
        <Input label="Assunto da Mensagem" value={subject} onChange={(e) => setSubject(e.target.value)} />
        <Textarea label="Mensagem / Nota de Acompanhamento" rows={5} value={note} onChange={(e) => setNote(e.target.value)} />
      </div>
    </Modal>
  );
}
