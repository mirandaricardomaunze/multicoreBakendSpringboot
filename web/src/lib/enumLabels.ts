/**
 * Tradução PT-MZ de todos os códigos técnicos que o backend devolve (enums dos contratos, estados gravados como texto,
 * tipos, métodos de pagamento, províncias…). Base: UiStatusLabels.humanStatus + PaymentMethods.labelOf do desktop.
 * Ortografia anterior a 1990 (Activo, Acção, Facturado), como no resto da aplicação.
 *
 * Só são traduzidos os códigos listados aqui: referências de produto, números de documento e siglas
 * (MZN, USD, IVA, IRPS, POS…) nunca passam por este dicionário.
 */
export const ENUM_LABELS: Record<string, string> = {
  // ── Estados de documentos e processos ──
  DRAFT: 'Rascunho', RASCUNHO: 'Rascunho', NEW: 'Novo', NOVO: 'Novo',
  PENDING: 'Pendente', PENDING_APPROVAL: 'Pendente de aprovação', PENDING_DISCOUNT_APPROVAL: 'Aprovação de desconto',
  PENDING_PICKUP: 'Aguarda levantamento', PENDING_RECEIPT: 'Aguarda recepção', PENDING_SYNC: 'Por sincronizar', PENDING_JUSTIFICATION: 'Por justificar',
  SUBMITTED: 'Submetido', EM_REVISAO: 'Em revisão', REVIEW_NEEDED: 'Requer revisão', REVISION_NEEDED: 'Requer revisão',
  APPROVED: 'Aprovado', APROVADO: 'Aprovado', REJECTED: 'Rejeitado', REJEITADO: 'Rejeitado',
  CANCELLED: 'Cancelado', CANCELED: 'Cancelado', VOIDED: 'Anulado', VOID: 'Anulado',
  ISSUED: 'Emitido', SENT: 'Enviado', ACCEPTED: 'Aceite', CONVERTED: 'Convertido',
  OPEN: 'Aberto', ABERTO: 'Aberto', ABERTA: 'Aberta', CLOSED: 'Fechado', FECHADO: 'Fechado', FECHADA: 'Fechada',
  ACTIVE: 'Activo', INACTIVE: 'Inactivo', VIGENTE: 'Vigente', SUSPENDED: 'Suspenso', EXPIRED: 'Expirado', VENCIDO: 'Vencido',
  RENEWED: 'Renovado', TRIAL: 'Período experimental', ARQUIVADO: 'Arquivado', CESSADO: 'Cessado',
  IN_PROGRESS: 'Em curso', COMPLETED: 'Concluído', DONE: 'Concluído', READY: 'Pronto', RESOLVED: 'Resolvido',
  SCHEDULED: 'Agendado', UNSCHEDULED: 'Não agendado', PLANNED: 'Planeado', ON_HOLD: 'Em espera',
  FAILED: 'Falhou', ERRO: 'Erro', SUCCESS: 'Sucesso', OK: 'OK', IGNORED: 'Ignorado', SYNCED: 'Sincronizado',
  TERMINATED: 'Rescindido', JA_EXISTE: 'Já existe', APPLIED: 'Aplicado', SETTLED: 'Liquidado', POSTED: 'Lançado',
  // Encomendas / logística
  ORDERED: 'Encomendado', AWAITING_SEPARATION: 'Aguarda separação', IN_SEPARATION: 'Em separação', SEPARATED: 'Separado',
  GUIDE_PENDING: 'Guia por aprovar', GUIDED: 'Expedido por guia', TRANSFER_PENDING: 'Transferência por aprovar', TRANSFERRED: 'Transferido para a loja',
  BILLED: 'Facturado', INVOICED: 'Facturado', INVOICE_ISSUED: 'Factura emitida', CREDIT_NOTE_ISSUED: 'Nota de crédito emitida',
  IN_TRANSIT: 'Em trânsito', TRANSIT: 'Em trânsito', SHIPPED: 'Expedido', DELIVERED: 'Entregue', ENTREGUE: 'Entregue', NOT_DELIVERED: 'Não entregue',
  POR_ENTREGAR: 'Por entregar', PARTIALLY_DELIVERED: 'Entregue parcialmente',
  RECEIVED: 'Recebido', PARTIALLY_RECEIVED: 'Parcialmente recebido', RECEIVED_WITH_DISCREPANCY: 'Recebido c/ divergência',
  RETURNED: 'Devolvido', REFUNDED: 'Reembolsado', SOLD: 'Vendido', DISCARDED: 'Descartado', WRITTEN_OFF: 'Abatido',
  IN_PRODUCTION: 'Em produção', TO_PRODUCE: 'Por produzir',
  // Pagamentos
  PAID: 'Pago', PAGO: 'Pago', PARTIALLY_PAID: 'Parcialmente pago', PARTIAL: 'Parcial', OVERDUE: 'Em atraso', POR_PAGAR: 'Por pagar',
  CHARGED: 'Cobrado', CHARGED_DIFFERENCE: 'Diferença cobrada', NO_DIFFERENCE: 'Sem diferença', LATE: 'Atrasado', MISSED: 'Falhado',
  DUE_TODAY: 'Vence hoje', DUE_SOON: 'Vence em breve', DUE_IN_7_DAYS: 'Vence em 7 dias', DUE_IN_15_DAYS: 'Vence em 15 dias', DUE_IN_30_DAYS: 'Vence em 30 dias',
  FUTURE: 'Futuro', RECENT_OVERDUE: 'Atraso recente', CRITICAL_OVERDUE: 'Atraso crítico',
  ATE_30: 'Até 30 dias', DE_31_A_60: '31 a 60 dias', DE_61_A_90: '61 a 90 dias', MAIS_DE_90: 'Mais de 90 dias',
  MATCHED: 'Conciliado', UNMATCHED: 'Por conciliar', RECONCILED: 'Reconciliado',
  // Métodos de pagamento (PaymentMethods)
  CASH: 'Numerário', DINHEIRO: 'Numerário', BANK_TRANSFER: 'Transferência bancária', CARD: 'Cartão', MPESA: 'M-Pesa', EMOLA: 'e-Mola',
  CREDIT: 'Crédito', DEBIT: 'Débito', STORE_VOUCHER: 'Vale de loja', BANK: 'Banco',
  // Activos / frota / equipamentos
  OPERATIONAL: 'Operacional', MAINTENANCE: 'Manutenção', INSPECTION: 'Inspecção', OUT_OF_SERVICE: 'Fora de serviço', REPAIR: 'Reparação',
  DEPRECIATING: 'Em amortização', FULLY_DEPRECIATED: 'Totalmente amortizado', DAMAGED: 'Danificado', MISSING: 'Em falta',
  DIESEL: 'Gasóleo', PETROL: 'Gasolina', GAS: 'Gás', ELECTRIC: 'Eléctrico', HYBRID: 'Híbrido', TYRES: 'Pneus',
  // Níveis / severidade / prioridade
  INFO: 'Informação', WARNING: 'Aviso', CAUTION: 'Atenção', CRITICAL: 'Crítico', URGENT: 'Urgente', SUSPICIOUS: 'Suspeito', HEALTHY: 'Saudável',
  LOW: 'Baixo', BAIXO: 'Baixo', MEDIUM: 'Médio', HIGH: 'Alto', ALTO: 'Alto', NORMAL: 'Normal', NONE: 'Nenhum',
  ESGOTADO: 'Esgotado', CRITICO: 'Crítico', EXPIRING_SOON: 'A expirar', FAVORABLE: 'Favorável', UNFAVORABLE: 'Desfavorável', ON_BUDGET: 'Dentro do orçamento',
  ACHIEVED: 'Atingido', UP: 'Subida', DOWN: 'Descida', IN: 'Entrada', OUT: 'Saída', LEFT: 'Esquerda', RIGHT: 'Direita', CENTER: 'Centro',
  // ── Tipos de documento ──
  INVOICE: 'Factura', FATURA: 'Factura', RECEIPT: 'Recibo', RECIBO: 'Recibo', CREDIT_NOTE: 'Nota de crédito', NOTA_CREDITO: 'Nota de crédito',
  DEBIT_NOTE: 'Nota de débito', NOTA_DEBITO: 'Nota de débito', QUOTATION: 'Cotação', COTACAO: 'Cotação', PROPOSAL: 'Proposta', PROPOSTA: 'Proposta',
  ORDER: 'Encomenda', ENCOMENDA: 'Encomenda', CUSTOMER_ORDER: 'Encomenda de cliente', FORMAL_ORDER: 'Encomenda formal',
  DELIVERY_GUIDE: 'Guia de entrega', GUIA_REMESSA: 'Guia de remessa', REMITTANCE_GUIDE: 'Guia de remessa', ENTREGA: 'Entrega',
  POS_RECEIPT: 'Talão POS', POS_Z_REPORT: 'Relatório Z', VENDA_POS: 'Venda POS', PICKING_REQUEST: 'Pedido de separação',
  PAYSLIP: 'Recibo de vencimento', EMPLOYMENT_CONTRACT: 'Contrato de trabalho', TERMINATION_CERTIFICATE: 'Certificado de cessação',
  TERMINATION_SETTLEMENT: 'Acerto de contas final', MEMORANDO: 'Memorando', ACTA: 'Acta', CARTA: 'Carta', ACORDO: 'Acordo', PLANO_ACCAO: 'Plano de acção',
  INVOICE_CANCELLATION: 'Anulação de factura', RECEIPT_CANCELLATION: 'Anulação de recibo', DOC_CANCELLATION: 'Anulação de documento', PAYMENT_VOID: 'Anulação de pagamento',
  CREDIT_OVERRIDE: 'Excepção de crédito', EXCESSIVE_DISCOUNT: 'Desconto excessivo',
  // ── Movimentos de stock e tesouraria ──
  PURCHASE: 'Compra', SALE: 'Venda', RETURN: 'Devolução', SUPPLIER_RETURN: 'Devolução a fornecedor', TRANSFER: 'Transferência', TRANSFERENCIA: 'Transferência',
  ADJUSTMENT: 'Ajuste', INVENTORY_ADJUSTMENT: 'Ajuste de inventário', STOCK_ADJUSTMENT: 'Ajuste de stock', STOCK_TRANSFER: 'Transferência de stock',
  STOCK_TRANSFER_PICKING: 'Separação de transferência', STOCK_SHRINKAGE: 'Quebra de stock', STOCK_WASTE: 'Desperdício', THEFT_OR_SHRINKAGE: 'Furto ou quebra',
  TRANSIT_LOSS: 'Perda em trânsito', COLD_CHAIN_FAILURE: 'Falha da cadeia de frio', INTERNAL_CONSUMPTION: 'Consumo interno', INTERNAL_REPLENISHMENT: 'Reposição interna',
  REPLENISHMENT: 'Reposição', PRODUCTION: 'Produção', PRODUCTION_CONSUMPTION: 'Consumo de produção', PRODUCTION_RUN: 'Ordem de produção',
  CARCASS_BREAKDOWN: 'Desmancha de carcaça', CARCASS_BREAKDOWN_CANCEL: 'Anulação de desmancha', DISASSEMBLY: 'Desmontagem', REPACKING: 'Reembalagem',
  OPENING_STOCK: 'Stock inicial', OPENING_BALANCE: 'Saldo inicial', OPENING_PAYABLES: 'Saldos iniciais a pagar', OPENING_RECEIVABLES: 'Saldos iniciais a receber',
  LANDED_COST: 'Custo de importação', ENTRY: 'Entrada', REVERSAL: 'Estorno', LEVANTAMENTO: 'Levantamento', CONSIGNMENT: 'Consignação',
  SANGRIA: 'Sangria', SUPRIMENTO: 'Suprimento', REFUND: 'Reembolso', CUSTOMER_REFUND: 'Reembolso a cliente', SUPPLIER_REFUND: 'Reembolso de fornecedor',
  SUPPLIER_PAYMENT: 'Pagamento a fornecedor', TREASURY_PAYOUT: 'Saída de tesouraria', TILL_CLOSE: 'Fecho de caixa', PAYROLL: 'Processamento salarial', PAYROLL_DELIVERY: 'Entrega de salários',
  ADVANCE_PAYMENTS: 'Adiantamentos', ASSET_DEPRECIATION: 'Amortização de activos', FLEET_FUEL: 'Combustível da frota', FLEET_MAINTENANCE: 'Manutenção da frota',
  COLLECTION: 'Cobrança', FREIGHT: 'Frete', FRETE: 'Frete', SEGURO: 'Seguro', DESPACHANTE: 'Despachante', DIREITOS_ADUANEIROS: 'Direitos aduaneiros',
  IVA_ADUANEIRO: 'IVA aduaneiro', OUTRO: 'Outro', OUTROS: 'Outros', OTHER: 'Outro', CORRECCAO: 'Correcção', AUMENTO: 'Aumento', PROMOCAO: 'Promoção',
  // ── Impostos e contabilidade ──
  IVA_STANDARD: 'IVA normal', IVA_REDUCED: 'IVA reduzido', IVA_ZERO: 'IVA zero', IVA_EXEMPT: 'IVA isento', EXEMPT: 'Isento',
  WITHHOLDING: 'Retenção na fonte', CORPORATE_INCOME: 'IRPC', EXCISE: 'Consumo específico',
  INSS_PATRONAL: 'INSS patronal', INSS_TRABALHADOR: 'INSS trabalhador',
  DEVEDORA: 'Devedora', CREDORA: 'Credora', CORRENTE: 'Corrente', RESULTADOS: 'Resultados', IMOBILIZADO: 'Imobilizado', EXISTENCIAS: 'Existências',
  TERCEIROS: 'Terceiros', CAPITAL_E_RESERVAS: 'Capital e reservas', CUSTOS_E_PERDAS: 'Custos e perdas', PROVEITOS_E_GANHOS: 'Proveitos e ganhos',
  MEIOS_CIRCULANTES_FINANCEIROS: 'Meios financeiros', HEADER: 'Cabeçalho',
  MONTHLY: 'Mensal', QUARTERLY: 'Trimestral', SEMIANNUAL: 'Semestral', BIANNUAL: 'Semestral', ANNUAL: 'Anual', DAYS: 'Dias', MONTHS: 'Meses',
  // ── RH ──
  JUSTIFIED: 'Justificada', UNJUSTIFIED: 'Injustificada', SICK: 'Baixa médica', MATERNITY: 'Maternidade', UNPAID_LEAVE: 'Licença sem vencimento',
  DESCANSO: 'Descanso', DIURNA: 'Diurna', NOCTURNA: 'Nocturna', MORNING: 'Manhã', AFTERNOON: 'Tarde',
  SEM_TERMO: 'Sem termo', TERMO_CERTO: 'Termo certo', TERMO_INCERTO: 'Termo incerto', TEMPORARIO: 'Temporário', ESTAGIO: 'Estágio',
  FIM_DO_TERMO: 'Fim do termo', JUSTA_CAUSA: 'Justa causa', MUTUO_ACORDO: 'Mútuo acordo', INICIATIVA_EMPREGADOR: 'Iniciativa do empregador',
  INICIATIVA_TRABALHADOR: 'Iniciativa do trabalhador', REVISAO_ANUAL: 'Revisão anual',
  PPE_PROTECTION: 'Protecção individual (EPI)', SAFETY_DEVICE: 'Dispositivo de segurança', CALIBRATION_TOOL: 'Ferramenta de calibração', WORK_TOOL: 'Ferramenta de trabalho',
  // ── Perfis ──
  ADMIN: 'Administrador', MANAGER: 'Gestor', SELLER: 'Vendedor', EMPLOYEE: 'Funcionário', CASHIER: 'Caixa', ACCOUNTANT: 'Contabilista', VIEWER: 'Consulta',
  SUPERADMIN: 'Administrador da plataforma',
  // ── Unidades, preços e promoções ──
  UNIT: 'Unidade', BOX: 'Caixa', PACKAGE: 'Embalagem', KIT: 'Kit', WEIGHT: 'Peso', PESO: 'Peso', VOLUME: 'Volume', LENGTH: 'Comprimento', AREA: 'Área',
  COUNT: 'Contagem', MASS: 'Massa', QUANTIDADE: 'Quantidade', VALOR: 'Valor', HEAP: 'Monte', CONE: 'Cone',
  PERCENT: 'Percentagem', FIXED: 'Valor fixo', PRICE: 'Preço', BUY_X_GET_Y: 'Leve X pague Y', GET: 'Oferta', MARKDOWNS: 'Remarcações',
  PERCENTAGE_OF_MARGIN: '% da margem', PERCENTAGE_OF_REVENUE: '% da facturação',
  DIRECT: 'Directo', MANUAL: 'Manual', PICKUP: 'Levantamento', DELIVERY: 'Entrega', IMPORTADO: 'Importado',
  // ── Empresa, planos e sectores ──
  BASIC: 'Básico', SIMPLIFIED: 'Simplificado', STANDARD: 'Padrão', PRO: 'Profissional', ENTERPRISE: 'Empresarial', COMPACT: 'Compacto',
  SOLE_TRADER: 'Empresário em nome individual', SINGLE_MEMBER_LIMITED: 'Sociedade unipessoal', PRIVATE_LIMITED: 'Sociedade por quotas',
  PUBLIC_LIMITED: 'Sociedade anónima', COOPERATIVE: 'Cooperativa', ASSOCIATION: 'Associação', ASSOCIADO: 'Associado',
  COMPANY: 'Empresa', BUSINESS_UNIT: 'Unidade de negócio', STORE: 'Loja', WAREHOUSE: 'Armazém', DEPOT: 'Depósito', CENTRAL: 'Central', TERMINAL: 'Terminal',
  GENERAL_RETAIL: 'Comércio geral', GROCERY: 'Mercearia', MERCEAR: 'Mercearia', BAKERY: 'Padaria', PADARIA: 'Padaria', BUTCHER: 'Talho',
  BEVERAGES: 'Bebidas', BEBIDAS: 'Bebidas', FRUIT_VEG: 'Frutas e legumes', PERISHABLES: 'Perecíveis', HARDWARE: 'Ferragens',
  BUILDING_MATERIALS: 'Materiais de construção', BLOCK_FACTORY: 'Fábrica de blocos', FASHION: 'Moda', FURNITURE: 'Mobiliário', AGRO: 'Agro',
  WHOLESALE: 'Grossista', ALIMENT: 'Alimentação', HIGIENE: 'Higiene', LIMPEZA: 'Limpeza', SERVICE: 'Serviço', SERVICES: 'Serviços',
  PRODUCT: 'Produto', PRODUCTS: 'Produtos', CATEGORY: 'Categoria', CLIENTS: 'Clientes', SUPPLIERS: 'Fornecedores',
  BUILDINGS: 'Edifícios', MACHINERY: 'Máquinas', VEHICLES: 'Viaturas', IT_EQUIPMENT: 'Equipamento informático',
  // Capacidades do perfil de actividade
  BULK_STOCK: 'Stock a granel', CUSTOMER_PROJECTS: 'Obras de clientes', CUSTOM_ORDERS: 'Encomendas personalizadas', DELIVERIES: 'Entregas',
  MULTI_UNIT_SALES: 'Venda em várias unidades', ORDER_PICKING: 'Separação de encomendas', PRICE_LISTS: 'Tabelas de preços', RETURNABLES: 'Vasilhame',
  TRUCK_SCALE: 'Báscula', VARIANTS: 'Variantes', WEIGHED_SALES: 'Venda ao peso', COMMERCIAL: 'Comercial', POS: 'POS',
  // Integrações / webhooks
  CATALOG_READ: 'Ler catálogo', ORDERS_READ: 'Ler encomendas', ORDERS_WRITE: 'Criar encomendas', ORDER_STATUS_CHANGED: 'Estado de encomenda alterado',
  STOCK_AVAILABILITY_CHANGED: 'Disponibilidade de stock alterada', AUDIT_SECURITY: 'Auditoria de segurança',
  // Origem, crédito, metas e outros (enums do backend sem comentário na primeira recolha)
  DESKTOP: 'Programa da loja', API: 'API externa', LOJA_ONLINE: 'Loja online', EXTERNAL_SERVICE: 'Serviço externo', AUTO: 'Automático', CUSTOM: 'Personalizado',
  BLOCKED_LIMIT_EXCEEDED: 'Bloqueado — limite excedido', BLOCKED_OVERDUE: 'Bloqueado — dívida vencida', NO_CREDIT_ALLOWED: 'Sem crédito autorizado',
  STORE_CREDIT: 'Crédito em loja', FULLY_REDEEMED: 'Totalmente utilizado', PARTIALLY_USED: 'Parcialmente utilizado',
  COUNTER_RECEIPT: 'Recibo de balcão', COUNTER_RECEIPT_REVERSAL: 'Estorno de recibo de balcão', CANCELLATION: 'Anulação', CORRECTION: 'Correcção',
  DISCOUNT: 'Desconto', SURCHARGE: 'Agravamento', WASTE: 'Desperdício', INVENTORY: 'Inventário', MANUFACTURING: 'Produção',
  STAFF_ADVANCE: 'Adiantamento a funcionário', STAFF_COST: 'Custo com pessoal', STAFF_EXPENSE: 'Despesa de funcionário',
  ADIANTAMENTO: 'Adiantamento', EMPRESTIMO: 'Empréstimo', CONTRATO: 'Contrato', RECORRENTE: 'Recorrente',
  ON_TRACK: 'No caminho certo', NO_GOAL: 'Sem meta', OVERLOAD: 'Sobrecarga', GOOD: 'Bom', BAD: 'Mau', NEUTRAL: 'Neutro', STABLE: 'Estável', UNSTABLE: 'Instável',
  ALERT: 'Alerta', WARN: 'Aviso', DANGER: 'Perigo', ERROR: 'Erro', DISCONNECTED: 'Desligado', CURRENT: 'Actual', ALL: 'Todos', TODOS: 'Todos',
  HOJE: 'Hoje', ESTA_SEMANA: 'Esta semana', ESTE_MES: 'Este mês', ESTE_ANO: 'Este ano',
  // Províncias
  MAPUTO_CITY: 'Maputo Cidade', MAPUTO_PROVINCE: 'Maputo Província', GAZA: 'Gaza', INHAMBANE: 'Inhambane', SOFALA: 'Sofala', MANICA: 'Manica',
  TETE: 'Tete', ZAMBEZIA: 'Zambézia', NAMPULA: 'Nampula', NIASSA: 'Niassa', CABO_DELGADO: 'Cabo Delgado',
};

/** Parece um código técnico (MAIÚSCULAS_COM_TRAÇO). */
export const ENUM_CODE = /^[A-Z][A-Z0-9_]*[A-Z0-9]$/;

/** Tradução do código, ou `undefined` se não estiver no dicionário. */
export function enumLabelOrNull(code: unknown): string | undefined {
  return typeof code === 'string' ? ENUM_LABELS[code.trim().toUpperCase()] : undefined;
}

/** Tradução para mostrar: dicionário ou, à falta dele, "Frase legível" em vez de CODIGO_TECNICO. */
export function enumLabel(code: string | null | undefined): string {
  if (!code) return '—';
  return ENUM_LABELS[code.trim().toUpperCase()] ?? (ENUM_CODE.test(code) ? code.charAt(0) + code.slice(1).toLowerCase().replace(/_/g, ' ') : code);
}
