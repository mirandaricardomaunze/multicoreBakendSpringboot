/**
 * Tabelas de Preço — equivalente a gui/sector/PriceListsPanel.java (+ PriceListFormDialog, PriceListItemDialog,
 * ClientPriceListAssignDialog). Tabelas à esquerda; preços (com escalões) e clientes atribuídos à direita.
 */
import { useMemo, useState } from 'react';
import {
  HiOutlineInformationCircle, HiOutlinePencil, HiOutlinePlus, HiOutlineTag, HiOutlineTrash, HiOutlineUserMinus, HiOutlineUserPlus,
  HiArrowPath,
} from 'react-icons/hi2';
import {
  Badge, Button, Card, Checkbox, ConfirmDialog, DataTable, EmptyState, ErrorState, Input, Modal, Select, Tabs, type Column, useRevealDetail,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { sectorPricingApi } from '@/api/modules/sectorPricing';
import { companyId } from '@/api/modules/sectorLookups';
import type { ClientPriceListDTO, PriceListDTO, PriceListItemDTO, SavePriceListRequest } from '@/contracts/generated';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import { parseNum, useClients, useProducts } from '@/components/sector/shared';
import { SearchPicker } from '@/components/sector/SearchPicker';
import { PRICE_DETAIL_KEY, PRICE_LISTS_KEY } from './keys';

/** Mesmo NUIT técnico do servidor (WalkInClientProvider.WALK_IN_TAX_ID): o cliente balcão não recebe tabela. */
const WALK_IN_TAX_ID = '000000000';

function validity(l: PriceListDTO): string {
  if (!l.validFrom && !l.validTo) return 'Sem prazo';
  return `${l.validFrom ? fmtDate(l.validFrom) : '…'} a ${l.validTo ? fmtDate(l.validTo) : '…'}`;
}

/** PriceListsPanel.difference */
export function difference(price: number | null | undefined, retail: number | null | undefined): string {
  if (price == null || retail == null || retail <= 0) return '—';
  const pct = Math.round(((price - retail) * 100 / retail) * 10) / 10;
  if (pct === 0) return 'Igual';
  return `${pct > 0 ? '+' : ''}${pct.toFixed(1).replace('.', ',')} %`;
}

interface ListsQuery { data: PriceListDTO[] | undefined; isLoading: boolean; error: unknown; refetch: () => unknown }

export function PriceListsTab({ lists }: { lists: ListsQuery }) {
  const [stateFilter, setStateFilter] = useState('');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const detailGrid = useRevealDetail(selectedId);
  const [form, setForm] = useState<{ existing: PriceListDTO | null } | null>(null);
  const [toDelete, setToDelete] = useState<PriceListDTO | null>(null);
  const [blocked, setBlocked] = useState<PriceListDTO | null>(null);

  const all = lists.data ?? [];
  const rows = all.filter((l) => !stateFilter || (stateFilter === 'ACTIVE' ? l.active : !l.active));
  const selected = all.find((l) => l.id === selectedId) ?? null;

  const remove = useAction((l: PriceListDTO) => sectorPricingApi.delete(l.id!), {
    success: () => `Tabela de preços «${toDelete?.name ?? ''}» eliminada.`,
    invalidate: [PRICE_LISTS_KEY],
    onSuccess: () => { setToDelete(null); setSelectedId(null); },
  });

  const askDelete = (l: PriceListDTO) => {
    if (l.clientCount > 0) setBlocked(l);
    else setToDelete(l);
  };

  const columns: Column<PriceListDTO>[] = [
    { key: 'name', header: 'Tabela' },
    { key: 'code', header: 'Código' },
    { key: 'validity', header: 'Validade', value: validity, render: (l) => validity(l) },
    { key: 'active', header: 'Estado', value: (l) => (l.active ? 'Activa' : 'Inactiva'), render: (l) => <Badge tone={l.active ? 'green' : 'slate'}>{l.active ? 'Activa' : 'Inactiva'}</Badge> },
    { key: 'itemCount', header: 'Preços', align: 'right' },
    { key: 'clientCount', header: 'Clientes', align: 'right' },
  ];

  return (
    <div ref={detailGrid} className="grid gap-4 xl:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]">
      <div>
        {lists.error ? <ErrorState error={lists.error} onRetry={() => lists.refetch()} /> : (
          <DataTable columns={columns} rows={rows} loading={lists.isLoading} searchPlaceholder="Nome ou código…"
            onRowClick={(l) => setSelectedId(l.id ?? null)} selectedKey={selectedId}
            toolbar={<>
              <Select value={stateFilter} onChange={(e) => setStateFilter(e.target.value)} className="w-40"
                options={[{ value: '', label: 'Todos os estados' }, { value: 'ACTIVE', label: 'Activa' }, { value: 'INACTIVE', label: 'Inactiva' }]} />
              <Button variant="outline" icon={<HiArrowPath />} onClick={() => lists.refetch()} aria-label="Actualizar" />
              <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setForm({ existing: null })}
                title="Criar uma tabela (ex.: Revendedor, Empreiteiro, Funcionário)">Nova Tabela</Button>
            </>} />
        )}
      </div>

      <div>
        {selected ? (
          <PriceListDetail list={selected} onEdit={() => setForm({ existing: selected })} onDelete={() => askDelete(selected)} />
        ) : (
          <Card>
            <EmptyState title="Preços por tipo de cliente"
              description="Escolha uma tabela à esquerda, ou crie a primeira. Um cliente com tabela paga o preço da tabela na fatura, na encomenda e na cotação; os restantes continuam com o preço normal." />
          </Card>
        )}
      </div>

      {form && <PriceListFormModal existing={form.existing} onClose={() => setForm(null)} onSaved={(s) => { setForm(null); setSelectedId(s.id ?? null); }} />}

      <ConfirmDialog open={!!toDelete} onClose={() => setToDelete(null)} loading={remove.isPending} title="Eliminar tabela" confirmLabel="Eliminar"
        message={toDelete ? `Eliminar a tabela ${toDelete.name} e os seus ${toDelete.itemCount} preços? Faturas já emitidas não mudam.` : ''}
        onConfirm={() => toDelete && remove.mutate(toDelete)} />
      <Modal open={!!blocked} onClose={() => setBlocked(null)} title="A tabela tem clientes" size="sm"
        footer={<Button onClick={() => setBlocked(null)}>OK</Button>}>
        <p className="text-sm">Retire-a dos {blocked?.clientCount} clientes ou desactive-a em Editar.</p>
      </Modal>
    </div>
  );
}

