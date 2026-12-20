/**
 * Validades — equivalente web de gui/sector/ExpiryPanel.java.
 * Separador "Lotes por Vencer" (14 dias): remarcar (promoção até à validade), abater vencido, aplicar regras.
 * Separador "Regras de Remarcação" (capacidade MARKDOWNS). Ao abrir, um gestor aplica as regras uma vez por dia.
 */
import { useEffect, useMemo, useState } from 'react';
import {
  HiOutlineArrowPath, HiOutlineChartBar, HiOutlineClock, HiOutlineExclamationTriangle, HiOutlinePencil, HiOutlinePlus,
  HiOutlineReceiptPercent, HiOutlineSparkles, HiOutlineTag, HiOutlineTrash,
} from 'react-icons/hi2';
import toast from 'react-hot-toast';
import {
  Badge, Button, Checkbox, DataTable, Input, KpiCard, KpiGrid, Modal, PageHeader, Select, Tabs, useTab, type Column, type Tone,
} from '@/components/ui';
import { useAction, useApi, useCompanyKey } from '@/hooks/api';
import { sectorExpiryApi } from '@/api/modules/sectorExpiry';
import { companyId, requestKey } from '@/api/modules/sectorLookups';
import { useActiveRole } from '@/auth/session';
import { useCapabilities } from '@/layout/useMenuModules';
import type { ExpiryLotDTO, MarkdownRuleDTO, SaveMarkdownRuleRequest } from '@/contracts/generated';
import { fmtDate, fmtMoney, fmtNumber, today } from '@/lib/format';
import { parseNum, useCategories } from '@/components/sector/shared';

const STAGES: Record<string, { label: string; tone: Tone }> = {
  EXPIRED: { label: 'Vencido', tone: 'red' },
  TODAY: { label: 'Vence hoje', tone: 'red' },
  SOON: { label: '1 a 2 dias', tone: 'amber' },
  WEEK: { label: 'Esta semana', tone: 'blue' },
  LATER: { label: 'Mais tarde', tone: 'slate' },
};
const stageOf = (s: string | null | undefined) => STAGES[s ?? ''] ?? STAGES.LATER;
const stageKey = (s: string | null | undefined) => (s && STAGES[s] ? s : 'LATER');

function daysText(d: number): string {
  if (d < 0) return ` (há ${-d} ${d === -1 ? 'dia' : 'dias'})`;
  if (d === 0) return ' (hoje)';
  return ` (${d} ${d === 1 ? 'dia' : 'dias'})`;
}
const pct = (v: number | null | undefined) => (v == null || Number(v) === 0 ? '—' : `${fmtNumber(v)}%`);

/** Dia em que as regras já foram aplicadas automaticamente, por empresa (o desktop guarda-o no painel). */
const rulesAppliedOn = new Map<number, string>();

