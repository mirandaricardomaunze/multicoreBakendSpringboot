/**
 * Ícone automático de um botão com texto (WEB_UI_CONSISTENCY_SPEC §6): quando o ecrã não lhe dá um, o botão recebe o
 * ícone da acção que a primeira palavra do texto nomeia ("Imprimir fatura" → impressora). Um texto que não começa por
 * uma acção conhecida ("Hoje", "+1") fica sem ícone. Para tirar o ícone de um botão: icon={null}.
 * O mesmo vocabulário do desktop (ButtonIconDefaults.java).
 */
import type { IconType } from 'react-icons';
import {
  HiOutlineAdjustmentsHorizontal, HiOutlineArrowDownTray, HiOutlineArrowLeft, HiOutlineArrowPath, HiOutlineArrowRight,
  HiOutlineArrowRightOnRectangle, HiOutlineArrowUpTray, HiOutlineArrowUturnLeft, HiOutlineArrowsRightLeft,
  HiOutlineBanknotes, HiOutlineBeaker, HiOutlineCalculator, HiOutlineCalendarDays, HiOutlineChartBar, HiOutlineCheck,
  HiOutlineCheckBadge, HiOutlineCheckCircle, HiOutlineChevronLeft, HiOutlineChevronRight, HiOutlineClipboardDocumentCheck,
  HiOutlineCog6Tooth, HiOutlineDocumentDuplicate, HiOutlineDocumentText, HiOutlineEye, HiOutlineFolderOpen, HiOutlineFunnel,
  HiOutlineHandRaised, HiOutlineLightBulb, HiOutlineLink, HiOutlineLockOpen, HiOutlineMagnifyingGlass, HiOutlineNoSymbol,
  HiOutlinePaperAirplane, HiOutlinePaperClip, HiOutlinePencilSquare, HiOutlinePlay, HiOutlinePlus, HiOutlinePrinter,
  HiOutlineScale, HiOutlineSquare3Stack3D, HiOutlineTrash, HiOutlineTruck, HiOutlineUserPlus, HiOutlineXCircle, HiOutlineXMark,
  HiOutlineBackspace, HiOutlineClock, HiOutlineArchiveBoxArrowDown, HiOutlineMinusCircle, HiOutlineShoppingCart,
  HiOutlineCursorArrowRays,
} from 'react-icons/hi2';

