/** Recolha e agregação dos dados do painel — equivalente a DashboardDataCoordinator + ProfitEngine do desktop. */
import { dashboardApi } from '@/api/modules/dashboard';
import type { InvoiceDTO, POSSalesSummaryDTO, PurchaseDTO } from '@/contracts/generated';
import { today } from '@/lib/format';
import { addDays, averageTicket, inRange, percentageChange, resolvePeriods, type PeriodFilter } from './period';

export const EXPIRY_ALERT_DAYS = 30;
/** Custo padrão estimado (65% do preço) quando não há preço de custo — ProfitEngine.DEFAULT_COST_RATIO. */
const DEFAULT_COST_RATIO = 0.65;

export interface RankedProduct { name: string; revenue: number; quantity: number; percent: number }
export interface ActivityEntry { id: string; title: string; subtitle: string; date: string; kind: 'invoice' | 'purchase' }
export interface ProfitMetrics {
  totalRevenue: number; totalCogs: number; grossProfit: number; profitMarginPercent: number;
  averageTicket: number; transactionCount: number; posRevenue: number; invoiceRevenue: number;
}

export interface DashboardData {
  totalBalance: number; totalSales: number; posSalesAmount: number; posTodayTotal: number; posSalesCount: number;
  previousSales: number; previousPosSales: number; salesTrendPercent: number | null; posTrendPercent: number | null;
  compLabel: string; salesAvgTicket: number; posAvgTicket: number;
  approvalCount: number; ticketCount: number; outputVat: number; inputVat: number; netVat: number; totalPurchases: number;
  lowStockCount: number; expiringCount: number; expiredCount: number; soonCount: number;
  topProducts: RankedProduct[]; recentActivities: ActivityEntry[]; profitMetrics: ProfitMetrics;
}

const num = (v: number | null | undefined) => (v == null ? 0 : Number(v));
const sum = <T,>(list: T[], f: (x: T) => number | null | undefined) => list.reduce((s, x) => s + num(f(x)), 0);
/** Os painéis do desktop não falham por um único widget: o que não responde conta como vazio. */
async function safe<T>(p: Promise<T>, fallback: T): Promise<T> {
  try { return (await p) ?? fallback; } catch { return fallback; }
}

export async function fetchDashboardData(period: PeriodFilter, companyId: number): Promise<DashboardData> {
  const now = today();
  const comp = resolvePeriods(period, now);
  const cur = comp.current, prev = comp.previous;

  const [accounts, allInvoices, posSummary, posPrevSummary, posToday, approvals, tickets, purchases, stocks, expiring] = await Promise.all([
    dashboardApi.getAllAccounts(),
    dashboardApi.getAllInvoices(),
    safe<POSSalesSummaryDTO | null>(dashboardApi.getPOSSalesSummary(companyId, cur.from, cur.to), null),
    prev ? safe<POSSalesSummaryDTO | null>(dashboardApi.getPOSSalesSummary(companyId, prev.from, prev.to), null) : Promise.resolve(null),
    safe<POSSalesSummaryDTO | null>(dashboardApi.getPOSSalesSummary(companyId, now, now), null),
    safe(dashboardApi.getPendingApprovals(), []),
    safe(dashboardApi.getAllTickets(), []),
    safe<PurchaseDTO[]>(dashboardApi.getPurchasesByCompany(companyId), []),
    safe(dashboardApi.getStocksByCompany(companyId), []),
    safe(dashboardApi.findExpiringBatches(companyId, addDays(now, EXPIRY_ALERT_DAYS)), []),
  ]);

  const totalBalance = sum(accounts ?? [], (a) => a.balance);
  const valid = (allInvoices ?? []).filter((i) => i.status === 'APPROVED' || i.status === 'PAID');
  const filtered = valid.filter((i) => inRange(i.createdAt, cur));
  const totalSales = sum(filtered, (i) => i.totalAmount);
  const prevSales = prev ? sum(valid.filter((i) => inRange(i.createdAt, prev)), (i) => i.totalAmount) : 0;
  const salesTrend = prev ? percentageChange(totalSales, prevSales) : null;

  const posSales = num(posSummary?.totalAmount);
  const posCount = posSummary?.count ?? 0;
  const posPrev = num(posPrevSummary?.totalAmount);
  const posTrend = prev ? percentageChange(posSales, posPrev) : null;

  const outputVat = sum(filtered, (i) => i.taxAmount);
  const isInRangeOrUndated = (d: string | null | undefined) => !d || inRange(d, cur);
  const periodPurchases = purchases.filter((p) => p.status !== 'CANCELLED' && isInRangeOrUndated(p.purchaseDate));
  const inputVat = sum(periodPurchases, (p) => p.taxAmount);
  const totalPurchases = sum(periodPurchases, (p) => p.totalAmount);

  const expiredCount = expiring.filter((b) => b.expirationDate && b.expirationDate.slice(0, 10) < now).length;

  return {
    totalBalance, totalSales, posSalesAmount: posSales, posTodayTotal: num(posToday?.totalAmount), posSalesCount: posCount,
    previousSales: prevSales, previousPosSales: posPrev, salesTrendPercent: salesTrend, posTrendPercent: posTrend,
    compLabel: comp.label, salesAvgTicket: averageTicket(totalSales, filtered.length), posAvgTicket: averageTicket(posSales, posCount),
    approvalCount: approvals.length, ticketCount: tickets.filter((t) => t.status === 'OPEN').length,
    outputVat, inputVat, netVat: outputVat - inputVat, totalPurchases,
    lowStockCount: stocks.filter((s) => num(s.quantity) < 5).length,
    expiringCount: expiring.length, expiredCount, soonCount: expiring.length - expiredCount,
    topProducts: topProducts(filtered), recentActivities: recentActivities(allInvoices ?? [], purchases),
    profitMetrics: profitMetrics(filtered, posSales),
  };
}