export default function ValidadesPage() {
  const [tab, setTab] = useTab('lots');
  const role = useActiveRole();
  const caps = useCapabilities();
  const markdowns = !caps || caps.length === 0 || caps.includes('MARKDOWNS');
  const company = useCompanyKey();
  const isManager = role === 'ADMIN' || role === 'MANAGER';

  const board = useApi(['sector', 'expiry', 'board'], () => sectorExpiryApi.board(14));
  const rules = useApi(['sector', 'expiry', 'rules'], sectorExpiryApi.rules);
  const [selected, setSelected] = useState<ExpiryLotDTO | null>(null);
  const [stage, setStage] = useState('');
  const [markdownLot, setMarkdownLot] = useState<ExpiryLotDTO | null>(null);
  const [writeOffLot, setWriteOffLot] = useState<ExpiryLotDTO | null>(null);
  const [rule, setRule] = useState<MarkdownRuleDTO | null | undefined>(undefined);

  const applyRules = useAction((silent: boolean) => sectorExpiryApi.applyRules().then((r) => ({ r, silent })), {
    invalidate: [['sector', 'expiry']], silentError: true,
    onSuccess: ({ r, silent }) => {
      if (r.created > 0) toast.success(`${r.created} ${r.created === 1 ? 'artigo remarcado' : 'artigos remarcados'} pelas regras.`);
      else if (!silent) toast.success('Nenhum artigo remarcado: os lotes já têm o desconto das regras.');
    },
  });
  const runApply = (silent: boolean) => applyRules.mutate(silent, {
    onError: (e) => { if (!silent) toast.error(`Não foi possível aplicar as regras: ${e.message}`); },
  });

  useEffect(() => {
    if (!isManager || !company) return;
    const d = today();
    if (rulesAppliedOn.get(company) === d) return;
    rulesAppliedOn.set(company, d);
    runApply(true);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isManager, company]);

  const lots = useMemo(() => (board.data?.lots ?? []).filter((l) => !stage || stageKey(l.stage) === stage), [board.data, stage]);
  const sel = selected && (board.data?.lots ?? []).find((l) => l.batchId === selected.batchId) ? selected : null;

  const columns: Column<ExpiryLotDTO>[] = [
    { key: 'stage', header: 'Situação', value: (l) => stageOf(l.stage).label, render: (l) => <Badge tone={stageOf(l.stage).tone}>{stageOf(l.stage).label}</Badge> },
    { key: 'expirationDate', header: 'Validade', render: (l) => `${fmtDate(l.expirationDate)}${daysText(l.daysLeft)}` },
    { key: 'productName', header: 'Artigo' },
    { key: 'batchNumber', header: 'Lote' },
    { key: 'warehouseName', header: 'Armazém' },
    { key: 'quantity', header: 'Qtd.', align: 'right', render: (l) => fmtNumber(l.quantity) },
    { key: 'costValue', header: 'Valor a custo', align: 'right', render: (l) => fmtMoney(l.costValue) },
    { key: 'markdownPct', header: 'Desconto hoje', align: 'right', render: (l) => pct(l.markdownPct) },
    { key: 'suggestedPct', header: 'Sugerido', align: 'right', render: (l) => pct(l.suggestedPct) },
  ];

  const ruleColumns: Column<MarkdownRuleDTO>[] = [
    { key: 'categoryName', header: 'Categoria', render: (r) => r.categoryName ?? 'Todos os perecíveis' },
    { key: 'daysBefore', header: 'A partir de', render: (r) => (r.daysBefore === 0 ? 'No dia da validade' : `${r.daysBefore} ${r.daysBefore === 1 ? 'dia antes' : 'dias antes'}`) },
    { key: 'percent', header: 'Desconto', align: 'right', render: (r) => pct(r.percent) },
    { key: 'active', header: 'Estado', render: (r) => <Badge tone={r.active ? 'green' : 'slate'}>{r.active ? 'Activo' : 'Inactivo'}</Badge> },
    { key: 'actions', header: '', align: 'right', sortable: false, render: (r) => <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => setRule(r)}>Editar</Button> },
  ];

  const b = board.data;
  const refresh = () => { board.refetch(); rules.refetch(); };

  return (
    <>
      <PageHeader title="Validades" subtitle="Lotes vencidos e por vencer, remarcação automática no POS e abate do que venceu, sem perder de vista o valor." icon={<HiOutlineClock />}
        actions={<Button variant="outline" icon={<HiOutlineArrowPath />} onClick={refresh}>Actualizar</Button>} />
      <KpiGrid>
        <KpiCard label="Vencido em stock" value={fmtMoney(b?.expiredCostValue)} hint="Valor a custo a abater" tone="red" icon={<HiOutlineExclamationTriangle />} />
        <KpiCard label="Em risco (7 dias)" value={fmtMoney(b?.atRiskCostValue)} hint="Valor a custo a vender já" tone="amber" icon={<HiOutlineClock />} />
        <KpiCard label="Lotes remarcados" value={b?.markedDownLots ?? '—'} hint="Com desconto hoje" tone="blue" icon={<HiOutlineTag />} />
        <KpiCard label="Perdas no mês" value={fmtMoney(b?.expiryLossesThisMonth)} hint="Abatido por validade" tone="slate" icon={<HiOutlineChartBar />} />
      </KpiGrid>

      <Tabs active={markdowns ? tab : 'lots'} onChange={setTab} tabs={[
        { id: 'lots', label: 'Lotes por Vencer', icon: <HiOutlineClock /> },
        ...(markdowns ? [{ id: 'rules', label: 'Regras de Remarcação', icon: <HiOutlineReceiptPercent /> }] : []),
      ]} />

      {tab === 'rules' && markdowns ? (
        <>
          <p className="mb-2 text-sm text-muted">Ex.: carne a 1 dia da validade com 40%; pão do dia anterior com 50%. A regra da categoria manda.</p>
          <DataTable columns={ruleColumns} rows={rules.data} loading={rules.isLoading} search={false}
            toolbar={<Button size="sm" variant="success" icon={<HiOutlinePlus />} onClick={() => setRule(null)}>Nova Regra</Button>} />
        </>
      ) : (
        <>
          <h3 className="mb-2 text-sm font-semibold text-slate-700 dark:text-slate-200">Lotes Vencidos e por Vencer (14 dias)</h3>
          <DataTable columns={columns} rows={lots} loading={board.isLoading} searchPlaceholder="Artigo, lote ou armazém…"
            rowKey={(l, i) => l.batchId ?? i} onRowClick={setSelected} selectedKey={sel?.batchId ?? null}
            toolbar={<>
              <Select value={stage} onChange={(e) => setStage(e.target.value)} placeholder="Todas as situações"
                options={Object.entries(STAGES).map(([k, v]) => ({ value: k, label: v.label }))} />
              {markdowns && <Button size="sm" variant="outline" icon={<HiOutlineSparkles />} loading={applyRules.isPending}
                title="Remarca agora todos os lotes cuja janela de desconto já começou" onClick={() => runApply(false)}>Aplicar Regras</Button>}
              <Button size="sm" variant="outline" icon={<HiOutlineTrash />} disabled={!sel || sel.daysLeft > 0}
                title="Abate o lote vencido como quebra por validade (aprovação acima da alçada)" onClick={() => sel && setWriteOffLot(sel)}>Abater Vencido</Button>
              {markdowns && <Button size="sm" icon={<HiOutlineTag />} disabled={!sel || sel.daysLeft < 0}
                title="Desconto no POS até ao fim da validade do lote (só gestão)" onClick={() => sel && setMarkdownLot(sel)}>Remarcar</Button>}
            </>} />
        </>
      )}

      {markdownLot && <MarkdownDialog lot={markdownLot} onClose={() => setMarkdownLot(null)} />}
      {writeOffLot && <WriteOffDialog lot={writeOffLot} onClose={() => setWriteOffLot(null)} />}
      {rule !== undefined && <RuleDialog existing={rule} onClose={() => setRule(undefined)} onSaved={() => rulesAppliedOn.delete(company)} />}
    </>
  );
}

