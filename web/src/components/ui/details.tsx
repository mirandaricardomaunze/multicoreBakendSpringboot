/**
 * Ficha de detalhes de um registo (WEB_UI_CONSISTENCY_SPEC §8) — a mesma em todas as tabelas: título e estado no
 * cabeçalho, todos os campos numa grelha de etiquetas, secções próprias da página (linhas de artigos, totais) e as
 * acções da linha no rodapé. O DataTable abre-a pelo olho de cada linha (ou duplo clique); as páginas só acrescentam
 * o que a linha não tem, com DetailSection, DocumentLines e DetailTotals.
 */
import type { ReactNode } from 'react';
import { cn } from '@/lib/cn';
import { Modal } from './dialogs';
import { Button } from './button';

export interface DetailField { label: ReactNode; value: ReactNode; align?: 'left' | 'right' | 'center' }

const empty = (v: ReactNode) => v === null || v === undefined || v === '' || v === false;

/** Grelha de campos (etiqueta por cima, valor por baixo): 1 coluna no telemóvel, 2 no tablet, 3 no desktop. */
export function DetailGrid({ fields }: { fields: DetailField[] }) {
  return (
    <dl className="grid grid-cols-1 gap-x-6 gap-y-3 sm:grid-cols-2 lg:grid-cols-3">
      {fields.map((f, i) => (
        <div key={i} className="min-w-0 border-b border-hairline/70 pb-2">
          <dt className="text-[11px] font-semibold uppercase tracking-wider text-muted">{f.label}</dt>
          <dd className={cn('mt-0.5 break-words text-sm font-medium text-fg', f.align === 'right' && 'tabular')}>{empty(f.value) ? <span className="text-muted">—</span> : f.value}</dd>
        </div>
      ))}
    </dl>
  );
}

/** Secção com título dentro da ficha. */
export function DetailSection({ title, children, actions }: { title: ReactNode; children: ReactNode; actions?: ReactNode }) {
  return (
    <section className="space-y-2">
      <div className="flex items-center justify-between gap-2">
        <h3 className="text-xs font-bold uppercase tracking-wider text-muted">{title}</h3>
        {actions}
      </div>
      {children}
    </section>
  );
}

export interface DocumentLine { product: ReactNode; code?: ReactNode; quantity: ReactNode; unitPrice?: ReactNode; discount?: ReactNode; tax?: ReactNode; total: ReactNode }

/** Linhas de um documento (artigos): tabela no ecrã largo, cartões no telemóvel. */
export function DocumentLines({ lines, title = 'Artigos' }: { lines: DocumentLine[]; title?: ReactNode }) {
  const has = (k: keyof DocumentLine) => lines.some((l) => !empty(l[k]));
  const cols: Array<[keyof DocumentLine, string, boolean]> = [
    ['code', 'Código', false], ['product', 'Artigo', false], ['quantity', 'Qtd', true], ['unitPrice', 'Preço unit.', true],
    ['discount', 'Desc.', true], ['tax', 'IVA', true], ['total', 'Total', true],
  ];
  const shown = cols.filter(([k]) => k === 'product' || k === 'total' || k === 'quantity' || has(k));
  return (
    <DetailSection title={`${typeof title === 'string' ? title : 'Artigos'} (${lines.length})`}>
      {lines.length === 0 ? <p className="text-sm text-muted">Sem linhas.</p> : <>
        <div className="hidden overflow-x-auto rounded-lg border border-hairline sm:block">
          <table className="min-w-full text-sm">
            <thead className="bg-thead"><tr>{shown.map(([k, h, r]) => <th key={k} className={cn('whitespace-nowrap px-3 py-2 text-[11px] font-semibold uppercase tracking-wider text-muted', r ? 'text-right' : 'text-left')}>{h}</th>)}</tr></thead>
            <tbody>{lines.map((l, i) => (
              <tr key={i} className="border-t border-hairline/70">{shown.map(([k, , r]) => <td key={k} className={cn('px-3 py-2', r ? 'whitespace-nowrap text-right tabular' : 'text-left', k === 'product' && 'font-medium')}>{empty(l[k]) ? '—' : l[k]}</td>)}</tr>
            ))}</tbody>
          </table>
        </div>
        <ul className="divide-y divide-hairline rounded-lg border border-hairline sm:hidden">
          {lines.map((l, i) => (
            <li key={i} className="flex items-start justify-between gap-3 px-3 py-2 text-sm">
              <div className="min-w-0"><div className="font-medium">{l.product}</div>
                <div className="text-xs text-muted">{l.quantity}{!empty(l.unitPrice) && <> × {l.unitPrice}</>}{!empty(l.discount) && <> · desc. {l.discount}</>}</div></div>
              <div className="shrink-0 font-semibold tabular">{l.total}</div>
            </li>
          ))}
        </ul>
      </>}
    </DetailSection>
  );
}

/** Bloco de totais alinhado à direita (subtotal, IVA, total, pago, saldo…); as linhas marcadas `true` em destaque. */
export function DetailTotals({ rows }: { rows: Array<[ReactNode, ReactNode, boolean?]> }) {
  const shown = rows.filter(([, v]) => !empty(v));
  return (
    <dl className="ml-auto w-full max-w-xs space-y-1 text-sm">
      {shown.map(([k, v, strong], i) => (
        <div key={i} className={cn('flex justify-between gap-4', strong && 'border-t border-hairline pt-1.5 text-base font-bold')}>
          <dt className={strong ? 'text-fg' : 'text-muted'}>{k}</dt><dd className="tabular">{v}</dd>
        </div>
      ))}
    </dl>
  );
}

/** Modal da ficha: cabeçalho (título + estado), campos, secções extra e acções. */
export function RecordDetails({ open, onClose, title, status, fields, children, actions }: {
  open: boolean; onClose: () => void; title: ReactNode; status?: ReactNode; fields: DetailField[]; children?: ReactNode; actions?: ReactNode;
}) {
  return (
    <Modal open={open} onClose={onClose} size="lg" title={title} subtitle="Detalhes"
      footer={<>{actions && <div className="mr-auto flex flex-wrap items-center gap-2" onClick={(e) => e.stopPropagation()}>{actions}</div>}<Button variant="outline" onClick={onClose}>Fechar</Button></>}>
      <div className="field-full space-y-5">
        {status && <div className="flex flex-wrap items-center gap-2 text-sm"><span className="text-muted">Estado</span>{status}</div>}
        <DetailGrid fields={fields} />
        {children}
      </div>
    </Modal>
  );
}
