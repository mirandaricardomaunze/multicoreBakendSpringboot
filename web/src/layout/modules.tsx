/**
 * Registo de módulos — espelha `MainFrameSidebarBuilder`, `MainFrameModuleTitles` e `SectorModules` do desktop.
 * O `card` do desktop é o caminho da rota na web (ex.: card "comercial" → /comercial).
 */
import { lazy, type ComponentType, type LazyExoticComponent, type ReactNode } from 'react';
import {
  HiOutlineSquares2X2, HiOutlineCalculator, HiOutlineClipboardDocumentList, HiOutlineShoppingCart, HiOutlineCube,
  HiOutlineBuildingStorefront, HiOutlineTag, HiOutlineArrowsRightLeft, HiOutlineWrenchScrewdriver, HiOutlineTruck,
  HiOutlineLightBulb, HiOutlineUsers, HiOutlineShieldCheck, HiOutlineTrophy, HiOutlineChatBubbleLeftRight,
  HiOutlineIdentification, HiOutlineDocumentText, HiOutlineBanknotes, HiOutlineReceiptPercent, HiOutlineBuildingOffice2,
  HiOutlineCheckBadge, HiOutlineFingerPrint, HiOutlineBell, HiOutlineCog6Tooth, HiOutlineServerStack, HiOutlineCurrencyDollar,
  HiOutlineInboxArrowDown, HiOutlineHomeModern, HiOutlineWallet, HiOutlineScissors, HiOutlineClock, HiOutlineCalendarDays,
  HiOutlineCalendar, HiOutlineArrowPathRoundedSquare, HiOutlineBeaker, HiOutlineSwatch, HiOutlineScale, HiOutlineEyeSlash,
  HiOutlineUserCircle, HiOutlineQuestionMarkCircle,
} from 'react-icons/hi2';

export interface ModuleDef {
  card: string;
  title: string;
  /** Cor semântica do módulo (UIHelper.MODULE_* / ACCENT_*). */
  color: string;
  /** Sinónimos para a pesquisa global (Ctrl+K). */
  keywords?: string;
  icon: ReactNode;
  /** Capacidade do perfil de actividade da empresa que liga o módulo (só módulos sectoriais). */
  capability?: string;
  /** Visível ao vendedor (SELLER). */
  sellerVisible?: boolean;
  /** Query string extra ao navegar (ex.: separador inicial). */
  search?: string;
  /** Página que a rota usa, quando diferente do card (ex.: movimentos abre comercial). */
  page?: string;
}

const i = (C: ComponentType<{ className?: string }>) => <C className="h-[18px] w-[18px]" />;

