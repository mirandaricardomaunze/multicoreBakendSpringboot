/** Dossiê de anomalia forense — ForensicAnomalyDetailsDialog do desktop. */
import { Button, DetailList, Modal } from '@/components/ui';
import type { ForensicAnomalyDTO } from '@/contracts/generated';
import { fmtDateTime, fmtMoney } from '@/lib/format';
import { SeverityBadge } from './severity';

export function ForensicAnomalyDetailsDialog({ anomaly, onClose }: { anomaly: ForensicAnomalyDTO | null; onClose: () => void }) {
  const a = anomaly;
  return (
    <Modal open={!!a} onClose={onClose} size="md"
      title={<div><div>Ocorrência: {a?.documentOrReference ?? '—'}</div><div className="text-xs font-normal text-muted">Dossiê de anomalia forense</div></div>}
      footer={<Button variant="outline" onClick={onClose}>Fechar</Button>}>
      {a && (
        <div className="space-y-4 text-sm">
          <DetailList items={[
            ['Data/Hora', fmtDateTime(a.timestamp)],
            ['Severidade', <SeverityBadge severity={a.severity} />],
            ['Categoria', a.categoryLabel ?? '—'],
            ['Operador / Utilizador', a.operator ?? '—'],
            ['Impacto Financeiro', fmtMoney(a.financialImpact ?? 0)],
            ['Motivo Original Declarado', a.justification ?? '—'],
          ]} />
          <section>
            <h4 className="mb-1 text-xs font-semibold uppercase tracking-wide text-muted">Detalhes analíticos</h4>
            <p className="whitespace-pre-wrap">{a.details ?? '—'}</p>
          </section>
          <section>
            <h4 className="mb-1 text-xs font-semibold uppercase tracking-wide text-muted">Recomendação preventiva da auditoria</h4>
            <p className="whitespace-pre-wrap">{a.recommendation ?? '—'}</p>
          </section>
        </div>
      )}
    </Modal>
  );
}