function MarkdownDialog({ lot, onClose }: { lot: ExpiryLotDTO; onClose: () => void }) {
  const [percent, setPercent] = useState(String(lot.suggestedPct ?? 20));
  const save = useAction((p: number) => sectorExpiryApi.markdown(lot.batchId!, p), {
    success: (r) => `${lot.productName} remarcado com ${pct(r.markdownPct)} até ${fmtDate(lot.expirationDate)}.`,
    invalidate: [['sector', 'expiry']], onSuccess: onClose,
  });
  const submit = () => {
    const v = parseNum(percent);
    if (v == null || v < 1 || v > 90) return toast.error('Indique um desconto entre 1 e 90%.');
    save.mutate(v);
  };
  return (
    <Modal open onClose={onClose} title="Remarcar Artigo" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button icon={<HiOutlineTag />} loading={save.isPending} onClick={submit}>Remarcar</Button></>}>
      <div className="space-y-3 text-sm">
        <p><b>{lot.productName}</b> · lote {lot.batchNumber}<br />Validade {fmtDate(lot.expirationDate)}{daysText(lot.daysLeft)} · {fmtNumber(lot.quantity)} em stock</p>
        <p className="text-muted">O POS aplica o desconto sozinho até ao fim da validade. Como a venda sai do lote mais antigo, este lote sai primeiro.</p>
        <Input label="Desconto (%)" required hint="Entre 1 e 90" inputMode="decimal" value={percent} onChange={(e) => setPercent(e.target.value)} />
      </div>
    </Modal>
  );
}

