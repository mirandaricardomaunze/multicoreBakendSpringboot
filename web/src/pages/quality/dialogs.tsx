/** QualityEquipmentFormDialog, QualityAssignmentDialog, QualityRenewalDialog e QualityPrintHelper do desktop. */
import { useEffect, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlinePlus } from 'react-icons/hi2';
import { Button, Checkbox, FormGrid, Input, Modal, Select, Textarea } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { errorText, openBlob } from '@/api/http';
import { qualityApi } from '@/api/modules/quality';
import { hrEmployeesApi } from '@/api/modules/hrEmployees';
import { fmtDate, today } from '@/lib/format';
import type { EquipmentAssignmentRequest, EquipmentCategory, EquipmentCreateRequest, EquipmentDTO, PeriodUnit } from '@/contracts/generated';

export const CATEGORY_LABELS: Record<EquipmentCategory, string> = {
  PPE_PROTECTION: 'Protecção Individual (EPI)', CALIBRATION_TOOL: 'Instrumento / Medição',
  SAFETY_DEVICE: 'Dispositivo de Segurança', WORK_TOOL: 'Ferramenta de Trabalho',
};
export const UNIT_LABELS: Record<PeriodUnit, string> = { DAYS: 'Dias', MONTHS: 'Meses' };
export const Q = ['quality'] as const;

export function printDeliverySheet(assignmentId: number, companyId: number) {
  openBlob(qualityApi.getDeliverySheetPdf(assignmentId, companyId)).catch((e) => toast.error(errorText(e)));
}

const iso = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
/** QualityAssignmentDialog.calculateExpiryDate */
export function calculateExpiry(assigned: string, value: number, unit?: PeriodUnit | null): string {
  if (!assigned) return '';
  const d = new Date(`${assigned}T00:00:00`);
  if (!unit || unit === 'MONTHS') {
    const day = d.getDate();
    d.setDate(1); d.setMonth(d.getMonth() + value);
    d.setDate(Math.min(day, new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()));
  } else d.setDate(d.getDate() + value);
  return iso(d);
}

export function EquipmentFormModal({ open, equipment, companyId, onClose }: { open: boolean; equipment: EquipmentDTO | null; companyId: number; onClose: () => void }) {
  const blank = () => ({
    code: equipment?.code ?? '', name: equipment?.name ?? '', category: (equipment?.category ?? 'PPE_PROTECTION') as EquipmentCategory,
    periodValue: Math.max(1, equipment?.periodValue ?? 6), periodUnit: (equipment?.periodUnit ?? 'DAYS') as PeriodUnit,
    warning: Math.max(1, equipment?.warningDaysBefore ?? 15), active: equipment?.active ?? true, description: equipment?.description ?? '',
  });
  const [f, setF] = useState(blank);
  const [error, setError] = useState<string | null>(null);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(() => { if (open) { setF(blank()); setError(null); } }, [open, equipment]);
  const save = useAction((req: EquipmentCreateRequest) => (equipment?.id ? qualityApi.updateEquipment(equipment.id, req) : qualityApi.createEquipment(req)), {
    success: (r) => `Equipamento «${r?.name ?? f.name}» gravado.`, invalidate: [[...Q]], onSuccess: onClose,
  });
  const submit = () => {
    if (!f.code.trim()) return setError('Por favor indique o código do equipamento.');
    if (!f.name.trim()) return setError('Por favor indique o nome do equipamento.');
    save.mutate({
      companyId, code: f.code.trim(), name: f.name.trim(), category: f.category, periodValue: f.periodValue, periodUnit: f.periodUnit,
      warningDaysBefore: f.warning, active: f.active, description: f.description.trim(),
    });
  };
  return (
    <Modal open={open} onClose={onClose} title={equipment ? 'Editar equipamento' : 'Registar novo equipamento / EPI'}
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>{equipment ? 'Actualizar' : 'Gravar equipamento'}</Button></>}>
      <p className="mb-3 text-sm text-muted">Equipamento ou EPI e o seu prazo de renovação.</p>
      <FormGrid>
        <Input label="Código / referência" required value={f.code} onChange={(e) => setF({ ...f, code: e.target.value })} />
        <Input label="Nome do equipamento" required value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} />
        <Select label="Categoria" value={f.category} onChange={(e) => setF({ ...f, category: e.target.value as EquipmentCategory })}
          options={(Object.keys(CATEGORY_LABELS) as EquipmentCategory[]).map((k) => ({ value: k, label: CATEGORY_LABELS[k] }))} />
        <div className="form-flow">
          <Input label="Prazo de validade" type="number" min={1} max={365} value={f.periodValue} onChange={(e) => setF({ ...f, periodValue: Math.max(1, Math.min(365, Number(e.target.value) || 1)) })} />
          <Select label="Unidade" value={f.periodUnit} onChange={(e) => setF({ ...f, periodUnit: e.target.value as PeriodUnit })}
            options={(Object.keys(UNIT_LABELS) as PeriodUnit[]).map((k) => ({ value: k, label: UNIT_LABELS[k] }))} />
        </div>
        <Input label="Aviso preventivo (dias antes da expiração)" type="number" min={1} max={90} value={f.warning}
          onChange={(e) => setF({ ...f, warning: Math.max(1, Math.min(90, Number(e.target.value) || 1)) })} />
        <div className="flex items-end pb-2"><Checkbox label="Equipamento activo para novas atribuições" checked={f.active} onChange={(v) => setF({ ...f, active: v })} /></div>
        <Textarea label="Instruções / descrição" value={f.description} onChange={(e) => setF({ ...f, description: e.target.value })} containerClassName="field-full" />
      </FormGrid>
      {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
    </Modal>
  );
}

