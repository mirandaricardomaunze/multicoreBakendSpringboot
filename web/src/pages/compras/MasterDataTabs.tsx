/** Gestão de Fornecedores, Gestão de Negócios e Custos de Importação (LandedCostPanel). */
import { useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineBriefcase, HiOutlineCheckCircle, HiOutlineCube, HiOutlinePencil, HiOutlinePlus, HiOutlineTrash } from 'react-icons/hi2';
import { Badge, Button, Card, Checkbox, ConfirmDialog, DataTable, Input, KpiCard, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { purchasesApi } from '@/api/modules/purchases';
import { stockProductsApi } from '@/api/modules/stockProducts';
import type {
  BusinessUnitDTO, CreateLandedCostRequest, CreateSupplierRequest, LandedCostAllocationDTO, LandedCostAllocationMethod,
  LandedCostChargeRequest, LandedCostPreviewDTO, LandedCostType, SupplierDTO,
} from '@/contracts/generated';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import { toNum, useCompanyId } from '@/components/domain/inventory';
import { CurrencyField, useBaseCurrency, useSuppliers, type CurrencyValue } from './shared';

/* ───────────── Fornecedores ───────────── */

export function SuppliersTab() {
  const companyId = useCompanyId();
  const q = useSuppliers();
  const [status, setStatus] = useState('');
  const [editing, setEditing] = useState<SupplierDTO | null | undefined>(undefined);
  const [toggle, setToggle] = useState<SupplierDTO | null>(null);
  const setActive = useAction((s: SupplierDTO) => purchasesApi.setSupplierActive(s.id!, companyId, !s.active), {
    success: 'Fornecedor actualizado.', invalidate: [['purchases', 'suppliers']], onSuccess: () => setToggle(null),
  });
  const rows = (q.data ?? []).filter((s) => !status || (status === 'A') === s.active);
  const columns: Column<SupplierDTO>[] = [
    { key: 'name', header: 'Nome do Fornecedor' }, { key: 'taxId', header: 'NUIT/NIF' }, { key: 'phone', header: 'Telefone' },
    { key: 'contactPerson', header: 'Contacto', wideOnly: true }, { key: 'email', header: 'Correio Electrónico', wideOnly: true }, { key: 'address', header: 'Endereço', wideOnly: true },
    { key: 'paymentTermDays', header: 'Prazo (dias)', align: 'right' },
    { key: 'active', header: 'Estado', render: (s) => <Badge tone={s.active ? 'green' : 'slate'}>{s.active ? 'Activo' : 'Inactivo'}</Badge> },
    { key: 'a', header: '', align: 'right', sortable: false, render: (s) => (
      <div className="flex justify-end gap-1">
        <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => setEditing(s)}>Editar</Button>
        <Button size="xs" variant={s.active ? 'ghost' : 'success'} onClick={() => setToggle(s)}>{s.active ? 'Desactivar' : 'Activar'}</Button>
      </div>
    ) },
  ];
  return (
    <>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} searchPlaceholder="Nome ou NUIT…"
        toolbar={<>
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados" options={[{ value: 'A', label: 'Activo' }, { value: 'I', label: 'Inactivo' }]} />
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setEditing(null)}>Novo Fornecedor</Button>
        </>} />
      {editing !== undefined && <SupplierForm existing={editing} onClose={() => setEditing(undefined)} />}
      <ConfirmDialog open={!!toggle} onClose={() => setToggle(null)} loading={setActive.isPending} tone={toggle?.active ? 'danger' : 'success'}
        title={toggle?.active ? 'Desactivar fornecedor' : 'Activar fornecedor'} message={`Confirma ${toggle?.active ? 'desactivar' : 'activar'} o fornecedor «${toggle?.name}»?`}
        onConfirm={() => toggle && setActive.mutate(toggle)} />
    </>
  );
}