/* ───────────────────────── Detalhe da tabela ───────────────────────── */

function PriceListDetail({ list, onEdit, onDelete }: { list: PriceListDTO; onEdit: () => void; onDelete: () => void }) {
  const [tab, setTab] = useState('items');
  const id = list.id!;
  const items = useApi([...PRICE_DETAIL_KEY, id, 'items'], () => sectorPricingApi.items(id));
  const clients = useApi([...PRICE_DETAIL_KEY, id, 'clients'], () => sectorPricingApi.clients(id));
  const [itemForm, setItemForm] = useState<{ existing: PriceListItemDTO | null } | null>(null);
  const [removeItem, setRemoveItem] = useState<PriceListItemDTO | null>(null);
  const [assignOpen, setAssignOpen] = useState(false);
  const [unassign, setUnassign] = useState<ClientPriceListDTO | null>(null);
  const invalidate = [PRICE_LISTS_KEY, PRICE_DETAIL_KEY];

  const deleteItem = useAction((it: PriceListItemDTO) => sectorPricingApi.deleteItem(it.id!), {
    success: 'Preço removido.', invalidate, onSuccess: () => setRemoveItem(null),
  });
  const doUnassign = useAction((c: ClientPriceListDTO) => sectorPricingApi.assign(c.clientId!, null), {
    success: 'Cliente retirado da tabela.', invalidate, onSuccess: () => setUnassign(null),
  });

  const itemColumns: Column<PriceListItemDTO>[] = [
    { key: 'productName', header: 'Produto' },
    { key: 'productSku', header: 'Código' },
    { key: 'minQuantity', header: 'A partir de', align: 'right', render: (i) => `${fmtNumber(i.minQuantity ?? 0)} ${(i.baseUnitCode ?? '').toLowerCase()}` },
    { key: 'price', header: 'Preço da tabela', align: 'right', render: (i) => fmtMoney(i.price) },
    { key: 'retailPrice', header: 'Preço normal', align: 'right', render: (i) => fmtMoney(i.retailPrice) },
    { key: 'diff', header: 'Diferença', align: 'right', sortable: false, render: (i) => difference(i.price, i.retailPrice) },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (i) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => setItemForm({ existing: i })}>Editar</Button>
          <Button size="xs" variant="ghost" icon={<HiOutlineTrash />} onClick={() => setRemoveItem(i)}>Remover</Button>
        </div>
      ),
    },
  ];
  const clientColumns: Column<ClientPriceListDTO>[] = [
    { key: 'clientName', header: 'Cliente' },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (c) => (
        <Button size="xs" variant="ghost" icon={<HiOutlineUserMinus />} title="O cliente volta ao preço normal" onClick={() => setUnassign(c)}>Retirar</Button>
      ),
    },
  ];

  return (
    <div className="space-y-3">
      <Card>
        <div className="flex flex-wrap items-center gap-3">
          <HiOutlineTag className="h-7 w-7 text-pink-500" />
          <div className="min-w-0 flex-1">
            <div className="text-base font-semibold">{list.name} · {list.code}</div>
            <div className="text-sm text-muted">
              {list.active ? 'Activa' : 'Inactiva'} · {validity(list)}{list.description ? ` · ${list.description}` : ''}
            </div>
          </div>
          <Button variant="outline" icon={<HiOutlinePencil />} onClick={onEdit}>Editar</Button>
          <Button variant="danger" icon={<HiOutlineTrash />} onClick={onDelete}>Eliminar</Button>
        </div>
      </Card>
      <Tabs active={tab} onChange={setTab} tabs={[{ id: 'items', label: 'Preços' }, { id: 'clients', label: 'Clientes' }]} />
      {tab === 'items' ? (
        items.error ? <ErrorState error={items.error} onRetry={() => items.refetch()} /> : (
          <DataTable columns={itemColumns} rows={items.data} loading={items.isLoading} searchPlaceholder="Produto ou código…"
            onRowClick={(i) => setItemForm({ existing: i })}
            toolbar={<Button variant="success" icon={<HiOutlinePlus />} onClick={() => setItemForm({ existing: null })}
              title="Preço de um produto nesta tabela; repita com outra quantidade para criar escalões">Adicionar Preço</Button>} />
        )
      ) : (
        clients.error ? <ErrorState error={clients.error} onRetry={() => clients.refetch()} /> : (
          <DataTable columns={clientColumns} rows={clients.data} loading={clients.isLoading} searchPlaceholder="Nome do cliente…"
            rowKey={(c) => c.clientId ?? 0}
            toolbar={<Button variant="success" icon={<HiOutlineUserPlus />} onClick={() => setAssignOpen(true)}>Atribuir Cliente</Button>} />
        )
      )}

      {itemForm && <PriceItemModal list={list} existing={itemForm.existing} onClose={() => setItemForm(null)} />}
      {assignOpen && <AssignClientModal list={list} onClose={() => setAssignOpen(false)} />}

      <ConfirmDialog open={!!removeItem} onClose={() => setRemoveItem(null)} loading={deleteItem.isPending} title="Remover preço" confirmLabel="Remover"
        message={`Remover o preço de ${removeItem?.productName ?? ''}? O produto volta ao preço normal para os clientes desta tabela.`}
        onConfirm={() => removeItem && deleteItem.mutate(removeItem)} />
      <ConfirmDialog open={!!unassign} onClose={() => setUnassign(null)} loading={doUnassign.isPending} title="Retirar cliente" confirmLabel="Retirar"
        message={`Retirar ${unassign?.clientName ?? ''} desta tabela? As próximas vendas a este cliente usam o preço normal.`}
        onConfirm={() => unassign && doUnassign.mutate(unassign)} />
    </div>
  );
}

