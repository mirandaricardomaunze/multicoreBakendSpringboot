/**
 * Promoções de Loja — equivalente a gui/PromotionsPanel.java + PromotionFormDialog.java:
 * lista, criação e activar/desactivar.
 */
import { useMemo, useState } from 'react';
import { HiArrowPath, HiOutlinePower, HiOutlineReceiptPercent } from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, ErrorState, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { sectorPromotionApi } from '@/api/modules/sectorPricing';
import { companyId } from '@/api/modules/sectorLookups';
import type { CreatePromotionRequest, PromotionDTO } from '@/contracts/generated';
import { fmtDate, today } from '@/lib/format';
import { discountInput } from '@/lib/discount';
import { parseNum, useCategories, useProducts } from '@/components/sector/shared';
import { SearchPicker } from '@/components/sector/SearchPicker';
import { PROMOTIONS_KEY } from './keys';

const typeLabel = (p: PromotionDTO) => (p.type === 'PERCENT' ? 'Percentagem' : 'Leve X, pague Y');
const scopeLabel = (p: PromotionDTO) => (p.productName ? `Produto: ${p.productName}` : p.categoryName ? `Categoria: ${p.categoryName}` : '—');
/** PromotionsOperationsCoordinator.benefit */
const benefit = (p: PromotionDTO) => (p.type === 'PERCENT'
  ? (p.percentValue == null ? '—' : `-${String(Number(p.percentValue)).replace('.', ',')}%`)
  : `Leve ${p.buyQuantity}, pague ${p.payQuantity}`);
const buName = (p: PromotionDTO) => (p.businessUnitName?.trim() ? p.businessUnitName : '—');

export function PromotionsTab() {
  const promotions = useApi([...PROMOTIONS_KEY], sectorPromotionApi.findByCompany);
  const [bu, setBu] = useState('');
  const [type, setType] = useState('');
  const [state, setState] = useState('');
  const [creating, setCreating] = useState(false);
  const [toggle, setToggle] = useState<PromotionDTO | null>(null);

  const businessUnits = useMemo(() => [...new Set((promotions.data ?? []).map(buName).filter((b) => b && b !== '—'))].sort() as string[],
    [promotions.data]);
  const rows = (promotions.data ?? []).filter((p) =>
    (!bu || buName(p) === bu) && (!type || p.type === type || (type === 'BUY_X_GET_Y' && p.type !== 'PERCENT'))
    && (!state || (state === 'ACTIVE' ? p.active : !p.active)));

  const setActive = useAction((p: PromotionDTO) => sectorPromotionApi.setActive(p.id!, !p.active), {
    success: (r) => `Promoção ${r?.active ? 'activada' : 'desactivada'}.`, invalidate: [PROMOTIONS_KEY], onSuccess: () => setToggle(null),
  });

  const columns: Column<PromotionDTO>[] = [
    { key: 'name', header: 'Nome' },
    { key: 'type', header: 'Tipo', value: typeLabel, render: typeLabel },
    { key: 'scope', header: 'Alcance', value: scopeLabel, render: scopeLabel },
    { key: 'benefit', header: 'Benefício', value: benefit, render: benefit },
    { key: 'startDate', header: 'Início', render: (p) => fmtDate(p.startDate) },
    { key: 'endDate', header: 'Fim', render: (p) => fmtDate(p.endDate) },
    { key: 'active', header: 'Estado', value: (p) => (p.active ? 'Activa' : 'Inactiva'), render: (p) => <Badge tone={p.active ? 'green' : 'slate'}>{p.active ? 'Activa' : 'Inactiva'}</Badge> },
    { key: 'businessUnitName', header: 'Negócio', value: buName, render: buName },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (p) => (
        <Button size="xs" variant={p.active ? 'ghost' : 'success'} icon={<HiOutlinePower />} onClick={() => setToggle(p)}>
          {p.active ? 'Desactivar' : 'Activar'}
        </Button>
      ),
    },
  ];

  if (promotions.error) return <ErrorState error={promotions.error} onRetry={() => promotions.refetch()} />;
  return (
    <>
      <DataTable columns={columns} rows={rows} loading={promotions.isLoading} searchPlaceholder="Nome, alcance ou benefício…"
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} className="w-40"
            options={[{ value: '', label: 'Todos os negócios' }, ...businessUnits.map((b) => ({ value: b, label: b }))]} />
          <Select value={type} onChange={(e) => setType(e.target.value)} className="w-40"
            options={[{ value: '', label: 'Todos os tipos' }, { value: 'PERCENT', label: 'Percentagem' }, { value: 'BUY_X_GET_Y', label: 'Leve X, pague Y' }]} />
          <Select value={state} onChange={(e) => setState(e.target.value)} className="w-36"
            options={[{ value: '', label: 'Todos os estados' }, { value: 'ACTIVE', label: 'Activa' }, { value: 'INACTIVE', label: 'Inactiva' }]} />
          <Button variant="outline" icon={<HiArrowPath />} onClick={() => promotions.refetch()} aria-label="Actualizar" />
          <Button variant="success" icon={<HiOutlineReceiptPercent />} onClick={() => setCreating(true)}>Nova Promoção</Button>
        </>} />

      {creating && <PromotionFormModal onClose={() => setCreating(false)} />}
      <ConfirmDialog open={!!toggle} onClose={() => setToggle(null)} loading={setActive.isPending}
        title={toggle?.active ? 'Desactivar promoção' : 'Activar promoção'} tone={toggle?.active ? 'danger' : 'success'}
        message={`Confirma ${toggle?.active ? 'desactivar' : 'activar'} a promoção «${toggle?.name ?? ''}»?`}
        onConfirm={() => toggle && setActive.mutate(toggle)} />
    </>
  );
}