function topProducts(invoices: InvoiceDTO[]): RankedProduct[] {
  const map = new Map<string, { revenue: number; quantity: number }>();
  for (const inv of invoices) for (const line of inv.lines ?? []) {
    const name = line.productName ?? 'Artigo';
    const acc = map.get(name) ?? { revenue: 0, quantity: 0 };
    acc.revenue += num(line.lineTotal);
    acc.quantity += line.quantity != null ? Math.trunc(Number(line.quantity)) : 1;
    map.set(name, acc);
  }
  const total = [...map.values()].reduce((s, p) => s + p.revenue, 0);
  return [...map.entries()].sort((a, b) => b[1].revenue - a[1].revenue).slice(0, 5)
    .map(([name, p]) => ({ name, revenue: p.revenue, quantity: p.quantity, percent: total > 0 ? Math.round((p.revenue * 1000) / total) / 10 : 0 }));
}

function recentActivities(invoices: InvoiceDTO[], purchases: PurchaseDTO[]): ActivityEntry[] {
  const list: ActivityEntry[] = [];
  invoices.slice(0, 4).forEach((inv, i) => list.push({
    id: `inv_${i}`, kind: 'invoice', title: `Fatura ${inv.invoiceNumber ?? ''}`, date: inv.createdAt ?? '',
    subtitle: `${inv.customerName || inv.clientName || 'Consumidor'}`,
  }));
  purchases.slice(0, 3).forEach((p, i) => list.push({
    id: `pur_${i}`, kind: 'purchase', title: `Compra ${p.purchaseNumber ?? ''}`, date: p.purchaseDate ?? '',
    subtitle: `Fornecedor: ${p.supplierName ?? 'Geral'}`,
  }));
  return list;
}

function profitMetrics(invoices: InvoiceDTO[], posRevenue: number): ProfitMetrics {
  let invoiceRev = 0, invoiceCogs = 0, invoiceCount = 0;
  for (const inv of invoices) {
    if (inv.status === 'CANCELLED' || inv.status === 'DRAFT') continue;
    const total = num(inv.totalAmount);
    invoiceRev += total;
    invoiceCount++;
    if (inv.lines) {
      for (const line of inv.lines) {
        const qty = line.quantity != null ? Number(line.quantity) : 1;
        const unit = num(line.unitPrice);
        invoiceCogs += (unit > 0 ? unit * DEFAULT_COST_RATIO : 0) * qty;
      }
    } else {
      invoiceCogs += total * DEFAULT_COST_RATIO;
    }
  }
  const posCogs = posRevenue * DEFAULT_COST_RATIO;
  const round = (v: number) => Math.round(v * 100) / 100;
  const totalRevenue = round(invoiceRev + posRevenue);
  const totalCogs = round(invoiceCogs + posCogs);
  const grossProfit = round(totalRevenue - totalCogs);
  const tx = invoiceCount + (posRevenue > 0 ? 1 : 0);
  return {
    totalRevenue, totalCogs, grossProfit,
    profitMarginPercent: totalRevenue > 0 ? Math.round((grossProfit * 1000) / totalRevenue) / 10 : 0,
    averageTicket: tx > 0 ? round(totalRevenue / tx) : 0, transactionCount: tx, posRevenue, invoiceRevenue: invoiceRev,
  };
}