function SupplierForm({ existing, onClose }: { existing: SupplierDTO | null; onClose: () => void }) {
  const companyId = useCompanyId();
  const [f, setF] = useState({
    name: existing?.name ?? '', taxId: existing?.taxId ?? '', phone: existing?.phone ?? '', contactPerson: existing?.contactPerson ?? '',
    email: existing?.email ?? '', address: existing?.address ?? '', term: String(existing?.paymentTermDays ?? 30),
  });
  const save = useAction(() => {
    if (!f.name.trim() || !f.taxId.trim()) throw new Error('Nome e NUIT/NIF são campos obrigatórios.');
    const term = Number.parseInt(f.term.trim(), 10);
    if (!Number.isFinite(term)) throw new Error('Indique o prazo de pagamento em dias (ex.: 30).');
    const req: CreateSupplierRequest = {
      name: f.name.trim(), taxId: f.taxId.trim(), email: f.email.trim(), address: f.address.trim(), phone: f.phone.trim(),
      contactPerson: f.contactPerson.trim(), companyId, paymentTermDays: term,
    };
    return existing ? purchasesApi.updateSupplier(existing.id!, req) : purchasesApi.createSupplier(req);
  }, { success: `Fornecedor '${f.name.trim()}' ${existing ? 'actualizado' : 'registado'}.`, invalidate: [['purchases', 'suppliers']], onSuccess: onClose });
  const field = (k: keyof typeof f, label: string, extra: Record<string, unknown> = {}) =>
    <Input label={label} value={f[k]} onChange={(e) => setF({ ...f, [k]: e.target.value })} {...extra} />;
  return (
    <Modal open onClose={onClose} title={existing ? 'Editar Fornecedor' : 'Novo Fornecedor'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Guardar</Button></>}>
      <div className="space-y-3">
        {field('name', 'Nome / Empresa', { required: true })}
        {field('taxId', 'NUIT / NIF (9 dígitos)', { required: true })}
        {field('phone', 'Telefone')}{field('contactPerson', 'Pessoa de Contacto')}
        {field('email', 'Correio Electrónico', { type: 'email' })}{field('address', 'Endereço')}
        {field('term', 'Prazo de pagamento (dias)', { inputMode: 'numeric' })}
      </div>
    </Modal>
  );
}

/* ───────────── Linhas de Negócio ───────────── */

export function BusinessUnitsTab() {
  const companyId = useCompanyId();
  const q = useApi(['purchases', 'business-units'], () => purchasesApi.getBusinessUnitsByCompany(companyId), { enabled: companyId > 0 });
  const [status, setStatus] = useState('');
  const [editing, setEditing] = useState<BusinessUnitDTO | null | undefined>(undefined);
  const toggle = useAction((b: BusinessUnitDTO) => purchasesApi.toggleActiveBusinessUnit(b.id!), {
    success: 'Estado da linha de negócio actualizado.', invalidate: [['purchases', 'business-units']],
  });
  const list = q.data ?? [];
  const rows = list.filter((b) => !status || (status === 'A') === b.active);
  return (
    <>
      <div className="mb-5 grid grid-cols-1 gap-3 sm:grid-cols-3">
        <KpiCard label="Total de Negócios" value={list.length} hint="Linhas registadas" tone="blue" icon={<HiOutlineBriefcase />} />
        <KpiCard label="Negócios Activos" value={list.filter((b) => b.active).length} hint="Em operação comercial" tone="green" icon={<HiOutlineCheckCircle />} />
        <KpiCard label="Artigos Vinculados" value={list.reduce((a, b) => a + (b.productCount ?? 0), 0)} hint="Total de produtos associados" tone="slate" icon={<HiOutlineCube />} />
      </div>
      <DataTable<BusinessUnitDTO> rows={rows} loading={q.isLoading} searchPlaceholder="Código, nome ou fornecedor…"
        toolbar={<>
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados" options={[{ value: 'A', label: 'Activo' }, { value: 'I', label: 'Inactivo' }]} />
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setEditing(null)}>Novo Negócio</Button>
        </>}
        columns={[
          { key: 'code', header: 'Código' }, { key: 'name', header: 'Nome da Linha de Negócio' },
          { key: 'supplierName', header: 'Fornecedor Principal', value: (b) => b.supplierName ?? '—' },
          { key: 'productCount', header: 'Artigos', align: 'right' },
          { key: 'description', header: 'Descrição Comercial', value: (b) => b.description || '—' },
          { key: 'active', header: 'Estado', render: (b) => <Badge tone={b.active ? 'green' : 'slate'}>{b.active ? 'Activo' : 'Inactivo'}</Badge> },
          { key: 'a', header: '', align: 'right', sortable: false, render: (b) => (
            <div className="flex justify-end gap-1">
              <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => setEditing(b)}>Editar</Button>
              <Button size="xs" variant="ghost" loading={toggle.isPending && toggle.variables?.id === b.id} onClick={() => toggle.mutate(b)}>{b.active ? 'Desactivar' : 'Activar'}</Button>
            </div>
          ) },
        ]} />
      {editing !== undefined && <BusinessUnitForm edit={editing} onClose={() => setEditing(undefined)} />}
    </>
  );
}

