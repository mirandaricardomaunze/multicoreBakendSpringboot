/**
 * Selecção de linhas e menu "Acções" do DataTable (WEB_UI_CONSISTENCY_SPEC §4): as acções nunca ficam dentro das
 * linhas — a coluna de botões sai da tabela e vai para o menu da barra, que actua sobre a linha seleccionada.
 */
import { cloneElement, useState, type ReactElement, type ReactNode } from 'react';
import { HiOutlineEye } from 'react-icons/hi2';
import { Button } from './button';
import { ActionMenu, isButtonLike, rowActionItems, textOf, type BtnLike } from './menu';
import type { Column } from './table';

export const isActionCol = <T,>(c: Column<T>) => ['actions', 'acoes', '_actions', 'a', 'x'].includes(c.key) || (c.header === '' && c.sortable === false && c.align === 'right');

type Key = string | number;

export function useRowActions<T>({ columns, visible, keyOf, selectedKey, onRowClick, withDetails, dense, renderTitle }: {
  columns: Column<T>[]; visible: T[]; keyOf: (row: T, i: number) => Key; selectedKey?: Key | null;
  onRowClick?: (row: T) => void; withDetails: boolean; dense?: boolean; renderTitle: (row: T) => ReactNode;
}) {
  const [picked, setPicked] = useState<Key | null>(null);
  const [open, setOpen] = useState<T | null>(null);

  // Só fica na tabela a coluna de acções com outra coisa além de botões (interruptor, campo).
  const menuCols = columns.filter((c) => isActionCol(c) && visible.every((r, i) => rowActionItems(c.render?.(r, i)) !== null));
  // A página que gere a selecção e o seu próprio menu (selectedKey) mantém-no; a tabela junta o seu ao lado.
  const ownSelection = selectedKey !== undefined;
  const pickedKey = ownSelection ? selectedKey : picked;
  const pickedRow = pickedKey == null ? null : visible.find((r, i) => keyOf(r, i) === pickedKey) ?? null;
  // Sem selecção própria, o onRowClick da página abre a sua ficha: passa a "Ver detalhes" (menu e duplo clique) e o
  // clique simples só selecciona — a mesma regra em todas as tabelas.
  const pageOpens = !!onRowClick && !ownSelection && !dense;
  const canOpen = pageOpens || withDetails;
  const openRow = (row: T) => (pageOpens ? onRowClick!(row) : setOpen(row));
  const hasMenu = menuCols.length > 0 || (canOpen && !ownSelection);
  const select = (row: T, i: number) => {
    // A click always selects. It used to toggle, so after an action the still-selected row needed two clicks to enable "Acções" again.
    if (hasMenu && !ownSelection) setPicked(keyOf(row, i));
    else onRowClick?.(row);
  };
  const items = (row: T) => [
    ...(canOpen ? [<Button key="ver" icon={<HiOutlineEye />} onClick={() => openRow(row)}>Ver detalhes</Button>] : []),
    ...menuCols.flatMap((c) => rowActionItems(c.render?.(row, 0)) ?? []),
  ];
  // The row's main action (the first enabled primary/success button of the actions column) shows beside "Acções"
  // for the selected row, as SelectionBar primary does (WEB_UI_CONSISTENCY_SPEC §4, UI-09); the rest stay in the menu.
  const rowItems = pickedRow ? items(pickedRow) : [];
  const mainIdx = rowItems.findIndex((el) => { const p = el.props as BtnLike; return isButtonLike(el) && (p.variant === 'primary' || p.variant === 'success') && !p.disabled && !p.loading; });
  const main = mainIdx < 0 ? null : (() => {
    const el = rowItems[mainIdx]; const p = el.props as BtnLike;
    return cloneElement(el as ReactElement<BtnLike & { size?: string; key?: string }>, { key: 'main', size: 'md', children: textOf(p.children) || p['aria-label'] || p.title });
  })();
  const menu = hasMenu && (
    <span className="inline-flex flex-wrap items-end gap-2">
      {main}
      <ActionMenu disabled={!pickedRow} title={pickedRow ? undefined : 'Seleccione uma linha na tabela'}
        header={pickedRow ? <>Seleccionada: <b className="text-fg">{renderTitle(pickedRow)}</b></> : undefined}>
        {pickedRow ? rowItems.filter((_, k) => k !== mainIdx) : <Button onClick={() => undefined}>—</Button>}
      </ActionMenu>
    </span>
  );
  return { menuCols, pickedKey, select, openRow, canOpen, hasMenu, menu, open, close: () => setOpen(null) };
}

/** Acções da linha no rodapé da ficha: até 3 botões à vista (com nome), mais do que isso num menu "Acções". */
export function detailActions<T>(cols: Column<T>[], row: T): ReactNode {
  const items = cols.flatMap((c) => rowActionItems(c.render?.(row, 0)) ?? []).filter(isButtonLike).map((el, i) => {
    const p = el.props as BtnLike;
    const name = textOf(p.children) || p['aria-label'] || p.title;
    return cloneElement(el as ReactElement<BtnLike & { size?: string; key?: number }>, { key: i, size: 'sm', children: name, variant: p.variant === 'ghost' || !p.variant ? 'outline' : p.variant });
  });
  if (items.length === 0) return null;
  return items.length <= 3 ? <>{items}</> : <ActionMenu align="left">{items}</ActionMenu>;
}
