/**
 * Linhas de documentos: o mesmo artigo nunca aparece em duas linhas (WEB_UI_CONSISTENCY_SPEC §10). Ao adicionar um
 * artigo que já está na lista, a quantidade dessa linha é somada em vez de se criar outra — como no POS.
 */
import toast from 'react-hot-toast';
import { fmtNumber } from '@/lib/format';

/**
 * Junta `added` à lista: se `same` encontra uma linha do mesmo artigo, `merge` devolve essa linha actualizada e
 * avisa o utilizador; senão acrescenta a linha nova. `name` e `qtyOf` só servem para o aviso.
 */
export function addOrMergeLine<L>(lines: L[], added: L, { same, merge, name, qtyOf }: {
  same: (line: L) => boolean; merge: (line: L) => L; name?: string; qtyOf?: (line: L) => number | null | undefined;
}): L[] {
  const i = lines.findIndex(same);
  if (i < 0) return [...lines, added];
  const updated = merge(lines[i]);
  const q = qtyOf?.(updated);
  toast(`${name ?? 'Artigo'} já estava na lista: quantidade actualizada${q != null ? ` para ${fmtNumber(q)}` : ''}.`, { id: 'line-merge' });
  return lines.map((l, j) => (j === i ? updated : l));
}

/** Soma duas quantidades escritas no formulário (texto ou número). */
export const sumQty = (a: string | number | null | undefined, b: string | number | null | undefined) =>
  (Number(String(a ?? 0).replace(',', '.')) || 0) + (Number(String(b ?? 0).replace(',', '.')) || 0);

/** Para listas em que a quantidade se escreve na própria linha: avisa que o artigo já lá está (em vez de não fazer nada). */
export function warnAlreadyListed(name?: string | null) {
  toast(`${name ?? 'Este artigo'} já está na lista — altere o valor nessa linha.`, { id: 'line-merge' });
}
