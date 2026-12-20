/** AssetDepreciationCoordinator do desktop: cálculo mensal das quotas e histórico de amortizações de um activo. */
import { useState } from 'react';
import { Button, DataTable, FormGrid, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { assetsApi } from '@/api/modules/assets';
import type { AssetDTO, DepreciationScheduleDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney } from '@/lib/format';

const MONTHS = ['Janeiro', 'Fevereiro', 'Março', 'Abril', 'Maio', 'Junho', 'Julho', 'Agosto', 'Setembro', 'Outubro', 'Novembro', 'Dezembro'];

export function RunDepreciationDialog({ onClose }: { onClose: () => void }) {
  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const run = useAction(async () => {
    const res = await assetsApi.runMonthlyDepreciation(year, month);
    if (!res || res.length === 0) throw new Error(`Nenhum activo elegível para amortização no período ${month}/${year}.`);
    return res;
  }, {
    success: (r) => `Amortizações do período calculadas (${r.length} activos) e valor líquido dos activos actualizado.`,
    invalidate: [['assets']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Calcular Amortizações do Período" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={run.isPending} onClick={() => run.mutate()}>Calcular</Button></>}>
      <p className="mb-3 text-sm text-muted">Executa o apuramento mensal das quotas de depreciação e actualiza o VLC</p>
      <FormGrid>
        <Input label="Ano de Competência" type="number" min={2000} max={2100} value={year} onChange={(e) => setYear(Number(e.target.value))} />
        <Select label="Mês de Competência" value={month} onChange={(e) => setMonth(Number(e.target.value))}
          options={MONTHS.map((m, i) => ({ value: i + 1, label: m }))} />
      </FormGrid>
    </Modal>
  );
}

export function DepreciationHistoryDialog({ asset, onClose }: { asset: AssetDTO; onClose: () => void }) {
  const q = useApi(['assets', 'history', asset.id], () => assetsApi.getDepreciationHistory(asset.id!));
  const columns: Column<DepreciationScheduleDTO>[] = [
    { key: 'period', header: 'Período', value: (d) => d.periodYear * 100 + d.periodMonth, render: (d) => `${d.periodMonth}/${d.periodYear}` },
    { key: 'calculationDate', header: 'Data Cálculo', render: (d) => fmtDate(d.calculationDate) },
    { key: 'openingBookValue', header: 'VLC Inicial', align: 'right', render: (d) => fmtMoney(d.openingBookValue) },
    { key: 'depreciationAmount', header: 'Quota Amortização', align: 'right', render: (d) => fmtMoney(d.depreciationAmount) },
    { key: 'accumulatedDepreciation', header: 'Amort. Acumulada', align: 'right', render: (d) => fmtMoney(d.accumulatedDepreciation) },
    { key: 'closingBookValue', header: 'VLC Final', align: 'right', render: (d) => fmtMoney(d.closingBookValue) },
  ];
  return (
    <Modal open onClose={onClose} title={`Histórico de Amortizações: ${asset.assetCode} - ${asset.name}`} size="lg"
      footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
      <p className="mb-3 text-sm text-muted">Registo cronológico das quotas de amortização processadas</p>
      {q.error ? <p className="text-sm text-red-600">Falha ao obter histórico de depreciações: {q.error.message}</p>
        : <DataTable columns={columns} rows={q.data} loading={q.isLoading} search={false} rowKey={(d) => `${d.periodYear}-${d.periodMonth}`} />}
    </Modal>
  );
}