function BusinessUnitForm({ edit, onClose }: { edit: BusinessUnitDTO | null; onClose: () => void }) {
  const suppliers = useSuppliers();
  const [code, setCode] = useState(edit?.code ?? '');
  const [name, setName] = useState(edit?.name ?? '');
  const [desc, setDesc] = useState(edit?.description ?? '');
  const [supplierId, setSupplierId] = useState(edit?.supplierId ? String(edit.supplierId) : '');
  const save = useAction(() => {
    const c = code.trim().toUpperCase(); const n = name.trim(); const d = desc.trim() || null;
    if (!c) throw new Error('Indique o código do negócio (ex.: UNL, BAT, FOOD).');
    if (!n) throw new Error('Indique o nome da linha de negócio.');
    const sid = supplierId ? Number(supplierId) : null;
    return edit
      ? purchasesApi.updateBusinessUnit(edit.id!, { code: c, name: n, supplierId: sid, description: d, active: edit.active })
      : purchasesApi.createBusinessUnit({ code: c, name: n, supplierId: sid, description: d });
  }, { success: `Linha de negócio «${name.trim()}» ${edit ? 'actualizada' : 'criada'}.`, invalidate: [['purchases', 'business-units']], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} title={edit ? `Editar Linha de Negócio ${edit.code}` : 'Nova Linha de Negócio'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Guardar</Button></>}>
      <p className="mb-3 text-sm text-muted">Associa produtos e compras à divisão comercial (ex.: Unilever, BAT, Alimentares).</p>
      <div className="form-flow">
        <Input label="Código (ex.: UNL, BAT, FOOD)" required value={code} onChange={(e) => setCode(e.target.value)} />
        <Input label="Nome da Linha de Negócio" required value={name} onChange={(e) => setName(e.target.value)} />
        <Select label="Fornecedor Fabricante Associado" value={supplierId} onChange={(e) => setSupplierId(e.target.value)}
          options={[{ value: '', label: '— Nenhum / Fornecedor livre —' }, ...(suppliers.data ?? []).map((s) => ({ value: s.id!, label: s.name ?? '' }))]} />
        <Input label="Descrição Comercial" value={desc} onChange={(e) => setDesc(e.target.value)} />
      </div>
    </Modal>
  );
}

/* ───────────── Custos de Importação (CI) ───────────── */

const CHARGE_TYPES: Record<LandedCostType, string> = {
  FRETE: 'Frete', SEGURO: 'Seguro', DIREITOS_ADUANEIROS: 'Direitos aduaneiros', DESPACHANTE: 'Despachante', IVA_ADUANEIRO: 'IVA aduaneiro', OUTRO: 'Outro',
};
const METHODS: Record<LandedCostAllocationMethod, string> = { VALOR: 'Valor', PESO: 'Peso', QUANTIDADE: 'Quantidade' };
interface ChargeDraft { request: LandedCostChargeRequest; supplierName: string; vatLabel: string }