/* ───────────────────────── PriceListFormDialog ───────────────────────── */

function PriceListFormModal({ existing, onClose, onSaved }: { existing: PriceListDTO | null; onClose: () => void; onSaved: (l: PriceListDTO) => void }) {
  const [code, setCode] = useState(existing?.code ?? '');
  const [name, setName] = useState(existing?.name ?? '');
  const [description, setDescription] = useState(existing?.description ?? '');
  const [from, setFrom] = useState(existing?.validFrom ?? '');
  const [to, setTo] = useState(existing?.validTo ?? '');
  const [active, setActive] = useState(existing ? existing.active : true);
  const [errors, setErrors] = useState<Record<string, string>>({});

  const save = useAction((req: SavePriceListRequest) => sectorPricingApi.save(req), {
    success: (s) => `Tabela de preços «${s?.name ?? name}» ${existing ? 'actualizada' : 'criada'}.`,
    invalidate: [PRICE_LISTS_KEY],
    onSuccess: (s) => onSaved(s),
  });

  const submit = () => {
    const e: Record<string, string> = {};
    if (!code.trim()) e.code = 'Obrigatório.';
    if (!name.trim()) e.name = 'Obrigatório.';
    if (from && to && to < from) e.to = 'A data de fim não pode ser anterior à de início.';
    setErrors(e);
    if (Object.keys(e).length) return;
    save.mutate({
      id: existing?.id ?? null, companyId: companyId(), code: code.trim(), name: name.trim(),
      description: description.trim() || null, validFrom: from || null, validTo: to || null, active,
    });
  };

  return (
    <Modal open onClose={onClose} title={existing ? 'Editar Tabela de Preço' : 'Nova Tabela de Preço'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">Preços próprios para um tipo de cliente</p>
        <Input label="Código" required hint="Ex.: REVENDA, EMPREITEIRO" error={errors.code} value={code} onChange={(e) => setCode(e.target.value)} />
        <Input label="Nome" required error={errors.name} value={name} onChange={(e) => setName(e.target.value)} />
        <Input label="Descrição" value={description} onChange={(e) => setDescription(e.target.value)} />
        <div className="form-flow">
          <Input label="Válida desde" type="date" value={from} onChange={(e) => setFrom(e.target.value)} />
          <Input label="Válida até" type="date" error={errors.to} value={to} onChange={(e) => setTo(e.target.value)} />
        </div>
        <Checkbox label="Tabela activa" checked={active} onChange={setActive} />
        <p className="text-xs text-muted">Deixe as datas vazias para uma tabela sem prazo. Uma tabela inactiva ou fora de prazo deixa de valer, e os clientes voltam ao preço normal.</p>
      </div>
    </Modal>
  );
}

/* ───────────────────────── PriceListItemDialog ───────────────────────── */

function PriceItemModal({ list, existing, onClose }: { list: PriceListDTO; existing: PriceListItemDTO | null; onClose: () => void }) {
  const products = useProducts();
  const [productId, setProductId] = useState<number | null>(existing?.productId ?? null);
  const [min, setMin] = useState(existing ? String(existing.minQuantity ?? 0) : '0');
  const [price, setPrice] = useState(existing?.price != null ? String(existing.price) : '');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const items = useMemo(() => (products.data ?? []).filter((p) => p.id != null).map((p) => ({
    id: p.id!, label: `${p.sku ?? ''} — ${p.name ?? ''}`, search: `${p.sku ?? ''} ${p.name ?? ''} ${p.barcode ?? ''} ${p.reference ?? ''}`,
  })), [products.data]);
  const product = (products.data ?? []).find((p) => p.id === productId) ?? null;
  const priceValue = parseNum(price);

  const save = useAction(() => sectorPricingApi.saveItem({
    companyId: companyId(), priceListId: list.id, productId, minQuantity: parseNum(min) ?? 0, price: priceValue,
  }), {
    success: (s) => `Preço de «${s?.productName ?? product?.name ?? ''}» na tabela «${list.name}» guardado: ${fmtMoney(s?.price ?? priceValue)}.`,
    invalidate: [PRICE_LISTS_KEY, PRICE_DETAIL_KEY],
    onSuccess: onClose,
  });

  const submit = () => {
    const e: Record<string, string> = {};
    if (productId == null) e.product = 'Escolha o produto.';
    if (priceValue == null || priceValue <= 0) e.price = 'O preço tem de ser maior que zero.';
    const m = parseNum(min) ?? 0;
    if (m < 0) e.min = 'A quantidade mínima não pode ser negativa.';
    setErrors(e);
    if (!Object.keys(e).length) save.mutate();
  };

  return (
    <Modal open onClose={onClose} title={existing ? 'Editar Preço' : 'Adicionar Preço'} size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">Tabela {list.name}</p>
        <SearchPicker label="Produto" required items={items} value={productId} onChange={setProductId} disabled={!!existing}
          placeholder={products.isLoading ? 'A carregar produtos…' : 'Pesquisar produto…'} error={errors.product} />
        <Input label="A partir de (quantidade)" inputMode="decimal" disabled={!!existing} error={errors.min} value={min} onChange={(e) => setMin(e.target.value)} />
        <Input label="Preço da tabela (MT)" required inputMode="decimal" error={errors.price} value={price} onChange={(e) => setPrice(e.target.value)} />
        <div className="flex items-center gap-2 text-sm font-semibold">
          <HiOutlineInformationCircle className="h-4 w-4 text-blue-500" />
          {product?.unitPrice == null
            ? <span className="font-normal text-muted">Escolha o produto para ver o preço normal.</span>
            : <span>Preço normal: {fmtMoney(product.unitPrice)}{priceValue != null ? ` · diferença ${difference(priceValue, product.unitPrice)}` : ''}</span>}
        </div>
        <p className="text-xs text-muted">O preço é por unidade base do produto e na mesma base de IVA do preço normal. <b>A partir de</b> cria escalões: por exemplo 0 a 900 MT e 10 a 850 MT.</p>
      </div>
    </Modal>
  );
}

/* ───────────────────────── ClientPriceListAssignDialog ───────────────────────── */

function AssignClientModal({ list, onClose }: { list: PriceListDTO; onClose: () => void }) {
  const clients = useClients();
  const [clientId, setClientId] = useState<number | null>(null);
  const [error, setError] = useState<string>();
  const items = useMemo(() => (clients.data ?? []).filter((c) => c.id != null && c.taxId !== WALK_IN_TAX_ID).map((c) => ({
    id: c.id!, label: `${c.name ?? ''}${c.taxId ? `  ·  NUIT ${c.taxId}` : ''}`, search: `${c.name ?? ''} ${c.taxId ?? ''} ${c.code ?? ''}`,
  })), [clients.data]);

  const assign = useAction((id: number) => sectorPricingApi.assign(id, list.id!), {
    success: `Cliente associado à tabela ${list.name}.`,
    invalidate: [PRICE_LISTS_KEY, PRICE_DETAIL_KEY],
    onSuccess: onClose,
  });

  return (
    <Modal open onClose={onClose} title="Atribuir Cliente" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={assign.isPending} onClick={() => (clientId == null ? setError('Escolha o cliente.') : assign.mutate(clientId))}>Guardar</Button></>}>
      <div className="space-y-3">
        <p className="text-xs text-muted">Tabela {list.name}</p>
        <SearchPicker label="Cliente" required items={items} value={clientId} onChange={(id) => { setClientId(id); setError(undefined); }}
          placeholder={clients.isLoading ? 'A carregar clientes…' : 'Pesquisar cliente por nome ou NUIT'} error={error} />
        <p className="text-xs text-muted">Se o cliente já tiver outra tabela, passa a usar esta. As faturas já emitidas não mudam.</p>
      </div>
    </Modal>
  );
}
