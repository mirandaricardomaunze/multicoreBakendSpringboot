/**
 * Directório de Clientes — ClientesPanel.buildDirectoryTab + ClientesOperationsCoordinator,
 * ClientFormDialog/ClientFormFields (validação NUIT/email/nome) e CustomerDetailDialog (ficha).
 */
import { useMemo, useState } from 'react';
import { HiOutlineArrowPath, HiOutlineDocumentArrowDown, HiOutlineEye, HiOutlinePencil, HiOutlineTrash, HiOutlineUserPlus, HiOutlineDocumentText } from 'react-icons/hi2';
import toast from 'react-hot-toast';
import {
  Button, ConfirmDialog, DataTable, DetailList, ErrorState, FormGrid, Input, KpiCard, KpiGrid, Modal, SearchInput, type Column,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { openBlob } from '@/api/http';
import { customersApi, customersPrintApi, type SaveClientRequest } from '@/api/modules/customers';
import type { ClientDTO } from '@/contracts/generated';
import { fmtMoney, fmtNumber } from '@/lib/format';
import { formatTerms, isValidEmail, isValidNuit, parseAmount } from './validation';

const creditLimitText = (v?: number | null) => (v == null ? 'Sem limite' : fmtMoney(v));

interface FormState { name: string; taxId: string; email: string; address: string; terms: string; creditLimit: string }
type FormErrors = Partial<Record<keyof FormState, string>>;

function toForm(c?: ClientDTO | null): FormState {
  return {
    name: c?.name ?? '', taxId: c?.taxId ?? '', email: c?.email ?? '', address: c?.address ?? '',
    terms: String(c?.paymentTermsDays ?? 0), creditLimit: c?.creditLimit == null ? '' : String(c.creditLimit),
  };
}

/** ClientFormFields.validateAll — todos os erros assinalados de uma vez. */
function validate(f: FormState): FormErrors {
  const e: FormErrors = {};
  const name = f.name.trim();
  if (!name) e.name = 'Campo obrigatório.';
  else if (name.length < 3) e.name = 'Nome deve ter no mínimo 3 caracteres.';
  const nuit = f.taxId.trim();
  if (!nuit) e.taxId = 'Campo obrigatório.';
  else if (!isValidNuit(nuit)) e.taxId = 'NUIT inválido (deve conter 9 dígitos válidos segundo a AT).';
  if (f.email.trim() && !isValidEmail(f.email)) e.email = 'Formato de email inválido (ex.: utilizador@empresa.co.mz).';
  const terms = Number(f.terms || '0');
  if (!Number.isInteger(terms) || terms < 0 || terms > 365) e.terms = 'O prazo de pagamento deve estar entre 0 e 365.';
  const limit = parseAmount(f.creditLimit);
  if (limit !== null && (Number.isNaN(limit) || limit < 0)) e.creditLimit = 'Valor monetário inválido.';
  return e;
}

export function ClientDirectory({ onOpenStatement }: { onOpenStatement?: (clientId: number) => void }) {
  const list = useApi(['customers', 'list'], customersApi.getClients);
  // A seller registers new clients but never edits nor deletes one (SellerWritePolicy).
  const canChange = useCanChangeRecords();
  const [q, setQ] = useState('');
  const [editing, setEditing] = useState<ClientDTO | null>(null);
  const [form, setForm] = useState<FormState | null>(null);
  const [errors, setErrors] = useState<FormErrors>({});
  const [detail, setDetail] = useState<ClientDTO | null>(null);
  const [toDelete, setToDelete] = useState<ClientDTO | null>(null);

  const rows = useMemo(() => {
    const term = q.trim().toLowerCase();
    const all = list.data ?? [];
    if (!term) return all;
    return all.filter((c) => [c.name, c.taxId, c.email, c.address].some((v) => v?.toLowerCase().includes(term)));
  }, [list.data, q]);

  const save = useAction(
    (req: SaveClientRequest) => (editing?.id ? customersApi.updateClient(editing.id, req) : customersApi.createClient(req)),
    {
      success: () => `Cliente «${form?.name.trim()}» ${editing ? 'actualizado' : 'criado'}.`,
      invalidate: [['customers']],
      onSuccess: () => setForm(null),
    },
  );
  const remove = useAction((c: ClientDTO) => customersApi.deleteClient(c.id!), {
    success: () => `Cliente «${toDelete?.name}» eliminado.`,
    invalidate: [['customers']],
    onSuccess: () => setToDelete(null),
  });
  const exportPdf = useAction(() => {
    if (rows.length === 0) throw new Error('Não existem dados na vista actual para exportar.');
    return openBlob(customersPrintApi.renderTable({
      title: 'Clientes',
      headers: ['ID', 'Nome', 'NUIT / NIF', 'Email', 'Endereço', 'Prazo de pagamento', 'Limite de Crédito'],
      rows: rows.map((c) => [
        String(c.id ?? ''), c.name ?? '', c.taxId ?? '', c.email ?? '', c.address ?? '',
        formatTerms(c.paymentTermsDays), creditLimitText(c.creditLimit),
      ]),
    }));
  });

  const openForm = (c?: ClientDTO) => {
    setEditing(c ?? null);
    setForm(toForm(c));
    setErrors({});
  };

  const submit = () => {
    if (!form) return;
    const e = validate(form);
    setErrors(e);
    if (Object.keys(e).length) {
      toast.error('Corrija os campos assinalados com formato inválido.');
      return;
    }
    save.mutate({
      name: form.name.trim(),
      taxId: form.taxId.trim(),
      email: form.email.trim() || null,
      address: form.address.trim(),
      // A seller never grants credit (the server refuses it): the client starts at cash payment with no credit.
      paymentTermsDays: canChange ? Number(form.terms || '0') : 0,
      creditLimit: canChange ? parseAmount(form.creditLimit) : 0,
    });
  };

  const set = (k: keyof FormState) => (e: { target: { value: string } }) => form && setForm({ ...form, [k]: e.target.value });

  const columns: Column<ClientDTO>[] = [
    { key: 'id', header: 'ID', wideOnly: true },
    { key: 'name', header: 'Nome', render: (c) => <span className="font-medium">{c.name}</span> },
    { key: 'taxId', header: 'NUIT / NIF' },
    { key: 'email', header: 'Email', wideOnly: true },
    { key: 'address', header: 'Endereço', wideOnly: true, className: 'max-w-full sm:w-[240px] truncate' },
    { key: 'paymentTermsDays', header: 'Prazo de pagamento', render: (c) => formatTerms(c.paymentTermsDays) },
    { key: 'creditLimit', header: 'Limite de Crédito', align: 'right', render: (c) => creditLimitText(c.creditLimit) },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (c) => (
        <div className="flex justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="ghost" icon={<HiOutlineEye />} onClick={() => setDetail(c)} title="Ver Ficha" />
          {canChange && <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => openForm(c)}>Editar</Button>}
          {canChange && <Button size="xs" variant="ghost" icon={<HiOutlineTrash className="text-red-600" />} onClick={() => setToDelete(c)} title="Eliminar" />}
        </div>
      ),
    },
  ];

  if (list.error) return <ErrorState error={list.error} onRetry={() => list.refetch()} />;

  return (
    <>
      <DataTable
        columns={columns} rows={rows} loading={list.isLoading} search={false} onRowClick={setDetail}
        toolbar={
          <>
            <SearchInput value={q} onChange={setQ} placeholder="Filtrar por nome, NUIT, email ou endereço…" className="w-72" />
            <Button variant="outline" size="sm" icon={<HiOutlineArrowPath />} onClick={() => list.refetch()}>Actualizar</Button>
            <Button variant="outline" size="sm" icon={<HiOutlineDocumentArrowDown />} loading={exportPdf.isPending} onClick={() => exportPdf.mutate()}>Exportar PDF</Button>
            <Button variant="success" size="sm" icon={<HiOutlineUserPlus />} onClick={() => openForm()}>Novo Cliente</Button>
          </>
        }
      />

      <Modal open={!!form} onClose={() => setForm(null)} title={editing ? `Editar Cliente — ${editing.name}` : 'Novo Cliente'}
        footer={<><Button variant="outline" onClick={() => setForm(null)}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Guardar</Button></>}>
        {form && (
          <div className="form-flow">
            <p className="text-sm text-muted">
              {editing ? `Alterar os dados do cliente ${editing.name}.` : 'Registe um novo cliente com NUIT, contactos e condições de crédito.'}
            </p>
            <Input label="Nome" required value={form.name} onChange={set('name')} error={errors.name} hint="Nome completo ou denominação social" />
            <FormGrid>
              <Input label="NUIT / NIF" required inputMode="numeric" maxLength={9} value={form.taxId} error={errors.taxId}
                onChange={(e) => setForm({ ...form, taxId: e.target.value.replace(/\D/g, '').slice(0, 9) })} />
              <Input label="Email" type="email" value={form.email} onChange={set('email')} error={errors.email} hint="Opcional." />
            </FormGrid>
            <Input label="Endereço" value={form.address} onChange={set('address')} />
            {!canChange && <p className="text-xs text-muted">O cliente fica a pronto pagamento, sem crédito. O prazo e o limite de crédito são definidos por um Gestor ou Administrador.</p>}
            {canChange && <FormGrid>
              <Input label="Prazo de pagamento (dias)" type="number" min={0} max={365} value={form.terms} onChange={set('terms')} error={errors.terms}
                hint="0 = pronto pagamento. Define o vencimento das faturas futuras deste cliente." />
              <Input label="Limite de crédito (MT)" inputMode="decimal" value={form.creditLimit} onChange={set('creditLimit')} error={errors.creditLimit}
                hint="Em branco = sem limite. Zero = não vende a crédito." />
            </FormGrid>}
          </div>
        )}
      </Modal>

      <Modal open={!!detail} onClose={() => setDetail(null)} title={`Ficha do Cliente — ${detail?.name ?? ''}`} size="lg"
        footer={detail && (
          <>
            {canChange && <Button variant="outline" icon={<HiOutlinePencil />} onClick={() => { const c = detail; setDetail(null); openForm(c); }}>Editar Cliente</Button>}
            {onOpenStatement && <Button icon={<HiOutlineDocumentText />} onClick={() => { const id = detail.id!; setDetail(null); onOpenStatement(id); }}>Conta Corrente</Button>}
          </>
        )}>
        {detail && (
          <div className="space-y-4">
            <p className="text-sm text-muted">
              Código: {detail.code || `CLI-${detail.id}`} | NUIT: {detail.taxId || '—'}
            </p>
            <KpiGrid>
              <KpiCard label="Limite de Crédito" value={detail.creditLimit != null ? fmtMoney(detail.creditLimit) : 'Sem limite'} hint="Tecto autorizado" tone="green" />
              <KpiCard label="Condições de Pagamento" value={detail.paymentTermsDays > 0 ? `${detail.paymentTermsDays} dias` : 'Pronto Pagamento'} hint="Prazo comercial" tone="blue" />
              <KpiCard label="Pontos de Fidelização" value={`${fmtNumber(detail.loyaltyPoints ?? 0)} pts`} hint="Saldo acumulado" tone="amber" />
              <KpiCard label="Ref. Fidelidade" value={detail.code || '—'} hint="Cartão / Identificador" tone="slate" />
            </KpiGrid>
            <h4 className="text-sm font-semibold">Dados Gerais & Fiscais</h4>
            <DetailList items={[
              ['Nome / Razão Social', detail.name],
              ['NUIT / NIF', detail.taxId || 'Consumidor Final'],
              ['Correio Electrónico (E-mail)', detail.email?.trim() || 'Não registado'],
              ['Endereço / Sede', detail.address?.trim() || 'Não especificado'],
            ]} />
            <h4 className="text-sm font-semibold">Condições Comerciais</h4>
            <DetailList items={[
              ['Prazo de Pagamento Acordado', detail.paymentTermsDays > 0 ? `${detail.paymentTermsDays} dias` : 'Pronto Pagamento'],
              ['Limite de Crédito Atribuído', detail.creditLimit != null ? fmtMoney(detail.creditLimit) : 'Crédito Livre'],
              ['Pontos de Fidelização', `${fmtNumber(detail.loyaltyPoints ?? 0)} pontos`],
              ['Código do Cartão / Referência', detail.code?.trim() || 'Sem cartão associado'],
            ]} />
          </div>
        )}
      </Modal>

      <ConfirmDialog open={!!toDelete} onClose={() => setToDelete(null)} loading={remove.isPending}
        title="Confirmar Eliminação" confirmLabel="Eliminar"
        message={`Eliminar o cliente '${toDelete?.name}'? Esta acção não pode ser revertida.`}
        onConfirm={() => toDelete && remove.mutate(toDelete)} />
    </>
  );
}
