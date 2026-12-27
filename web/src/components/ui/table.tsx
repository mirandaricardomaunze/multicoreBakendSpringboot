/** Tabela de dados (DocumentTable + TableFilter) e paginação. */
import { useEffect, useMemo, useState, type ReactNode } from 'react';
import { HiChevronLeft, HiChevronRight, HiChevronUpDown, HiChevronUp, HiChevronDown } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { statusTone } from '@/lib/labels';
import { enumLabelOrNull } from '@/lib/enumLabels';
import { TONES, type Tone } from './tokens';
import { Button } from './button';
import { SearchInput } from './fields';
import { Loading, EmptyState } from './feedback';
import { ActionMenu, flattenActions, isButtonLike, textOf, type BtnLike } from './menu';
import { detailActions, isActionCol, useRowActions } from './tableRowActions';
import { RecordDetails } from './details';
import { useWideColumnsFit } from './tableFit';

/* ───────────────────────── Tabela (DocumentTable + TableFilter) ───────────────────────── */

export interface Column<T> {
  key: string;
  header: ReactNode;
  render?: (row: T, index: number) => ReactNode;
  /** valor para ordenação/pesquisa quando difere do render */
  value?: (row: T) => string | number | null | undefined;
  align?: 'left' | 'right' | 'center';
  className?: string;
  sortable?: boolean;
  /** Esconde a coluna na vista de cartões (telemóvel). */
  hideOnMobile?: boolean;
  /** Secondary column, shown only from 1280 px (xl) up: narrower windows keep the columns that matter in view. */
  wideOnly?: boolean;
  /** Mostra a célula no topo do cartão, ao lado do título (telemóvel). Por omissão: a coluna de estado. */
  mobileBadge?: boolean;
}

/** A coluna de estado sobe para o cabeçalho do cartão, para o cartão ficar mais baixo. */
const isBadgeCol = <T,>(c: Column<T>) => c.mobileBadge ?? (/^(status|estado|state)$/i.test(c.key) || (typeof c.header === 'string' && /^estado$/i.test(c.header)));

export interface DataTableProps<T> {
  columns: Column<T>[];
  rows: T[] | null | undefined;
  rowKey?: (row: T, index: number) => string | number;
  onRowClick?: (row: T) => void;
  search?: boolean;
  searchPlaceholder?: string;
  pageSize?: number;
  toolbar?: ReactNode;
  /** Filtros dentro do cartão, à esquerda das acções. */
  filters?: ReactNode;
  empty?: ReactNode;
  loading?: boolean;
  selectedKey?: string | number | null;
  footer?: ReactNode;
  dense?: boolean;
  title?: ReactNode;
  /** Tom da linha; por omissão deduzido da coluna de estado (status/state/Estado). */
  rowTone?: (row: T) => Tone | null | undefined;
  /**
   * Ficha de detalhes (olho em cada linha, duplo clique): por omissão mostra todas as colunas; uma função acrescenta
   * secções (linhas de artigos, totais); false desliga (tabelas de edição). Desligada em tabelas `dense`.
   */
  details?: false | ((row: T) => ReactNode);
}

function cellValue<T>(row: T, col: Column<T>): unknown {
  if (col.value) return col.value(row);
  return (row as Record<string, unknown>)[col.key];
}
const STATUS_KEYS = ['status', 'state', 'estado', 'situacao'];