const BY_VERB: Record<string, IconType> = {
  // criar / acrescentar
  novo: HiOutlinePlus, nova: HiOutlinePlus, adicionar: HiOutlinePlus, acrescentar: HiOutlinePlus, criar: HiOutlinePlus,
  registar: HiOutlinePlus, lancar: HiOutlinePlus, inserir: HiOutlinePlus, convidar: HiOutlineUserPlus,
  // editar / alterar
  editar: HiOutlinePencilSquare, alterar: HiOutlinePencilSquare, corrigir: HiOutlinePencilSquare, justificar: HiOutlinePencilSquare,
  mudar: HiOutlineArrowsRightLeft, definir: HiOutlineAdjustmentsHorizontal, ajustar: HiOutlineAdjustmentsHorizontal,
  acertar: HiOutlineScale, conciliar: HiOutlineScale, apurar: HiOutlineScale, marcar: HiOutlineCheck,
  agendar: HiOutlineCalendarDays, remarcar: HiOutlineCalendarDays, estender: HiOutlineClock, vincular: HiOutlineLink,
  estruturar: HiOutlineSquare3Stack3D, contar: HiOutlineClipboardDocumentCheck,
  // remover / anular
  remover: HiOutlineTrash, eliminar: HiOutlineTrash, apagar: HiOutlineTrash, descartar: HiOutlineTrash,
  anular: HiOutlineNoSymbol, revogar: HiOutlineNoSymbol, cessar: HiOutlineNoSymbol, desactivar: HiOutlineNoSymbol,
  desativar: HiOutlineNoSymbol, retirar: HiOutlineMinusCircle, rejeitar: HiOutlineXCircle, recusar: HiOutlineXCircle, limpar: HiOutlineBackspace,
  // guardar / confirmar
  guardar: HiOutlineArchiveBoxArrowDown, gravar: HiOutlineArchiveBoxArrowDown, confirmar: HiOutlineCheck, ok: HiOutlineCheck,
  aceitar: HiOutlineCheck, concordar: HiOutlineCheck, aplicar: HiOutlineCheck, activar: HiOutlineCheck, ativar: HiOutlineCheck,
  aprovar: HiOutlineCheckCircle, autorizar: HiOutlineCheckCircle, resolver: HiOutlineCheckCircle,
  concluir: HiOutlineCheckBadge, finalizar: HiOutlineCheckBadge, verificar: HiOutlineClipboardDocumentCheck,
  conferir: HiOutlineClipboardDocumentCheck, conformidade: HiOutlineClipboardDocumentCheck, assumir: HiOutlineHandRaised,
  // fechar / navegar
  fechar: HiOutlineXMark, cancelar: HiOutlineXMark, sair: HiOutlineArrowRightOnRectangle, voltar: HiOutlineArrowLeft,
  anterior: HiOutlineChevronLeft, seguinte: HiOutlineChevronRight, proximo: HiOutlineChevronRight,
  continuar: HiOutlineArrowRight, avancar: HiOutlineArrowRight, proceder: HiOutlineArrowRight, entrar: HiOutlineArrowRight,
  // abrir / ver / pesquisar
  abrir: HiOutlineFolderOpen, reabrir: HiOutlineLockOpen, ver: HiOutlineEye, 'pre-visualizar': HiOutlineEye,
  pesquisar: HiOutlineMagnifyingGlass, procurar: HiOutlineMagnifyingGlass, filtrar: HiOutlineFunnel,
  escolher: HiOutlineCursorArrowRays, seleccionar: HiOutlineCheck, selecionar: HiOutlineCheck, analisar: HiOutlineChartBar, relatorio: HiOutlineChartBar,
  // imprimir / documentos
  imprimir: HiOutlinePrinter, reimprimir: HiOutlinePrinter, exportar: HiOutlineArrowDownTray, descarregar: HiOutlineArrowDownTray,
  importar: HiOutlineArrowUpTray, carregar: HiOutlineArrowUpTray, emitir: HiOutlineDocumentText, faturar: HiOutlineDocumentText,
  facturar: HiOutlineDocumentText, termo: HiOutlineDocumentText, gerar: HiOutlineCog6Tooth, processar: HiOutlineCog6Tooth,
  copiar: HiOutlineDocumentDuplicate, duplicar: HiOutlineDocumentDuplicate, anexar: HiOutlinePaperClip,
  // enviar / sincronizar
  enviar: HiOutlinePaperAirplane, reenviar: HiOutlinePaperAirplane, submeter: HiOutlinePaperAirplane, pedir: HiOutlinePaperAirplane,
  actualizar: HiOutlineArrowPath, atualizar: HiOutlineArrowPath, sincronizar: HiOutlineArrowPath, renovar: HiOutlineArrowPath,
  repor: HiOutlineArrowUturnLeft, desfazer: HiOutlineArrowUturnLeft, restaurar: HiOutlineArrowUturnLeft,
  devolver: HiOutlineArrowUturnLeft, calcular: HiOutlineCalculator, recalcular: HiOutlineCalculator, simular: HiOutlineCalculator,
  custo: HiOutlineCalculator, testar: HiOutlineBeaker, sugerir: HiOutlineLightBulb, iniciar: HiOutlinePlay,
  // dinheiro / logística
  receber: HiOutlineBanknotes, cobrar: HiOutlineBanknotes, pagar: HiOutlineBanknotes, amortizar: HiOutlineBanknotes,
  encomendar: HiOutlineShoppingCart, entregar: HiOutlineTruck, levantar: HiOutlineTruck, transferir: HiOutlineArrowsRightLeft,
};

/** Primeira palavra do texto, sem acentos nem pontuação ("Pré-visualizar…" → "pre-visualizar"). */
export function actionWord(label: string): string {
  const first = label.trim().split(/\s+/)[0] ?? '';
  return first.normalize('NFD').replace(/\p{M}+/gu, '').toLowerCase().replace(/[^a-z-]/g, '');
}

/** Ícone da acção que o texto do botão nomeia, ou null quando o texto não começa por uma acção conhecida. */
export function defaultButtonIcon(label: string): IconType | null {
  return BY_VERB[actionWord(label)] ?? null;
}