function WriteOffDialog({ lot, onClose }: { lot: ExpiryLotDTO; onClose: () => void }) {
  const [notes, setNotes] = useState('');
  const [key] = useState(() => `EXP-${requestKey()}`);
  const save = useAction(sectorExpiryApi.writeOff, {
    success: `Lote ${lot.batchNumber} enviado para abate por validade.`, invalidate: [['sector', 'expiry']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Abater Lote Vencido" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="danger" icon={<HiOutlineTrash />} loading={save.isPending}
        onClick={() => save.mutate({ companyId: companyId(), batchId: lot.batchId, notes: notes.trim(), requestKey: key })}>Abater</Button></>}>
      <div className="space-y-3 text-sm">
        <p>Abater <b>{fmtNumber(lot.quantity)}</b> de <b>{lot.productName}</b> (lote {lot.batchNumber}, {fmtMoney(lot.costValue)} a custo) como quebra por validade.
          Acima da alçada fica à espera de aprovação da gestão.</p>
        <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
      </div>
    </Modal>
  );
}

function RuleDialog({ existing, onClose, onSaved }: { existing: MarkdownRuleDTO | null; onClose: () => void; onSaved: () => void }) {
  const categories = useCategories();
  const [categoryId, setCategoryId] = useState<number | null>(existing?.categoryId ?? null);
  const [days, setDays] = useState(String(existing?.daysBefore ?? 1));
  const [percent, setPercent] = useState(String(existing?.percent ?? 30));
  const [active, setActive] = useState(existing ? existing.active : true);
  const save = useAction(sectorExpiryApi.saveRule, {
    success: (r) => `Regra de remarcação de «${r.categoryName ?? 'Todos os perecíveis'}» guardada (${pct(r.percent)}).`,
    invalidate: [['sector', 'expiry']], onSuccess: () => { onSaved(); onClose(); },
  });
  const submit = () => {
    const v = parseNum(percent);
    if (v == null || v < 1 || v > 90) return toast.error('Indique um desconto entre 1 e 90%.');
    const d = Math.min(60, Math.max(0, Math.trunc(parseNum(days) ?? 0)));
    const req: SaveMarkdownRuleRequest = { id: existing?.id ?? null, companyId: companyId(), categoryId, daysBefore: d, percent: v, active };
    save.mutate(req);
  };
  return (
    <Modal open onClose={onClose} title={existing ? 'Editar Regra' : 'Nova Regra de Remarcação'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-sm text-muted">Desconto automático perto da validade.</p>
        <Select label="Categoria" value={categoryId ?? ''} onChange={(e) => setCategoryId(e.target.value ? Number(e.target.value) : null)}
          placeholder="Todos os perecíveis" options={(categories.data ?? []).filter((c) => c.id != null).map((c) => ({ value: c.id!, label: c.name ?? '' }))} />
        <Input label="Dias antes da validade (0 = no próprio dia)" type="number" min={0} max={60} value={days} onChange={(e) => setDays(e.target.value)} />
        <Input label="Desconto (%)" inputMode="decimal" value={percent} onChange={(e) => setPercent(e.target.value)} />
        <Checkbox label="Regra activa" checked={active} onChange={setActive} />
      </div>
    </Modal>
  );
}