/** Tabela com pesquisa, ordenação, paginação, tom por estado e vista de cartões em ecrãs estreitos. */
export function DataTable<T>({ columns, rows, rowKey, onRowClick, search = true, searchPlaceholder, pageSize = 25, toolbar, filters, empty, loading, selectedKey, footer, dense, title, rowTone, details }: DataTableProps<T>) {
  const [q, setQ] = useState('');
  const [sort, setSort] = useState<{ key: string; dir: 1 | -1 } | null>(null);
  const [page, setPage] = useState(0);
  const list = useMemo(() => rows ?? [], [rows]);

  const statusCol = useMemo(() => columns.find((c) => STATUS_KEYS.includes(c.key.toLowerCase()) || (typeof c.header === 'string' && /^(estado|situação|status)$/i.test(c.header))), [columns]);
  const toneFor = (row: T): Tone | null => {
    if (rowTone) return rowTone(row) ?? null;
    if (!statusCol) return null;
    const v = cellValue(row, statusCol);
    if (typeof v !== 'string') return null;
    const t = statusTone(v);
    return t === 'slate' || t === 'blue' ? null : t;
  };

  const filtered = useMemo(() => {
    let r = list;
    const term = q.trim().toLowerCase();
    if (term) {
      r = r.filter((row) => columns.some((c) => {
        const v = cellValue(row, c);
        return v !== null && v !== undefined && typeof v !== 'object' && String(v).toLowerCase().includes(term);
      }) || JSON.stringify(row).toLowerCase().includes(term));
    }
    if (sort) {
      const col = columns.find((c) => c.key === sort.key);
      if (col) {
        r = [...r].sort((a, b) => {
          const va = cellValue(a, col) as string | number | null, vb = cellValue(b, col) as string | number | null;
          if (va == null) return 1; if (vb == null) return -1;
          return (typeof va === 'number' && typeof vb === 'number' ? va - vb : String(va).localeCompare(String(vb), 'pt', { numeric: true })) * sort.dir;
        });
      }
    }
    return r;
  }, [list, q, sort, columns]);

  useEffect(() => setPage(0), [q, rows]);
  const pages = Math.max(1, Math.ceil(filtered.length / pageSize));
  const visible = filtered.slice(page * pageSize, page * pageSize + pageSize);
  const align = (a?: string) => (a === 'right' ? 'text-right' : a === 'center' ? 'text-center' : 'text-left');
  const keyOf = (row: T, i: number) => (rowKey ? rowKey(row, i) : ((row as { id?: number }).id ?? i));

  const dataCols = columns.filter((c) => !isActionCol(c));
  const primary = dataCols[0];
  // Título da ficha: a primeira coluna que não seja um número interno (ID/#).
  const titleCol = dataCols.find((c) => !/^(id|#|n\.?º?)$/i.test(c.key) && !(typeof c.header === 'string' && /^(id|#)$/i.test(c.header))) ?? primary;
  const withDetails = details !== false && !dense && dataCols.length >= 2;
  const { menuCols, pickedKey, select, openRow, canOpen, hasMenu, menu: rowMenu, open, close } = useRowActions({
    columns, visible, keyOf, selectedKey, onRowClick, withDetails, dense, renderTitle: (r) => (titleCol ? renderCell(titleCol, r, 0) : null) });
  const actionCols = columns.filter((c) => isActionCol(c) && !menuCols.includes(c));
  const shownCols = columns.filter((c) => !menuCols.includes(c));
  const span = shownCols.length;
  const { box, wideClass, cards } = useWideColumnsFit(shownCols.some((c) => c.wideOnly));
  const showTop = search || toolbar || filters || title || rowMenu;

  const emptyNode = empty ?? <EmptyState title={q ? 'Nenhum resultado para a pesquisa.' : 'Sem registos.'} description={q ? 'Experimente outro termo ou limpe a pesquisa.' : undefined} />;

  return (
    <div className="card min-w-0 overflow-hidden">
      {showTop && (
        <div className="flex flex-col gap-2 border-b border-hairline p-3 lg:flex-row lg:flex-wrap lg:items-end">
          {title && <h3 className="mr-2 text-sm font-semibold text-fg">{title}</h3>}
          {search && <SearchInput value={q} onChange={setQ} placeholder={searchPlaceholder} className="w-full lg:w-72" />}
          {filters && <div className="flex flex-wrap items-end gap-2 [&>*]:min-w-[150px] [&>*]:flex-1 lg:[&>*]:flex-none">{filters}</div>}
          {/* Below lg the bar wraps: the row menu goes first, so it never ends up alone on a line of its own. */}
          {(toolbar || rowMenu) && <div className="btn-collapse flex flex-wrap items-end gap-2 lg:ml-auto">{toolbar}{rowMenu && <div className="order-first lg:order-none">{rowMenu}</div>}</div>}
        </div>
      )}

      {/* Tabela — md e acima */}
      <div ref={box} className="hidden overflow-x-auto md:block">
        <table className={cn('min-w-full text-sm', cards && 'hidden')}>
          <thead className="sticky top-0 z-[1] bg-thead">
            <tr className="border-b border-hairline">
              {shownCols.map((c) => {
                const sortable = c.sortable !== false && !isActionCol(c) && c.header !== '';
                const on = sort?.key === c.key;
                return (
                  <th key={c.key} scope="col"
                    className={cn('whitespace-nowrap px-3 py-2.5 text-[11px] font-semibold uppercase tracking-wider text-muted', align(c.align), sortable && 'cursor-pointer select-none hover:text-fg', c.wideOnly && wideClass)}
                    onClick={() => sortable && setSort((s) => (s?.key === c.key ? { key: c.key, dir: s.dir === 1 ? -1 : 1 } : { key: c.key, dir: 1 }))}>
                    <span className={cn('inline-flex items-center gap-1', c.align === 'right' && 'flex-row-reverse')}>
                      {c.header}
                      {sortable && (on ? (sort!.dir === 1 ? <HiChevronUp className="h-3 w-3 text-brand-500" /> : <HiChevronDown className="h-3 w-3 text-brand-500" />) : <HiChevronUpDown className="h-3 w-3 opacity-0 group-hover:opacity-40" />)}
                    </span>
                  </th>
                );
              })}
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr><td colSpan={span}><Loading rows={5} /></td></tr>
            ) : visible.length === 0 ? (
              <tr><td colSpan={span}>{emptyNode}</td></tr>
            ) : visible.map((row, i) => {
              const key = keyOf(row, i);
              const tone = toneFor(row);
              const selected = pickedKey != null && pickedKey === key;
              const clickable = onRowClick || hasMenu;
              return (
                <tr key={key} onClick={clickable ? () => select(row, i) : undefined} onDoubleClick={canOpen ? () => openRow(row) : undefined}
                  aria-selected={hasMenu ? selected : undefined}
                  className={cn('border-b border-hairline/70 transition-colors last:border-0',
                    i % 2 === 1 && 'bg-zebra/60', tone && TONES[tone].row,
                    clickable && 'cursor-pointer', 'hover:bg-brand-500/[.04]', selected && '!bg-selection')}>
                  {shownCols.map((c, ci) => (
                    <td key={c.key} className={cn('whitespace-nowrap px-3 text-fg', dense ? 'py-1.5' : 'h-row py-2', align(c.align), c.align === 'right' && 'tabular', ci === 0 && tone && 'relative', c.wideOnly && wideClass, c.className)}>
                      {ci === 0 && tone && <span className={cn('absolute inset-y-1 left-0 w-[3px] rounded-r', TONES[tone].bar)} />}
                      {renderCell(c, row, i)}
                    </td>
                  ))}
                </tr>
              );
            })}
          </tbody>
          {footer && <tfoot className="border-t-2 border-hairline bg-thead font-semibold tabular">{footer}</tfoot>}
        </table>
      </div>

      {/* Lista de cartões — telemóvel, e tablet quando a tabela não cabe no cartão (tableFit.ts) */}
      <div className={cn(!cards && 'md:hidden')}>
        {loading ? <Loading rows={4} /> : visible.length === 0 ? emptyNode : (
          <ul className="divide-y divide-hairline">
            {visible.map((row, i) => {
              const key = keyOf(row, i);
              const tone = toneFor(row);
              const badge = dataCols.slice(1).find((c) => !c.hideOnMobile && isBadgeCol(c));
              const rest = dataCols.slice(1).filter((c) => !c.hideOnMobile && c !== badge);
              // Sem estado no topo, uma única coluna de acções ocupa esse lugar (cartão mais baixo).
              const topActions = !badge && actionCols.length === 1;
              const actions = actionCols.length > 0 && <div className={cn('flex flex-wrap justify-end gap-1.5', !topActions && 'mt-2.5')} onClick={(e) => e.stopPropagation()}>
                {actionCols.map((c) => <div key={c.key} className="flex flex-wrap justify-end gap-1.5 [&>div]:flex-wrap">{renderCell(c, row, i)}</div>)}
              </div>;
              return (
                <li key={key} onClick={onRowClick || hasMenu ? () => select(row, i) : undefined} onDoubleClick={canOpen ? () => openRow(row) : undefined} aria-selected={hasMenu ? pickedKey === key : undefined}
                  className={cn('relative px-4 py-2.5', tone && TONES[tone].row, (onRowClick || hasMenu) && 'cursor-pointer active:bg-chrome-fill', pickedKey === key && 'bg-selection ring-1 ring-inset ring-brand-500/40')}>
                  {tone && <span className={cn('absolute inset-y-2 left-0 w-[3px] rounded-r', TONES[tone].bar)} />}
                  {(primary || badge || topActions) && (
                    <div className="mb-1.5 flex items-start justify-between gap-2">
                      {primary && <div className="min-w-0 truncate text-sm font-semibold text-fg">{renderCell(primary, row, i)}</div>}
                      {badge && <div className="shrink-0 text-xs">{renderCell(badge, row, i)}</div>}
                      {topActions && <div className="max-w-[65%] shrink-0">{actions}</div>}
                    </div>
                  )}
                  <dl className="grid grid-cols-2 gap-x-3 gap-y-1.5 text-xs">
                    {rest.map((c) => (
                      <div key={c.key} className="min-w-0">
                        {c.header !== '' && <dt className="truncate text-[10px] font-semibold uppercase tracking-wide text-muted">{c.header}</dt>}
                        <dd className={cn('truncate text-fg', c.align === 'right' && 'tabular')}>{renderCell(c, row, i)}</dd>
                      </div>
                    ))}
                  </dl>
                  {!topActions && actions}
                </li>
              );
            })}
          </ul>
        )}
        {footer && <table className="w-full border-t-2 border-hairline bg-thead text-xs font-semibold"><tfoot>{footer}</tfoot></table>}
      </div>

      {open && <RecordDetails open onClose={close} title={titleCol ? renderCell(titleCol, open, 0) : 'Detalhes'}
        status={statusCol ? renderCell(statusCol, open, 0) : undefined}
        fields={dataCols.filter((c) => c !== titleCol && c !== statusCol && c.header !== '').map((c) => ({ label: c.header, value: renderCell(c, open, 0), align: c.align }))}
        actions={detailActions(menuCols, open)}>
        {typeof details === 'function' ? details(open) : null}
      </RecordDetails>}

      <div className="flex flex-wrap items-center justify-between gap-2 border-t border-hairline bg-thead/40 px-3 py-2 text-xs text-muted">
        <span className="tabular">{filtered.length === list.length ? `${list.length} ${list.length === 1 ? 'registo' : 'registos'}` : `${filtered.length} de ${list.length} registos`}</span>
        {filtered.length > pageSize && (
          <div className="flex items-center gap-2">
            <span className="tabular">Página {page + 1} de {pages}</span>
            <Button size="xs" variant="outline" disabled={page === 0} onClick={() => setPage(page - 1)} icon={<HiChevronLeft />} aria-label="Página anterior" />
            <Button size="xs" variant="outline" disabled={page + 1 >= pages} onClick={() => setPage(page + 1)} icon={<HiChevronRight />} aria-label="Página seguinte" />
          </div>
        )}
      </div>
    </div>
  );
}
/** Célula: render próprio ou valor formatado; códigos técnicos (BILLED, CASH…) aparecem sempre traduzidos. */
function renderCell<T>(c: Column<T>, row: T, i: number): ReactNode {
  if (c.render) {
    const out = c.render(row, i);
    if (isActionCol(c)) {
      // Muitos botões na linha espalham a tabela: agrupam-se num menu ⋯ (3+ botões, ou 2 com texto).
      const items = flattenActions(out).filter(isButtonLike);
      const withText = items.filter((el) => textOf((el.props as BtnLike).children)).length;
      if (items.length >= 3 || (items.length === 2 && withText === 2)) return <div className="flex justify-end" onClick={(e) => e.stopPropagation()}><ActionMenu compact>{out}</ActionMenu></div>;
      return out;
    }
    return typeof out === 'string' ? (enumLabelOrNull(out) ?? out) : out;
  }
  return formatCell(cellValue(row, c));
}
function formatCell(v: unknown): ReactNode {
  if (v === null || v === undefined || v === '') return <span className="text-muted">—</span>;
  if (typeof v === 'string') return enumLabelOrNull(v) ?? v;
  if (typeof v === 'boolean') return v ? 'Sim' : 'Não';
  if (typeof v === 'object') return Array.isArray(v) ? `${v.length} itens` : '…';
  return String(v);
}

/** Paginação controlada pelo servidor (PageResponse). */
export function Pager({ page, totalPages, totalElements, onChange }: { page: number; totalPages: number; totalElements?: number; onChange: (p: number) => void }) {
  if (totalPages <= 1) return null; // numa só página o DataTable já mostra a contagem
  return (
    <div className="mt-3 flex flex-wrap items-center justify-end gap-2 text-xs text-muted">
      {totalElements !== undefined && <span className="tabular">{totalElements} {totalElements === 1 ? 'registo' : 'registos'}</span>}
      {totalPages > 1 && <>
        <span className="tabular">Página {page + 1} de {totalPages}</span>
        <Button size="xs" variant="outline" disabled={page === 0} onClick={() => onChange(page - 1)} icon={<HiChevronLeft />} aria-label="Página anterior" />
        <Button size="xs" variant="outline" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)} icon={<HiChevronRight />} aria-label="Página seguinte" />
      </>}
    </div>
  );
}