export function AssignmentModal({ open, companyId, onClose }: { open: boolean; companyId: number; onClose: () => void }) {
  const employees = useApi(['quality', 'employees'], hrEmployeesApi.getAllEmployees, { enabled: open });
  const equipments = useApi([...Q, 'active-equipments'], () => qualityApi.listActiveEquipments(companyId), { enabled: open });
  const [employeeId, setEmployeeId] = useState('');
  const [equipmentId, setEquipmentId] = useState('');
  const [assigned, setAssigned] = useState(today());
  const [expiry, setExpiry] = useState('');
  const [manualExpiry, setManualExpiry] = useState(false);
  const [qty, setQty] = useState(1);
  const [size, setSize] = useState('');
  const [serial, setSerial] = useState('');
  const [notes, setNotes] = useState('');
  const [print, setPrint] = useState(true);
  const [newEquipment, setNewEquipment] = useState(false);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    if (!open) return;
    setEmployeeId(''); setEquipmentId(''); setAssigned(today()); setExpiry(''); setManualExpiry(false); setQty(1); setSize(''); setSerial(''); setNotes(''); setPrint(true); setError(null);
  }, [open]);

  const eq = (equipments.data ?? []).find((e) => String(e.id) === equipmentId);
  const calculated = eq ? calculateExpiry(assigned || today(), eq.periodValue, eq.periodUnit) : '';
  useEffect(() => { if (!manualExpiry && calculated) setExpiry(calculated); }, [calculated, manualExpiry]);
  const period = eq ? `${eq.periodValue} ${eq.periodUnitLabel ?? (eq.periodUnit ? UNIT_LABELS[eq.periodUnit] : '')}` : '';

  const save = useAction((req: EquipmentAssignmentRequest) => qualityApi.assignEquipment(req), {
    success: (r) => `Equipamento «${r?.equipmentName ?? ''}» atribuído a ${r?.employeeName ?? ''}.`,
    invalidate: [[...Q]],
    onSuccess: (r) => { onClose(); if (print && r?.id) printDeliverySheet(r.id, companyId); },
  });
  const submit = () => {
    setError(null);
    if (!employeeId) return setError('Por favor seleccione um colaborador.');
    if (!eq) return setError('Por favor seleccione o equipamento a atribuir.');
    if (!assigned) return setError('Seleccione uma data de entrega válida.');
    if (!expiry) return setError('Indique a data de validade do equipamento.');
    if (expiry <= assigned) return setError('A validade deve ser posterior à data de entrega.');
    save.mutate({
      companyId, equipmentId: eq.id, employeeId: Number(employeeId), assignedDate: assigned, quantity: qty,
      sizeOrSpec: size.trim(), serialNumber: serial.trim(), notes: notes.trim(), expiryDate: expiry,
    });
  };

  return (
    <>
      <Modal open={open && !newEquipment} onClose={onClose} title="Atribuir equipamento / EPI a trabalhador" size="lg"
        footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={submit}>Gravar atribuição</Button></>}>
        <FormGrid>
          <Select label="Colaborador (RH)" required value={employeeId} onChange={(e) => setEmployeeId(e.target.value)} placeholder="- Seleccione o colaborador -"
            options={(employees.data ?? []).map((e) => ({ value: e.id!, label: `${e.name ?? ''}${e.department ? ` (${e.department})` : ''}` }))} />
          <div className="flex items-end gap-2">
            <Select label="Equipamento a atribuir" required containerClassName="flex-1" value={equipmentId}
              onChange={(e) => { setEquipmentId(e.target.value); setManualExpiry(false); }}
              placeholder={(equipments.data?.length ?? 0) === 0 ? '- Nenhum equipamento registado -' : '- Seleccione o equipamento -'}
              options={(equipments.data ?? []).map((e) => ({ value: e.id!, label: `${e.code ?? ''} - ${e.name ?? ''} [Validade: ${e.periodValue} ${e.periodUnitLabel ?? ''}]` }))} />
            <Button variant="outline" icon={<HiOutlinePlus />} aria-label="Novo equipamento" onClick={() => setNewEquipment(true)} />
          </div>
          <Input label="Data de entrega" type="date" value={assigned} onChange={(e) => setAssigned(e.target.value)} />
          <Input label="Validade até" type="date" value={expiry} onChange={(e) => { setExpiry(e.target.value); setManualExpiry(true); }}
            hint={!eq ? 'Seleccione o equipamento para calcular a validade.' : expiry === calculated ? `Calculada: ${period} após a entrega.` : `Definida à mão (o equipamento prevê ${period}: ${fmtDate(calculated)}).`} />
          <Input label="Quantidade" type="number" min={1} max={999} value={qty} onChange={(e) => setQty(Math.max(1, Math.min(999, Number(e.target.value) || 1)))} />
          <Input label="Tamanho / calibre" placeholder="Ex: Tam. 42, XL, L, 50mm..." value={size} onChange={(e) => setSize(e.target.value)} />
          <Input label="Nº série (se aplicável)" placeholder="Lote ou nº de série do fabricante (opcional)" value={serial} onChange={(e) => setSerial(e.target.value)} containerClassName="field-full" />
          <Textarea label="Observações da entrega" value={notes} onChange={(e) => setNotes(e.target.value)} containerClassName="field-full" />
          <Checkbox label="Imprimir termo de entrega (EPI) após gravar" checked={print} onChange={setPrint} />
        </FormGrid>
        {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
      </Modal>
      <EquipmentFormModal open={open && newEquipment} equipment={null} companyId={companyId} onClose={() => setNewEquipment(false)} />
    </>
  );
}