export function LandedCostTab() {
  const companyId = useCompanyId();
  const purchases = useApi(['purchases', 'invoices'], () => purchasesApi.getPurchasesByCompany(companyId), { enabled: companyId > 0 });
  const received = (purchases.data ?? []).filter((p) => p.status === 'COMPLETED' && p.warehouseId != null);
  const [chosen, setChosen] = useState<number[]>([]);
  const [charges, setCharges] = useState<ChargeDraft[]>([]);
  const [method, setMethod] = useState<LandedCostAllocationMethod>('VALOR');
  const [preview, setPreview] = useState<LandedCostPreviewDTO | null>(null);
  const [adding, setAdding] = useState(false);
  const request = (): CreateLandedCostRequest => {
    if (!chosen.length) throw new Error('Escolha pelo menos uma compra recebida.');
    if (!charges.length) throw new Error('Indique pelo menos uma linha de custo.');
    return { purchaseIds: chosen, allocationMethod: method, documentDate: null, charges: charges.map((c) => c.request) };
  };
  const doPreview = useAction(() => purchasesApi.previewLandedCost(request()), { onSuccess: setPreview });
  const confirm = useAction(() => purchasesApi.confirmLandedCost(request()), {
    success: (d) => `${d.documentNumber} confirmado · Dívidas criadas em contas a pagar: ${(d.charges ?? []).map((c) => c.payableNumber).join(', ')}.`,
    invalidate: [['purchases']], onSuccess: () => { setChosen([]); setCharges([]); setMethod('VALOR'); setPreview(null); },
  });
  const changed = <T,>(fn: (v: T) => void) => (v: T) => { fn(v); setPreview(null); };
  return (
    <div className="space-y-4">
      <div className="grid gap-4 lg:grid-cols-2">
        <Card title="Compras recebidas" bodyClassName="p-0">
          <p className="px-4 pt-3 text-xs text-muted">Escolha as compras a que os custos se aplicam.</p>
          <DataTable search={false} dense rows={received} columns={[
            { key: 'c', header: 'Escolher', sortable: false, render: (p) => <Checkbox label="" checked={chosen.includes(p.id!)} onChange={(v) => changed(setChosen)(v ? [...chosen, p.id!] : chosen.filter((x) => x !== p.id))} /> },
            { key: 'purchaseNumber', header: 'Nº Documento' }, { key: 'supplierName', header: 'Fornecedor' },
            { key: 'purchaseDate', header: 'Data', render: (p) => fmtDate(p.purchaseDate) }, { key: 'currency', header: 'Moeda' },
            { key: 'base', header: 'Total (moeda base)', align: 'right', render: (p) => fmtMoney(p.baseTotalAmount ?? p.totalAmount) },
          ]} />
        </Card>
        <Card title="Linhas de custo" actions={<Button size="sm" icon={<HiOutlinePlus />} onClick={() => setAdding(true)}>Nova linha</Button>} bodyClassName="p-0">
          <p className="px-4 pt-3 text-xs text-muted">Cada linha gera uma dívida ao seu fornecedor.</p>
          <DataTable search={false} dense rows={charges} rowKey={(_, i) => i} columns={[
            { key: 't', header: 'Tipo', render: (c) => CHARGE_TYPES[c.request.type!] }, { key: 's', header: 'Fornecedor', render: (c) => c.supplierName },
            { key: 'cur', header: 'Moeda', render: (c) => c.request.currency }, { key: 'r', header: 'Câmbio', render: (c) => (c.request.exchangeRate == null ? 'Proposto/1' : String(c.request.exchangeRate)) },
            { key: 'v', header: 'Valor', align: 'right', render: (c) => fmtNumber(c.request.amount) }, { key: 'iva', header: 'IVA', render: (c) => c.vatLabel },
            { key: 'x', header: '', sortable: false, render: (_c, i) => <Button size="xs" variant="ghost" icon={<HiOutlineTrash />} onClick={() => changed(setCharges)(charges.filter((_, j) => j !== i))} /> },
          ]} />
        </Card>
      </div>
      <Card title="Pré-visualização por artigo (moeda base)" actions={<>
        <Select value={method} onChange={(e) => changed(setMethod)(e.target.value as LandedCostAllocationMethod)} options={Object.entries(METHODS).map(([v, l]) => ({ value: v, label: `Repartição: ${l}` }))} />
        <Button size="sm" variant="outline" loading={doPreview.isPending} onClick={() => doPreview.mutate()}>Pré-visualizar</Button>
        <Button size="sm" variant="success" disabled={!preview} loading={confirm.isPending} onClick={() => confirm.mutate()}>Confirmar CI</Button>
      </>} bodyClassName="p-0">
        {preview && <p className="px-4 pt-3 text-sm">Custo nos artigos <b>{fmtMoney(preview.capitalizableCost)}</b> · IVA dedutível <b>{fmtMoney(preview.deductibleVat)}</b> · Total das dívidas <b>{fmtMoney(preview.payableTotal)}</b></p>}
        <DataTable<LandedCostAllocationDTO> search={false} dense rows={preview?.lines ?? []} rowKey={(_, i) => i} columns={[
          { key: 'purchaseNumber', header: 'Compra' }, { key: 'productName', header: 'Artigo' },
          { key: 'receivedQuantity', header: 'Qtd recebida', align: 'right', render: (l) => fmtNumber(l.receivedQuantity) },
          { key: 'unitCostBefore', header: 'Custo unit. original', align: 'right', render: (l) => fmtMoney(l.unitCostBefore) },
          { key: 'shareAmount', header: 'Custo acrescentado', align: 'right', render: (l) => fmtMoney(l.shareAmount) },
          { key: 'unitCostAfter', header: 'Custo unit. final', align: 'right', render: (l) => fmtMoney(l.unitCostAfter) },
        ]} />
      </Card>
      {adding && <ChargeModal onClose={() => setAdding(false)} onAdd={(c) => { changed(setCharges)([...charges, c]); setAdding(false); }} />}
    </div>
  );
}