function plusMonth(d: string): string {
  const [y, m, day] = d.split('-').map(Number);
  const dt = new Date(y, m, 1); // mês seguinte
  const last = new Date(dt.getFullYear(), dt.getMonth() + 1, 0).getDate();
  dt.setDate(Math.min(day, last));
  return `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, '0')}-${String(dt.getDate()).padStart(2, '0')}`;
}

/** PromotionFormDialog */
function PromotionFormModal({ onClose }: { onClose: () => void }) {
  const products = useProducts();
  const categories = useCategories();
  const [name, setName] = useState('');
  const [percent, setPercent] = useState(true);
  const [byProduct, setByProduct] = useState(true);
  const [productId, setProductId] = useState<number | null>(null);
  const [categoryId, setCategoryId] = useState<number | null>(null);
  const [percentValue, setPercentValue] = useState('');
  const [buy, setBuy] = useState('');
  const [pay, setPay] = useState('');
  const [start, setStart] = useState(today());
  const [end, setEnd] = useState(plusMonth(today()));
  const [error, setError] = useState<string>();

  const productItems = useMemo(() => (products.data ?? []).filter((p) => p.id != null).map((p) => ({
    id: p.id!, label: `${p.sku ?? ''} — ${p.name ?? ''}`, search: `${p.sku ?? ''} ${p.name ?? ''} ${p.barcode ?? ''}`,
  })), [products.data]);

  const create = useAction((req: CreatePromotionRequest) => sectorPromotionApi.createPromotion(req), {
    success: `Promoção «${name.trim()}» criada.`, invalidate: [PROMOTIONS_KEY], onSuccess: onClose,
  });

  const scopeProduct = percent ? byProduct : true;
  const submit = () => {
    if (!name.trim()) return setError('Indique o nome da promoção.');
    if (scopeProduct && productId == null) return setError('Seleccione um produto.');
    if (!scopeProduct && categoryId == null) return setError('Seleccione uma categoria.');
    const pv = percent ? parseNum(percentValue) : null;
    if (percent && pv == null) return setError('Indique o desconto (%).');
    const b = percent ? null : parseNum(buy);
    const y = percent ? null : parseNum(pay);
    if (!percent && (b == null || y == null || !Number.isInteger(b) || !Number.isInteger(y))) return setError('Indique quantidades inteiras em «Leve» e «Pague».');
    if (!start || !end) return setError('Indique as datas de início e fim.');
    setError(undefined);
    create.mutate({
      companyId: companyId(), name: name.trim(), type: percent ? 'PERCENT' : 'BUY_X_GET_Y',
      productId: scopeProduct ? productId : null, categoryId: scopeProduct ? null : categoryId,
      percentValue: pv, buyQuantity: b, payQuantity: y, startDate: start, endDate: end,
    });
  };

  return (
    <Modal open onClose={onClose} title="Nova Promoção" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={create.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">Campanha de desconto na loja</p>
        <Input label="Nome" required value={name} onChange={(e) => setName(e.target.value)} />
        <div className="form-flow">
          <Select label="Tipo" value={percent ? 'PERCENT' : 'BUY_X_GET_Y'} onChange={(e) => setPercent(e.target.value === 'PERCENT')}
            options={[{ value: 'PERCENT', label: 'Percentagem' }, { value: 'BUY_X_GET_Y', label: 'Leve X, pague Y' }]} />
          <Select label="Alcance" disabled={!percent} value={scopeProduct ? 'P' : 'C'} onChange={(e) => setByProduct(e.target.value === 'P')}
            options={[{ value: 'P', label: 'Produto' }, { value: 'C', label: 'Categoria' }]} />
        </div>
        <SearchPicker label="Produto" items={productItems} value={productId} onChange={setProductId} disabled={!scopeProduct}
          placeholder={products.isLoading ? 'A carregar produtos…' : 'Pesquisar produto…'} />
        <Select label="Categoria" disabled={scopeProduct} value={categoryId ?? ''} placeholder="—"
          onChange={(e) => setCategoryId(e.target.value ? Number(e.target.value) : null)}
          options={(categories.data ?? []).filter((c) => c.id != null).map((c) => ({ value: c.id!, label: c.name ?? '' }))} />
        <div className="form-flow">
          <Input label="Desconto (%)" inputMode="decimal" disabled={!percent} value={percentValue} onChange={(e) => setPercentValue(discountInput(e.target.value))} />
          <Input label="Leve (X)" inputMode="numeric" disabled={percent} value={buy} onChange={(e) => setBuy(e.target.value)} />
          <Input label="Pague (Y)" inputMode="numeric" disabled={percent} value={pay} onChange={(e) => setPay(e.target.value)} />
        </div>
        <div className="form-flow">
          <Input label="Início" type="date" value={start} onChange={(e) => setStart(e.target.value)} />
          <Input label="Fim" type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
        </div>
        {error && <p className="text-sm text-red-600">{error}</p>}
      </div>
    </Modal>
  );
}
