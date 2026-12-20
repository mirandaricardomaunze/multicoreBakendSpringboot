/**
 * Categorias — equivalente web do separador de categorias do desktop.
 * PÁGINA DE REFERÊNCIA: o padrão (api/modules → useApi/useAction → DataTable + Modal) é o que todas as páginas seguem.
 */
import { useState } from 'react';
import { HiOutlinePlus, HiOutlinePencil, HiOutlineTag } from 'react-icons/hi2';
import { Badge, Button, DataTable, Input, Modal, PageHeader, ConfirmDialog, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { categoriesApi } from '@/api/modules/categories';
import type { CreateProductCategoryRequest, ProductCategoryDTO } from '@/contracts/generated';

const EMPTY: CreateProductCategoryRequest = { code: '', name: '', colorHex: '#3b82f6' };

export default function CategoriasPage() {
  const list = useApi(['categories'], categoriesApi.list);
  const [editing, setEditing] = useState<ProductCategoryDTO | null>(null);
  const [form, setForm] = useState<CreateProductCategoryRequest | null>(null);
  const [toggle, setToggle] = useState<ProductCategoryDTO | null>(null);

  const save = useAction(
    (req: CreateProductCategoryRequest) => (editing?.id ? categoriesApi.update(editing.id, req) : categoriesApi.create(req)),
    { success: 'Categoria guardada.', invalidate: [['categories']], onSuccess: () => setForm(null) },
  );
  const setActive = useAction(
    (c: ProductCategoryDTO) => categoriesApi.setActive(c.id!, !c.active),
    { success: 'Estado actualizado.', invalidate: [['categories']], onSuccess: () => setToggle(null) },
  );

  const open = (c?: ProductCategoryDTO) => {
    setEditing(c ?? null);
    setForm(c ? { code: c.code ?? '', name: c.name ?? '', colorHex: c.colorHex ?? '#3b82f6' } : EMPTY);
  };

  const columns: Column<ProductCategoryDTO>[] = [
    { key: 'colorHex', header: '', sortable: false, render: (c) => <span className="inline-block h-4 w-4 rounded" style={{ background: c.colorHex ?? '#cbd5e1' }} /> },
    { key: 'code', header: 'Código' },
    { key: 'name', header: 'Nome' },
    { key: 'active', header: 'Estado', render: (c) => <Badge tone={c.active ? 'green' : 'slate'}>{c.active ? 'Activa' : 'Inactiva'}</Badge> },
    {
      key: 'actions', header: '', align: 'right', sortable: false,
      render: (c) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => open(c)}>Editar</Button>
          <Button size="xs" variant={c.active ? 'ghost' : 'success'} onClick={() => setToggle(c)}>{c.active ? 'Desactivar' : 'Activar'}</Button>
        </div>
      ),
    },
  ];

  return (
    <>
      <PageHeader title="Categorias" subtitle="Organização do catálogo de produtos" icon={<HiOutlineTag />}
        actions={<Button icon={<HiOutlinePlus />} onClick={() => open()}>Nova categoria</Button>} />
      <DataTable columns={columns} rows={list.data} loading={list.isLoading} searchPlaceholder="Pesquisar categorias…" />

      <Modal open={!!form} onClose={() => setForm(null)} title={editing ? 'Editar categoria' : 'Nova categoria'} size="sm"
        footer={<><Button variant="outline" onClick={() => setForm(null)}>Cancelar</Button><Button loading={save.isPending} onClick={() => form && save.mutate(form)}>Guardar</Button></>}>
        {form && (
          <div className="form-flow">
            <Input label="Código" required maxLength={30} value={form.code ?? ''} onChange={(e) => setForm({ ...form, code: e.target.value })} />
            <Input label="Nome" required value={form.name ?? ''} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            <Input label="Cor" type="color" value={form.colorHex ?? '#3b82f6'} onChange={(e) => setForm({ ...form, colorHex: e.target.value })} className="p-1" />
          </div>
        )}
      </Modal>

      <ConfirmDialog open={!!toggle} onClose={() => setToggle(null)} loading={setActive.isPending}
        title={toggle?.active ? 'Desactivar categoria' : 'Activar categoria'} tone={toggle?.active ? 'danger' : 'success'}
        message={`Confirma ${toggle?.active ? 'desactivar' : 'activar'} a categoria «${toggle?.name}»?`}
        onConfirm={() => toggle && setActive.mutate(toggle)} />
    </>
  );
}