export function RenewalModal({ assignmentId, companyId, onClose }: { assignmentId: number | null; companyId: number; onClose: () => void }) {
  const [date, setDate] = useState(today());
  const [notes, setNotes] = useState('Renovação periódica de EPI');
  const [print, setPrint] = useState(true);
  useEffect(() => { if (assignmentId != null) { setDate(today()); setNotes('Renovação periódica de EPI'); setPrint(true); } }, [assignmentId]);
  const renew = useAction(() => qualityApi.renewAssignment(assignmentId!, companyId, date, notes), {
    success: (r) => `Equipamento «${r?.equipmentName ?? ''}» de ${r?.employeeName ?? ''} renovado.`,
    invalidate: [[...Q]],
    onSuccess: (r) => { onClose(); if (print && r?.id) printDeliverySheet(r.id, companyId); },
  });
  return (
    <Modal open={assignmentId != null} onClose={onClose} title="Renovar equipamento" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button disabled={!date} loading={renew.isPending} onClick={() => renew.mutate()}>Confirmar renovação</Button></>}>
      <p className="mb-3 text-sm text-muted">Nova entrega do equipamento ao colaborador.</p>
      <div className="form-flow">
        <Input label="Nova data de entrega" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
        <Input label="Observações / motivo" value={notes} onChange={(e) => setNotes(e.target.value)} />
        <Checkbox label="Imprimir termo de entrega actualizado" checked={print} onChange={setPrint} />
      </div>
    </Modal>
  );
}
