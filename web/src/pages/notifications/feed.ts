/**
 * Agregação dos alertas operacionais — NotificationFeed + Notification*AlertProvider do desktop.
 * Os fornecedores que no desktop "degradam suavemente" (try/catch) ignoram erros; os restantes
 * fazem falhar o carregamento, como no desktop.
 */
import { notificationsApi as api } from '@/api/modules/notifications';
import { fmtDate, fmtDateTime, fmtMoney, fmtNumber, today } from '@/lib/format';

export interface NotificationItem { type: string; title: string; detail: string; when: string; moduleCard: string; priority: number }

const EXPIRY_ALERT_DAYS = 30;
const SUBSCRIPTION_ALERT_DAYS = 7;
const DEFAULT_LOW_STOCK = 5;
const IN_TRANSIT_OVERDUE_HOURS = 48;

const days = (n: number) => { const a = Math.abs(n); return `${a} ${a === 1 ? 'dia' : 'dias'}`; };
const counts = (n: number, s: string, p: string) => `${fmtNumber(n)} ${n === 1 ? s : p}`;
function elapsed(n: number): string {
  const a = Math.abs(n);
  if (a < 31) return days(a);
  const months = Math.round(a / 30.4375);
  if (months < 12) return `${months} ${months === 1 ? 'mês' : 'meses'}`;
  const years = Math.floor(months / 12), rest = months % 12;
  const y = `${years} ${years === 1 ? 'ano' : 'anos'}`;
  return rest === 0 ? y : `${y} e ${rest} ${rest === 1 ? 'mês' : 'meses'}`;
}
const dayDiff = (iso: string) => Math.round((new Date(`${iso.slice(0, 10)}T00:00:00`).getTime() - new Date(`${today()}T00:00:00`).getTime()) / 86400000);
const plusDays = (n: number) => { const d = new Date(`${today()}T00:00:00`); d.setDate(d.getDate() + n); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`; };
const pad2 = (n: number) => String(n).padStart(2, '0');

async function soft(fn: () => Promise<void>) { try { await fn(); } catch { /* degrada suavemente */ } }

function humanDocumentType(type?: string | null) {
  if (!type) return 'Documento';
  return ({ ORDER: 'Encomenda', INVOICE: 'Fatura', DELIVERY_GUIDE: 'Guia de Remessa', EXPENSE: 'Despesa' } as Record<string, string>)[type] ?? type.replace(/_/g, ' ');
}
function fitnessLabel(r?: string | null) {
  return r === 'FIT' ? 'Apto' : r === 'FIT_WITH_RESTRICTIONS' ? 'Apto com restrições' : r === 'UNFIT' ? 'Inapto' : 'Sem resultado';
}

export async function loadNotifications(companyId: number | null, role: string | null | undefined, superAdmin = false): Promise<NotificationItem[]> {
  const items: NotificationItem[] = [];
  const add = (type: string, title: string, detail: string, when: string | null | undefined, moduleCard: string, priority: number) =>
    items.push({ type, title, detail: detail ?? '', when: when ?? '', moduleCard, priority });
  const managerOrAdmin = role === 'ADMIN' || role === 'MANAGER';
  const admin = role === 'ADMIN';
  const sellerOrAbove = managerOrAdmin || role === 'SELLER';
  // Cada fonte só é pedida a quem a pode ler (ApiRolePolicy do backend): sem 403 nem ecrã de erro para os outros perfis.
  const tasks: Array<Promise<void>> = [];

  // Alertas críticos do sistema — o backend só os mostra ao super-administrador (PermissionGuard.requireSuperAdmin).
  if (superAdmin) tasks.push(soft(async () => {
    for (const inc of (await api.incidents()) ?? []) {
      if (!inc.resolved && inc.severity?.toUpperCase() === 'CRITICAL') {
        add('Alerta do Sistema', `Falha Crítica: ${inc.subsystem}`, `${inc.tenantName} — ${inc.message}`, inc.timestamp ? fmtDate(inc.timestamp) : 'Agora', 'config', 3);
      }
    }
  }));

  // Aprovações
  if (managerOrAdmin) tasks.push((async () => {
    for (const a of (await api.pendingApprovals()) ?? []) {
      let detail = humanDocumentType(a.documentType);
      if (a.description?.trim()) detail += ` — ${a.description}`;
      add('Aprovações', 'Pedido de aprovação pendente', detail, a.createdAt ? fmtDate(a.createdAt.slice(0, 10)) : 'Pendente', 'approvals', 2);
    }
  })());

  // Risco de crédito
  if (managerOrAdmin) tasks.push(soft(async () => {
    const s = await api.creditRiskSummary(today());
    if (!s) return;
    const crit = s.criticalRiskCount, blk = s.blockedClientsCount, high = s.highRiskCount, overdue = s.totalOverdue ?? 0;
    if (crit > 0 || blk > 0) {
      add('Risco de Crédito', `Risco crítico: ${counts(crit + blk, 'cliente bloqueado ou em incumprimento', 'clientes bloqueados ou em incumprimento')}`,
        `Total vencido em mora: ${fmtMoney(overdue)}. Acção de cobrança requerida.`, 'Cobrança urgente', 'risco_credito', 3);
    } else if (high > 0 && overdue > 0) {
      add('Risco de Crédito', `Risco elevado: ${counts(high, 'cliente', 'clientes')} com faturas em mora`, `Total vencido em mora: ${fmtMoney(overdue)}.`, 'Acompanhar', 'risco_credito', 2);
    }
  }));

  if (companyId != null) {
    // Quebras por validar
    if (managerOrAdmin) tasks.push(soft(async () => {
      const pending = (await api.stockWaste(companyId, 'PENDING_APPROVAL')) ?? [];
      if (!pending.length) return;
      const loss = pending.reduce((t, w) => t + (w.totalCost ?? 0), 0);
      add('Quebras de Stock', counts(pending.length, 'quebra de stock por validar', 'quebras de stock por validar'),
        `Perda estimada: ${fmtMoney(loss)}. Alçada gerencial requerida.`, 'Aprovação pendente', 'stock_waste', 2);
    }));
    // Stock baixo
    if (sellerOrAbove) tasks.push((async () => {
      for (const s of (await api.stocksByCompany(companyId)) ?? []) {
        const threshold = s.minStock != null && s.minStock > 0 ? s.minStock : DEFAULT_LOW_STOCK;
        if (s.quantity == null || s.quantity >= threshold) continue;
        add('Stock', `Stock baixo: ${s.productName}`, `${s.warehouseName ?? 'Armazém'} — disponível ${fmtNumber(s.quantity)}, mínimo ${fmtNumber(threshold)}`, 'Repor stock', 'stock', 2);
      }
    })());
    // Validades
    if (sellerOrAbove) tasks.push((async () => {
      for (const b of (await api.expiringBatches(companyId, plusDays(EXPIRY_ALERT_DAYS))) ?? []) {
        if (!b.expirationDate) continue;
        const expired = dayDiff(b.expirationDate) < 0;
        add('Validades', `${expired ? 'Lote vencido: ' : 'Lote a vencer: '}${b.productName}`,
          `Lote ${b.batchNumber ?? 'sem número'} · ${b.warehouseName ?? 'Armazém'}`, fmtDate(b.expirationDate), 'stock', expired ? 3 : 2);
      }
    })());
  }

  // Assinatura
  tasks.push((async () => {
    const sub = await api.mySubscription();
    if (!sub || !sub.hasSubscription) return;
    const blocked = sub.status === 'EXPIRED' || sub.status === 'SUSPENDED';
    const d = sub.daysRemaining;
    if (!blocked && (d == null || d < 0 || d > SUBSCRIPTION_ALERT_DAYS)) return;
    const status = sub.statusLabel ?? 'indisponível';
    const title = blocked ? `Assinatura ${status.toLowerCase()}` : d === 0 ? 'A assinatura expira hoje' : `A assinatura expira em ${days(d ?? 0)}`;
    add('Assinatura', title, sub.planLabel ? `Plano ${sub.planLabel}` : 'Consulte a sua assinatura', sub.validUntil ? fmtDate(sub.validUntil) : status, 'config', blocked ? 3 : 2);
  })());

  // RH: contratos
  if (managerOrAdmin) tasks.push((async () => {
    const alerts = await api.contractAlerts();
    if (!alerts) return;
    for (const c of alerts.endingSoon ?? []) {
      const d = c.daysUntilEnd ?? 0;
      add('Contratos', d <= 0 ? `Contrato termina hoje: ${c.employeeName}` : `Contrato termina em ${days(d)}: ${c.employeeName}`,
        `${c.contractNumber} · ${c.contractTypeLabel}`, c.endDate ? fmtDate(c.endDate) : 'Sem termo', 'hr', d <= 7 ? 3 : 2);
    }
    for (const c of alerts.probationEndingSoon ?? []) {
      const d = c.probationEndDate ? dayDiff(c.probationEndDate) : 0;
      add('Contratos', d <= 0 ? `Período experimental termina hoje: ${c.employeeName}` : `Período experimental termina em ${days(d)}: ${c.employeeName}`,
        `${c.contractNumber} · decidir a confirmação`, c.probationEndDate ? fmtDate(c.probationEndDate) : '', 'hr', 3);
    }
  })());

  // RH: retenções
  if (managerOrAdmin) tasks.push((async () => {
    for (const l of (await api.payrollLiabilityAlerts()) ?? []) {
      const period = `${pad2(l.month ?? 0)}/${l.year}`;
      let title: string, priority: number;
      if (l.overdue) { title = `Retenção em atraso: ${l.liabilityTypeLabel} de ${period}`; priority = 3; }
      else if (!l.dueDate) { title = `Retenção sem prazo definido: ${l.liabilityTypeLabel} de ${period}`; priority = 2; }
      else {
        const d = l.daysUntilDue ?? 0;
        title = d <= 0 ? `Retenção a entregar hoje: ${l.liabilityTypeLabel} de ${period}` : `Retenção a entregar em ${days(d)}: ${l.liabilityTypeLabel} de ${period}`;
        priority = 3;
      }
      const amount = fmtMoney(l.amount);
      add('Retenções', title, l.dueDate ? `${amount} a entregar` : `${amount} — configure o prazo legal em RH › Valores Legais`,
        l.dueDate ? fmtDate(l.dueDate) : 'Prazo por configurar', 'hr', priority);
    }
  })());

  // RH: documentos dos colaboradores
  if (managerOrAdmin) tasks.push((async () => {
    for (const doc of (await api.expiringEmployeeDocuments()) ?? []) {
      if (!doc.expiryDate) continue;
      const d = doc.daysUntilExpiry ?? 0;
      const title = doc.expired ? `${doc.documentType} caducado: ${doc.employeeName}`
        : d === 0 ? `${doc.documentType} caduca hoje: ${doc.employeeName}` : `${doc.documentType} caduca em ${days(d)}: ${doc.employeeName}`;
      add('Documentos', title, doc.documentNumber ? `Nº ${doc.documentNumber}` : 'Documento do colaborador', fmtDate(doc.expiryDate), 'hr', doc.expired || d <= 15 ? 3 : 2);
    }
  })());

  // RH: saúde ocupacional
  if (managerOrAdmin) tasks.push((async () => {
    const [exams, missing] = await Promise.all([api.expiringHealthExams(), api.missingHealthExams()]);
    for (const e of exams ?? []) {
      const d = e.daysUntilExpiry;
      const title = d < 0 ? `Exame ocupacional expirado: ${e.employeeName}` : d === 0 ? `Exame ocupacional expira hoje: ${e.employeeName}` : `Renovar exame em ${days(d)}: ${e.employeeName}`;
      add('Saúde Ocupacional', title, `Agendar exame periódico · ${fitnessLabel(e.fitnessResult)}`, fmtDate(e.expiryDate), 'hr', d <= 15 ? 3 : 2);
    }
    for (const m of missing ?? []) {
      add('Saúde Ocupacional', `Sem exame de aptidão: ${m.employeeName}`,
        m.daysSinceHire == null ? 'Admissão por registar · exame de admissão nunca realizado' : `Admitido há ${elapsed(m.daysSinceHire)} sem exame de admissão`,
        m.hireDate ? fmtDate(m.hireDate) : '—', 'hr', 3);
    }
  })());

  if (companyId != null) {
    // Qualidade & HST
    if (managerOrAdmin) tasks.push(soft(async () => {
      for (const a of (await api.expiredWorkerAlerts(companyId)) ?? []) {
        const worker = a.employeeName ?? 'Colaborador';
        const role2 = a.employeeRole?.trim() ? ` (${a.employeeRole})` : '';
        for (const it of a.items ?? []) {
          const d = it.daysOverdueOrRemaining;
          let title: string, priority: number, when: string;
          if (d < 0) { const o = Math.abs(d); title = `EPI / Equipamento Expirado: ${worker}`; priority = 3; when = o === 1 ? 'Expirou há 1 dia' : `Expirou há ${o} dias`; }
          else if (d === 0) { title = `EPI / Equipamento Expira Hoje: ${worker}`; priority = 3; when = 'Expira hoje'; }
          else { title = `EPI / Equipamento a Expirar: ${worker}`; priority = 2; when = `Expira em ${d} dias`; }
          add('Qualidade & HST', title, `${it.equipmentName ?? 'Equipamento'}${role2} · Vencimento: ${it.expiryDate ? fmtDate(it.expiryDate) : '—'}`, when, 'quality', priority);
        }
      }
    }));
    // Metas comerciais
    if (managerOrAdmin) tasks.push(soft(async () => {
      for (const p of (await api.activeGoalsSummary(companyId)) ?? []) {
        const detail = `Progresso: ${p.progressPct}% · Alvo: ${p.targetRevenue != null ? fmtMoney(p.targetRevenue) : '—'}`;
        if (p.alertLevel === 'CRITICAL') add('Meta Comercial', `Meta em Risco Crítico: ${p.goalName}`, detail, '', 'desempenho', 3);
        else if (p.alertLevel === 'LATE') add('Meta Comercial', `Meta Atrasada: ${p.goalName}`, detail, '', 'desempenho', 2);
      }
    }));
    // Stock em trânsito
    if (managerOrAdmin) tasks.push(soft(async () => {
      const now = Date.now();
      for (const t of (await api.inTransit(companyId)) ?? []) {
        const dispatched = t.dispatchedAt ?? t.transferDate;
        if (!dispatched) continue;
        const hours = Math.floor((now - new Date(dispatched).getTime()) / 3_600_000);
        if (hours < IN_TRANSIT_OVERDUE_HOURS) continue;
        const d = Math.floor(hours / 24);
        const timeDesc = d > 1 ? `${d} dias` : `${hours} horas`;
        const driver = t.driverName?.trim() ? t.driverName : t.responsible?.trim() ? t.responsible : 'Transportador';
        add('Stock em Trânsito', `Guia ${t.transferNumber} em trânsito há ${timeDesc}`,
          `${t.originWarehouseName} › ${t.destinationWarehouseName} · Despachada há ${timeDesc} por ${driver} · Recepção pendente no destino`,
          fmtDate(dispatched.slice(0, 10)), 'stock_transfers', d >= 5 ? 3 : 2);
      }
    }));
  }

  // Orçamento
  if (managerOrAdmin) tasks.push(soft(async () => {
    for (const a of (await api.budgetAlerts(new Date().getFullYear())) ?? []) {
      add('Orçamento', a.message ?? '', `Real ${fmtMoney(a.actual)} de ${fmtMoney(a.budgeted)} orçados em custos`, `${pad2(a.month)}/${a.year}`, 'contabilidade', a.thresholdPercent >= 100 ? 3 : 2);
    }
  }));
  // Webhooks desactivados
  if (admin) tasks.push(soft(async () => {
    for (const a of (await api.webhookAlerts()) ?? []) add('Webhook', a.message ?? '', a.url ?? '', a.disabledAt ? fmtDateTime(a.disabledAt) : '', 'config', 3);
  }));
  // Loja online
  if (sellerOrAbove) tasks.push(soft(async () => {
    for (const o of (await api.onlineShopUnbilled()) ?? []) {
      let detail = o.number ?? '';
      if (o.customerName?.trim()) detail += ` — ${o.customerName}`;
      if (o.fulfilmentLabel?.trim()) detail += ` · ${o.fulfilmentLabel}`;
      add('Loja online', 'Encomenda da loja online por facturar', detail, o.createdAt ? fmtDate(o.createdAt.slice(0, 10)) : 'Por facturar', 'comercial', 2);
    }
  }));

  await Promise.all(tasks);
  return items.sort((a, b) => b.priority - a.priority || a.type.localeCompare(b.type, 'pt') || a.title.localeCompare(b.title, 'pt'));
}