function ChargeModal({ onClose, onAdd }: { onClose: () => void; onAdd: (c: ChargeDraft) => void }) {
  const suppliers = useSuppliers();
  const vat = useApi(['stock', 'vat-rates'], stockProductsApi.getActiveVatRates);
  const base = useBaseCurrency();
  const [type, setType] = useState<LandedCostType>('FRETE');
  const [supplierId, setSupplierId] = useState('');
  const [currency, setCurrency] = useState<CurrencyValue>({ currency: base, rate: '' });
  const [amount, setAmount] = useState('');
  const [vatId, setVatId] = useState('');
  const takesVat = type !== 'IVA_ADUANEIRO';
  const add = () => {
    const sup = suppliers.data?.find((s) => s.id === Number(supplierId));
    if (!sup) { toast.error('Escolha o fornecedor da linha de custo.'); return; }
    const v = toNum(amount);
    if (v == null || v <= 0) { toast.error('Indique o valor sem IVA.'); return; }
    const foreign = currency.currency !== base;
    const vatRate = takesVat && vatId ? vat.data?.find((r) => r.id === Number(vatId)) : undefined;
    onAdd({
      request: { type, supplierId: sup.id, currency: currency.currency, exchangeRate: foreign ? toNum(currency.rate) : null, amount: v, taxRateId: vatRate?.id ?? null },
      supplierName: sup.name ?? '', vatLabel: vatRate?.name ?? 'Sem IVA',
    });
  };
  return (
    <Modal open onClose={onClose} title="Nova linha de custo" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button icon={<HiOutlinePlus />} onClick={add}>Adicionar linha</Button></>}>
      <p className="mb-3 text-sm text-muted">Frete, seguro, direitos, despachante ou IVA aduaneiro.</p>
      <div className="form-flow">
        <Select label="Tipo" value={type} onChange={(e) => { setType(e.target.value as LandedCostType); if (e.target.value === 'IVA_ADUANEIRO') setVatId(''); }}
          options={Object.entries(CHARGE_TYPES).map(([v, l]) => ({ value: v, label: l }))} />
        <Select label="Fornecedor" value={supplierId} placeholder="— Seleccione —" onChange={(e) => setSupplierId(e.target.value)} options={(suppliers.data ?? []).map((s) => ({ value: s.id!, label: s.name ?? '' }))} />
        <CurrencyField value={currency} onChange={setCurrency} base={base} />
        <Input label="Valor sem IVA (moeda da linha)" required inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} hint="Valor do serviço ou imposto." />
        <Select label="IVA do serviço" disabled={!takesVat} value={vatId} onChange={(e) => setVatId(e.target.value)} hint="Taxas de IVA da empresa. O IVA aduaneiro não leva taxa."
          options={[{ value: '', label: 'Sem IVA' }, ...(vat.data ?? []).map((r) => ({ value: r.id!, label: r.name ?? '' }))]} />
      </div>
    </Modal>
  );
}