export const MODULES: Record<string, ModuleDef> = {
  dashboard: { card: 'dashboard', title: 'Painel Inicial', icon: i(HiOutlineSquares2X2), color: '#3b82f6', keywords: 'inicio resumo kpi' },
  pos: { card: 'pos', title: 'POS — Caixa', icon: i(HiOutlineCalculator), color: '#ec4899', keywords: 'caixa venda balcao talao' },
  comercial: { card: 'comercial', title: 'Vendas & Faturação', icon: i(HiOutlineClipboardDocumentList), color: '#8b5cf6', keywords: 'vendas fatura cotacao encomenda guia recibo nota credito debito' },
  movimentos: { card: 'movimentos', title: 'Movimentos', icon: i(HiOutlineArrowsRightLeft), page: 'comercial', search: '?tab=movimentos', color: '#3b82f6', keywords: 'movimentos historico stock vendas' },
  compras: { card: 'compras', title: 'Compras', icon: i(HiOutlineShoppingCart), color: '#f59e0b', keywords: 'fornecedor compra encomenda recepcao pagar' },
  stock: { card: 'stock', title: 'Stock', icon: i(HiOutlineCube), color: '#10b981', keywords: 'produto artigo inventario lote transferencia quebra' },
  armazens: { card: 'armazens', title: 'Armazéns', icon: i(HiOutlineBuildingStorefront), color: '#06b6d4', keywords: 'armazem deposito loja localizacao' },
  categorias: { card: 'categorias', title: 'Categorias', icon: i(HiOutlineTag), color: '#ec4899', keywords: 'categoria familia grupo' },
  manufacturing: { card: 'manufacturing', title: 'Produção & Fabrico', icon: i(HiOutlineWrenchScrewdriver), color: '#3b82f6', keywords: 'producao fabrico bom ficha tecnica ordem' },
  fleet: { card: 'fleet', title: 'Gestão de Frotas', icon: i(HiOutlineTruck), color: '#06b6d4', keywords: 'frota viatura combustivel manutencao manifesto' },
  assistente_ia: { card: 'assistente_ia', title: 'Assistente de Gestão', icon: i(HiOutlineLightBulb), color: '#f97316', keywords: 'ia assistente pergunta analise' },
  hr: { card: 'hr', title: 'Recursos Humanos', icon: i(HiOutlineUsers), color: '#8b5cf6', keywords: 'funcionario salario recibo ferias contrato rh' },
  quality: { card: 'quality', title: 'Qualidade & HST', icon: i(HiOutlineShieldCheck), color: '#06b6d4', keywords: 'qualidade hst epi equipamento' },
  desempenho: { card: 'desempenho', title: 'Desempenho Comercial', icon: i(HiOutlineTrophy), color: '#8b5cf6', keywords: 'metas ranking comissoes bonus' },
  crm: { card: 'crm', title: 'CRM & Assistência', icon: i(HiOutlineChatBubbleLeftRight), sellerVisible: true, color: '#3b82f6', keywords: 'ticket assistencia folha obra' },
  clientes: { card: 'clientes', title: 'Clientes', icon: i(HiOutlineIdentification), sellerVisible: true, color: '#0ea5e9', keywords: 'cliente conta corrente risco credito cobranca' },
  recurring: { card: 'recurring', title: 'Avenças & Contratos', icon: i(HiOutlineDocumentText), color: '#3b82f6', keywords: 'avenca contrato recorrente mensalidade' },
  financeiro: { card: 'financeiro', title: 'Tesouraria', icon: i(HiOutlineBanknotes), color: '#10b981', keywords: 'tesouraria banco caixa reconciliacao cambio fluxo' },
  fiscal: { card: 'fiscal', title: 'Área Fiscal', icon: i(HiOutlineReceiptPercent), color: '#ca8a04', keywords: 'iva imposto saft retencao declaracao' },
  contabilidade: { card: 'contabilidade', title: 'Contabilidade', icon: i(HiOutlineCalculator), color: '#7c3aed', keywords: 'diario balancete razao orcamento plano contas' },
  assets: { card: 'assets', title: 'Activos & Património', icon: i(HiOutlineBuildingOffice2), color: '#3b82f6', keywords: 'activos patrimonio amortizacao depreciacao' },
  approvals: { card: 'approvals', title: 'Aprovações', icon: i(HiOutlineCheckBadge), color: '#f59e0b', keywords: 'aprovar pendente autorizar' },
  auditoria_forense: { card: 'auditoria_forense', title: 'Auditoria Forense', icon: i(HiOutlineFingerPrint), color: '#ef4444', keywords: 'auditoria fraude anomalia' },
  notifications: { card: 'notifications', title: 'Notificações', icon: i(HiOutlineBell), color: '#06b6d4', keywords: 'alertas avisos' },
  config: { card: 'config', title: 'Configurações', icon: i(HiOutlineCog6Tooth), color: '#3b82f6', keywords: 'utilizadores empresa backup licenca integracoes' },
  plataforma: { card: 'plataforma', title: 'Plataforma', icon: i(HiOutlineServerStack), color: '#3b82f6', keywords: 'empresas subscricoes' },
  ajuda: { card: 'ajuda', title: 'Guia rápido', icon: i(HiOutlineQuestionMarkCircle), sellerVisible: true, color: '#0ea5e9', keywords: 'ajuda guia manual como usar passos' },
  'meu-perfil': { card: 'meu-perfil', title: 'Os meus recibos e férias', icon: i(HiOutlineUserCircle), color: '#8b5cf6' },
  // ─── Sectoriais (SectorModules) ───
  precos: { card: 'precos', title: 'Preços', icon: i(HiOutlineCurrencyDollar), capability: 'PRICE_LISTS', color: '#ec4899', keywords: 'tabela preco promocao' },
  levantamentos: { card: 'levantamentos', title: 'Levantamentos', icon: i(HiOutlineInboxArrowDown), capability: 'PENDING_PICKUP', sellerVisible: true, color: '#f97316', keywords: 'levantamento material estaleiro' },
  obras: { card: 'obras', title: 'Obras', icon: i(HiOutlineHomeModern), capability: 'CUSTOMER_PROJECTS', sellerVisible: true, color: '#f97316', keywords: 'obra projecto' },
  adiantamentos: { card: 'adiantamentos', title: 'Adiantamentos', icon: i(HiOutlineWallet), capability: 'ADVANCE_PAYMENTS', color: '#10b981', keywords: 'adiantamento sinal' },
  talho: { card: 'talho', title: 'Talho', icon: i(HiOutlineScissors), capability: 'CARCASS_BREAKDOWN', sellerVisible: true, color: '#ef4444', keywords: 'carcaca desmancha' },
  validades: { card: 'validades', title: 'Validades', icon: i(HiOutlineClock), capability: 'PERISHABLES', sellerVisible: true, color: '#f59e0b', keywords: 'validade perecivel prazo' },
  'plano-producao': { card: 'plano-producao', title: 'Plano de Produção', icon: i(HiOutlineCalendarDays), capability: 'PRODUCTION', sellerVisible: true, color: '#f97316' },
  'agenda-encomendas': { card: 'agenda-encomendas', title: 'Agenda de Encomendas', icon: i(HiOutlineCalendar), capability: 'CUSTOM_ORDERS', sellerVisible: true, color: '#ec4899' },
  consignacao: { card: 'consignacao', title: 'Consignação e Rota', icon: i(HiOutlineArrowPathRoundedSquare), capability: 'CONSIGNMENT', sellerVisible: true, color: '#3b82f6' },
  vasilhame: { card: 'vasilhame', title: 'Vasilhame', icon: i(HiOutlineBeaker), capability: 'RETURNABLES', sellerVisible: true, color: '#10b981', keywords: 'grade garrafa retornavel' },
  variantes: { card: 'variantes', title: 'Variantes', icon: i(HiOutlineSwatch), capability: 'VARIANTS', color: '#ec4899' },
  bascula: { card: 'bascula', title: 'Báscula', icon: i(HiOutlineScale), capability: 'TRUCK_SCALE', sellerVisible: true, color: '#06b6d4', keywords: 'pesagem camiao balanca' },
  excepcoes: { card: 'excepcoes', title: 'Excepções', icon: i(HiOutlineEyeSlash), color: '#ef4444' },
};

export interface SidebarSection { title: string; cards: string[] }

const SECTOR_SELLER = ['levantamentos', 'obras', 'talho', 'validades', 'plano-producao', 'agenda-encomendas', 'consignacao', 'vasilhame', 'bascula'];
const SECTOR_MANAGER = ['obras', 'adiantamentos', 'talho', 'validades', 'plano-producao', 'agenda-encomendas', 'consignacao', 'vasilhame', 'variantes', 'bascula', 'excepcoes', 'precos'];

/** Menu por perfil — mesma ordem e regras do `MainFrameSidebarBuilder`. */
export function sidebarFor(role: string | null, superAdmin: boolean): SidebarSection[] {
  if (superAdmin) return [{ title: 'Plataforma', cards: ['plataforma'] }];
  if (role === 'SELLER') {
    return [
      { title: 'Vendas', cards: ['dashboard', 'pos', 'comercial', 'levantamentos', 'clientes', ...SECTOR_SELLER.filter((c) => c !== 'levantamentos'), 'crm'] },
      // 2026-12-31: a seller sees stock levels and creates transfers; a manager approves them.
      { title: 'Stock', cards: ['stock'] },
      { title: 'Avisos', cards: ['notifications', 'meu-perfil', 'ajuda'] },
    ];
  }
  if (role !== 'MANAGER' && role !== 'ADMIN') {
    return [{ title: 'Área pessoal', cards: ['dashboard', 'notifications', 'meu-perfil', 'ajuda'] }];
  }
  return [
    { title: 'Operações', cards: ['dashboard', 'pos', 'comercial', 'levantamentos', 'compras', 'stock', 'armazens', 'categorias', 'movimentos', 'manufacturing', 'fleet'] },
    { title: 'Gestão & CRM', cards: ['assistente_ia', 'hr', 'quality', 'desempenho', 'crm', 'clientes', ...SECTOR_MANAGER, 'recurring'] },
    { title: 'Finanças & Fiscal', cards: ['financeiro', 'fiscal', 'contabilidade', 'assets', 'approvals', 'auditoria_forense'] },
    { title: 'Sistema', cards: ['notifications', 'config', 'meu-perfil', 'ajuda'] },
  ];
}

/**
 * Um perfil de actividade nunca guardado não restringe nada (SA-C01). `hidden` são os módulos que a empresa escolheu
 * esconder (docs/MODULOS_VISIVEIS_SPEC.md).
 */
export function moduleEnabled(card: string, capabilities: string[] | null, hidden: string[] = []): boolean {
  if (hidden.includes(card)) return false;
  const cap = MODULES[card]?.capability;
  return !cap || !capabilities || capabilities.length === 0 || capabilities.includes(cap);
}

/** Páginas: cada módulo vive em src/pages/<card>/index.tsx (carregado sob pedido). */
const pageFiles = import.meta.glob('../pages/*/index.tsx') as Record<string, () => Promise<{ default: ComponentType }>>;
const cache = new Map<string, LazyExoticComponent<ComponentType>>();
export function pageFor(card: string): LazyExoticComponent<ComponentType> | null {
  const page = MODULES[card]?.page ?? card;
  const loader = pageFiles[`../pages/${page}/index.tsx`];
  if (!loader) return null;
  if (!cache.has(page)) cache.set(page, lazy(loader));
  return cache.get(page)!;
}
