/* eslint-disable */
// GERADO AUTOMATICAMENTE por scripts/gen-contracts.mjs a partir de manager/contracts.
// NÃO EDITAR À MÃO — correr `npm run gen:contracts` depois de mudar os contratos Java.
// Campos de tipo referência em Java podem vir a null: por isso são opcionais e `| null`.

/** mz/multicore/erp/modules/hr/dto/AbsenceDTO.java */
export interface AbsenceDTO {
  id?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  absenceType?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  totalDays: number;
  reason?: string | null;
  hasSupportingDocument: boolean;
}

/** mz/multicore/erp/modules/licensing/dto/AcceptLicenseRequest.java */
export interface AcceptLicenseRequest {
  version?: string | null;
  sha256?: string | null;
  authorizedRepresentative: boolean;
  declaration?: string | null;
}

/** mz/multicore/erp/modules/accounting/model/AccountClass.java */
export type AccountClass = 'MEIOS_CIRCULANTES_FINANCEIROS' | 'TERCEIROS' | 'EXISTENCIAS' | 'IMOBILIZADO' | 'CAPITAL_E_RESERVAS' | 'CUSTOS_E_PERDAS' | 'PROVEITOS_E_GANHOS' | 'RESULTADOS';
export const AccountClassValues = ['MEIOS_CIRCULANTES_FINANCEIROS', 'TERCEIROS', 'EXISTENCIAS', 'IMOBILIZADO', 'CAPITAL_E_RESERVAS', 'CUSTOS_E_PERDAS', 'PROVEITOS_E_GANHOS', 'RESULTADOS'] as const;

/** mz/multicore/erp/modules/accounting/dto/AccountDTO.java */
export interface AccountDTO {
  id?: number | null;
  code?: string | null;
  name?: string | null;
  accountClass?: AccountClass | null;
  classLabel?: string | null;
  nature?: AccountNature | null;
  postable: boolean;
  active: boolean;
  parentCode?: string | null;
}

/** mz/multicore/erp/modules/accounting/dto/CreateJournalEntryRequest.java */
export interface AccountingCreateJournalEntryRequestLine {
  accountCode?: string | null;
  debit?: number | null;
  credit?: number | null;
  description?: string | null;
  costCenterId?: number | null;
}

/** mz/multicore/erp/modules/accounting/dto/AccountingPeriodDTO.java */
export interface AccountingPeriodDTO {
  id?: number | null;
  year: number;
  month: number;
  closed: boolean;
  closedBy?: string | null;
  closedAt?: string | null;
  reopenedBy?: string | null;
  reopenedAt?: string | null;
  reopenReason?: string | null;
}

/** mz/multicore/erp/modules/accounting/dto/SaveBudgetRequest.java */
export interface AccountingSaveBudgetRequestLine {
  accountCode?: string | null;
  costCenterId?: number | null;
  month?: number | null;
  amount?: number | null;
}

/** mz/multicore/erp/modules/accounting/model/AccountNature.java */
export type AccountNature = 'DEVEDORA' | 'CREDORA';
export const AccountNatureValues = ['DEVEDORA', 'CREDORA'] as const;

/** mz/multicore/erp/modules/activity/model/ActivityCapability.java */
export type ActivityCapability = 'MULTI_UNIT_SALES' | 'PRICE_LISTS' | 'WEIGHED_SALES' | 'PERISHABLES' | 'PRODUCTION' | 'CARCASS_BREAKDOWN' | 'MARKDOWNS' | 'CUSTOM_ORDERS' | 'ADVANCE_PAYMENTS' | 'PENDING_PICKUP' | 'DELIVERIES' | 'CUSTOMER_PROJECTS' | 'BULK_STOCK' | 'CONSIGNMENT' | 'RETURNABLES' | 'TRUCK_SCALE' | 'VARIANTS';
export const ActivityCapabilityValues = ['MULTI_UNIT_SALES', 'PRICE_LISTS', 'WEIGHED_SALES', 'PERISHABLES', 'PRODUCTION', 'CARCASS_BREAKDOWN', 'MARKDOWNS', 'CUSTOM_ORDERS', 'ADVANCE_PAYMENTS', 'PENDING_PICKUP', 'DELIVERIES', 'CUSTOMER_PROJECTS', 'BULK_STOCK', 'CONSIGNMENT', 'RETURNABLES', 'TRUCK_SCALE', 'VARIANTS'] as const;

/** mz/multicore/erp/modules/activity/dto/ActivityCatalogDTO.java */
export interface ActivityCatalogDTO {
  profiles?: ActivityOptionDTO[] | null;
  capabilities?: ActivityOptionDTO[] | null;
  modules?: MenuModuleOptionDTO[] | null;
}

/** mz/multicore/erp/modules/activity/dto/ActivityOptionDTO.java */
export interface ActivityOptionDTO {
  code?: string | null;
  label?: string | null;
  description?: string | null;
  capabilities?: string[] | null;
}

/** mz/multicore/erp/modules/activity/model/ActivityProfile.java */
export type ActivityProfile = 'GENERAL_RETAIL' | 'GROCERY' | 'WHOLESALE' | 'BUTCHER' | 'BAKERY' | 'BUILDING_MATERIALS' | 'BLOCK_FACTORY' | 'HARDWARE' | 'FRUIT_VEG' | 'BEVERAGES' | 'GAS' | 'FASHION' | 'AGRO' | 'REPACKING' | 'SERVICES';
export const ActivityProfileValues = ['GENERAL_RETAIL', 'GROCERY', 'WHOLESALE', 'BUTCHER', 'BAKERY', 'BUILDING_MATERIALS', 'BLOCK_FACTORY', 'HARDWARE', 'FRUIT_VEG', 'BEVERAGES', 'GAS', 'FASHION', 'AGRO', 'REPACKING', 'SERVICES'] as const;

/** mz/multicore/erp/modules/support/dto/AddMessageRequest.java */
export interface AddMessageRequest {
  body?: string | null;
}

/** mz/multicore/erp/modules/variants/dto/AddVariantValuesRequest.java */
export interface AddVariantValuesRequest {
  companyId?: number | null;
  values1?: string[] | null;
  values2?: string[] | null;
}

/** mz/multicore/erp/modules/performance/dto/AdjustBonusRequest.java */
export interface AdjustBonusRequest {
  adjustedAmount?: number | null;
  justification?: string | null;
}

/** mz/multicore/erp/modules/platform/dto/OnboardCompanyRequest.java */
export interface Administrator {
  username?: string | null;
  name?: string | null;
  password?: string | null;
}

/** mz/multicore/erp/modules/comercial/model/AgingBucket.java */
export type AgingBucket = 'CORRENTE' | 'ATE_30' | 'DE_31_A_60' | 'DE_61_A_90' | 'MAIS_DE_90';
export const AgingBucketValues = ['CORRENTE', 'ATE_30', 'DE_31_A_60', 'DE_61_A_90', 'MAIS_DE_90'] as const;

/** mz/multicore/erp/modules/comercial/dto/AgingBucketTotalDTO.java */
export interface AgingBucketTotalDTO {
  bucket?: AgingBucket | null;
  label?: string | null;
  amount?: number | null;
  invoiceCount: number;
}

/** mz/multicore/erp/modules/comercial/dto/AgingSummaryDTO.java */
export interface AgingSummaryDTO {
  referenceDate?: string | null;
  buckets?: AgingBucketTotalDTO[] | null;
  clients?: ClientAgingDTO[] | null;
  total?: number | null;
  overdueTotal?: number | null;
}

/** mz/multicore/erp/modules/intelligence/dto/AiAssistantRequest.java */
export interface AiAssistantRequest {
  question?: string | null;
}

/** mz/multicore/erp/modules/intelligence/dto/AiAssistantResponse.java */
export interface AiAssistantResponse {
  answer?: string | null;
  generatedAt?: string | null;
  evidence?: AiEvidenceDTO[] | null;
  externalModelUsed: boolean;
  notice?: string | null;
}

/** mz/multicore/erp/modules/intelligence/dto/AiDocumentReviewRequest.java */
export interface AiDocumentReviewRequest {
  reason?: string | null;
}

/** mz/multicore/erp/modules/intelligence/dto/AiDocumentVersionDTO.java */
export interface AiDocumentVersionDTO {
  id?: number | null;
  versionNumber: number;
  instructions?: string | null;
  generatedContent?: string | null;
  generatedBy?: string | null;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/intelligence/dto/AiEvidenceDTO.java */
export interface AiEvidenceDTO {
  metric?: string | null;
  label?: string | null;
  value?: number | null;
  period?: string | null;
}

/** mz/multicore/erp/modules/intelligence/dto/AiManagedDocumentDTO.java */
export interface AiManagedDocumentDTO {
  id?: number | null;
  documentNumber?: string | null;
  title?: string | null;
  documentType?: string | null;
  status?: string | null;
  currentVersion: number;
  authorUsername?: string | null;
  createdAt?: string | null;
  submittedAt?: string | null;
  reviewedAt?: string | null;
  reviewedBy?: string | null;
  rejectionReason?: string | null;
}

/** mz/multicore/erp/modules/intelligence/dto/AiOperationalDraftRequest.java */
export interface AiOperationalDraftRequest {
  request?: string | null;
}

/** mz/multicore/erp/modules/intelligence/dto/AiOperationalDraftResponse.java */
export interface AiOperationalDraftResponse {
  draftType?: string | null;
  targetModule?: string | null;
  summary?: string | null;
  explicitFields?: string[] | null;
  missingFields?: string[] | null;
  readyForReview: boolean;
  warning?: string | null;
}

/** mz/multicore/erp/modules/intelligence/dto/AiProfessionalDocumentRequest.java */
export interface AiProfessionalDocumentRequest {
  documentType?: string | null;
  title?: string | null;
  instructions?: string | null;
  analysis?: AiAssistantResponse | null;
}

/** mz/multicore/erp/modules/performance/model/AlertLevel.java */
export type AlertLevel = 'NONE' | 'CAUTION' | 'LATE' | 'CRITICAL';
export const AlertLevelValues = ['NONE', 'CAUTION', 'LATE', 'CRITICAL'] as const;

/** mz/multicore/erp/modules/publicapi/dto/ApiKeyDTO.java */
export interface ApiKeyDTO {
  id?: number | null;
  name?: string | null;
  keyPrefix?: string | null;
  permissions?: ApiKeyPermission[] | null;
  createdAt?: string | null;
  createdBy?: string | null;
  lastUsedAt?: string | null;
  revokedAt?: string | null;
  revokedBy?: string | null;
  active: boolean;
}

/** mz/multicore/erp/modules/publicapi/model/ApiKeyPermission.java */
export type ApiKeyPermission = 'CATALOG_READ' | 'ORDERS_READ' | 'ORDERS_WRITE';
export const ApiKeyPermissionValues = ['CATALOG_READ', 'ORDERS_READ', 'ORDERS_WRITE'] as const;

/** mz/multicore/erp/modules/promotions/dto/AppliedPromotionDTO.java */
export interface AppliedPromotionDTO {
  name?: string | null;
  discountPercent?: number | null;
}

/** mz/multicore/erp/modules/advances/dto/ApplyAdvanceRequest.java */
export interface ApplyAdvanceRequest {
  companyId?: number | null;
  invoiceId?: number | null;
}

/** mz/multicore/erp/modules/expiry/dto/ApplyMarkdownsResultDTO.java */
export interface ApplyMarkdownsResultDTO {
  created: number;
  alreadyMarkedDown: number;
  products?: string[] | null;
}

/** mz/multicore/erp/modules/approvals/dto/ApprovalActionDTO.java */
export interface ApprovalActionDTO {
  comments?: string | null;
}

/** mz/multicore/erp/modules/approvals/dto/ApprovalLimitsDTO.java */
export interface ApprovalLimitsDTO {
  autoApproveLimit?: number | null;
  managerLimit?: number | null;
  baseAutoApproveLimit?: number | null;
  baseManagerLimit?: number | null;
  companyDefined: boolean;
  updatedBy?: string | null;
  updatedAt?: string | null;
}

/** mz/multicore/erp/modules/approvals/dto/ApprovalRequestDTO.java */
export interface ApprovalRequestDTO {
  id?: number | null;
  documentType?: string | null;
  documentId?: number | null;
  amount?: number | null;
  submitter?: string | null;
  status?: ApprovalStatus | null;
  requiredRole?: string | null;
  description?: string | null;
  rejectionReason?: string | null;
  createdAt?: string | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/approvals/model/ApprovalStatus.java */
export type ApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export const ApprovalStatusValues = ['PENDING', 'APPROVED', 'REJECTED'] as const;

/** mz/multicore/erp/modules/performance/dto/ApproveBonusRequest.java */
export interface ApproveBonusRequest {
  approvedAmount?: number | null;
  justification?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/ApproveIrpsRefundsRequest.java */
export interface ApproveIrpsRefundsRequest {
  payslipIds?: number[] | null;
}

/** mz/multicore/erp/modules/inventory/dto/ApproveWasteRequest.java */
export interface ApproveWasteRequest {
  approved: boolean;
  notes?: string | null;
}

/** mz/multicore/erp/modules/users/dto/AppUserDTO.java */
export interface AppUserDTO {
  id?: number | null;
  username?: string | null;
  name?: string | null;
  role?: string | null;
  active: boolean;
  hasManagerPin: boolean;
  email?: string | null;
  companyRoleId?: number | null;
}

/** mz/multicore/erp/modules/assets/model/AssetCategory.java */
export type AssetCategory = 'BUILDINGS' | 'VEHICLES' | 'MACHINERY' | 'IT_EQUIPMENT' | 'FURNITURE' | 'OTHER';
export const AssetCategoryValues = ['BUILDINGS', 'VEHICLES', 'MACHINERY', 'IT_EQUIPMENT', 'FURNITURE', 'OTHER'] as const;

/** mz/multicore/erp/modules/assets/dto/AssetDTO.java */
export interface AssetDTO {
  id?: number | null;
  companyId?: number | null;
  assetCode?: string | null;
  name?: string | null;
  category?: AssetCategory | null;
  status?: AssetStatus | null;
  acquisitionDate?: string | null;
  acquisitionCost?: number | null;
  residualValue?: number | null;
  annualDepreciationRate?: number | null;
  accumulatedDepreciation?: number | null;
  netBookValue?: number | null;
  serialNumber?: string | null;
  location?: string | null;
  assignedEmployee?: string | null;
}

/** mz/multicore/erp/modules/dashboard/dto/OperationalPulseDTO.java */
export interface AssetPulse {
  totalAssets: number;
  totalAcquisitionCost?: number | null;
  accumulatedDepreciation?: number | null;
  netBookValue?: number | null;
}

/** mz/multicore/erp/modules/assets/model/AssetStatus.java */
export type AssetStatus = 'ACTIVE' | 'DEPRECIATING' | 'FULLY_DEPRECIATED' | 'MAINTENANCE' | 'WRITTEN_OFF' | 'SOLD';
export const AssetStatusValues = ['ACTIVE', 'DEPRECIATING', 'FULLY_DEPRECIATED', 'MAINTENANCE', 'WRITTEN_OFF', 'SOLD'] as const;

/** mz/multicore/erp/modules/pricing/dto/AssignClientPriceListRequest.java */
export interface AssignClientPriceListRequest {
  companyId?: number | null;
  clientId?: number | null;
  priceListId?: number | null;
}

/** mz/multicore/erp/modules/quality/dto/AssignmentStatus.java */
export type AssignmentStatus = 'ACTIVE' | 'EXPIRING_SOON' | 'EXPIRED' | 'RENEWED' | 'RETURNED' | 'DISCARDED';
export const AssignmentStatusValues = ['ACTIVE', 'EXPIRING_SOON', 'EXPIRED', 'RENEWED', 'RETURNED', 'DISCARDED'] as const;

/** mz/multicore/erp/modules/audit/dto/AuditLogDTO.java */
export interface AuditLogDTO {
  eventTime?: string | null;
  username?: string | null;
  action?: string | null;
  details?: string | null;
  ipAddress?: string | null;
}

/** mz/multicore/erp/modules/authorization/dto/CompanyRoleDTO.java */
export interface AuthorizationCompanyRoleDTO {
  id?: number | null;
  name?: string | null;
  baseRole?: string | null;
  builtIn: boolean;
  permissions?: string[] | null;
}

/** mz/multicore/erp/modules/backup/dto/BackupStatusDTO.java */
export interface BackupStatusDTO {
  autoEnabled: boolean;
  lastTime?: string | null;
  lastSuccess?: boolean | null;
  lastMessage?: string | null;
}

/** mz/multicore/erp/modules/backup/dto/BackupVerificationDTO.java */
export interface BackupVerificationDTO {
  fileName?: string | null;
  companyId?: number | null;
  generatedAt?: string | null;
  totalSections: number;
  itemCounts?: Record<string, number> | null;
}

/** mz/multicore/erp/modules/accounting/dto/BalanceSheetDTO.java */
export interface BalanceSheetDTO {
  asOf?: string | null;
  assets?: FinancialStatementLineDTO[] | null;
  liabilities?: FinancialStatementLineDTO[] | null;
  equity?: FinancialStatementLineDTO[] | null;
  currentResult?: number | null;
  totalAssets?: number | null;
  totalLiabilities?: number | null;
  totalEquityAndLiabilities?: number | null;
  balanced: boolean;
}

/** mz/multicore/erp/modules/platform/dto/OnboardCompanyRequest.java */
export interface BankAccount {
  bankName?: string | null;
  accountNumber?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/BankPaymentFileDTO.java */
export interface BankPaymentFileDTO {
  year: number;
  month: number;
  totalAmount?: number | null;
  paymentCount: number;
  lines?: BankPaymentLineDTO[] | null;
  missingAccount?: string[] | null;
  csv?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/BankPaymentFileDTO.java */
export interface BankPaymentLineDTO {
  employeeNumber?: string | null;
  employeeName?: string | null;
  bankName?: string | null;
  bankAccount?: string | null;
  payslipNumber?: string | null;
  netPay?: number | null;
}

/** mz/multicore/erp/modules/financeira/model/BankReconciliationStatus.java */
export type BankReconciliationStatus = 'OPEN' | 'RECONCILED' | 'CLOSED';
export const BankReconciliationStatusValues = ['OPEN', 'RECONCILED', 'CLOSED'] as const;

/** mz/multicore/erp/modules/financeira/dto/BankReconciliationSummaryDTO.java */
export interface BankReconciliationSummaryDTO {
  treasuryAccountId?: number | null;
  accountName?: string | null;
  bankBalance?: number | null;
  systemBalance?: number | null;
  difference?: number | null;
  totalPendingItems: number;
  openStatementsCount: number;
  lastReconciledDate?: string | null;
}

/** mz/multicore/erp/modules/financeira/dto/BankStatementDTO.java */
export interface BankStatementDTO {
  id?: number | null;
  treasuryAccountId?: number | null;
  accountName?: string | null;
  statementReference?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  openingBalance?: number | null;
  closingBalance?: number | null;
  calculatedBalance?: number | null;
  difference?: number | null;
  status?: BankReconciliationStatus | null;
  totalItems: number;
  matchedItemsCount: number;
  unmatchedItemsCount: number;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/financeira/dto/BankStatementItemDTO.java */
export interface BankStatementItemDTO {
  id?: number | null;
  statementId?: number | null;
  transactionDate?: string | null;
  valueDate?: string | null;
  description?: string | null;
  reference?: string | null;
  amount?: number | null;
  balanceAfter?: number | null;
  status?: BankStatementItemStatus | null;
  matchedTransactionId?: number | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/financeira/dto/BankStatementItemImportDTO.java */
export interface BankStatementItemImportDTO {
  transactionDate?: string | null;
  valueDate?: string | null;
  description?: string | null;
  reference?: string | null;
  amount?: number | null;
  balanceAfter?: number | null;
}

/** mz/multicore/erp/modules/financeira/model/BankStatementItemStatus.java */
export type BankStatementItemStatus = 'UNMATCHED' | 'MATCHED' | 'IGNORED';
export const BankStatementItemStatusValues = ['UNMATCHED', 'MATCHED', 'IGNORED'] as const;

/** mz/multicore/erp/modules/currency/dto/BaseCurrencyDTO.java */
export interface BaseCurrencyDTO {
  currency?: string | null;
  editable: boolean;
}

/** mz/multicore/erp/modules/recurring/dto/BatchBillingResultDTO.java */
export interface BatchBillingResultDTO {
  executionDate?: string | null;
  contractsProcessed: number;
  invoicesGenerated: number;
  totalBilledAmount?: number | null;
  generatedInvoiceNumbers?: string[] | null;
  errors?: string[] | null;
}

/** mz/multicore/erp/modules/recurring/model/BillingFrequency.java */
export type BillingFrequency = 'MONTHLY' | 'QUARTERLY' | 'BIANNUAL' | 'ANNUAL';
export const BillingFrequencyValues = ['MONTHLY', 'QUARTERLY', 'BIANNUAL', 'ANNUAL'] as const;

/** mz/multicore/erp/modules/manufacturing/dto/BillOfMaterialsDTO.java */
export interface BillOfMaterialsDTO {
  id?: number | null;
  companyId?: number | null;
  bomCode?: string | null;
  name?: string | null;
  finishedProductId?: number | null;
  finishedProductSku?: string | null;
  finishedProductName?: string | null;
  baseQuantity?: number | null;
  bomType?: BomType | null;
  active: boolean;
  estimatedLaborCost?: number | null;
  estimatedOverheadCost?: number | null;
  totalEstimatedCost?: number | null;
  items?: BomItemDTO[] | null;
}

/** mz/multicore/erp/modules/manufacturing/dto/BomItemDTO.java */
export interface BomItemDTO {
  id?: number | null;
  rawMaterialProductId?: number | null;
  rawMaterialSku?: string | null;
  rawMaterialName?: string | null;
  requiredQuantity?: number | null;
  unitOfMeasure?: string | null;
  scrapPercentage?: number | null;
  estimatedUnitCost?: number | null;
}

/** mz/multicore/erp/modules/manufacturing/model/BomType.java */
export type BomType = 'STANDARD' | 'DISASSEMBLY' | 'KIT';
export const BomTypeValues = ['STANDARD', 'DISASSEMBLY', 'KIT'] as const;

/** mz/multicore/erp/modules/performance/model/BonusStatus.java */
export type BonusStatus = 'PENDING' | 'APPROVED' | 'PAID' | 'CANCELLED';
export const BonusStatusValues = ['PENDING', 'APPROVED', 'PAID', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/performance/model/BonusType.java */
export type BonusType = 'FIXED' | 'PERCENTAGE_OF_REVENUE' | 'PERCENTAGE_OF_MARGIN';
export const BonusTypeValues = ['FIXED', 'PERCENTAGE_OF_REVENUE', 'PERCENTAGE_OF_MARGIN'] as const;

/** mz/multicore/erp/modules/hr/dto/PayrollTaxConfigDTO.java */
export interface BracketDTO {
  lowerBound?: number | null;
  upperBound?: number | null;
  rate?: number | null;
  fixedDeduction?: number | null;
  dependentDeduction?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/SavePayrollTaxConfigRequest.java */
export interface BracketRequest {
  lowerBound?: number | null;
  upperBound?: number | null;
  rate?: number | null;
  fixedDeduction?: number | null;
  dependentDeduction?: number | null;
}

/** mz/multicore/erp/modules/butchery/dto/BreakdownLineRequest.java */
export interface BreakdownLineRequest {
  productId?: number | null;
  kg?: number | null;
}

/** mz/multicore/erp/modules/butchery/dto/BreakdownTemplateDTO.java */
export interface BreakdownTemplateDTO {
  id?: number | null;
  name?: string | null;
  sourceProductId?: number | null;
  sourceProductName?: string | null;
  lossTolerancePct?: number | null;
  active: boolean;
  expectedYieldTotal?: number | null;
  lines?: BreakdownTemplateLineDTO[] | null;
}

/** mz/multicore/erp/modules/butchery/dto/BreakdownTemplateLineDTO.java */
export interface BreakdownTemplateLineDTO {
  productId?: number | null;
  productName?: string | null;
  productSku?: string | null;
  expectedYieldPct?: number | null;
  unitPrice?: number | null;
}

/** mz/multicore/erp/modules/accounting/dto/BudgetAlertDTO.java */
export interface BudgetAlertDTO {
  id?: number | null;
  costCenterId?: number | null;
  costCenterCode?: string | null;
  costCenterName?: string | null;
  year: number;
  month: number;
  thresholdPercent: number;
  budgeted?: number | null;
  actual?: number | null;
  message?: string | null;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/accounting/dto/BudgetDTO.java */
export interface BudgetDTO {
  id?: number | null;
  year: number;
  lines?: BudgetLineDTO[] | null;
  totalExpenses?: number | null;
  totalRevenues?: number | null;
}

/** mz/multicore/erp/modules/accounting/dto/BudgetLineDTO.java */
export interface BudgetLineDTO {
  accountCode?: string | null;
  accountName?: string | null;
  costCenterId?: number | null;
  costCenterCode?: string | null;
  costCenterName?: string | null;
  month: number;
  amount?: number | null;
}

/** mz/multicore/erp/modules/accounting/model/BudgetVarianceDirection.java */
export type BudgetVarianceDirection = 'FAVORABLE' | 'UNFAVORABLE' | 'ON_BUDGET';
export const BudgetVarianceDirectionValues = ['FAVORABLE', 'UNFAVORABLE', 'ON_BUDGET'] as const;

/** mz/multicore/erp/modules/accounting/dto/BudgetVarianceDTO.java */
export interface BudgetVarianceDTO {
  year: number;
  month: number;
  cumulative: boolean;
  costCenterId?: number | null;
  lines?: BudgetVarianceLineDTO[] | null;
}

/** mz/multicore/erp/modules/accounting/dto/BudgetVarianceLineDTO.java */
export interface BudgetVarianceLineDTO {
  accountCode?: string | null;
  accountName?: string | null;
  accountClass: number;
  costCenterId?: number | null;
  costCenterCode?: string | null;
  costCenterName?: string | null;
  budgeted?: number | null;
  actual?: number | null;
  variance?: number | null;
  variancePercent?: number | null;
  direction?: BudgetVarianceDirection | null;
}

/** mz/multicore/erp/modules/accounting/dto/BudgetVarianceQuery.java */
export interface BudgetVarianceQuery {
  year?: number | null;
  month?: number | null;
  cumulative: boolean;
  costCenterId?: number | null;
}

/** mz/multicore/erp/modules/bulkstock/dto/BulkMeasurementDTO.java */
export interface BulkMeasurementDTO {
  id?: number | null;
  productId?: number | null;
  productName?: string | null;
  baseUnitCode?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  method?: string | null;
  methodLabel?: string | null;
  volumeM3?: number | null;
  measuredQuantity?: number | null;
  pendingPickup?: number | null;
  systemQuantity?: number | null;
  difference?: number | null;
  differencePercent?: number | null;
  tolerancePercent?: number | null;
  withinTolerance: boolean;
  status?: string | null;
  statusLabel?: string | null;
  notes?: string | null;
  measuredBy?: string | null;
  measuredAt?: string | null;
  reviewedBy?: string | null;
  rejectionReason?: string | null;
}

/** mz/multicore/erp/modules/bulkstock/model/BulkMeasurementMethod.java */
export type BulkMeasurementMethod = 'DIRECT' | 'BOX' | 'HEAP' | 'CONE';
export const BulkMeasurementMethodValues = ['DIRECT', 'BOX', 'HEAP', 'CONE'] as const;

/** mz/multicore/erp/modules/bulkstock/dto/BulkMeasurementRequest.java */
export interface BulkMeasurementRequest {
  companyId?: number | null;
  productId?: number | null;
  warehouseId?: number | null;
  method?: string | null;
  quantity?: number | null;
  dimension1?: number | null;
  dimension2?: number | null;
  dimension3?: number | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/bulkstock/model/BulkMeasurementStatus.java */
export type BulkMeasurementStatus = 'NO_DIFFERENCE' | 'APPLIED' | 'PENDING_APPROVAL' | 'REJECTED';
export const BulkMeasurementStatusValues = ['NO_DIFFERENCE', 'APPLIED', 'PENDING_APPROVAL', 'REJECTED'] as const;

/** mz/multicore/erp/modules/bulkstock/dto/BulkStockSettingDTO.java */
export interface BulkStockSettingDTO {
  productId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  baseUnitCode?: string | null;
  tolerancePercent?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/BusinessUnitDTO.java */
export interface BusinessUnitDTO {
  id?: number | null;
  code?: string | null;
  name?: string | null;
  supplierId?: number | null;
  supplierName?: string | null;
  description?: string | null;
  active: boolean;
  productCount: number;
}

/** mz/multicore/erp/modules/butchery/dto/CancelBreakdownRequest.java */
export interface CancelBreakdownRequest {
  companyId?: number | null;
  reason?: string | null;
}

/** mz/multicore/erp/modules/pickup/dto/CancelPickupRequest.java */
export interface CancelPickupRequest {
  companyId?: number | null;
  reason?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CancelReasonRequest.java */
export interface CancelReasonRequest {
  reason?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CancelSiteReturnRequest.java */
export interface CancelSiteReturnRequest {
  reason?: string | null;
}

/** mz/multicore/erp/modules/butchery/dto/CarcassBreakdownDTO.java */
export interface CarcassBreakdownDTO {
  id?: number | null;
  number?: string | null;
  createdAt?: string | null;
  createdBy?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  templateId?: number | null;
  templateName?: string | null;
  sourceProductId?: number | null;
  sourceProductName?: string | null;
  inputKg?: number | null;
  inputCost?: number | null;
  outputKg?: number | null;
  lossKg?: number | null;
  lossPct?: number | null;
  lossTolerancePct?: number | null;
  lossAboveTolerance: boolean;
  status?: CarcassBreakdownStatus | null;
  reference?: string | null;
  notes?: string | null;
  cancellationReason?: string | null;
  lines?: CarcassBreakdownLineDTO[] | null;
  costPerSaleableKg?: number | null;
}

/** mz/multicore/erp/modules/butchery/dto/CarcassBreakdownLineDTO.java */
export interface CarcassBreakdownLineDTO {
  productId?: number | null;
  productName?: string | null;
  kg?: number | null;
  unitSalePrice?: number | null;
  allocatedCost?: number | null;
  costPerKg?: number | null;
  expectedYieldPct?: number | null;
  realYieldPct?: number | null;
}

/** mz/multicore/erp/modules/butchery/model/CarcassBreakdownStatus.java */
export type CarcassBreakdownStatus = 'POSTED' | 'CANCELLED';
export const CarcassBreakdownStatusValues = ['POSTED', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/pos/dto/CashDenominationDTO.java */
export interface CashDenominationDTO {
  denomination?: number | null;
  count: number;
  subtotal?: number | null;
}

/** mz/multicore/erp/modules/financeira/dto/CashFlowAlertDTO.java */
export interface CashFlowAlertDTO {
  status?: string | null;
  alertMessage?: string | null;
  firstDeficitBucket?: string | null;
  maxDeficitAmount?: number | null;
  recommendation?: string | null;
}

/** mz/multicore/erp/modules/financeira/dto/CashFlowBucketDTO.java */
export interface CashFlowBucketDTO {
  bucketCode?: string | null;
  bucketLabel?: string | null;
  inflows?: number | null;
  outflows?: number | null;
  netMovement?: number | null;
  projectedCumulativeBalance?: number | null;
}

/** mz/multicore/erp/modules/financeira/dto/CashFlowForecastDTO.java */
export interface CashFlowForecastDTO {
  generatedDate?: string | null;
  currentCashBalance?: number | null;
  currentBankBalance?: number | null;
  totalAvailableLiquidity?: number | null;
  totalReceivables?: number | null;
  totalPayables?: number | null;
  netProjectedPosition?: number | null;
  buckets?: CashFlowBucketDTO[] | null;
  topReceivables?: CashFlowItemDTO[] | null;
  topPayables?: CashFlowItemDTO[] | null;
  alert?: CashFlowAlertDTO | null;
}

/** mz/multicore/erp/modules/financeira/dto/CashFlowItemDTO.java */
export interface CashFlowItemDTO {
  id?: number | null;
  type?: string | null;
  documentNumber?: string | null;
  entityName?: string | null;
  dueDate?: string | null;
  amount?: number | null;
  bucketCode?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/CashMovementRequest.java */
export interface CashMovementRequest {
  type?: string | null;
  amount?: number | null;
  description?: string | null;
}

/** mz/multicore/erp/modules/reports/dto/CashMovementSummaryDTO.java */
export interface CashMovementSummaryDTO {
  movementType?: string | null;
  amount?: number | null;
}

/** mz/multicore/erp/modules/currency/dto/ChangeBaseCurrencyRequest.java */
export interface ChangeBaseCurrencyRequest {
  currency?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/ChangeEmployeeStatusRequest.java */
export interface ChangeEmployeeStatusRequest {
  status?: string | null;
}

/** mz/multicore/erp/architecture/security/dto/AuthDTOs.java */
export interface ChangePasswordRequest {
  currentPassword?: string | null;
  newPassword?: string | null;
}

/** mz/multicore/erp/modules/crm/dto/ChangeTicketStatusRequest.java */
export interface ChangeTicketStatusRequest {
  status?: string | null;
  note?: string | null;
}

/** mz/multicore/erp/architecture/changes/ChangeVersionDTO.java */
export interface ChangeVersionDTO {
  epoch?: string | null;
  version: number;
}

/** mz/multicore/erp/modules/returnables/dto/ChargeReturnablesRequest.java */
export interface ChargeReturnablesRequest {
  companyId?: number | null;
  clientId?: number | null;
  itemId?: number | null;
  quantity?: number | null;
  notes?: string | null;
  requestKey?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/ClientAgingDTO.java */
export interface ClientAgingDTO {
  clientId?: number | null;
  clientName?: string | null;
  clientTaxId?: string | null;
  corrente?: number | null;
  ate30?: number | null;
  de31a60?: number | null;
  de61a90?: number | null;
  maisDe90?: number | null;
  total?: number | null;
  overdue?: number | null;
  oldestDueDate?: string | null;
  maxDaysOverdue: number;
}

/** mz/multicore/erp/modules/comercial/dto/ClientCreditEligibilityDTO.java */
export interface ClientCreditEligibilityDTO {
  clientId?: number | null;
  clientName?: string | null;
  creditAllowed: boolean;
  problematic: boolean;
  restrictionReason?: string | null;
  defaultPaymentTermsDays: number;
  creditLimit?: number | null;
  totalDebt?: number | null;
  availableCredit?: number | null;
  maxDaysOverdue: number;
}

/** mz/multicore/erp/modules/comercial/dto/ClientCreditRiskDTO.java */
export interface ClientCreditRiskDTO {
  clientId?: number | null;
  clientName?: string | null;
  clientTaxId?: string | null;
  email?: string | null;
  address?: string | null;
  creditLimit?: number | null;
  totalDebt?: number | null;
  availableCredit?: number | null;
  oldestDueDate?: string | null;
  maxDaysOverdue: number;
  corrente?: number | null;
  ate30?: number | null;
  de31a60?: number | null;
  de61a90?: number | null;
  maisDe90?: number | null;
  totalOverdue?: number | null;
  riskLevel?: CreditRiskLevel | null;
  isBlocked: boolean;
  blockReason?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/ClientDTO.java */
export interface ClientDTO {
  id?: number | null;
  name?: string | null;
  taxId?: string | null;
  email?: string | null;
  address?: string | null;
  paymentTermsDays: number;
  creditLimit?: number | null;
  loyaltyPoints?: number | null;
  code?: string | null;
  version?: number | null;
}

/** mz/multicore/erp/modules/pricing/dto/ClientPriceListDTO.java */
export interface ClientPriceListDTO {
  clientId?: number | null;
  clientName?: string | null;
  priceListId?: number | null;
  priceListName?: string | null;
}

/** mz/multicore/erp/architecture/version/ClientVersionUsageDTO.java */
export interface ClientVersionUsageDTO {
  companyId?: number | null;
  companyName?: string | null;
  clientVersion?: string | null;
  lastUsername?: string | null;
  firstSeenAt?: string | null;
  lastSeenAt?: string | null;
}

/** mz/multicore/erp/modules/financeira/dto/CloseBankStatementRequest.java */
export interface CloseBankStatementRequest {
  justification?: string | null;
}

/** mz/multicore/erp/modules/productionplan/dto/ClosePlanRequest.java */
export interface ClosePlanRequest {
  companyId?: number | null;
  leftovers?: LeftoverRequest[] | null;
}

/** mz/multicore/erp/modules/pos/dto/CloseSessionRequest.java */
export interface CloseSessionRequest {
  closingBalanceReal?: number | null;
  depositAccountId?: number | null;
  notes?: string | null;
  cashBreakdownJson?: string | null;
}

/** mz/multicore/erp/modules/comercial/model/CollectionRadarBucket.java */
export type CollectionRadarBucket = 'CRITICAL_OVERDUE' | 'RECENT_OVERDUE' | 'DUE_TODAY' | 'DUE_IN_7_DAYS' | 'DUE_IN_15_DAYS' | 'DUE_IN_30_DAYS' | 'FUTURE';
export const CollectionRadarBucketValues = ['CRITICAL_OVERDUE', 'RECENT_OVERDUE', 'DUE_TODAY', 'DUE_IN_7_DAYS', 'DUE_IN_15_DAYS', 'DUE_IN_30_DAYS', 'FUTURE'] as const;

/** mz/multicore/erp/modules/comercial/dto/CollectionRadarItemDTO.java */
export interface CollectionRadarItemDTO {
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  clientNuit?: string | null;
  clientPhone?: string | null;
  clientEmail?: string | null;
  issueDate?: string | null;
  dueDate?: string | null;
  totalAmount?: number | null;
  paidAmount?: number | null;
  remainingBalance?: number | null;
  daysUntilDue: number;
  bucket?: CollectionRadarBucket | null;
}

/** mz/multicore/erp/modules/comercial/dto/CollectionRadarSummaryDTO.java */
export interface CollectionRadarSummaryDTO {
  companyId?: number | null;
  referenceDate?: string | null;
  criticalOverdueTotal?: number | null;
  criticalOverdueCount: number;
  recentOverdueTotal?: number | null;
  recentOverdueCount: number;
  dueTodayTotal?: number | null;
  dueTodayCount: number;
  dueIn7DaysTotal?: number | null;
  dueIn7DaysCount: number;
  dueIn15DaysTotal?: number | null;
  dueIn15DaysCount: number;
  dueIn30DaysTotal?: number | null;
  dueIn30DaysCount: number;
  totalReceivable?: number | null;
  totalInvoicesCount: number;
}

/** mz/multicore/erp/modules/comercial/dto/CollectionReminderTemplateDTO.java */
export interface CollectionReminderTemplateDTO {
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  clientName?: string | null;
  channel?: string | null;
  recipientContact?: string | null;
  subject?: string | null;
  message?: string | null;
}

/** mz/multicore/erp/architecture/security/dto/AuthDTOs.java */
export interface CompanyAccess {
  id?: number | null;
  name?: string | null;
  role?: string | null;
}

/** mz/multicore/erp/modules/activity/dto/CompanyActivityDTO.java */
export interface CompanyActivityDTO {
  companyId?: number | null;
  configured: boolean;
  profiles?: string[] | null;
  capabilities?: string[] | null;
  hiddenModules?: string[] | null;
}

/** mz/multicore/erp/modules/company/model/CompanyLegalForm.java */
export type CompanyLegalForm = 'SOLE_TRADER' | 'SINGLE_MEMBER_LIMITED' | 'PRIVATE_LIMITED' | 'PUBLIC_LIMITED' | 'COOPERATIVE' | 'ASSOCIATION' | 'OTHER';
export const CompanyLegalFormValues = ['SOLE_TRADER', 'SINGLE_MEMBER_LIMITED', 'PRIVATE_LIMITED', 'PUBLIC_LIMITED', 'COOPERATIVE', 'ASSOCIATION', 'OTHER'] as const;

/** mz/multicore/erp/modules/platform/dto/CompanyProfile.java */
export interface CompanyProfile {
  tradeName?: string | null;
  legalForm?: CompanyLegalForm | null;
  registryNumber?: string | null;
  shareCapital?: number | null;
  activityLicense?: string | null;
  activityCode?: string | null;
  vatRegime?: VatRegime | null;
  taxOffice?: string | null;
  neighborhood?: string | null;
  city?: string | null;
  province?: MozambiqueProvince | null;
  postalCode?: string | null;
  secondaryPhone?: string | null;
  website?: string | null;
  contactName?: string | null;
  contactPhone?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CompleteOrderPickingRequest.java */
export interface CompleteOrderPickingRequest {
  orderId?: number | null;
  terminalName?: string | null;
  notes?: string | null;
  lines?: OrderPickingConfirmationLineRequest[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/ConfirmDeliveryRequest.java */
export interface ConfirmDeliveryRequest {
  receiverName?: string | null;
  receiverDocument?: string | null;
  signature?: string | null;
  photo?: string | null;
}

/** mz/multicore/erp/modules/consignment/dto/ConsignmentDTO.java */
export interface ConsignmentDTO {
  id?: number | null;
  number?: string | null;
  deliveryDate?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  route?: string | null;
  sourceWarehouseId?: number | null;
  sourceWarehouseName?: string | null;
  status?: ConsignmentStatus | null;
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  invoiceTotal?: number | null;
  createdBy?: string | null;
  settledBy?: string | null;
  lines?: ConsignmentLineDTO[] | null;
}

/** mz/multicore/erp/modules/consignment/dto/ConsignmentLineDTO.java */
export interface ConsignmentLineDTO {
  id?: number | null;
  productId?: number | null;
  productName?: string | null;
  delivered?: number | null;
  returned?: number | null;
  damaged?: number | null;
  sold?: number | null;
}

/** mz/multicore/erp/modules/consignment/model/ConsignmentStatus.java */
export type ConsignmentStatus = 'OPEN' | 'SETTLED';
export const ConsignmentStatusValues = ['OPEN', 'SETTLED'] as const;

/** mz/multicore/erp/modules/hr/dto/ContractAlertsDTO.java */
export interface ContractAlertsDTO {
  endingSoon?: EmploymentContractDTO[] | null;
  probationEndingSoon?: EmploymentContractDTO[] | null;
}

/** mz/multicore/erp/modules/recurring/model/ContractStatus.java */
export type ContractStatus = 'ACTIVE' | 'SUSPENDED' | 'EXPIRED' | 'CANCELLED';
export const ContractStatusValues = ['ACTIVE', 'SUSPENDED', 'EXPIRED', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/comercial/dto/ConvertOrderToTransferRequest.java */
export interface ConvertOrderToTransferRequest {
  responsible?: string | null;
  vehicle?: string | null;
  notes?: string | null;
  driverName?: string | null;
  vehiclePlate?: string | null;
}

/** mz/multicore/erp/modules/accounting/dto/CopyBudgetRequest.java */
export interface CopyBudgetRequest {
  year?: number | null;
  adjustmentPercent?: number | null;
}

/** mz/multicore/erp/modules/currency/dto/CorrectExchangeRateRequest.java */
export interface CorrectExchangeRateRequest {
  rate?: number | null;
}

/** mz/multicore/erp/modules/accounting/dto/CostCenterDTO.java */
export interface CostCenterDTO {
  id?: number | null;
  code?: string | null;
  name?: string | null;
  type?: CostCenterType | null;
  warehouseId?: number | null;
  active: boolean;
  defaultCenter: boolean;
}

/** mz/multicore/erp/modules/accounting/dto/CostCenterResultDTO.java */
export interface CostCenterResultDTO {
  from?: string | null;
  to?: string | null;
  centers?: CostCenterResultLineDTO[] | null;
  totalRevenue?: number | null;
  totalExpense?: number | null;
  netResult?: number | null;
}

/** mz/multicore/erp/modules/accounting/dto/CostCenterResultLineDTO.java */
export interface CostCenterResultLineDTO {
  costCenterId?: number | null;
  costCenterCode?: string | null;
  costCenterName?: string | null;
  revenue?: number | null;
  expense?: number | null;
  result?: number | null;
}

/** mz/multicore/erp/modules/accounting/model/CostCenterType.java */
export type CostCenterType = 'WAREHOUSE' | 'MANUAL';
export const CostCenterTypeValues = ['WAREHOUSE', 'MANUAL'] as const;

/** mz/multicore/erp/modules/inventory/dto/SaveCountsRequest.java */
export interface CountEntry {
  productId?: number | null;
  countedQuantity?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/CreateAbsenceRequest.java */
export interface CreateAbsenceRequest {
  employeeId?: number | null;
  absenceType?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  reason?: string | null;
  hasSupportingDocument: boolean;
}

/** mz/multicore/erp/modules/publicapi/dto/CreateApiKeyRequest.java */
export interface CreateApiKeyRequest {
  name?: string | null;
  permissions?: ApiKeyPermission[] | null;
}

/** mz/multicore/erp/modules/assets/dto/CreateAssetRequest.java */
export interface CreateAssetRequest {
  assetCode?: string | null;
  name?: string | null;
  category?: AssetCategory | null;
  acquisitionDate?: string | null;
  acquisitionCost?: number | null;
  residualValue?: number | null;
  annualDepreciationRate?: number | null;
  serialNumber?: string | null;
  location?: string | null;
  assignedEmployee?: string | null;
}

/** mz/multicore/erp/modules/financeira/dto/CreateBankExpenseAndMatchRequest.java */
export interface CreateBankExpenseAndMatchRequest {
  statementItemId?: number | null;
  description?: string | null;
  amount?: number | null;
}

/** mz/multicore/erp/modules/manufacturing/dto/CreateBomRequest.java */
export interface CreateBomItemRequest {
  rawMaterialProductId?: number | null;
  requiredQuantity?: number | null;
  scrapPercentage?: number | null;
}

/** mz/multicore/erp/modules/manufacturing/dto/CreateBomRequest.java */
export interface CreateBomRequest {
  bomCode?: string | null;
  name?: string | null;
  finishedProductId?: number | null;
  baseQuantity?: number | null;
  bomType?: BomType | null;
  estimatedLaborCost?: number | null;
  estimatedOverheadCost?: number | null;
  items?: CreateBomItemRequest[] | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreateBusinessUnitRequest.java */
export interface CreateBusinessUnitRequest {
  code?: string | null;
  name?: string | null;
  supplierId?: number | null;
  description?: string | null;
}

/** mz/multicore/erp/modules/platform/dto/CreateCompanyRequest.java */
export interface CreateCompanyRequest {
  name?: string | null;
  taxId?: string | null;
  email?: string | null;
  address?: string | null;
  phone?: string | null;
  profile?: CompanyProfile | null;
}

/** mz/multicore/erp/modules/authorization/dto/CreateCompanyRoleRequest.java */
export interface CreateCompanyRoleRequest {
  name?: string | null;
  baseRole?: string | null;
  permissions?: string[] | null;
}

/** mz/multicore/erp/modules/hr/dto/CreateContractRequest.java */
export interface CreateContractRequest {
  employeeId?: number | null;
  contractType?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  probationEndDate?: string | null;
  agreedSalary?: number | null;
  weeklyHours: number;
  jobTitle?: string | null;
  workLocation?: string | null;
  termReason?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateCreditNoteLineRequest.java */
export interface CreateCreditNoteLineRequest {
  invoiceLineId?: number | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateCreditNoteRequest.java */
export interface CreateCreditNoteRequest {
  invoiceId?: number | null;
  reason?: string | null;
  warehouseId?: number | null;
  description?: string | null;
  lines?: CreateCreditNoteLineRequest[] | null;
}

/** mz/multicore/erp/modules/publicapi/dto/CreatedApiKeyDTO.java */
export interface CreatedApiKeyDTO {
  key?: ApiKeyDTO | null;
  secret?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateDebitNoteLineRequest.java */
export interface CreateDebitNoteLineRequest {
  description?: string | null;
  amount?: number | null;
  taxRate?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateDebitNoteRequest.java */
export interface CreateDebitNoteRequest {
  invoiceId?: number | null;
  reason?: string | null;
  description?: string | null;
  lines?: CreateDebitNoteLineRequest[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateDeliveryGuideRequest.java */
export interface CreateDeliveryGuideRequest {
  orderId?: number | null;
  responsible?: string | null;
  vehicle?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/webhooks/dto/CreatedWebhookSubscriptionDTO.java */
export interface CreatedWebhookSubscriptionDTO {
  subscription?: WebhookSubscriptionDTO | null;
  secret?: string | null;
}

/** mz/multicore/erp/modules/currency/dto/CreateExchangeRateRequest.java */
export interface CreateExchangeRateRequest {
  currency?: string | null;
  rateDate?: string | null;
  rate?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/CreateExpenseClaimRequest.java */
export interface CreateExpenseClaimRequest {
  employeeId?: number | null;
  amount?: number | null;
  category?: string | null;
  description?: string | null;
  costCenterId?: number | null;
}

/** mz/multicore/erp/modules/fleet/dto/CreateFleetManifestRequest.java */
export interface CreateFleetManifestRequest {
  vehicleId?: number | null;
  driverName?: string | null;
  driverPhone?: string | null;
  routeName?: string | null;
  departureTime?: string | null;
  notes?: string | null;
  deliveryGuideIds?: number[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateFulfillmentOrderRequest.java */
export interface CreateFulfillmentOrderRequest {
  idempotencyKey?: string | null;
  order?: CreateOrderRequest | null;
  terminalName?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateInstallmentPlanRequest.java */
export interface CreateInstallmentPlanRequest {
  invoiceId?: number | null;
  numberOfInstallments: number;
  intervalDays: number;
  firstDueDate?: string | null;
  customAmounts?: number[] | null;
}

/** mz/multicore/erp/modules/inventory/dto/CreateInventoryCountRequest.java */
export interface CreateInventoryCountRequest {
  warehouseId?: number | null;
  note?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/CreateInventorySessionRequest.java */
export interface CreateInventorySessionRequest {
  description?: string | null;
  blindCounting: boolean;
  categoryFilter?: string | null;
  warehouseId?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateInvoiceLineRequest.java */
export interface CreateInvoiceLineRequest {
  productId?: number | null;
  quantity?: number | null;
  taxRate?: number | null;
  discountPercentage?: number | null;
  batchNumber?: string | null;
  serialNumber?: string | null;
  unitPrice?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateInvoiceRequest.java */
export interface CreateInvoiceRequest {
  clientId?: number | null;
  companyId?: number | null;
  warehouseId?: number | null;
  lines?: CreateInvoiceLineRequest[] | null;
  dueDate?: string | null;
  businessUnitId?: number | null;
  customerName?: string | null;
}

/** mz/multicore/erp/modules/accounting/dto/CreateJournalEntryRequest.java */
export interface CreateJournalEntryRequest {
  entryDate?: string | null;
  description?: string | null;
  lines?: AccountingCreateJournalEntryRequestLine[] | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreateLandedCostRequest.java */
export interface CreateLandedCostRequest {
  purchaseIds?: number[] | null;
  allocationMethod?: LandedCostAllocationMethod | null;
  documentDate?: string | null;
  charges?: LandedCostChargeRequest[] | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreateOpeningPayableRequest.java */
export interface CreateOpeningPayableRequest {
  supplierId?: number | null;
  originalNumber?: string | null;
  documentDate?: string | null;
  dueDate?: string | null;
  amount?: number | null;
  description?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateOpeningReceivableRequest.java */
export interface CreateOpeningReceivableRequest {
  clientId?: number | null;
  originalNumber?: string | null;
  documentDate?: string | null;
  dueDate?: string | null;
  amount?: number | null;
  description?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateOrderRequest.java */
export interface CreateOrderRequest {
  clientId?: number | null;
  walkInName?: string | null;
  companyId?: number | null;
  warehouseId?: number | null;
  lines?: CreateInvoiceLineRequest[] | null;
  kind?: OrderKind | null;
  paymentTerms?: string | null;
  deliveryTerms?: string | null;
  deliveryDays?: number | null;
  destinationWarehouseId?: number | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/CreatePayrollDeductionRequest.java */
export interface CreatePayrollDeductionRequest {
  employeeId?: number | null;
  kind?: string | null;
  description?: string | null;
  principalAmount?: number | null;
  installmentAmount?: number | null;
  installments?: number | null;
  startDate?: string | null;
  endDate?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/CreatePayslipRequest.java */
export interface CreatePayslipRequest {
  employeeId?: number | null;
  year?: number | null;
  month?: number | null;
  allowances?: number | null;
  overtime?: number | null;
  irpsDeduction?: number | null;
  inssDeduction?: number | null;
  otherDeductions?: number | null;
  notes?: string | null;
  overtimeOverrideReason?: string | null;
}

/** mz/multicore/erp/modules/platform/dto/CreatePlatformUserRequest.java */
export interface CreatePlatformUserRequest {
  username?: string | null;
  name?: string | null;
  password?: string | null;
  companyId?: number | null;
  companyRole?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateProductCategoryRequest.java */
export interface CreateProductCategoryRequest {
  code?: string | null;
  name?: string | null;
  colorHex?: string | null;
}

/** mz/multicore/erp/modules/manufacturing/dto/CreateProductionOrderRequest.java */
export interface CreateProductionOrderRequest {
  bomId?: number | null;
  plannedQuantity?: number | null;
  sourceWarehouseId?: number | null;
  targetWarehouseId?: number | null;
  plannedEndDate?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateProductRequest.java */
export interface CreateProductRequest {
  sku?: string | null;
  reference?: string | null;
  barcode?: string | null;
  name?: string | null;
  unitPrice?: number | null;
  purchasePrice?: number | null;
  minStock?: number | null;
  unitsPerBox: number;
  packagesPerBox?: number | null;
  unitsPerPackage?: number | null;
  categoryId?: number | null;
  saleType?: string | null;
  stockTracked: boolean;
  taxRateId?: number | null;
  description?: string | null;
  wholesalePrice?: number | null;
  wholesaleMinQty?: number | null;
  netUnitWeightKg?: number | null;
  grossUnitWeightKg?: number | null;
  businessUnitId?: number | null;
  tracksExpiry?: boolean | null;
  shelfLifeDays?: number | null;
}

/** mz/multicore/erp/modules/promotions/dto/CreatePromotionRequest.java */
export interface CreatePromotionRequest {
  companyId?: number | null;
  name?: string | null;
  type?: string | null;
  productId?: number | null;
  categoryId?: number | null;
  percentValue?: number | null;
  buyQuantity?: number | null;
  payQuantity?: number | null;
  startDate?: string | null;
  endDate?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreatePurchaseLineRequest.java */
export interface CreatePurchaseLineRequest {
  productId?: number | null;
  quantity?: number | null;
  unitPrice?: number | null;
  batchNumber?: string | null;
  expirationDate?: string | null;
  serialNumber?: string | null;
  taxRate?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreatePurchaseOrderLineRequest.java */
export interface CreatePurchaseOrderLineRequest {
  productId?: number | null;
  quantity?: number | null;
  unitPrice?: number | null;
  batchNumber?: string | null;
  expirationDate?: string | null;
  serialNumber?: string | null;
  taxRate?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreatePurchaseOrderRequest.java */
export interface CreatePurchaseOrderRequest {
  supplierId?: number | null;
  warehouseId?: number | null;
  companyId?: number | null;
  expectedDate?: string | null;
  notes?: string | null;
  lines?: CreatePurchaseOrderLineRequest[] | null;
  currency?: string | null;
  exchangeRate?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreatePurchaseRequest.java */
export interface CreatePurchaseRequest {
  supplierId?: number | null;
  warehouseId?: number | null;
  companyId?: number | null;
  financeAccountId?: number | null;
  lines?: CreatePurchaseLineRequest[] | null;
  currency?: string | null;
  exchangeRate?: number | null;
  supplierInvoiceNumber?: string | null;
  supplierInvoiceDate?: string | null;
  dueDate?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateQuotationLineRequest.java */
export interface CreateQuotationLineRequest {
  productId?: number | null;
  quantity?: number | null;
  discountPercentage?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateQuotationRequest.java */
export interface CreateQuotationRequest {
  clientId?: number | null;
  walkInName?: string | null;
  companyId?: number | null;
  warehouseId?: number | null;
  validityDays?: number | null;
  paymentTerms?: string | null;
  deliveryTerms?: string | null;
  deliveryDays?: number | null;
  notes?: string | null;
  lines?: CreateQuotationLineRequest[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateReceiptRequest.java */
export interface CreateReceiptRequest {
  invoiceId?: number | null;
  treasuryAccountId?: number | null;
  paymentMethod?: string | null;
  amountPaid?: number | null;
}

/** mz/multicore/erp/modules/recurring/dto/CreateRecurringContractRequest.java */
export interface CreateRecurringContractRequest {
  contractNumber?: string | null;
  customerId?: number | null;
  description?: string | null;
  frequency?: BillingFrequency | null;
  billingDayOfMonth: number;
  fixedAmount?: number | null;
  startDate?: string | null;
  endDate?: string | null;
  autoRenew: boolean;
}

/** mz/multicore/erp/modules/hr/dto/CreateSalaryChangeRequest.java */
export interface CreateSalaryChangeRequest {
  employeeId?: number | null;
  newSalary?: number | null;
  effectiveDate?: string | null;
  reason?: string | null;
  jobTitle?: string | null;
  department?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/performance/dto/CreateSalesGoalRequest.java */
export interface CreateSalesGoalRequest {
  companyId?: number | null;
  name?: string | null;
  period?: GoalPeriod | null;
  periodStart?: string | null;
  periodEnd?: string | null;
  scope?: GoalScope | null;
  scopeRefId?: number | null;
  scopeLabel?: string | null;
  targetRevenue?: number | null;
  targetMargin?: number | null;
  targetMarginPct?: number | null;
  bonusType?: BonusType | null;
  bonusValue?: number | null;
  bonusCap?: number | null;
  autoApplyBonus?: boolean | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateStandaloneDeliveryGuideLineRequest.java */
export interface CreateStandaloneDeliveryGuideLineRequest {
  productId?: number | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreateStandaloneDeliveryGuideRequest.java */
export interface CreateStandaloneDeliveryGuideRequest {
  clientId?: number | null;
  warehouseId?: number | null;
  responsible?: string | null;
  vehicle?: string | null;
  notes?: string | null;
  lines?: CreateStandaloneDeliveryGuideLineRequest[] | null;
}

/** mz/multicore/erp/modules/inventory/dto/CreateStockAdjustmentRequest.java */
export interface CreateStockAdjustmentRequest {
  companyId?: number | null;
  productId?: number | null;
  warehouseId?: number | null;
  countedQuantity?: number | null;
  reason?: string | null;
  idempotencyKey?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/CreateStockTransferLineRequest.java */
export interface CreateStockTransferLineRequest {
  productId?: number | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/inventory/dto/CreateStockTransferRequest.java */
export interface CreateStockTransferRequest {
  companyId?: number | null;
  originWarehouseId?: number | null;
  destinationWarehouseId?: number | null;
  responsible?: string | null;
  vehicle?: string | null;
  notes?: string | null;
  lines?: CreateStockTransferLineRequest[] | null;
  driverName?: string | null;
  vehiclePlate?: string | null;
  requiresReceipt?: boolean | null;
}

/** mz/multicore/erp/modules/inventory/dto/CreateStockWasteRequest.java */
export interface CreateStockWasteRequest {
  companyId?: number | null;
  warehouseId?: number | null;
  productId?: number | null;
  batchId?: number | null;
  quantity?: number | null;
  reason?: WasteReason | null;
  notes?: string | null;
  idempotencyKey?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreateSupplierRequest.java */
export interface CreateSupplierRequest {
  name?: string | null;
  taxId?: string | null;
  email?: string | null;
  address?: string | null;
  phone?: string | null;
  contactPerson?: string | null;
  companyId?: number | null;
  paymentTermDays?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreateSupplierReturnRequest.java */
export interface CreateSupplierReturnRequest {
  reason?: string | null;
  lines?: PurchasesCreateSupplierReturnRequestLine[] | null;
}

/** mz/multicore/erp/modules/fiscal/dto/CreateTaxRateRequest.java */
export interface CreateTaxRateRequest {
  code?: string | null;
  name?: string | null;
  type?: string | null;
  rate?: number | null;
  legalBasis?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/CreateTerminationRequest.java */
export interface CreateTerminationRequest {
  employeeId?: number | null;
  terminationDate?: string | null;
  reason?: string | null;
  noticeServed: boolean;
  compensationAmount?: number | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/CreateTimeEntryRequest.java */
export interface CreateTimeEntryRequest {
  employeeId?: number | null;
  entryDate?: string | null;
  checkIn?: string | null;
  checkOut?: string | null;
  breakMinutes: number;
  source?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/financeira/dto/CreateTreasuryAccountRequest.java */
export interface CreateTreasuryAccountRequest {
  name?: string | null;
  accountType?: TreasuryAccountType | null;
  accountNumber?: string | null;
}

/** mz/multicore/erp/modules/units/dto/CreateUnitOfMeasureRequest.java */
export interface CreateUnitOfMeasureRequest {
  companyId?: number | null;
  code?: string | null;
  name?: string | null;
  symbol?: string | null;
  decimals: number;
}

/** mz/multicore/erp/modules/hr/dto/CreateVacationRequest.java */
export interface CreateVacationRequest {
  employeeId?: number | null;
  startDate?: string | null;
  endDate?: string | null;
  yearReference?: number | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/variants/dto/CreateVariantFamilyRequest.java */
export interface CreateVariantFamilyRequest {
  companyId?: number | null;
  name?: string | null;
  skuPrefix?: string | null;
  templateProductId?: number | null;
  attribute1?: string | null;
  values1?: string[] | null;
  attribute2?: string | null;
  values2?: string[] | null;
}

/** mz/multicore/erp/modules/fleet/dto/CreateVehicleRequest.java */
export interface CreateVehicleRequest {
  licensePlate?: string | null;
  make?: string | null;
  model?: string | null;
  manufacturingYear: number;
  fuelType?: FuelType | null;
  initialOdometerKm?: number | null;
  assignedDriverName?: string | null;
  insuranceExpiryDate?: string | null;
  inspectionExpiryDate?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/CreateWarehouseRequest.java */
export interface CreateWarehouseRequest {
  name?: string | null;
  warehouseNumber?: string | null;
  capacity?: number | null;
  location?: string | null;
  companyId?: number | null;
  type?: WarehouseType | null;
  allowsSales: boolean;
  manager?: string | null;
  phone?: string | null;
}

/** mz/multicore/erp/modules/webhooks/dto/CreateWebhookSubscriptionRequest.java */
export interface CreateWebhookSubscriptionRequest {
  url?: string | null;
  events?: string[] | null;
}

/** mz/multicore/erp/modules/fiscal/dto/CreateWithholdingRequest.java */
export interface CreateWithholdingRequest {
  companyId?: number | null;
  recordDate?: string | null;
  beneficiaryName?: string | null;
  beneficiaryTaxId?: string | null;
  serviceDescription?: string | null;
  baseAmount?: number | null;
  taxRate?: number | null;
  taxCategory?: string | null;
}

/** mz/multicore/erp/modules/crm/dto/CreateWorkSheetRequest.java */
export interface CreateWorkSheetRequest {
  ticketId?: number | null;
  technicianName?: string | null;
  hoursWorked?: number | null;
  description?: string | null;
  partsUsed?: string | null;
  partsCost?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreditExceptionApprovalRequest.java */
export interface CreditExceptionApprovalRequest {
  clientId?: number | null;
  requestedAmount?: number | null;
  reason?: string | null;
  salesperson?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreditNoteDTO.java */
export interface CreditNoteDTO {
  id?: number | null;
  noteNumber?: string | null;
  issueDate?: string | null;
  companyId?: number | null;
  clientId?: number | null;
  clientName?: string | null;
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  reason?: string | null;
  status?: string | null;
  totalBeforeTax?: number | null;
  taxAmount?: number | null;
  totalAmount?: number | null;
  description?: string | null;
  approvedBy?: string | null;
  approvedAt?: string | null;
  rejectionReason?: string | null;
  lines?: CreditNoteLineDTO[] | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/CreditNoteLineDTO.java */
export interface CreditNoteLineDTO {
  id?: number | null;
  productId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  quantity?: number | null;
  unitPrice?: number | null;
  taxRate?: number | null;
  lineTotal?: number | null;
  batchNumber?: string | null;
}

/** mz/multicore/erp/modules/comercial/model/CreditRiskLevel.java */
export type CreditRiskLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export const CreditRiskLevelValues = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'] as const;

/** mz/multicore/erp/modules/comercial/dto/CreditRiskSummaryDTO.java */
export interface CreditRiskSummaryDTO {
  referenceDate?: string | null;
  totalReceivable?: number | null;
  totalOverdue?: number | null;
  totalCreditLimit?: number | null;
  totalDebtorClients: number;
  blockedClientsCount: number;
  criticalRiskCount: number;
  highRiskCount: number;
  mediumRiskCount: number;
  lowRiskCount: number;
}

/** mz/multicore/erp/modules/crm/dto/CreateTicketRequest.java */
export interface CrmCreateTicketRequest {
  clientId?: number | null;
  subject?: string | null;
  description?: string | null;
  priority?: string | null;
  assignedTechnician?: string | null;
}

/** mz/multicore/erp/modules/crm/dto/CrmSettingsDTO.java */
export interface CrmSettingsDTO {
  hourlyRate?: number | null;
  labourSku?: string | null;
  labourProductName?: string | null;
}

/** mz/multicore/erp/modules/crm/dto/SupportTicketDTO.java */
export interface CrmSupportTicketDTO {
  id?: number | null;
  clientId?: number | null;
  clientName?: string | null;
  subject?: string | null;
  description?: string | null;
  status?: string | null;
  statusLabel?: string | null;
  priority?: string | null;
  priorityLabel?: string | null;
  assignedTechnician?: string | null;
  closingNote?: string | null;
  createdAt?: string | null;
  resolvedAt?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/CurrencyBalanceDTO.java */
export interface CurrencyBalanceDTO {
  currency?: string | null;
  outstanding?: number | null;
  baseOutstanding?: number | null;
}

/** mz/multicore/erp/modules/company/model/CurrencyCode.java */
export type CurrencyCode = 'MZN' | 'USD' | 'ZAR' | 'EUR';
export const CurrencyCodeValues = ['MZN', 'USD', 'ZAR', 'EUR'] as const;

/** mz/multicore/erp/modules/advances/dto/CustomerAdvanceDTO.java */
export interface CustomerAdvanceDTO {
  id?: number | null;
  clientId?: number | null;
  clientName?: string | null;
  orderId?: number | null;
  orderNumber?: string | null;
  amount?: number | null;
  status?: CustomerAdvanceStatus | null;
  advanceInvoiceId?: number | null;
  advanceInvoiceNumber?: string | null;
  receiptId?: number | null;
  receiptNumber?: string | null;
  paymentMethod?: string | null;
  appliedInvoiceId?: number | null;
  appliedInvoiceNumber?: string | null;
  creditNoteId?: number | null;
  creditNoteNumber?: string | null;
  offsetReceiptNumber?: string | null;
  notes?: string | null;
  createdBy?: string | null;
  createdAt?: string | null;
  appliedAt?: string | null;
}

/** mz/multicore/erp/modules/advances/model/CustomerAdvanceStatus.java */
export type CustomerAdvanceStatus = 'OPEN' | 'APPLIED' | 'REFUNDED';
export const CustomerAdvanceStatusValues = ['OPEN', 'APPLIED', 'REFUNDED'] as const;

/** mz/multicore/erp/modules/projects/dto/CustomerProjectDTO.java */
export interface CustomerProjectDTO {
  id?: number | null;
  clientId?: number | null;
  clientName?: string | null;
  code?: string | null;
  name?: string | null;
  address?: string | null;
  contact?: string | null;
  active: boolean;
  orderCount: number;
  orderedTotal?: number | null;
  outstanding?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/CustomerStatementDTO.java */
export interface CustomerStatementDTO {
  clientId?: number | null;
  clientName?: string | null;
  clientTaxId?: string | null;
  address?: string | null;
  email?: string | null;
  phone?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  openingBalance?: number | null;
  totalDebits?: number | null;
  totalCredits?: number | null;
  closingBalance?: number | null;
  overdueAmount?: number | null;
  lines?: CustomerStatementLineDTO[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/CustomerStatementLineDTO.java */
export interface CustomerStatementLineDTO {
  date?: string | null;
  documentType?: string | null;
  documentNumber?: string | null;
  description?: string | null;
  reference?: string | null;
  debit?: number | null;
  credit?: number | null;
  runningBalance?: number | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
}

/** mz/multicore/erp/modules/customorders/dto/CustomOrderDTO.java */
export interface CustomOrderDTO {
  orderId?: number | null;
  orderNumber?: string | null;
  orderStatus?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  contactPhone?: string | null;
  deliveryDate?: string | null;
  deliveryTime?: string | null;
  mode?: DeliveryMode | null;
  deliveryAddress?: string | null;
  personalization?: string | null;
  hasImage: boolean;
  stage?: CustomOrderStage | null;
  total?: number | null;
  advancePaid?: number | null;
  sentToPlan: boolean;
  lines?: CustomOrderLineDTO[] | null;
}

/** mz/multicore/erp/modules/customorders/dto/CustomOrderLineDTO.java */
export interface CustomOrderLineDTO {
  productId?: number | null;
  productName?: string | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/customorders/model/CustomOrderStage.java */
export type CustomOrderStage = 'TO_PRODUCE' | 'IN_PRODUCTION' | 'READY' | 'DELIVERED';
export const CustomOrderStageValues = ['TO_PRODUCE', 'IN_PRODUCTION', 'READY', 'DELIVERED'] as const;

/** mz/multicore/erp/modules/customorders/dto/CustomOrderStageRequest.java */
export interface CustomOrderStageRequest {
  companyId?: number | null;
  stage?: CustomOrderStage | null;
}

/** mz/multicore/erp/modules/reports/dto/DailyStoreReportDTO.java */
export interface DailyStoreReportDTO {
  date?: string | null;
  sales?: SalesSummaryDTO | null;
  outstandingCredit?: number | null;
  paymentsByMethod?: PaymentMethodSummaryDTO[] | null;
  cashMovements?: CashMovementSummaryDTO[] | null;
  topProducts?: TopProductDTO[] | null;
  salesByOperator?: OperatorSalesSummaryDTO[] | null;
  grossMarginByProduct?: ProductMarginDTO[] | null;
}

/** mz/multicore/erp/modules/monitoring/dto/DatabaseHealthDTO.java */
export interface DatabaseHealthDTO {
  status?: string | null;
  responseTimeMs: number;
  activeConnections: number;
  idleConnections: number;
  maxConnections: number;
  databaseEngine?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/DebitNoteDTO.java */
export interface DebitNoteDTO {
  id?: number | null;
  noteNumber?: string | null;
  issueDate?: string | null;
  companyId?: number | null;
  clientId?: number | null;
  clientName?: string | null;
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  reason?: string | null;
  status?: string | null;
  totalBeforeTax?: number | null;
  taxAmount?: number | null;
  totalAmount?: number | null;
  description?: string | null;
  approvedBy?: string | null;
  approvedAt?: string | null;
  rejectionReason?: string | null;
  lines?: DebitNoteLineDTO[] | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/DebitNoteLineDTO.java */
export interface DebitNoteLineDTO {
  id?: number | null;
  description?: string | null;
  amount?: number | null;
  taxRate?: number | null;
  lineTotal?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/DebtCollectionNoticeDTO.java */
export interface DebtCollectionNoticeDTO {
  clientId?: number | null;
  clientName?: string | null;
  clientTaxId?: string | null;
  address?: string | null;
  email?: string | null;
  referenceDate?: string | null;
  noticeReference?: string | null;
  totalOverdue?: number | null;
  maxDaysOverdue: number;
  overdueInvoices?: OverdueInvoiceItemDTO[] | null;
  paymentBankAccounts?: string[] | null;
  companyName?: string | null;
  companyTaxId?: string | null;
  companyAddress?: string | null;
  companyPhone?: string | null;
  companyEmail?: string | null;
  customMessage?: string | null;
}

/** mz/multicore/erp/modules/consignment/dto/DeliverConsignmentRequest.java */
export interface DeliverConsignmentRequest {
  companyId?: number | null;
  clientId?: number | null;
  warehouseId?: number | null;
  deliveryDate?: string | null;
  route?: string | null;
  lines?: DeliverLineRequest[] | null;
  requestKey?: string | null;
}

/** mz/multicore/erp/modules/consignment/dto/DeliverLineRequest.java */
export interface DeliverLineRequest {
  productId?: number | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/DeliveryAgendaDTO.java */
export interface DeliveryAgendaDTO {
  day?: string | null;
  vehicleId?: number | null;
  vehicles?: DeliveryAgendaVehicleDTO[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/DeliveryAgendaEntryDTO.java */
export interface DeliveryAgendaEntryDTO {
  guideId?: number | null;
  guideNumber?: string | null;
  clientName?: string | null;
  address?: string | null;
  contact?: string | null;
  deliveryStatus?: string | null;
  deliveryStatusLabel?: string | null;
  notDeliveredReason?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/DeliveryAgendaVehicleDTO.java */
export interface DeliveryAgendaVehicleDTO {
  vehicleId?: number | null;
  vehicleLabel?: string | null;
  morning?: DeliveryAgendaEntryDTO[] | null;
  afternoon?: DeliveryAgendaEntryDTO[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/DeliveryGuideDTO.java */
export interface DeliveryGuideDTO {
  id?: number | null;
  guideNumber?: string | null;
  guideDate?: string | null;
  companyId?: number | null;
  orderId?: number | null;
  orderNumber?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  status?: string | null;
  totalAmount?: number | null;
  responsible?: string | null;
  vehicle?: string | null;
  notes?: string | null;
  approvedBy?: string | null;
  approvedAt?: string | null;
  rejectionReason?: string | null;
  lines?: DeliveryGuideLineDTO[] | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  invoiceNumber?: string | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/DeliveryGuideLineDTO.java */
export interface DeliveryGuideLineDTO {
  id?: number | null;
  productId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  quantity?: number | null;
  unitPrice?: number | null;
  lineTotal?: number | null;
  batchNumber?: string | null;
  unitsPerBox: number;
  netUnitWeightKg?: number | null;
  grossUnitWeightKg?: number | null;
  lineGrossWeightKg?: number | null;
  quantityPercentage?: number | null;
  weightPercentage?: number | null;
}

/** mz/multicore/erp/modules/customorders/model/DeliveryMode.java */
export type DeliveryMode = 'PICKUP' | 'DELIVERY';
export const DeliveryModeValues = ['PICKUP', 'DELIVERY'] as const;

/** mz/multicore/erp/modules/comercial/dto/DeliveryProofDTO.java */
export interface DeliveryProofDTO {
  guideId?: number | null;
  guideNumber?: string | null;
  deliveryStatus?: string | null;
  deliveryStatusLabel?: string | null;
  receiverName?: string | null;
  receiverDocument?: string | null;
  deliveredAt?: string | null;
  deliveredBy?: string | null;
  hasSignature: boolean;
  hasPhoto: boolean;
}

/** mz/multicore/erp/modules/comercial/dto/DeliveryScheduleDTO.java */
export interface DeliveryScheduleDTO {
  guideId?: number | null;
  guideNumber?: string | null;
  deliveryStatus?: string | null;
  deliveryStatusLabel?: string | null;
  scheduledDate?: string | null;
  scheduledPeriod?: string | null;
  scheduledPeriodLabel?: string | null;
  vehicleId?: number | null;
  vehicleLabel?: string | null;
  notDeliveredReason?: string | null;
}

/** mz/multicore/erp/modules/assets/dto/DepreciationScheduleDTO.java */
export interface DepreciationScheduleDTO {
  assetId?: number | null;
  assetCode?: string | null;
  periodYear: number;
  periodMonth: number;
  calculationDate?: string | null;
  openingBookValue?: number | null;
  depreciationAmount?: number | null;
  closingBookValue?: number | null;
  accumulatedDepreciation?: number | null;
}

/** mz/multicore/erp/modules/purchases/model/DiscrepancyType.java */
export type DiscrepancyType = 'DAMAGED' | 'MISSING';
export const DiscrepancyTypeValues = ['DAMAGED', 'MISSING'] as const;

/** mz/multicore/erp/modules/documents/dto/DocumentBankAccountDTO.java */
export interface DocumentBankAccountDTO {
  bankName?: string | null;
  holder?: string | null;
  accountNumber?: string | null;
}

/** mz/multicore/erp/modules/documents/dto/DocumentColumnsDTO.java */
export interface DocumentColumnsDTO {
  barcode: boolean;
  reference: boolean;
  description: boolean;
  expiry: boolean;
  quantity: boolean;
  packages: boolean;
  boxes: boolean;
  boxPercentage: boolean;
  unitPrice: boolean;
  tax: boolean;
  subtotal: boolean;
  footer?: string | null;
}

/** mz/multicore/erp/modules/documents/model/DocumentLogoPosition.java */
export type DocumentLogoPosition = 'LEFT' | 'CENTER' | 'RIGHT';
export const DocumentLogoPositionValues = ['LEFT', 'CENTER', 'RIGHT'] as const;

/** mz/multicore/erp/modules/printing/dto/DocumentPrintStatusDTO.java */
export interface DocumentPrintStatusDTO {
  documentType?: SensitiveDocumentType | null;
  documentId?: number | null;
  printCount: number;
  printedAt?: string | null;
  lastPrintedBy?: string | null;
  lastAuthorizedBy?: string | null;
  lastReason?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/DocumentScopeDTO.java */
export interface DocumentScopeDTO {
  ownOnly: boolean;
}

/** mz/multicore/erp/modules/documents/dto/DocumentTemplateDTO.java */
export interface DocumentTemplateDTO {
  accentColor?: string | null;
  logoPosition?: DocumentLogoPosition | null;
  notes?: string | null;
  bankAccounts?: DocumentBankAccountDTO[] | null;
  showQrCode: boolean;
}

/** mz/multicore/erp/modules/documents/model/DocumentType.java */
export type DocumentType = 'COMMERCIAL' | 'POS_RECEIPT';
export const DocumentTypeValues = ['COMMERCIAL', 'POS_RECEIPT'] as const;

/** mz/multicore/erp/modules/pickup/dto/EligibleInvoiceDTO.java */
export interface EligibleInvoiceDTO {
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  invoiceDate?: string | null;
  clientName?: string | null;
  totalAmount?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/EmailDispatchResultDTO.java */
export interface EmailDispatchResultDTO {
  success: boolean;
  message?: string | null;
  recipientEmail?: string | null;
  messageId?: string | null;
}

/** mz/multicore/erp/modules/pos/scale/EmbeddedMeasure.java */
export type EmbeddedMeasure = 'WEIGHT' | 'PRICE';
export const EmbeddedMeasureValues = ['WEIGHT', 'PRICE'] as const;

/** mz/multicore/erp/modules/hr/dto/EmployeeDocumentDTO.java */
export interface EmployeeDocumentDTO {
  id?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  documentType?: string | null;
  documentNumber?: string | null;
  issueDate?: string | null;
  expiryDate?: string | null;
  daysUntilExpiry?: number | null;
  expired: boolean;
  notes?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/EmployeeDTO.java */
export interface EmployeeDTO {
  id?: number | null;
  employeeNumber?: string | null;
  name?: string | null;
  email?: string | null;
  phone?: string | null;
  photo?: string | null;
  taxId?: string | null;
  inssNumber?: string | null;
  dependentsCount: number;
  department?: string | null;
  baseSalary?: number | null;
  role?: string | null;
  hireDate?: string | null;
  contractEndDate?: string | null;
  status?: string | null;
  username?: string | null;
  bankName?: string | null;
  bankAccount?: string | null;
}

/** mz/multicore/erp/modules/performance/dto/EmployeeRankingDTO.java */
export interface EmployeeRankingDTO {
  rank: number;
  employeeId?: number | null;
  employeeName?: string | null;
  revenue?: number | null;
  grossMargin?: number | null;
  avgTicket?: number | null;
  invoiceCount: number;
  goalProgressPct?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/EmploymentContractDTO.java */
export interface EmploymentContractDTO {
  id?: number | null;
  contractNumber?: string | null;
  employeeId?: number | null;
  employeeName?: string | null;
  contractType?: string | null;
  contractTypeLabel?: string | null;
  status?: string | null;
  statusLabel?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  probationEndDate?: string | null;
  agreedSalary?: number | null;
  weeklyHours: number;
  jobTitle?: string | null;
  workLocation?: string | null;
  termReason?: string | null;
  renewedFromId?: number | null;
  renewedFromNumber?: string | null;
  terminationDate?: string | null;
  terminationReason?: string | null;
  expired: boolean;
  inProbation: boolean;
  daysUntilEnd?: number | null;
}

/** mz/multicore/erp/modules/quality/dto/EquipmentAssignmentRequest.java */
export interface EquipmentAssignmentRequest {
  companyId?: number | null;
  equipmentId?: number | null;
  employeeId?: number | null;
  assignedDate?: string | null;
  quantity: number;
  sizeOrSpec?: string | null;
  serialNumber?: string | null;
  notes?: string | null;
  expiryDate?: string | null;
}

/** mz/multicore/erp/modules/quality/dto/EquipmentCategory.java */
export type EquipmentCategory = 'PPE_PROTECTION' | 'CALIBRATION_TOOL' | 'SAFETY_DEVICE' | 'WORK_TOOL';
export const EquipmentCategoryValues = ['PPE_PROTECTION', 'CALIBRATION_TOOL', 'SAFETY_DEVICE', 'WORK_TOOL'] as const;

/** mz/multicore/erp/modules/quality/dto/EquipmentCreateRequest.java */
export interface EquipmentCreateRequest {
  companyId?: number | null;
  code?: string | null;
  name?: string | null;
  category?: EquipmentCategory | null;
  periodValue: number;
  periodUnit?: PeriodUnit | null;
  warningDaysBefore: number;
  active: boolean;
  description?: string | null;
}

/** mz/multicore/erp/modules/quality/dto/EquipmentDTO.java */
export interface EquipmentDTO {
  id?: number | null;
  companyId?: number | null;
  code?: string | null;
  name?: string | null;
  category?: EquipmentCategory | null;
  categoryLabel?: string | null;
  periodValue: number;
  periodUnit?: PeriodUnit | null;
  periodUnitLabel?: string | null;
  warningDaysBefore: number;
  active: boolean;
  description?: string | null;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/exceptions/dto/ExceptionFindingDTO.java */
export interface ExceptionFindingDTO {
  sector?: string | null;
  code?: string | null;
  severity?: ExceptionSeverity | null;
  title?: string | null;
  detail?: string | null;
  operator?: string | null;
  date?: string | null;
  reference?: string | null;
  amount?: number | null;
}

/** mz/multicore/erp/modules/exceptions/dto/ExceptionReportDTO.java */
export interface ExceptionReportDTO {
  from?: string | null;
  to?: string | null;
  generatedAt?: string | null;
  high: number;
  medium: number;
  low: number;
  findings?: ExceptionFindingDTO[] | null;
}

/** mz/multicore/erp/modules/exceptions/model/ExceptionSeverity.java */
export type ExceptionSeverity = 'HIGH' | 'MEDIUM' | 'LOW';
export const ExceptionSeverityValues = ['HIGH', 'MEDIUM', 'LOW'] as const;

/** mz/multicore/erp/modules/currency/dto/ExchangeRateDTO.java */
export interface ExchangeRateDTO {
  id?: number | null;
  currency?: string | null;
  rateDate?: string | null;
  rate?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/ExpenseClaimDTO.java */
export interface ExpenseClaimDTO {
  id?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  amount?: number | null;
  category?: string | null;
  description?: string | null;
  status?: ExpenseStatus | null;
  rejectionReason?: string | null;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/hr/model/ExpenseStatus.java */
export type ExpenseStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED';
export const ExpenseStatusValues = ['PENDING_APPROVAL', 'APPROVED', 'REJECTED'] as const;

/** mz/multicore/erp/modules/quality/dto/ExpiredWorkerAlertDTO.java */
export interface ExpiredEquipmentItemDTO {
  assignmentId?: number | null;
  equipmentId?: number | null;
  equipmentCode?: string | null;
  equipmentName?: string | null;
  assignedDate?: string | null;
  expiryDate?: string | null;
  daysOverdueOrRemaining: number;
  status?: AssignmentStatus | null;
  statusLabel?: string | null;
}

/** mz/multicore/erp/modules/quality/dto/ExpiredWorkerAlertDTO.java */
export interface ExpiredWorkerAlertDTO {
  employeeId?: number | null;
  employeeName?: string | null;
  employeeDepartment?: string | null;
  employeeRole?: string | null;
  totalExpiredItems: number;
  totalExpiringSoonItems: number;
  items?: ExpiredEquipmentItemDTO[] | null;
}

/** mz/multicore/erp/modules/inventory/dto/ExpiringBatchAlertDTO.java */
export interface ExpiringBatchAlertDTO {
  batchId?: number | null;
  batchNumber?: string | null;
  productId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  categoryName?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  quantity?: number | null;
  unitCost?: number | null;
  potentialLossValue?: number | null;
  expirationDate?: string | null;
  daysUntilExpiration: number;
  alertLevel?: string | null;
}

/** mz/multicore/erp/modules/expiry/dto/ExpiryBoardDTO.java */
export interface ExpiryBoardDTO {
  lots?: ExpiryLotDTO[] | null;
  expiredCostValue?: number | null;
  atRiskCostValue?: number | null;
  markedDownLots: number;
  expiryLossesThisMonth?: number | null;
}

/** mz/multicore/erp/modules/expiry/dto/ExpiryLotDTO.java */
export interface ExpiryLotDTO {
  batchId?: number | null;
  productId?: number | null;
  productName?: string | null;
  sku?: string | null;
  categoryName?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  batchNumber?: string | null;
  expirationDate?: string | null;
  daysLeft: number;
  quantity?: number | null;
  unitCost?: number | null;
  costValue?: number | null;
  unitPrice?: number | null;
  saleValue?: number | null;
  stage?: string | null;
  markdownPct?: number | null;
  suggestedPct?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/ExtendQuotationValidityRequest.java */
export interface ExtendQuotationValidityRequest {
  validUntil?: string | null;
}

/** mz/multicore/erp/modules/accounting/dto/FinancialStatementLineDTO.java */
export interface FinancialStatementLineDTO {
  accountCode?: string | null;
  accountName?: string | null;
  amount?: number | null;
}

/** mz/multicore/erp/modules/weighbridge/dto/FirstWeighingRequest.java */
export interface FirstWeighingRequest {
  companyId?: number | null;
  plate?: string | null;
  driver?: string | null;
  direction?: WeighingDirection | null;
  counterparty?: string | null;
  productId?: number | null;
  reference?: string | null;
  weightKg?: number | null;
  fromScale: boolean;
  notes?: string | null;
  requestKey?: string | null;
}

/** mz/multicore/erp/modules/fiscal/dto/FiscalSalesExportDTO.java */
export interface FiscalSalesExportDTO {
  xml?: string | null;
  numberOfInvoices: number;
  totalNet?: number | null;
  totalTax?: number | null;
  totalGross?: number | null;
  numberOfCreditNotes: number;
  numberOfDebitNotes: number;
  numberOfReceipts: number;
}

/** mz/multicore/erp/modules/fleet/dto/FleetManifestDTO.java */
export interface FleetManifestDTO {
  id?: number | null;
  manifestNumber?: string | null;
  companyId?: number | null;
  manifestDate?: string | null;
  status?: string | null;
  vehicleId?: number | null;
  vehiclePlate?: string | null;
  vehicleModel?: string | null;
  driverName?: string | null;
  driverPhone?: string | null;
  routeName?: string | null;
  departureTime?: string | null;
  notes?: string | null;
  totalStops: number;
  totalBoxes?: number | null;
  totalPackages?: number | null;
  totalAmount?: number | null;
  totalAmountToCollect?: number | null;
  stops?: FleetManifestStopDTO[] | null;
}

/** mz/multicore/erp/modules/fleet/dto/FleetManifestStopDTO.java */
export interface FleetManifestStopDTO {
  sequence: number;
  documentType?: string | null;
  documentId?: number | null;
  documentNumber?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  deliveryAddress?: string | null;
  contactPhone?: string | null;
  boxCount?: number | null;
  packageCount?: number | null;
  totalAmount?: number | null;
  amountToCollect?: number | null;
  paymentTerms?: string | null;
}

/** mz/multicore/erp/modules/dashboard/dto/OperationalPulseDTO.java */
export interface FleetPulse {
  activeVehicles: number;
  totalVehicles: number;
  monthlyFuelLiters?: number | null;
  monthlyFuelCost?: number | null;
  avgEfficiencyKmPerLiter?: number | null;
  maintenanceAlerts: number;
}

/** mz/multicore/erp/modules/audit/dto/ForensicAnomalyDTO.java */
export interface ForensicAnomalyDTO {
  id?: number | null;
  timestamp?: string | null;
  operator?: string | null;
  category?: ForensicCategory | null;
  categoryLabel?: string | null;
  severity?: ForensicSeverity | null;
  documentOrReference?: string | null;
  financialImpact?: number | null;
  details?: string | null;
  justification?: string | null;
  recommendation?: string | null;
}

/** mz/multicore/erp/modules/audit/dto/ForensicAuditSummaryDTO.java */
export interface ForensicAuditSummaryDTO {
  totalAnomalies: number;
  criticalCount: number;
  suspiciousCount: number;
  infoCount: number;
  totalFinancialRisk?: number | null;
  complianceScore?: string | null;
  anomalies?: ForensicAnomalyDTO[] | null;
}

/** mz/multicore/erp/modules/audit/dto/ForensicCategory.java */
export type ForensicCategory = 'DOC_CANCELLATION' | 'EXCESSIVE_DISCOUNT' | 'STOCK_SHRINKAGE' | 'CREDIT_OVERRIDE' | 'PAYMENT_VOID' | 'AUDIT_SECURITY';
export const ForensicCategoryValues = ['DOC_CANCELLATION', 'EXCESSIVE_DISCOUNT', 'STOCK_SHRINKAGE', 'CREDIT_OVERRIDE', 'PAYMENT_VOID', 'AUDIT_SECURITY'] as const;

/** mz/multicore/erp/modules/audit/dto/ForensicSeverity.java */
export type ForensicSeverity = 'CRITICAL' | 'SUSPICIOUS' | 'INFO';
export const ForensicSeverityValues = ['CRITICAL', 'SUSPICIOUS', 'INFO'] as const;

/** mz/multicore/erp/modules/fleet/dto/FuelLogDTO.java */
export interface FuelLogDTO {
  id?: number | null;
  vehicleId?: number | null;
  vehicleLicensePlate?: string | null;
  logTimestamp?: string | null;
  odometerKm?: number | null;
  litersFilled?: number | null;
  pricePerLiter?: number | null;
  totalCost?: number | null;
  gasStationName?: string | null;
  driverName?: string | null;
  distanceTraveledSinceLastFillKm?: number | null;
  consumptionRateKmPerLiter?: number | null;
}

/** mz/multicore/erp/modules/fleet/model/FuelType.java */
export type FuelType = 'DIESEL' | 'PETROL' | 'HYBRID' | 'ELECTRIC';
export const FuelTypeValues = ['DIESEL', 'PETROL', 'HYBRID', 'ELECTRIC'] as const;

/** mz/multicore/erp/modules/performance/model/GoalPeriod.java */
export type GoalPeriod = 'MONTHLY' | 'QUARTERLY' | 'SEMIANNUAL' | 'ANNUAL';
export const GoalPeriodValues = ['MONTHLY', 'QUARTERLY', 'SEMIANNUAL', 'ANNUAL'] as const;

/** mz/multicore/erp/modules/performance/model/GoalScope.java */
export type GoalScope = 'COMPANY' | 'BUSINESS_UNIT' | 'WAREHOUSE' | 'CATEGORY' | 'PRODUCT' | 'EMPLOYEE';
export const GoalScopeValues = ['COMPANY', 'BUSINESS_UNIT', 'WAREHOUSE', 'CATEGORY', 'PRODUCT', 'EMPLOYEE'] as const;

/** mz/multicore/erp/modules/performance/model/GoalStatus.java */
export type GoalStatus = 'ACTIVE' | 'ACHIEVED' | 'MISSED' | 'CANCELLED';
export const GoalStatusValues = ['ACTIVE', 'ACHIEVED', 'MISSED', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/purchases/dto/GoodsReceiptDiscrepancyDTO.java */
export interface GoodsReceiptDiscrepancyDTO {
  id?: number | null;
  orderNumber?: string | null;
  supplierName?: string | null;
  productName?: string | null;
  type?: DiscrepancyType | null;
  typeLabel?: string | null;
  quantity?: number | null;
  unitPrice?: number | null;
  amount?: number | null;
  notes?: string | null;
  occurredOn?: string | null;
  resolved: boolean;
  resolutionNotes?: string | null;
}

/** mz/multicore/erp/modules/platform/dto/GrantAccessRequest.java */
export interface GrantAccessRequest {
  companyId?: number | null;
  role?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/HealthProviderDTO.java */
export interface HealthProviderDTO {
  id?: number | null;
  name?: string | null;
  taxId?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/HrPolicyConfigDTO.java */
export interface HrPolicyConfigDTO {
  id?: number | null;
  name?: string | null;
  effectiveFrom?: string | null;
  effectiveTo?: string | null;
  vacationDaysYear1?: number | null;
  vacationDaysYear2?: number | null;
  vacationDaysYear3Plus?: number | null;
  irpsDeliveryDay?: number | null;
  inssDeliveryDay?: number | null;
  noticeDaysEmployee?: number | null;
  noticeDaysEmployer?: number | null;
  legalBasis?: string | null;
  active: boolean;
}

/** mz/multicore/erp/modules/financeira/dto/ImportBankStatementRequest.java */
export interface ImportBankStatementRequest {
  treasuryAccountId?: number | null;
  statementReference?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  openingBalance?: number | null;
  closingBalance?: number | null;
  items?: BankStatementItemImportDTO[] | null;
}

/** mz/multicore/erp/modules/dataimport/dto/ImportCommitResultDTO.java */
export interface ImportCommitResultDTO {
  created: number;
  associated: number;
  alreadyExisting: number;
}

/** mz/multicore/erp/modules/dataimport/dto/ImportPreviewDTO.java */
export interface ImportPreviewDTO {
  rows?: ImportRowDTO[] | null;
  extraColumns?: string[] | null;
  categoriesToCreate?: string[] | null;
}

/** mz/multicore/erp/modules/dataimport/dto/ImportRowDTO.java */
export interface ImportRowDTO {
  lineNumber: number;
  status?: ImportRowStatus | null;
  column?: string | null;
  message?: string | null;
}

/** mz/multicore/erp/modules/dataimport/dto/ImportRowStatus.java */
export type ImportRowStatus = 'NOVO' | 'JA_EXISTE' | 'ASSOCIADO' | 'ERRO';
export const ImportRowStatusValues = ['NOVO', 'JA_EXISTE', 'ASSOCIADO', 'ERRO'] as const;

/** mz/multicore/erp/modules/dataimport/dto/ImportTemplateDTO.java */
export interface ImportTemplateDTO {
  fileName?: string | null;
  content?: string | null;
}

/** mz/multicore/erp/modules/accounting/dto/IncomeStatementDTO.java */
export interface IncomeStatementDTO {
  from?: string | null;
  to?: string | null;
  revenues?: FinancialStatementLineDTO[] | null;
  expenses?: FinancialStatementLineDTO[] | null;
  totalRevenue?: number | null;
  totalExpense?: number | null;
  netResult?: number | null;
}

/** mz/multicore/erp/modules/pos/dto/InitiateMobilePaymentRequest.java */
export interface InitiateMobilePaymentRequest {
  provider?: MobilePaymentProvider | null;
  phoneNumber?: string | null;
  amount?: number | null;
  reference?: string | null;
  companyId?: number | null;
  operator?: string | null;
}

/** mz/multicore/erp/architecture/quantity/LogisticsLoadCalculator.java */
export interface Input {
  quantity?: number | null;
  grossUnitWeightKg?: number | null;
}

/** mz/multicore/erp/modules/accounting/dto/InventoryAdjustmentDTO.java */
export interface InventoryAdjustmentDTO {
  goodsStockValue?: number | null;
  goodsBookValue?: number | null;
  finishedStockValue?: number | null;
  finishedBookValue?: number | null;
  posted: boolean;
}

/** mz/multicore/erp/modules/inventory/dto/InventoryClosePreviewDTO.java */
export interface InventoryClosePreviewDTO {
  sessionId?: number | null;
  inventoryNumber?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  countedLines: number;
  adjustLines: number;
  uncountedLines: number;
  surplusValue?: number | null;
  deficitValue?: number | null;
  netValue?: number | null;
  lines?: InventoryClosePreviewLineDTO[] | null;
}

/** mz/multicore/erp/modules/inventory/dto/InventoryClosePreviewLineDTO.java */
export interface InventoryClosePreviewLineDTO {
  productId?: number | null;
  productCode?: string | null;
  productName?: string | null;
  expectedQuantity?: number | null;
  countedQuantity?: number | null;
  difference?: number | null;
  financialImpact?: number | null;
}

/** mz/multicore/erp/modules/inventory/dto/InventoryCountDTO.java */
export interface InventoryCountDTO {
  id?: number | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  status?: string | null;
  note?: string | null;
  createdBy?: string | null;
  createdAt?: string | null;
  appliedAt?: string | null;
  totalItems: number;
  countedItems: number;
  lines?: InventoryCountLineDTO[] | null;
}

/** mz/multicore/erp/modules/inventory/dto/InventoryCountLineDTO.java */
export interface InventoryCountLineDTO {
  lineId?: number | null;
  productId?: number | null;
  sku?: string | null;
  name?: string | null;
  countedQuantity?: number | null;
  systemQuantity?: number | null;
}

/** mz/multicore/erp/modules/inventory/dto/InventoryItemDTO.java */
export interface InventoryItemDTO {
  id?: number | null;
  productId?: number | null;
  productCode?: string | null;
  productName?: string | null;
  barcode?: string | null;
  expectedQuantity?: number | null;
  countedQuantity?: number | null;
  difference?: number | null;
  unitCost?: number | null;
  financialImpact?: number | null;
  notes?: string | null;
  counted: boolean;
}

/** mz/multicore/erp/modules/inventory/dto/ReceiveStockTransferRequest.java */
export interface InventoryReceiveStockTransferRequestReceiveLine {
  lineId?: number | null;
  receivedQuantity?: number | null;
  discrepancyReason?: string | null;
  lostInTransit?: boolean | null;
}

/** mz/multicore/erp/modules/inventory/dto/InventorySessionDTO.java */
export interface InventorySessionDTO {
  id?: number | null;
  inventoryNumber?: string | null;
  description?: string | null;
  status?: InventoryStatus | null;
  blindCounting: boolean;
  startDate?: string | null;
  endDate?: string | null;
  companyId?: number | null;
  totalItems: number;
  itemsCounted: number;
  totalSurplusValue?: number | null;
  totalDeficitValue?: number | null;
  netFinancialImpact?: number | null;
  items?: InventoryItemDTO[] | null;
  notes?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/InventoryStatus.java */
export type InventoryStatus = 'DRAFT' | 'IN_PROGRESS' | 'CLOSED' | 'CANCELLED';
export const InventoryStatusValues = ['DRAFT', 'IN_PROGRESS', 'CLOSED', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/comercial/dto/InvoiceDTO.java */
export interface InvoiceDTO {
  id?: number | null;
  invoiceNumber?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  clientTaxId?: string | null;
  totalBeforeTax?: number | null;
  taxAmount?: number | null;
  totalAmount?: number | null;
  amountPaid?: number | null;
  status?: InvoiceStatus | null;
  rejectionReason?: string | null;
  lines?: InvoiceLineDTO[] | null;
  createdAt?: string | null;
  createdBy?: string | null;
  dueDate?: string | null;
  daysOverdue: number;
  agingBucket?: AgingBucket | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  customerName?: string | null;
  noteAdjustment?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/InvoiceInstallmentDTO.java */
export interface InvoiceInstallmentDTO {
  id?: number | null;
  invoiceId?: number | null;
  installmentNumber: number;
  totalInstallments: number;
  dueDate?: string | null;
  amount?: number | null;
  paidAmount?: number | null;
  remainingBalance?: number | null;
  status?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/InvoiceLineDTO.java */
export interface InvoiceLineDTO {
  id?: number | null;
  productId?: number | null;
  productName?: string | null;
  sku?: string | null;
  quantity?: number | null;
  unitPrice?: number | null;
  taxRate?: number | null;
  lineTotal?: number | null;
  discountPercentage?: number | null;
  batchNumber?: string | null;
  serialNumber?: string | null;
}

/** mz/multicore/erp/modules/comercial/model/InvoiceStatus.java */
export type InvoiceStatus = 'DRAFT' | 'PENDING_APPROVAL' | 'PENDING_DISCOUNT_APPROVAL' | 'APPROVED' | 'PARTIALLY_PAID' | 'REJECTED' | 'PAID' | 'CANCELLED';
export const InvoiceStatusValues = ['DRAFT', 'PENDING_APPROVAL', 'PENDING_DISCOUNT_APPROVAL', 'APPROVED', 'PARTIALLY_PAID', 'REJECTED', 'PAID', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/hr/dto/IrpsRegularizationRowDTO.java */
export interface IrpsRegularizationRowDTO {
  payslipId?: number | null;
  payslipNumber?: string | null;
  employeeId?: number | null;
  employeeName?: string | null;
  year: number;
  month: number;
  taxableIncome?: number | null;
  dependents: number;
  withheld?: number | null;
  due?: number | null;
  difference?: number | null;
  status?: string | null;
  refundPayslipNumber?: string | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/pickup/dto/IssuePickupLineRequest.java */
export interface IssuePickupLineRequest {
  invoiceLineId?: number | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/pickup/dto/IssuePickupRequest.java */
export interface IssuePickupRequest {
  companyId?: number | null;
  accountId?: number | null;
  collectorName?: string | null;
  collectorDocument?: string | null;
  vehiclePlate?: string | null;
  notes?: string | null;
  requestKey?: string | null;
  lines?: IssuePickupLineRequest[] | null;
  offlineIssuedAt?: string | null;
  offlineIssuedBy?: string | null;
}

/** mz/multicore/erp/modules/fiscal/dto/IvaSummaryDTO.java */
export interface IvaLineDTO {
  documentNumber?: string | null;
  partner?: string | null;
  base?: number | null;
  tax?: number | null;
  total?: number | null;
}

/** mz/multicore/erp/modules/fiscal/dto/IvaSummaryDTO.java */
export interface IvaSummaryDTO {
  year: number;
  month: number;
  companyId?: number | null;
  salesBase?: number | null;
  outputTax?: number | null;
  purchasesBase?: number | null;
  inputTax?: number | null;
  netDue?: number | null;
  previousCredit?: number | null;
  payableAmount?: number | null;
  creditToCarry?: number | null;
  fiscalStatus?: string | null;
  sales?: IvaLineDTO[] | null;
  purchases?: IvaLineDTO[] | null;
}

/** mz/multicore/erp/modules/accounting/dto/JournalEntryDTO.java */
export interface JournalEntryDTO {
  id?: number | null;
  entryNumber?: string | null;
  entryDate?: string | null;
  description?: string | null;
  source?: JournalSource | null;
  sourceLabel?: string | null;
  sourceDocumentNumber?: string | null;
  totalDebit?: number | null;
  totalCredit?: number | null;
  lines?: JournalLineDTO[] | null;
}

/** mz/multicore/erp/modules/accounting/dto/JournalLineDTO.java */
export interface JournalLineDTO {
  id?: number | null;
  accountCode?: string | null;
  accountName?: string | null;
  debit?: number | null;
  credit?: number | null;
  description?: string | null;
}

/** mz/multicore/erp/modules/accounting/model/JournalSource.java */
export type JournalSource = 'MANUAL' | 'INVOICE' | 'INVOICE_CANCELLATION' | 'RECEIPT_CANCELLATION' | 'CUSTOMER_REFUND' | 'TRANSIT_LOSS' | 'SUPPLIER_RETURN' | 'INVENTORY_ADJUSTMENT' | 'SUPPLIER_REFUND' | 'TREASURY_PAYOUT' | 'TILL_CLOSE' | 'RECEIPT' | 'PURCHASE' | 'SUPPLIER_PAYMENT' | 'LANDED_COST' | 'CREDIT_NOTE' | 'DEBIT_NOTE' | 'PAYROLL' | 'PAYROLL_DELIVERY' | 'PRODUCTION' | 'ASSET_DEPRECIATION' | 'FLEET_FUEL' | 'FLEET_MAINTENANCE' | 'STOCK_WASTE' | 'STOCK_ADJUSTMENT' | 'CARCASS_BREAKDOWN' | 'CARCASS_BREAKDOWN_CANCEL' | 'PRODUCTION_RUN' | 'PRODUCTION_CONSUMPTION';
export const JournalSourceValues = ['MANUAL', 'INVOICE', 'INVOICE_CANCELLATION', 'RECEIPT_CANCELLATION', 'CUSTOMER_REFUND', 'TRANSIT_LOSS', 'SUPPLIER_RETURN', 'INVENTORY_ADJUSTMENT', 'SUPPLIER_REFUND', 'TREASURY_PAYOUT', 'TILL_CLOSE', 'RECEIPT', 'PURCHASE', 'SUPPLIER_PAYMENT', 'LANDED_COST', 'CREDIT_NOTE', 'DEBIT_NOTE', 'PAYROLL', 'PAYROLL_DELIVERY', 'PRODUCTION', 'ASSET_DEPRECIATION', 'FLEET_FUEL', 'FLEET_MAINTENANCE', 'STOCK_WASTE', 'STOCK_ADJUSTMENT', 'CARCASS_BREAKDOWN', 'CARCASS_BREAKDOWN_CANCEL', 'PRODUCTION_RUN', 'PRODUCTION_CONSUMPTION'] as const;

/** mz/multicore/erp/modules/purchases/dto/LandedCostAllocationDTO.java */
export interface LandedCostAllocationDTO {
  purchaseLineId?: number | null;
  purchaseNumber?: string | null;
  productId?: number | null;
  productName?: string | null;
  receivedQuantity?: number | null;
  stockQuantity?: number | null;
  shareAmount?: number | null;
  stockAmount?: number | null;
  soldAmount?: number | null;
  unitCostBefore?: number | null;
  unitCostAfter?: number | null;
}

/** mz/multicore/erp/modules/purchases/model/LandedCostAllocationMethod.java */
export type LandedCostAllocationMethod = 'VALOR' | 'PESO' | 'QUANTIDADE';
export const LandedCostAllocationMethodValues = ['VALOR', 'PESO', 'QUANTIDADE'] as const;

/** mz/multicore/erp/modules/purchases/dto/LandedCostChargeDTO.java */
export interface LandedCostChargeDTO {
  type?: LandedCostType | null;
  supplierId?: number | null;
  supplierName?: string | null;
  currency?: string | null;
  exchangeRate?: number | null;
  amount?: number | null;
  vatRatePercent?: number | null;
  vatAmount?: number | null;
  totalAmount?: number | null;
  baseCostAmount?: number | null;
  baseVatAmount?: number | null;
  payableId?: number | null;
  payableNumber?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/LandedCostChargeRequest.java */
export interface LandedCostChargeRequest {
  type?: LandedCostType | null;
  supplierId?: number | null;
  currency?: string | null;
  exchangeRate?: number | null;
  amount?: number | null;
  taxRateId?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/LandedCostDocumentDTO.java */
export interface LandedCostDocumentDTO {
  id?: number | null;
  documentNumber?: string | null;
  documentDate?: string | null;
  allocationMethod?: LandedCostAllocationMethod | null;
  purchaseIds?: number[] | null;
  purchaseNumbers?: string[] | null;
  charges?: LandedCostChargeDTO[] | null;
  allocations?: LandedCostAllocationDTO[] | null;
}

/** mz/multicore/erp/modules/purchases/dto/LandedCostPreviewDTO.java */
export interface LandedCostPreviewDTO {
  allocationMethod?: LandedCostAllocationMethod | null;
  capitalizableCost?: number | null;
  deductibleVat?: number | null;
  payableTotal?: number | null;
  lines?: LandedCostAllocationDTO[] | null;
}

/** mz/multicore/erp/modules/purchases/model/LandedCostType.java */
export type LandedCostType = 'FRETE' | 'SEGURO' | 'DIREITOS_ADUANEIROS' | 'DESPACHANTE' | 'IVA_ADUANEIRO' | 'OUTRO';
export const LandedCostTypeValues = ['FRETE', 'SEGURO', 'DIREITOS_ADUANEIROS', 'DESPACHANTE', 'IVA_ADUANEIRO', 'OUTRO'] as const;

/** mz/multicore/erp/modules/accounting/dto/LedgerDTO.java */
export interface LedgerDTO {
  accountCode?: string | null;
  accountName?: string | null;
  from?: string | null;
  to?: string | null;
  openingBalance?: number | null;
  movements?: LedgerMovementDTO[] | null;
  totalDebit?: number | null;
  totalCredit?: number | null;
  closingBalance?: number | null;
}

/** mz/multicore/erp/modules/accounting/dto/LedgerMovementDTO.java */
export interface LedgerMovementDTO {
  date?: string | null;
  entryNumber?: string | null;
  description?: string | null;
  sourceDocumentNumber?: string | null;
  debit?: number | null;
  credit?: number | null;
  runningBalance?: number | null;
}

/** mz/multicore/erp/modules/productionplan/dto/LeftoverRequest.java */
export interface LeftoverRequest {
  planLineId?: number | null;
  quantity?: number | null;
  writeOff: boolean;
}

/** mz/multicore/erp/modules/licensing/dto/LicenseAcceptanceDTO.java */
export interface LicenseAcceptanceDTO {
  id?: number | null;
  companyId?: number | null;
  licenseVersion?: string | null;
  licenseSha256?: string | null;
  acceptedBy?: string | null;
  acceptedAt?: string | null;
  clientVersion?: string | null;
}

/** mz/multicore/erp/modules/licensing/dto/LicenseTermsDTO.java */
export interface LicenseTermsDTO {
  version?: string | null;
  title?: string | null;
  content?: string | null;
  sha256?: string | null;
  accepted: boolean;
  acceptedBy?: string | null;
  acceptedAt?: string | null;
}

/** mz/multicore/erp/architecture/pricing/LineCalculator.java */
export interface LineAmounts {
  net?: number | null;
  tax?: number | null;
  total?: number | null;
}

/** mz/multicore/erp/architecture/security/dto/AuthDTOs.java */
export interface LoginRequest {
  username?: string | null;
  password?: string | null;
  totpCode?: string | null;
  channel?: string | null;
}

/** mz/multicore/erp/architecture/security/dto/AuthDTOs.java */
export interface LoginResponse {
  token?: string | null;
  expiresAt?: string | null;
  username?: string | null;
  displayName?: string | null;
  role?: string | null;
  superAdmin: boolean;
  companies?: CompanyAccess[] | null;
  twoFactorRequired: boolean;
  passwordChangeRequired: boolean;
  twoFactorSetupRequired: boolean;
}

/** mz/multicore/erp/modules/onlineshop/dto/LookupOnlineShopOrderRequest.java */
export interface LookupOnlineShopOrderRequest {
  number?: string | null;
  phone?: string | null;
}

/** mz/multicore/erp/modules/reports/dto/LowStockAlertDTO.java */
export interface LowStockAlertDTO {
  productId?: number | null;
  sku?: string | null;
  name?: string | null;
  warehouse?: string | null;
  quantity?: number | null;
  minStock?: number | null;
}

/** mz/multicore/erp/modules/fleet/model/MaintenanceType.java */
export type MaintenanceType = 'SERVICE' | 'REPAIR' | 'TYRES' | 'OTHER';
export const MaintenanceTypeValues = ['SERVICE', 'REPAIR', 'TYRES', 'OTHER'] as const;

/** mz/multicore/erp/modules/financeira/dto/ManualReconciliationRequest.java */
export interface ManualReconciliationRequest {
  statementItemId?: number | null;
  treasuryTransactionId?: number | null;
}

/** mz/multicore/erp/modules/dashboard/dto/OperationalPulseDTO.java */
export interface ManufacturingPulse {
  plannedOrders: number;
  inProgressOrders: number;
  completedOrders: number;
  totalCipValue?: number | null;
}

/** mz/multicore/erp/modules/expiry/dto/MarkdownRequest.java */
export interface MarkdownRequest {
  companyId?: number | null;
  batchId?: number | null;
  percent?: number | null;
}

/** mz/multicore/erp/modules/expiry/dto/MarkdownRuleDTO.java */
export interface MarkdownRuleDTO {
  id?: number | null;
  categoryId?: number | null;
  categoryName?: string | null;
  daysBefore: number;
  percent?: number | null;
  active: boolean;
}

/** mz/multicore/erp/modules/comercial/dto/MarkNotDeliveredRequest.java */
export interface MarkNotDeliveredRequest {
  reason?: string | null;
}

/** mz/multicore/erp/modules/pickup/dto/MaterialPickupDTO.java */
export interface MaterialPickupDTO {
  id?: number | null;
  accountId?: number | null;
  number?: string | null;
  pickedAt?: string | null;
  collectorName?: string | null;
  collectorDocument?: string | null;
  vehiclePlate?: string | null;
  notes?: string | null;
  status?: string | null;
  statusLabel?: string | null;
  cancelReason?: string | null;
  issuedBy?: string | null;
  lines?: MaterialPickupLineDTO[] | null;
  requestKey?: string | null;
  offlineIssuedAt?: string | null;
  offlineIssuedBy?: string | null;
}

/** mz/multicore/erp/modules/pickup/dto/MaterialPickupLineDTO.java */
export interface MaterialPickupLineDTO {
  invoiceLineId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  unitCode?: string | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/pickup/model/MaterialPickupStatus.java */
export type MaterialPickupStatus = 'ISSUED' | 'CANCELLED';
export const MaterialPickupStatusValues = ['ISSUED', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/productionplan/dto/MaterialRequirementDTO.java */
export interface MaterialRequirementDTO {
  productId?: number | null;
  productName?: string | null;
  unit?: string | null;
  required?: number | null;
  inStock?: number | null;
  shortage?: number | null;
}

/** mz/multicore/erp/modules/monitoring/dto/MemoryHealthDTO.java */
export interface MemoryHealthDTO {
  heapUsedBytes: number;
  heapMaxBytes: number;
  heapUsedPercent: number;
  nonHeapUsedBytes: number;
}

/** mz/multicore/erp/modules/activity/model/MenuModule.java */
export type MenuModule = 'POS' | 'PURCHASES' | 'STOCK' | 'WAREHOUSES' | 'CATEGORIES' | 'MOVEMENTS' | 'MANUFACTURING';
export const MenuModuleValues = ['POS', 'PURCHASES', 'STOCK', 'WAREHOUSES', 'CATEGORIES', 'MOVEMENTS', 'MANUFACTURING'] as const;

/** mz/multicore/erp/modules/activity/dto/MenuModuleOptionDTO.java */
export interface MenuModuleOptionDTO {
  code?: string | null;
  label?: string | null;
  description?: string | null;
  optional: boolean;
  suggestedProfiles?: string[] | null;
}

/** mz/multicore/erp/modules/hr/dto/MissingHealthExamDTO.java */
export interface MissingHealthExamDTO {
  employeeId?: number | null;
  employeeName?: string | null;
  role?: string | null;
  department?: string | null;
  hireDate?: string | null;
  daysSinceHire?: number | null;
}

/** mz/multicore/erp/modules/pos/dto/MobilePaymentAvailabilityDTO.java */
export interface MobilePaymentAvailabilityDTO {
  simulationEnabled: boolean;
}

/** mz/multicore/erp/modules/pos/dto/MobilePaymentProvider.java */
export type MobilePaymentProvider = 'MPESA' | 'EMOLA';
export const MobilePaymentProviderValues = ['MPESA', 'EMOLA'] as const;

/** mz/multicore/erp/modules/pos/dto/MobilePaymentResponse.java */
export interface MobilePaymentResponse {
  transactionId?: string | null;
  provider?: MobilePaymentProvider | null;
  phoneNumber?: string | null;
  amount?: number | null;
  reference?: string | null;
  financialReference?: string | null;
  status?: MobilePaymentStatus | null;
  message?: string | null;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/MobilePaymentStatus.java */
export type MobilePaymentStatus = 'PENDING' | 'SUCCESS' | 'FAILED' | 'EXPIRED' | 'CANCELLED';
export const MobilePaymentStatusValues = ['PENDING', 'SUCCESS', 'FAILED', 'EXPIRED', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/pos/dto/MobilePaymentStatusResponse.java */
export interface MobilePaymentStatusResponse {
  transactionId?: string | null;
  status?: MobilePaymentStatus | null;
  financialReference?: string | null;
  message?: string | null;
}

/** mz/multicore/erp/modules/movimentos/dto/MovimentoDTO.java */
export interface MovimentoDTO {
  tipo?: MovimentoTipo | null;
  documentId?: number | null;
  numero?: string | null;
  cliente?: string | null;
  data?: string | null;
  estado?: string | null;
  total?: number | null;
  artigos?: string | null;
  quantidade?: number | null;
  armazem?: string | null;
}

/** mz/multicore/erp/modules/movimentos/dto/MovimentoTipo.java */
export type MovimentoTipo = 'FATURA' | 'VENDA_POS' | 'COTACAO' | 'ENCOMENDA' | 'GUIA_REMESSA' | 'NOTA_CREDITO' | 'NOTA_DEBITO' | 'RECIBO' | 'TRANSFERENCIA' | 'INVENTARIO';
export const MovimentoTipoValues = ['FATURA', 'VENDA_POS', 'COTACAO', 'ENCOMENDA', 'GUIA_REMESSA', 'NOTA_CREDITO', 'NOTA_DEBITO', 'RECIBO', 'TRANSFERENCIA', 'INVENTARIO'] as const;

/** mz/multicore/erp/modules/company/model/MozambiqueProvince.java */
export type MozambiqueProvince = 'MAPUTO_CITY' | 'MAPUTO_PROVINCE' | 'GAZA' | 'INHAMBANE' | 'SOFALA' | 'MANICA' | 'TETE' | 'ZAMBEZIA' | 'NAMPULA' | 'CABO_DELGADO' | 'NIASSA';
export const MozambiqueProvinceValues = ['MAPUTO_CITY', 'MAPUTO_PROVINCE', 'GAZA', 'INHAMBANE', 'SOFALA', 'MANICA', 'TETE', 'ZAMBEZIA', 'NAMPULA', 'CABO_DELGADO', 'NIASSA'] as const;

/** mz/multicore/erp/modules/subscription/dto/MySubscriptionDTO.java */
export interface MySubscriptionDTO {
  companyName?: string | null;
  hasSubscription: boolean;
  plan?: string | null;
  planLabel?: string | null;
  status?: string | null;
  statusLabel?: string | null;
  startDate?: string | null;
  validUntil?: string | null;
  daysRemaining?: number | null;
  monthlyPrice?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/OccupationalHealthAttachmentDTO.java */
export interface OccupationalHealthAttachmentDTO {
  examId?: number | null;
  fileName?: string | null;
  content?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/OccupationalHealthCostDTO.java */
export interface OccupationalHealthCostDTO {
  from?: string | null;
  to?: string | null;
  examCount: number;
  total?: number | null;
  paid?: number | null;
  pending?: number | null;
  byProvider?: OccupationalHealthProviderCostDTO[] | null;
}

/** mz/multicore/erp/modules/hr/dto/OccupationalHealthExamDTO.java */
export interface OccupationalHealthExamDTO {
  id?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  cardNumber?: string | null;
  examDate?: string | null;
  expiryDate?: string | null;
  fitnessResult?: string | null;
  providerId?: number | null;
  providerName?: string | null;
  clinic?: string | null;
  doctorName?: string | null;
  restrictions?: string | null;
  notes?: string | null;
  cost?: number | null;
  invoiceNumber?: string | null;
  paid: boolean;
  paidAt?: string | null;
  hasAttachment: boolean;
  attachmentName?: string | null;
  daysUntilExpiry: number;
  validityStatus?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/OccupationalHealthProviderCostDTO.java */
export interface OccupationalHealthProviderCostDTO {
  providerId?: number | null;
  providerName?: string | null;
  examCount: number;
  total?: number | null;
  pending?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/OccupationalHealthSummaryDTO.java */
export interface OccupationalHealthSummaryDTO {
  employeeId?: number | null;
  hasExam: boolean;
  fitnessResult?: string | null;
  examDate?: string | null;
  expiryDate?: string | null;
  daysUntilExpiry?: number | null;
  validityStatus?: string | null;
}

/** mz/multicore/erp/modules/platform/dto/OnboardCompanyRequest.java */
export interface OnboardCompanyRequest {
  company?: CreateCompanyRequest | null;
  administrator?: Administrator | null;
  subscription?: SaveSubscriptionRequest | null;
  bankAccount?: BankAccount | null;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopDeliveryZoneDTO.java */
export interface OnlineShopDeliveryZoneDTO {
  name?: string | null;
  fee?: number | null;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopFulfilment.java */
export type OnlineShopFulfilment = 'LEVANTAMENTO' | 'ENTREGA';
export const OnlineShopFulfilmentValues = ['LEVANTAMENTO', 'ENTREGA'] as const;

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopOrderDTO.java */
export interface OnlineShopOrderDTO {
  number?: string | null;
  statusLabel?: string | null;
  lines?: OnlineShopOrderLineDTO[] | null;
  totalAmount?: number | null;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopOrderLineDTO.java */
export interface OnlineShopOrderLineDTO {
  sku?: string | null;
  name?: string | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopOrderLineRequest.java */
export interface OnlineShopOrderLineRequest {
  sku?: string | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopPickupStoreDTO.java */
export interface OnlineShopPickupStoreDTO {
  id?: number | null;
  name?: string | null;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopProductDTO.java */
export interface OnlineShopProductDTO {
  sku?: string | null;
  name?: string | null;
  category?: string | null;
  priceWithVat?: number | null;
  available: boolean;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopPublicationDTO.java */
export interface OnlineShopPublicationDTO {
  productId?: number | null;
  published: boolean;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopSettingsDTO.java */
export interface OnlineShopSettingsDTO {
  enabled: boolean;
  publicCode?: string | null;
  pickupWarehouseIds?: number[] | null;
  deliveryZones?: OnlineShopDeliveryZoneDTO[] | null;
  contactPhone?: string | null;
  autoCancelDays: number;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopStorefrontDTO.java */
export interface OnlineShopStorefrontDTO {
  name?: string | null;
  contactPhone?: string | null;
  pickupStores?: OnlineShopPickupStoreDTO[] | null;
  deliveryZones?: OnlineShopDeliveryZoneDTO[] | null;
}

/** mz/multicore/erp/modules/onlineshop/dto/OnlineShopUnbilledOrderDTO.java */
export interface OnlineShopUnbilledOrderDTO {
  orderId?: number | null;
  number?: string | null;
  customerName?: string | null;
  fulfilmentLabel?: string | null;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/pickup/dto/OpenPickupAccountRequest.java */
export interface OpenPickupAccountRequest {
  companyId?: number | null;
  invoiceId?: number | null;
  deadline?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/OpenSessionRequest.java */
export interface OpenSessionRequest {
  operator?: string | null;
  openingBalance?: number | null;
  companyId?: number | null;
}

/** mz/multicore/erp/modules/reports/dto/OpenTillSessionDTO.java */
export interface OpenTillSessionDTO {
  sessionId?: number | null;
  operator?: string | null;
  openingBalance?: number | null;
  openedAt?: string | null;
}

/** mz/multicore/erp/modules/dashboard/dto/OperationalPulseDTO.java */
export interface OperationalPulseDTO {
  manufacturing?: ManufacturingPulse | null;
  fleet?: FleetPulse | null;
  recurring?: RecurringPulse | null;
  assets?: AssetPulse | null;
}

/** mz/multicore/erp/modules/reports/dto/OperatorSalesSummaryDTO.java */
export interface OperatorSalesSummaryDTO {
  operator?: string | null;
  salesCount: number;
  total?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/OrderActionRequest.java */
export interface OrderActionRequest {
  reason?: string | null;
  terminalName?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/OrderDTO.java */
export interface OrderDTO {
  id?: number | null;
  orderNumber?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  clientTaxId?: string | null;
  walkInName?: string | null;
  totalBeforeTax?: number | null;
  taxAmount?: number | null;
  totalAmount?: number | null;
  status?: string | null;
  invoiceId?: number | null;
  lines?: OrderLineDTO[] | null;
  createdAt?: string | null;
  printedAt?: string | null;
  printCount: number;
  lastPrintedBy?: string | null;
  kind?: OrderKind | null;
  kindLabel?: string | null;
  statusLabel?: string | null;
  quotationId?: number | null;
  quotationNumber?: string | null;
  paymentTerms?: string | null;
  deliveryTerms?: string | null;
  expectedDeliveryDate?: string | null;
  deliveryOverdue: boolean;
  warehouseId?: number | null;
  warehouseName?: string | null;
  destinationWarehouseId?: number | null;
  destinationWarehouseName?: string | null;
  stockTransferId?: number | null;
  transferNumber?: string | null;
  version: number;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  notes?: string | null;
  origin?: string | null;
  originLabel?: string | null;
  contactPhone?: string | null;
  fulfilmentLabel?: string | null;
  deliveryAddress?: string | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/OrderEventDTO.java */
export interface OrderEventDTO {
  id?: number | null;
  eventType?: string | null;
  previousStatus?: string | null;
  newStatus?: string | null;
  actor?: string | null;
  actorRole?: string | null;
  terminalName?: string | null;
  details?: string | null;
  occurredAt?: string | null;
}

/** mz/multicore/erp/modules/comercial/model/OrderKind.java */
export type OrderKind = 'FORMAL_ORDER' | 'PICKING_REQUEST' | 'INTERNAL_REPLENISHMENT';
export const OrderKindValues = ['FORMAL_ORDER', 'PICKING_REQUEST', 'INTERNAL_REPLENISHMENT'] as const;

/** mz/multicore/erp/modules/comercial/dto/OrderLineDTO.java */
export interface OrderLineDTO {
  id?: number | null;
  productId?: number | null;
  productName?: string | null;
  sku?: string | null;
  quantity?: number | null;
  unitPrice?: number | null;
  taxRate?: number | null;
  lineTotal?: number | null;
  discountPercentage?: number | null;
  batchNumber?: string | null;
  serialNumber?: string | null;
  unitsPerBox: number;
  netUnitWeightKg?: number | null;
  grossUnitWeightKg?: number | null;
  lineGrossWeightKg?: number | null;
  quantityPercentage?: number | null;
  weightPercentage?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/OrderPickingConfirmationLineRequest.java */
export interface OrderPickingConfirmationLineRequest {
  lineId?: number | null;
  confirmedQuantity?: number | null;
  batchNumber?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/OrderPickingDetailsDTO.java */
export interface OrderPickingDetailsDTO {
  orderId?: number | null;
  orderNumber?: string | null;
  clientName?: string | null;
  warehouseName?: string | null;
  status?: string | null;
  lines?: OrderPickingLineDTO[] | null;
  totalItems: number;
  totalBoxes?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/OrderPickingLineDTO.java */
export interface OrderPickingLineDTO {
  lineId?: number | null;
  productId?: number | null;
  productReference?: string | null;
  barcode?: string | null;
  productName?: string | null;
  requestedQuantity?: number | null;
  confirmedQuantity?: number | null;
  packagesPerBox?: number | null;
  unitsPerPackage?: number | null;
  boxes?: number | null;
  batchNumber?: string | null;
  expiryDate?: string | null;
  warehouseLocation?: string | null;
}

/** mz/multicore/erp/modules/comercial/model/OrderStatus.java */
export type OrderStatus = 'PENDING_APPROVAL' | 'PENDING' | 'AWAITING_SEPARATION' | 'IN_SEPARATION' | 'SEPARATED' | 'GUIDE_PENDING' | 'GUIDED' | 'TRANSFER_PENDING' | 'TRANSFERRED' | 'BILLED' | 'INVOICED' | 'CANCELLED';
export const OrderStatusValues = ['PENDING_APPROVAL', 'PENDING', 'AWAITING_SEPARATION', 'IN_SEPARATION', 'SEPARATED', 'GUIDE_PENDING', 'GUIDED', 'TRANSFER_PENDING', 'TRANSFERRED', 'BILLED', 'INVOICED', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/comercial/model/OrderTerms.java */
export interface OrderTerms {
  quotationId?: number | null;
  quotationNumber?: string | null;
  paymentTerms?: string | null;
  deliveryTerms?: string | null;
  deliveryDays?: number | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/OverdueInvoiceItemDTO.java */
export interface OverdueInvoiceItemDTO {
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  issueDate?: string | null;
  dueDate?: string | null;
  daysOverdue: number;
  totalAmount?: number | null;
  paidAmount?: number | null;
  outstandingAmount?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/OvertimeRateConfigDTO.java */
export interface OvertimeRateConfigDTO {
  id?: number | null;
  name?: string | null;
  effectiveFrom?: string | null;
  effectiveTo?: string | null;
  dayMultiplier?: number | null;
  nightMultiplier?: number | null;
  restDayMultiplier?: number | null;
  legalBasis?: string | null;
  active: boolean;
}

/** mz/multicore/erp/modules/hr/dto/OvertimeValuationDTO.java */
export interface OvertimeValuationDTO {
  dayHours?: number | null;
  nightHours?: number | null;
  restDayHours?: number | null;
  amount?: number | null;
  configName?: string | null;
  legalBasis?: string | null;
}

/** mz/multicore/erp/architecture/quantity/PackageQuantity.java */
export interface PackageQuantity {
  boxes: number;
  looseUnits: number;
  totalUnits: number;
  unitsPerBox: number;
}

/** mz/multicore/erp/architecture/quantity/PackagingComposition.java */
export interface PackagingComposition {
  packagesPerBox: number;
  unitsPerPackage: number;
  unitsPerBox: number;
}

/** mz/multicore/erp/architecture/quantity/PackagingQuantity.java */
export interface PackagingQuantity {
  boxes: number;
  packages: number;
  looseUnits: number;
  totalUnits: number;
  composition?: PackagingComposition | null;
}

/** mz/multicore/erp/architecture/paging/PageResponse.java */
export interface PageResponse<T> {
  items?: T[] | null;
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** mz/multicore/erp/modules/purchases/dto/PayableDTO.java */
export interface PayableDTO {
  purchaseId?: number | null;
  purchaseNumber?: string | null;
  supplierId?: number | null;
  supplierName?: string | null;
  totalAmount?: number | null;
  amountPaid?: number | null;
  outstanding?: number | null;
  purchaseDate?: string | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  currency?: string | null;
  exchangeRate?: number | null;
  baseTotalAmount?: number | null;
  baseOutstanding?: number | null;
  supplierInvoiceNumber?: string | null;
  dueDate?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/PayablesAgingDTO.java */
export interface PayablesAgingDTO {
  referenceDate?: string | null;
  buckets?: AgingBucketTotalDTO[] | null;
  suppliers?: SupplierAgingDTO[] | null;
  total?: number | null;
  overdueTotal?: number | null;
}

/** mz/multicore/erp/modules/financeira/dto/PayInvoiceRequest.java */
export interface PayInvoiceRequest {
  invoiceId?: number | null;
  accountId?: number | null;
}

/** mz/multicore/erp/modules/reports/dto/PaymentMethodSummaryDTO.java */
export interface PaymentMethodSummaryDTO {
  method?: string | null;
  amount?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollCalculationDTO.java */
export interface PayrollCalculationDTO {
  grossPay?: number | null;
  taxableIncome?: number | null;
  irps?: number | null;
  employeeInss?: number | null;
  employerInss?: number | null;
  netPay?: number | null;
  irpsRate?: number | null;
  employeeInssRate?: number | null;
  employerInssRate?: number | null;
  configName?: string | null;
  legalBasis?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollCostDTO.java */
export interface PayrollCostDTO {
  year: number;
  month: number;
  grossPay?: number | null;
  employerInss?: number | null;
  totalCost?: number | null;
  netPay?: number | null;
  lines?: PayrollCostLineDTO[] | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollCostDTO.java */
export interface PayrollCostLineDTO {
  employeeId?: number | null;
  employeeNumber?: string | null;
  employeeName?: string | null;
  baseSalary?: number | null;
  allowances?: number | null;
  overtime?: number | null;
  grossPay?: number | null;
  employerInss?: number | null;
  totalCost?: number | null;
  netPay?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollDeductionDTO.java */
export interface PayrollDeductionDTO {
  id?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  kind?: string | null;
  kindLabel?: string | null;
  description?: string | null;
  principalAmount?: number | null;
  installmentAmount?: number | null;
  installments?: number | null;
  startDate?: string | null;
  endDate?: string | null;
  appliedAmount?: number | null;
  outstandingAmount?: number | null;
  settled: boolean;
  paidOut: boolean;
  active: boolean;
  notes?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollFiscalSummaryDTO.java */
export interface PayrollFiscalLineDTO {
  employeeNumber?: string | null;
  employeeName?: string | null;
  taxId?: string | null;
  inssNumber?: string | null;
  grossPay?: number | null;
  taxableIncome?: number | null;
  irps?: number | null;
  employeeInss?: number | null;
  employerInss?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollFiscalSummaryDTO.java */
export interface PayrollFiscalSummaryDTO {
  year: number;
  month: number;
  grossPay?: number | null;
  taxableIncome?: number | null;
  irpsWithheld?: number | null;
  employeeInss?: number | null;
  employerInss?: number | null;
  totalInss?: number | null;
  lines?: PayrollFiscalLineDTO[] | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollLiabilityDTO.java */
export interface PayrollLiabilityDTO {
  id?: number | null;
  year: number;
  month: number;
  liabilityType?: string | null;
  liabilityTypeLabel?: string | null;
  amount?: number | null;
  dueDate?: string | null;
  daysUntilDue?: number | null;
  overdue: boolean;
  status?: string | null;
  statusLabel?: string | null;
  paymentDate?: string | null;
  paymentReference?: string | null;
  deliveredBy?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollPeriodDTO.java */
export interface PayrollPeriodDTO {
  id?: number | null;
  year: number;
  month: number;
  status?: string | null;
  statusLabel?: string | null;
  closedBy?: string | null;
  closedAt?: string | null;
  reopenReason?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollRunDTO.java */
export interface PayrollRunDTO {
  generated?: PayslipDTO[] | null;
  skipped?: PayrollSkipDTO[] | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollRunDTO.java */
export interface PayrollSkipDTO {
  employeeId?: number | null;
  employeeName?: string | null;
  reason?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/PayrollTaxConfigDTO.java */
export interface PayrollTaxConfigDTO {
  id?: number | null;
  name?: string | null;
  effectiveFrom?: string | null;
  effectiveTo?: string | null;
  employeeInssRate?: number | null;
  employerInssRate?: number | null;
  legalBasis?: string | null;
  active: boolean;
  brackets?: BracketDTO[] | null;
  dependentReductions?: number[] | null;
}

/** mz/multicore/erp/modules/hr/dto/PayslipDeductionLineDTO.java */
export interface PayslipDeductionLineDTO {
  id?: number | null;
  deductionId?: number | null;
  kind?: string | null;
  kindLabel?: string | null;
  description?: string | null;
  amount?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/PayslipDTO.java */
export interface PayslipDTO {
  id?: number | null;
  payslipNumber?: string | null;
  employeeId?: number | null;
  employeeName?: string | null;
  employeeDepartment?: string | null;
  year: number;
  month: number;
  baseSalary?: number | null;
  allowances?: number | null;
  overtime?: number | null;
  salesBonus?: number | null;
  irpsDeduction?: number | null;
  inssDeduction?: number | null;
  employerInss?: number | null;
  taxableIncome?: number | null;
  otherDeductions?: number | null;
  absenceDeduction?: number | null;
  grossPay?: number | null;
  totalDeductions?: number | null;
  netPay?: number | null;
  status?: string | null;
  paymentDate?: string | null;
  notes?: string | null;
  irpsRefund?: number | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/pickup/dto/PendingPickupStockDTO.java */
export interface PendingPickupStockDTO {
  productId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  unitCode?: string | null;
  warehouseName?: string | null;
  pendingQuantity?: number | null;
  accountCount: number;
}

/** mz/multicore/erp/modules/performance/dto/PerformanceReportDTO.java */
export interface PerformanceReportDTO {
  companyId?: number | null;
  from?: string | null;
  to?: string | null;
  goals?: SalesGoalDTO[] | null;
  progresses?: SalesGoalProgressDTO[] | null;
  rankings?: EmployeeRankingDTO[] | null;
  bonuses?: SalesGoalBonusDTO[] | null;
  totalRevenue?: number | null;
  totalMargin?: number | null;
  totalBonuses?: number | null;
}

/** mz/multicore/erp/modules/quality/dto/PeriodUnit.java */
export type PeriodUnit = 'DAYS' | 'MONTHS';
export const PeriodUnitValues = ['DAYS', 'MONTHS'] as const;

/** mz/multicore/erp/modules/authorization/dto/PermissionMatrixDTO.java */
export interface PermissionActionDTO {
  key?: string | null;
  label?: string | null;
}

/** mz/multicore/erp/modules/authorization/dto/PermissionMatrixDTO.java */
export interface PermissionAreaDTO {
  key?: string | null;
  label?: string | null;
  actions?: string[] | null;
  administratorOnly: boolean;
}

/** mz/multicore/erp/modules/authorization/dto/PermissionMatrixDTO.java */
export interface PermissionMatrixDTO {
  actions?: PermissionActionDTO[] | null;
  areas?: PermissionAreaDTO[] | null;
}

/** mz/multicore/erp/modules/backup/dto/PhysicalBackupResultDTO.java */
export interface PhysicalBackupResultDTO {
  filePath?: string | null;
  database?: string | null;
  sizeBytes: number;
}

/** mz/multicore/erp/modules/pickup/dto/PickupAccountDTO.java */
export interface PickupAccountDTO {
  summary?: PickupAccountSummaryDTO | null;
  notes?: string | null;
  invoiceActive: boolean;
  lines?: PickupBalanceLineDTO[] | null;
  pickups?: MaterialPickupDTO[] | null;
}

/** mz/multicore/erp/modules/pickup/model/PickupAccountStatus.java */
export type PickupAccountStatus = 'OPEN' | 'COMPLETED' | 'CANCELLED';
export const PickupAccountStatusValues = ['OPEN', 'COMPLETED', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/pickup/dto/PickupAccountSummaryDTO.java */
export interface PickupAccountSummaryDTO {
  id?: number | null;
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  invoiceDate?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  warehouseName?: string | null;
  deadline?: string | null;
  overdue: boolean;
  status?: string | null;
  statusLabel?: string | null;
  lineCount: number;
  pendingLineCount: number;
  lastPickupAt?: string | null;
}

/** mz/multicore/erp/modules/pickup/dto/PickupBalanceLineDTO.java */
export interface PickupBalanceLineDTO {
  invoiceLineId?: number | null;
  productId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  unitCode?: string | null;
  invoiced?: number | null;
  credited?: number | null;
  picked?: number | null;
  balance?: number | null;
}

/** mz/multicore/erp/modules/pickup/dto/PickupContingencyIncidentDTO.java */
export interface PickupContingencyIncidentDTO {
  id?: number | null;
  accountId?: number | null;
  invoiceNumber?: string | null;
  clientName?: string | null;
  requestKey?: string | null;
  collectorName?: string | null;
  collectorDocument?: string | null;
  vehiclePlate?: string | null;
  notes?: string | null;
  offlineIssuedAt?: string | null;
  offlineIssuedBy?: string | null;
  reason?: string | null;
  status?: string | null;
  statusLabel?: string | null;
  createdAt?: string | null;
  createdBy?: string | null;
  lines?: PickupContingencyIncidentLineDTO[] | null;
  resolution?: string | null;
  resolutionLabel?: string | null;
  resolutionNote?: string | null;
  resolvedBy?: string | null;
  resolvedAt?: string | null;
  resolutionSlips?: string | null;
}

/** mz/multicore/erp/modules/pickup/dto/PickupContingencyIncidentLineDTO.java */
export interface PickupContingencyIncidentLineDTO {
  invoiceLineId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  unitCode?: string | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/pickup/model/PickupContingencyIncidentStatus.java */
export type PickupContingencyIncidentStatus = 'REVIEW_NEEDED' | 'RESOLVED';
export const PickupContingencyIncidentStatusValues = ['REVIEW_NEEDED', 'RESOLVED'] as const;

/** mz/multicore/erp/modules/pickup/model/PickupIncidentResolution.java */
export type PickupIncidentResolution = 'ACCEPTED' | 'CHARGED_DIFFERENCE' | 'VOIDED';
export const PickupIncidentResolutionValues = ['ACCEPTED', 'CHARGED_DIFFERENCE', 'VOIDED'] as const;

/** mz/multicore/erp/modules/onlineshop/dto/PlaceOnlineShopOrderRequest.java */
export interface PlaceOnlineShopOrderRequest {
  customerName?: string | null;
  phone?: string | null;
  nuit?: string | null;
  fulfilment?: OnlineShopFulfilment | null;
  pickupWarehouseId?: number | null;
  deliveryZone?: string | null;
  deliveryAddress?: string | null;
  notes?: string | null;
  lines?: OnlineShopOrderLineRequest[] | null;
  website?: string | null;
}

/** mz/multicore/erp/modules/productionplan/dto/PlanLineRequest.java */
export interface PlanLineRequest {
  bomId?: number | null;
  plannedQty?: number | null;
}

/** mz/multicore/erp/modules/platform/dto/PlatformCompanyDTO.java */
export interface PlatformCompanyDTO {
  id?: number | null;
  name?: string | null;
  taxId?: string | null;
  email?: string | null;
  address?: string | null;
  phone?: string | null;
  hasLogo: boolean;
  active: boolean;
  userCount: number;
  profile?: CompanyProfile | null;
}

/** mz/multicore/erp/modules/platform/dto/PlatformUserDTO.java */
export interface PlatformPlatformUserDTOCompanyRoleDTO {
  companyId?: number | null;
  companyName?: string | null;
  role?: string | null;
}

/** mz/multicore/erp/modules/platform/dto/PlatformUserDTO.java */
export interface PlatformUserDTO {
  id?: number | null;
  username?: string | null;
  name?: string | null;
  role?: string | null;
  active: boolean;
  platformAdmin: boolean;
  companies?: PlatformPlatformUserDTOCompanyRoleDTO[] | null;
}

/** mz/multicore/erp/modules/portal/dto/PortalOpenTillDTO.java */
export interface PortalOpenTillDTO {
  sessionId?: number | null;
  operator?: string | null;
  openedAt?: string | null;
}

/** mz/multicore/erp/modules/portal/dto/PortalOverdueClientDTO.java */
export interface PortalOverdueClientDTO {
  clientId?: number | null;
  clientName?: string | null;
  amount?: number | null;
  invoices: number;
  maxDaysOverdue: number;
}

/** mz/multicore/erp/modules/portal/dto/PortalStoreSalesDTO.java */
export interface PortalStoreSalesDTO {
  store?: string | null;
  today?: number | null;
  month?: number | null;
}

/** mz/multicore/erp/modules/portal/dto/PortalSummaryDTO.java */
export interface PortalSummaryDTO {
  date?: string | null;
  salesToday?: number | null;
  salesMonth?: number | null;
  salesByStore?: PortalStoreSalesDTO[] | null;
  openTills?: PortalOpenTillDTO[] | null;
  lowStock?: LowStockAlertDTO[] | null;
  overdueTotal?: number | null;
  overdueClients?: PortalOverdueClientDTO[] | null;
  pendingApprovals: number;
}

/** mz/multicore/erp/modules/comercial/dto/POSCatalogItemDTO.java */
export interface POSCatalogItemDTO {
  product?: ProductDTO | null;
  sellable: boolean;
  stockQuantity?: number | null;
}

/** mz/multicore/erp/modules/pos/dto/POSCheckoutLineRequest.java */
export interface POSCheckoutLineRequest {
  productId?: number | null;
  quantity?: number | null;
  discountPercentage?: number | null;
  batchNumber?: string | null;
  serialNumber?: string | null;
  unitPrice?: number | null;
  weightSource?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/POSCheckoutRequest.java */
export interface POSCheckoutRequest {
  operator?: string | null;
  companyId?: number | null;
  clientId?: number | null;
  walkInName?: string | null;
  warehouseId?: number | null;
  treasuryAccountId?: number | null;
  lines?: POSCheckoutLineRequest[] | null;
  payments?: PosPaymentRequest[] | null;
  contingencyReference?: string | null;
  quotationId?: number | null;
  discountAuthorization?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/PosContingencyStatus.java */
export type PosContingencyStatus = 'PENDING_SYNC' | 'SYNCED' | 'REVISION_NEEDED';
export const PosContingencyStatusValues = ['PENDING_SYNC', 'SYNCED', 'REVISION_NEEDED'] as const;

/** mz/multicore/erp/modules/pos/dto/PosOwnSalesDTO.java */
export interface PosOwnSalesDTO {
  totalSales?: number | null;
  saleCount: number;
}

/** mz/multicore/erp/modules/pos/dto/PosPaymentAccountDTO.java */
export interface PosPaymentAccountDTO {
  id?: number | null;
  name?: string | null;
  accountType?: TreasuryAccountType | null;
}

/** mz/multicore/erp/modules/pos/dto/PosPaymentRequest.java */
export interface PosPaymentRequest {
  method?: string | null;
  amount?: number | null;
  tenderedAmount?: number | null;
  reference?: string | null;
  treasuryAccountId?: number | null;
  idempotencyKey?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/POSReturnRequest.java */
export interface POSReturnRequest {
  operator?: string | null;
  companyId?: number | null;
  invoiceId?: number | null;
  warehouseId?: number | null;
  reason?: string | null;
  refundMethod?: string | null;
  treasuryAccountId?: number | null;
  lines?: CreateCreditNoteLineRequest[] | null;
  idempotencyKey?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/POSReturnResultDTO.java */
export interface POSReturnResultDTO {
  creditNote?: CreditNoteDTO | null;
  voucher?: StoreVoucherDTO | null;
  message?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/PosSalePaymentSummaryDTO.java */
export interface PosSalePaymentSummaryDTO {
  invoiceId?: number | null;
  tenderedAmount?: number | null;
  changeGiven?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/POSSalesSummaryDTO.java */
export interface POSSalesSummaryDTO {
  count: number;
  totalAmount?: number | null;
  previousCount?: number | null;
  previousTotalAmount?: number | null;
  countVariationPercent?: number | null;
  totalVariationPercent?: number | null;
}

/** mz/multicore/erp/modules/pos/dto/PosSessionSummaryDTO.java */
export interface PosSessionSummaryDTO {
  sessionId?: number | null;
  operator?: string | null;
  openDate?: string | null;
  closeDate?: string | null;
  status?: string | null;
  openingBalance?: number | null;
  expectedCash?: number | null;
  countedCash?: number | null;
  difference?: number | null;
  totalSalesAmount?: number | null;
  saleCount: number;
}

/** mz/multicore/erp/modules/butchery/dto/PostBreakdownRequest.java */
export interface PostBreakdownRequest {
  companyId?: number | null;
  warehouseId?: number | null;
  templateId?: number | null;
  sourceProductId?: number | null;
  inputKg?: number | null;
  inputCost?: number | null;
  reference?: string | null;
  notes?: string | null;
  lines?: BreakdownLineRequest[] | null;
  requestKey?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/PosZReportDTO.java */
export interface PosZReportDTO {
  sessionId?: number | null;
  operator?: string | null;
  currentOperator?: string | null;
  openDate?: string | null;
  closeDate?: string | null;
  status?: string | null;
  openingBalance?: number | null;
  cashSales?: number | null;
  cardSales?: number | null;
  mpesaSales?: number | null;
  chequeSales?: number | null;
  creditSales?: number | null;
  totalSales?: number | null;
  suprimentos?: number | null;
  sangrias?: number | null;
  refunds?: number | null;
  expectedCash?: number | null;
  countedCash?: number | null;
  difference?: number | null;
  saleCount: number;
  refundsCount: number;
  closingNotes?: string | null;
  cashBreakdownJson?: string | null;
  shiftReconciliations?: ShiftReconciliationDTO[] | null;
  counterReceipts?: number | null;
}

/** mz/multicore/erp/modules/pricing/dto/PriceListDTO.java */
export interface PriceListDTO {
  id?: number | null;
  companyId?: number | null;
  code?: string | null;
  name?: string | null;
  description?: string | null;
  validFrom?: string | null;
  validTo?: string | null;
  active: boolean;
  itemCount: number;
  clientCount: number;
}

/** mz/multicore/erp/modules/pricing/dto/PriceListItemDTO.java */
export interface PriceListItemDTO {
  id?: number | null;
  priceListId?: number | null;
  productId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  baseUnitCode?: string | null;
  minQuantity?: number | null;
  price?: number | null;
  retailPrice?: number | null;
}

/** mz/multicore/erp/modules/inventory/dto/ProductBatchDTO.java */
export interface ProductBatchDTO {
  id?: number | null;
  productId?: number | null;
  sku?: string | null;
  productName?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  batchNumber?: string | null;
  expirationDate?: string | null;
  entryDate?: string | null;
  quantity?: number | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/ProductCategoryDTO.java */
export interface ProductCategoryDTO {
  id?: number | null;
  code?: string | null;
  name?: string | null;
  colorHex?: string | null;
  active: boolean;
}

/** mz/multicore/erp/modules/comercial/dto/ProductDTO.java */
export interface ProductDTO {
  id?: number | null;
  sku?: string | null;
  reference?: string | null;
  barcode?: string | null;
  name?: string | null;
  unitPrice?: number | null;
  purchasePrice?: number | null;
  minStock?: number | null;
  wholesalePrice?: number | null;
  wholesaleMinQty?: number | null;
  unitsPerBox: number;
  packagesPerBox: number;
  unitsPerPackage: number;
  saleType?: string | null;
  stockTracked: boolean;
  categoryId?: number | null;
  categoryName?: string | null;
  taxRateId?: number | null;
  taxRate?: number | null;
  taxRateLabel?: string | null;
  description?: string | null;
  image?: string | null;
  netUnitWeightKg?: number | null;
  grossUnitWeightKg?: number | null;
  version?: number | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  businessUnitCode?: string | null;
  tracksExpiry: boolean;
  shelfLifeDays?: number | null;
}

/** mz/multicore/erp/modules/manufacturing/dto/ProductionOrderDTO.java */
export interface ProductionOrderDTO {
  id?: number | null;
  companyId?: number | null;
  orderNumber?: string | null;
  bomId?: number | null;
  bomCode?: string | null;
  finishedProductId?: number | null;
  finishedProductSku?: string | null;
  finishedProductName?: string | null;
  plannedQuantity?: number | null;
  producedQuantity?: number | null;
  status?: ProductionOrderStatus | null;
  startDate?: string | null;
  plannedEndDate?: string | null;
  completionDate?: string | null;
  sourceWarehouseId?: number | null;
  targetWarehouseId?: number | null;
  totalProductionCost?: number | null;
  unitProductionCost?: number | null;
}

/** mz/multicore/erp/modules/manufacturing/model/ProductionOrderStatus.java */
export type ProductionOrderStatus = 'DRAFT' | 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
export const ProductionOrderStatusValues = ['DRAFT', 'PLANNED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'] as const;

/** mz/multicore/erp/modules/productionplan/dto/ProductionPlanDTO.java */
export interface ProductionPlanDTO {
  id?: number | null;
  planDate?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  status?: ProductionPlanStatus | null;
  notes?: string | null;
  lines?: ProductionPlanLineDTO[] | null;
  runs?: ProductionRunDTO[] | null;
  producedCost?: number | null;
  closedBy?: string | null;
}

/** mz/multicore/erp/modules/productionplan/dto/ProductionPlanLineDTO.java */
export interface ProductionPlanLineDTO {
  id?: number | null;
  bomId?: number | null;
  bomName?: string | null;
  productId?: number | null;
  productName?: string | null;
  plannedQty?: number | null;
  producedQty?: number | null;
  remainingQty?: number | null;
  leftoverQty?: number | null;
  lastUnitCost?: number | null;
  unitPrice?: number | null;
}

/** mz/multicore/erp/modules/productionplan/model/ProductionPlanStatus.java */
export type ProductionPlanStatus = 'OPEN' | 'CLOSED';
export const ProductionPlanStatusValues = ['OPEN', 'CLOSED'] as const;

/** mz/multicore/erp/modules/productionplan/dto/ProductionRunDTO.java */
export interface ProductionRunDTO {
  id?: number | null;
  lineId?: number | null;
  productName?: string | null;
  quantity?: number | null;
  batchNumber?: string | null;
  expirationDate?: string | null;
  ingredientCost?: number | null;
  totalCost?: number | null;
  unitCost?: number | null;
  createdBy?: string | null;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/productionplan/dto/ProductionSuggestionDTO.java */
export interface ProductionSuggestionDTO {
  bomId?: number | null;
  productId?: number | null;
  productName?: string | null;
  suggestedQty?: number | null;
  weeks: number;
}

/** mz/multicore/erp/modules/reports/dto/ProductMarginDTO.java */
export interface ProductMarginDTO {
  productId?: number | null;
  sku?: string | null;
  name?: string | null;
  revenue?: number | null;
  estimatedCost?: number | null;
  grossMargin?: number | null;
}

/** mz/multicore/erp/modules/units/dto/ProductUnitDTO.java */
export interface ProductUnitDTO {
  id?: number | null;
  unitCode?: string | null;
  unitName?: string | null;
  unitSymbol?: string | null;
  dimension?: string | null;
  factorToBase?: number | null;
  barcode?: string | null;
  sellable: boolean;
  purchasable: boolean;
  defaultSale: boolean;
  defaultPurchase: boolean;
  derived: boolean;
}

/** mz/multicore/erp/modules/units/dto/ProductUnitsDTO.java */
export interface ProductUnitsDTO {
  productId?: number | null;
  productName?: string | null;
  baseUnit?: UnitOfMeasureDTO | null;
  baseUnitLocked: boolean;
  baseUnitLockReason?: string | null;
  units?: ProductUnitDTO[] | null;
}

/** mz/multicore/erp/modules/projects/dto/ProjectStatementDTO.java */
export interface ProjectStatementDTO {
  project?: CustomerProjectDTO | null;
  lines?: ProjectStatementLineDTO[] | null;
  orderedTotal?: number | null;
  invoicedTotal?: number | null;
  outstanding?: number | null;
}

/** mz/multicore/erp/modules/projects/dto/ProjectStatementLineDTO.java */
export interface ProjectStatementLineDTO {
  orderId?: number | null;
  orderNumber?: string | null;
  orderDate?: string | null;
  orderStatus?: string | null;
  orderTotal?: number | null;
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  invoiceTotal?: number | null;
  outstanding?: number | null;
}

/** mz/multicore/erp/modules/promotions/dto/PromotionDTO.java */
export interface PromotionDTO {
  id?: number | null;
  name?: string | null;
  type?: string | null;
  productId?: number | null;
  productName?: string | null;
  categoryId?: number | null;
  categoryName?: string | null;
  percentValue?: number | null;
  buyQuantity?: number | null;
  payQuantity?: number | null;
  startDate?: string | null;
  endDate?: string | null;
  active: boolean;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
}

/** mz/multicore/erp/modules/currency/dto/ProposedExchangeRateDTO.java */
export interface ProposedExchangeRateDTO {
  currency?: string | null;
  documentDate?: string | null;
  rate?: number | null;
  rateDate?: string | null;
  manualRateRequired: boolean;
}

/** mz/multicore/erp/modules/purchases/dto/PurchaseDocumentPrintDTO.java */
export interface PurchaseDocumentPrintDTO {
  id?: number | null;
  companyId?: number | null;
  documentNumber?: string | null;
  documentDate?: string | null;
  supplierName?: string | null;
  supplierTaxId?: string | null;
  warehouseName?: string | null;
  currency?: string | null;
  baseCurrency?: string | null;
  exchangeRate?: number | null;
  subtotal?: number | null;
  taxAmount?: number | null;
  totalAmount?: number | null;
  baseTotalAmount?: number | null;
  lines?: PurchasesPurchaseDocumentPrintDTOLine[] | null;
}

/** mz/multicore/erp/modules/purchases/dto/PurchaseDTO.java */
export interface PurchaseDTO {
  id?: number | null;
  purchaseNumber?: string | null;
  supplierId?: number | null;
  supplierName?: string | null;
  warehouseId?: number | null;
  companyId?: number | null;
  totalAmount?: number | null;
  taxAmount?: number | null;
  amountPaid?: number | null;
  status?: string | null;
  purchaseDate?: string | null;
  lines?: PurchaseLineDTO[] | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  returnedAmount?: number | null;
  currency?: string | null;
  exchangeRate?: number | null;
  baseTotalAmount?: number | null;
  supplierInvoiceNumber?: string | null;
  supplierInvoiceDate?: string | null;
  dueDate?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/PurchaseLineDTO.java */
export interface PurchaseLineDTO {
  id?: number | null;
  productId?: number | null;
  productName?: string | null;
  sku?: string | null;
  quantity?: number | null;
  unitPrice?: number | null;
  taxRate?: number | null;
  lineTotal?: number | null;
  batchNumber?: string | null;
  expirationDate?: string | null;
  serialNumber?: string | null;
  returnedQuantity?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/PurchaseOrderDTO.java */
export interface PurchaseOrderDTO {
  id?: number | null;
  orderNumber?: string | null;
  supplierId?: number | null;
  supplierName?: string | null;
  warehouseId?: number | null;
  companyId?: number | null;
  expectedDate?: string | null;
  orderDate?: string | null;
  receivedAt?: string | null;
  totalAmount?: number | null;
  taxAmount?: number | null;
  status?: string | null;
  notes?: string | null;
  lines?: PurchaseOrderLineDTO[] | null;
  version: number;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  currency?: string | null;
  exchangeRate?: number | null;
  baseTotalAmount?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/PurchaseOrderLineDTO.java */
export interface PurchaseOrderLineDTO {
  id?: number | null;
  productId?: number | null;
  productName?: string | null;
  productSku?: string | null;
  quantity?: number | null;
  receivedQuantity?: number | null;
  unitPrice?: number | null;
  taxRate?: number | null;
  lineTotal?: number | null;
  batchNumber?: string | null;
  expirationDate?: string | null;
  serialNumber?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/CreateSupplierReturnRequest.java */
export interface PurchasesCreateSupplierReturnRequestLine {
  purchaseLineId?: number | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/PurchaseDocumentPrintDTO.java */
export interface PurchasesPurchaseDocumentPrintDTOLine {
  description?: string | null;
  quantity?: number | null;
  unitPrice?: number | null;
  taxRate?: number | null;
  lineTotal?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/ReceivePurchaseOrderRequest.java */
export interface PurchasesReceivePurchaseOrderRequestReceiveLine {
  lineId?: number | null;
  quantity?: number | null;
  damagedQuantity?: number | null;
  missingQuantity?: number | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/quality/dto/QualityKpiDTO.java */
export interface QualityKpiDTO {
  activeAssignmentsCount: number;
  expiringSoonCount: number;
  expiredCount: number;
  expiredWorkersCount: number;
  totalEquipmentsCount: number;
}

/** mz/multicore/erp/modules/comercial/dto/QuotationDTO.java */
export interface QuotationDTO {
  id?: number | null;
  quotationNumber?: string | null;
  quotationDate?: string | null;
  validUntil?: string | null;
  expired: boolean;
  daysUntilExpiry: number;
  companyId?: number | null;
  clientId?: number | null;
  clientName?: string | null;
  clientTaxId?: string | null;
  walkInName?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  totalBeforeTax?: number | null;
  taxAmount?: number | null;
  totalAmount?: number | null;
  status?: string | null;
  statusLabel?: string | null;
  paymentTerms?: string | null;
  deliveryTerms?: string | null;
  deliveryDays?: number | null;
  notes?: string | null;
  sentAt?: string | null;
  decidedAt?: string | null;
  decidedBy?: string | null;
  rejectionReason?: string | null;
  orderId?: number | null;
  orderNumber?: string | null;
  createdBy?: string | null;
  lines?: QuotationLineDTO[] | null;
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  version: number;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/QuotationLineDTO.java */
export interface QuotationLineDTO {
  id?: number | null;
  productId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  quantity?: number | null;
  unitPrice?: number | null;
  taxRate?: number | null;
  discountPercentage?: number | null;
  lineTotal?: number | null;
  unitsPerBox: number;
}

/** mz/multicore/erp/modules/comercial/dto/ReceiptDTO.java */
export interface ReceiptDTO {
  id?: number | null;
  receiptNumber?: string | null;
  invoiceNumber?: string | null;
  clientName?: string | null;
  amountPaid?: number | null;
  paymentMethod?: string | null;
  status?: string | null;
  receiptDate?: string | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
}

/** mz/multicore/erp/modules/advances/dto/ReceiveAdvanceRequest.java */
export interface ReceiveAdvanceRequest {
  companyId?: number | null;
  clientId?: number | null;
  warehouseId?: number | null;
  treasuryAccountId?: number | null;
  paymentMethod?: string | null;
  amount?: number | null;
  orderId?: number | null;
  notes?: string | null;
  requestKey?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/ReceivePurchaseOrderRequest.java */
export interface ReceivePurchaseOrderRequest {
  lines?: PurchasesReceivePurchaseOrderRequestReceiveLine[] | null;
  idempotencyKey?: string | null;
  supplierInvoiceNumber?: string | null;
  supplierInvoiceDate?: string | null;
  dueDate?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/ReceiveStockTransferRequest.java */
export interface ReceiveStockTransferRequest {
  notes?: string | null;
  lines?: InventoryReceiveStockTransferRequestReceiveLine[] | null;
  idempotencyKey?: string | null;
}

/** mz/multicore/erp/modules/fleet/dto/RecordFuelLogRequest.java */
export interface RecordFuelLogRequest {
  vehicleId?: number | null;
  logTimestamp?: string | null;
  odometerKm?: number | null;
  litersFilled?: number | null;
  pricePerLiter?: number | null;
  gasStationName?: string | null;
  driverName?: string | null;
}

/** mz/multicore/erp/modules/fleet/dto/RecordMaintenanceRequest.java */
export interface RecordMaintenanceRequest {
  vehicleId?: number | null;
  type?: MaintenanceType | null;
  serviceDate?: string | null;
  odometerKm?: number | null;
  workshop?: string | null;
  description?: string | null;
  cost?: number | null;
}

/** mz/multicore/erp/modules/subscription/dto/RecordPaymentRequest.java */
export interface RecordPaymentRequest {
  amount?: number | null;
  method?: string | null;
  paidAt?: string | null;
  periodStart?: string | null;
  periodEnd?: string | null;
  reference?: string | null;
  paymentDetails?: string | null;
  note?: string | null;
}

/** mz/multicore/erp/modules/returnables/dto/RecordReturnableRequest.java */
export interface RecordReturnableRequest {
  companyId?: number | null;
  clientId?: number | null;
  itemId?: number | null;
  warehouseId?: number | null;
  type?: ReturnableMovementType | null;
  quantity?: number | null;
  reference?: string | null;
  notes?: string | null;
  requestKey?: string | null;
}

/** mz/multicore/erp/modules/productionplan/dto/RecordRunRequest.java */
export interface RecordRunRequest {
  companyId?: number | null;
  planLineId?: number | null;
  quantity?: number | null;
  expirationDate?: string | null;
  requestKey?: string | null;
}

/** mz/multicore/erp/modules/recurring/dto/RecurringAutoBillingDTO.java */
export interface RecurringAutoBillingDTO {
  enabled: boolean;
  scheduleLabel?: string | null;
  lastRunAt?: string | null;
  lastRunSummary?: string | null;
}

/** mz/multicore/erp/modules/recurring/dto/RecurringContractDTO.java */
export interface RecurringContractDTO {
  id?: number | null;
  companyId?: number | null;
  contractNumber?: string | null;
  customerId?: number | null;
  customerName?: string | null;
  customerNuit?: string | null;
  description?: string | null;
  status?: ContractStatus | null;
  frequency?: BillingFrequency | null;
  billingDayOfMonth: number;
  fixedAmount?: number | null;
  startDate?: string | null;
  endDate?: string | null;
  nextBillingDate?: string | null;
  lastBilledDate?: string | null;
  autoRenew: boolean;
}

/** mz/multicore/erp/modules/dashboard/dto/OperationalPulseDTO.java */
export interface RecurringPulse {
  activeContracts: number;
  monthlyRecurringRevenue?: number | null;
  contractsDueBilling: number;
}

/** mz/multicore/erp/modules/advances/dto/RefundAdvanceRequest.java */
export interface RefundAdvanceRequest {
  companyId?: number | null;
  reason?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/RegisterMovementRequest.java */
export interface RegisterMovementRequest {
  productId?: number | null;
  warehouseId?: number | null;
  quantity?: number | null;
  movementType?: string | null;
  batchNumber?: string | null;
  serialNumber?: string | null;
  description?: string | null;
  expirationDate?: string | null;
  idempotencyKey?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/RegisterPackagedEntryRequest.java */
export interface RegisterPackagedEntryRequest {
  productId?: number | null;
  warehouseId?: number | null;
  boxes: number;
  packagesPerBox: number;
  unitsPerPackage: number;
  loosePackages: number;
  looseUnits: number;
  batchNumber?: string | null;
  serialNumber?: string | null;
  description?: string | null;
  expirationDate?: string | null;
  idempotencyKey?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/RegisterSiteReturnRequest.java */
export interface RegisterSiteReturnRequest {
  reason?: string | null;
  lines?: SiteReturnLineRequest[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/RejectionReasonRequest.java */
export interface RejectionReasonRequest {
  rejectionReason?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/RejectStockTransferRequest.java */
export interface RejectStockTransferRequest {
  rejectionReason?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/RenewContractRequest.java */
export interface RenewContractRequest {
  startDate?: string | null;
  endDate?: string | null;
  agreedSalary?: number | null;
  termReason?: string | null;
}

/** mz/multicore/erp/modules/accounting/dto/ReopenAccountingPeriodRequest.java */
export interface ReopenAccountingPeriodRequest {
  reason?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/ReorderSuggestionDTO.java */
export interface ReorderSuggestionDTO {
  productId?: number | null;
  sku?: string | null;
  name?: string | null;
  currentStock?: number | null;
  minStock?: number | null;
  unitsPerBox: number;
  suggestedBoxes?: number | null;
  suggestedUnits?: number | null;
  dailySalesRate?: number | null;
  daysRemaining?: number | null;
  urgencyStatus?: string | null;
  supplierId?: number | null;
  supplierName?: string | null;
  estimatedUnitPrice?: number | null;
  estimatedTotalCost?: number | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/ReprintAuthorizationRequest.java */
export interface ReprintAuthorizationRequest {
  approverUsername?: string | null;
  approverPassword?: string | null;
  reason?: string | null;
  terminalName?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/DiscountAuthorizationDTOs.java */
export interface Request {
  pin?: string | null;
  maxDiscountPercent?: number | null;
}

/** mz/multicore/erp/modules/users/dto/UserSecurityRequestsDTOs.java */
export interface ResetUserPasswordRequest {
  newPassword?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/ResolveDiscrepancyRequest.java */
export interface ResolveDiscrepancyRequest {
  resolutionNotes?: string | null;
}

/** mz/multicore/erp/modules/pricing/dto/ResolvedPriceDTO.java */
export interface ResolvedPriceDTO {
  productId?: number | null;
  clientId?: number | null;
  quantity?: number | null;
  unitPrice?: number | null;
  source?: string | null;
  priceListName?: string | null;
}

/** mz/multicore/erp/modules/pickup/dto/ResolvePickupIncidentRequest.java */
export interface ResolvePickupIncidentRequest {
  companyId?: number | null;
  decision?: PickupIncidentResolution | null;
  note?: string | null;
  invoiceId?: number | null;
}

/** mz/multicore/erp/modules/pos/dto/DiscountAuthorizationDTOs.java */
export interface Response {
  approved: boolean;
  managerName?: string | null;
  message?: string | null;
  token?: string | null;
}

/** mz/multicore/erp/modules/returnables/dto/ReturnableBalanceDTO.java */
export interface ReturnableBalanceDTO {
  clientId?: number | null;
  clientName?: string | null;
  itemId?: number | null;
  itemName?: string | null;
  balance?: number | null;
  value?: number | null;
  lastMovement?: string | null;
  daysOut: number;
}

/** mz/multicore/erp/modules/comercial/dto/ReturnableInvoiceLineDTO.java */
export interface ReturnableInvoiceLineDTO {
  invoiceLineId?: number | null;
  productId?: number | null;
  productCode?: string | null;
  productName?: string | null;
  unitPrice?: number | null;
  taxRate?: number | null;
  invoicedQuantity?: number | null;
  alreadyReturnedQuantity?: number | null;
  returnableQuantity?: number | null;
  boxes?: number | null;
  packsPerBox: number;
  unitsPerPack: number;
  batchNumber?: string | null;
  expiryDate?: string | null;
}

/** mz/multicore/erp/modules/returnables/dto/ReturnableItemDTO.java */
export interface ReturnableItemDTO {
  id?: number | null;
  productId?: number | null;
  productName?: string | null;
  sku?: string | null;
  chargeValue?: number | null;
  active: boolean;
  withClients?: number | null;
}

/** mz/multicore/erp/modules/returnables/dto/ReturnableMovementDTO.java */
export interface ReturnableMovementDTO {
  id?: number | null;
  createdAt?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  itemId?: number | null;
  itemName?: string | null;
  type?: ReturnableMovementType | null;
  quantity?: number | null;
  reference?: string | null;
  invoiceNumber?: string | null;
  notes?: string | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/returnables/model/ReturnableMovementType.java */
export type ReturnableMovementType = 'OUT' | 'IN' | 'CHARGED';
export const ReturnableMovementTypeValues = ['OUT', 'IN', 'CHARGED'] as const;

/** mz/multicore/erp/modules/comercial/dto/ReturnedQtyDTO.java */
export interface ReturnedQtyDTO {
  invoiceLineId?: number | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/bulkstock/dto/ReviewBulkMeasurementRequest.java */
export interface ReviewBulkMeasurementRequest {
  companyId?: number | null;
  reason?: string | null;
}

/** mz/multicore/erp/modules/fiscal/dto/SaftValidationResult.java */
export interface SaftValidationResult {
  xsdConfigured: boolean;
  valid: boolean;
  errors?: string[] | null;
  message?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/SalaryChangeDTO.java */
export interface SalaryChangeDTO {
  id?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  previousSalary?: number | null;
  newSalary?: number | null;
  difference?: number | null;
  effectiveDate?: string | null;
  reason?: string | null;
  reasonLabel?: string | null;
  jobTitle?: string | null;
  department?: string | null;
  approvedBy?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/performance/dto/SalesGoalBonusDTO.java */
export interface SalesGoalBonusDTO {
  id?: number | null;
  goalId?: number | null;
  goalName?: string | null;
  employeeId?: number | null;
  employeeName?: string | null;
  companyId?: number | null;
  calculatedAmount?: number | null;
  approvedAmount?: number | null;
  justification?: string | null;
  status?: BonusStatus | null;
  payslipId?: number | null;
  createdBy?: string | null;
  approvedBy?: string | null;
}

/** mz/multicore/erp/modules/performance/dto/SalesGoalDTO.java */
export interface SalesGoalDTO {
  id?: number | null;
  companyId?: number | null;
  name?: string | null;
  period?: GoalPeriod | null;
  periodStart?: string | null;
  periodEnd?: string | null;
  scope?: GoalScope | null;
  scopeRefId?: number | null;
  scopeLabel?: string | null;
  targetRevenue?: number | null;
  targetMargin?: number | null;
  targetMarginPct?: number | null;
  bonusType?: BonusType | null;
  bonusValue?: number | null;
  bonusCap?: number | null;
  status?: GoalStatus | null;
  autoApplyBonus: boolean;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/performance/dto/SalesGoalProgressDTO.java */
export interface SalesGoalProgressDTO {
  goalId?: number | null;
  goalName?: string | null;
  scope?: GoalScope | null;
  scopeLabel?: string | null;
  targetRevenue?: number | null;
  currentRevenue?: number | null;
  targetMargin?: number | null;
  currentMargin?: number | null;
  progressPct?: number | null;
  daysElapsed: number;
  daysTotal: number;
  projectedRevenue?: number | null;
  isOnTrack: boolean;
  bonusEstimate?: number | null;
  alertLevel?: AlertLevel | null;
}

/** mz/multicore/erp/modules/comercial/dto/SalesReturnWizardLineRequest.java */
export interface SalesReturnWizardLineRequest {
  invoiceLineId?: number | null;
  quantity?: number | null;
  restock: boolean;
}

/** mz/multicore/erp/modules/comercial/dto/SalesReturnWizardRequest.java */
export interface SalesReturnWizardRequest {
  invoiceId?: number | null;
  reason?: string | null;
  warehouseId?: number | null;
  autoApprove: boolean;
  description?: string | null;
  lines?: SalesReturnWizardLineRequest[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/SalesReturnWizardResultDTO.java */
export interface SalesReturnWizardResultDTO {
  creditNoteId?: number | null;
  creditNoteNumber?: string | null;
  invoiceId?: number | null;
  invoiceNumber?: string | null;
  status?: string | null;
  totalCredited?: number | null;
  restockedLinesCount: number;
  createdAt?: string | null;
  message?: string | null;
}

/** mz/multicore/erp/modules/reports/dto/SalesSummaryDTO.java */
export interface SalesSummaryDTO {
  count: number;
  totalAmount?: number | null;
}

/** mz/multicore/erp/modules/accounting/dto/SaveAccountRequest.java */
export interface SaveAccountRequest {
  code?: string | null;
  name?: string | null;
  nature?: AccountNature | null;
  postable: boolean;
}

/** mz/multicore/erp/modules/butchery/dto/SaveBreakdownTemplateRequest.java */
export interface SaveBreakdownTemplateRequest {
  id?: number | null;
  companyId?: number | null;
  name?: string | null;
  sourceProductId?: number | null;
  lossTolerancePct?: number | null;
  active: boolean;
  lines?: TemplateLineRequest[] | null;
}

/** mz/multicore/erp/modules/accounting/dto/SaveBudgetRequest.java */
export interface SaveBudgetRequest {
  year?: number | null;
  lines?: AccountingSaveBudgetRequestLine[] | null;
}

/** mz/multicore/erp/modules/bulkstock/dto/SaveBulkStockSettingRequest.java */
export interface SaveBulkStockSettingRequest {
  companyId?: number | null;
  productId?: number | null;
  tolerancePercent?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/SaveClientRequest.java */
export interface SaveClientRequest {
  name?: string | null;
  taxId?: string | null;
  email?: string | null;
  address?: string | null;
  paymentTermsDays?: number | null;
  creditLimit?: number | null;
}

/** mz/multicore/erp/modules/accounting/dto/SaveCostCenterRequest.java */
export interface SaveCostCenterRequest {
  code?: string | null;
  name?: string | null;
  active?: boolean | null;
}

/** mz/multicore/erp/modules/inventory/dto/SaveCountsRequest.java */
export interface SaveCountsRequest {
  counts?: CountEntry[] | null;
}

/** mz/multicore/erp/modules/projects/dto/SaveCustomerProjectRequest.java */
export interface SaveCustomerProjectRequest {
  id?: number | null;
  companyId?: number | null;
  clientId?: number | null;
  name?: string | null;
  address?: string | null;
  contact?: string | null;
  active: boolean;
}

/** mz/multicore/erp/modules/customorders/dto/SaveCustomOrderRequest.java */
export interface SaveCustomOrderRequest {
  companyId?: number | null;
  deliveryDate?: string | null;
  deliveryTime?: string | null;
  mode?: DeliveryMode | null;
  deliveryAddress?: string | null;
  contactPhone?: string | null;
  personalization?: string | null;
  imageBase64?: string | null;
  removeImage: boolean;
}

/** mz/multicore/erp/modules/hr/dto/SaveEmployeeDocumentRequest.java */
export interface SaveEmployeeDocumentRequest {
  employeeId?: number | null;
  documentType?: string | null;
  documentNumber?: string | null;
  issueDate?: string | null;
  expiryDate?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/SaveHrPolicyConfigRequest.java */
export interface SaveHrPolicyConfigRequest {
  name?: string | null;
  effectiveFrom?: string | null;
  effectiveTo?: string | null;
  vacationDaysYear1?: number | null;
  vacationDaysYear2?: number | null;
  vacationDaysYear3Plus?: number | null;
  irpsDeliveryDay?: number | null;
  inssDeliveryDay?: number | null;
  noticeDaysEmployee?: number | null;
  noticeDaysEmployer?: number | null;
  legalBasis?: string | null;
}

/** mz/multicore/erp/modules/expiry/dto/SaveMarkdownRuleRequest.java */
export interface SaveMarkdownRuleRequest {
  id?: number | null;
  companyId?: number | null;
  categoryId?: number | null;
  daysBefore: number;
  percent?: number | null;
  active: boolean;
}

/** mz/multicore/erp/modules/hr/dto/SaveOccupationalHealthExamRequest.java */
export interface SaveOccupationalHealthExamRequest {
  employeeId?: number | null;
  cardNumber?: string | null;
  examDate?: string | null;
  expiryDate?: string | null;
  fitnessResult?: string | null;
  providerId?: number | null;
  clinic?: string | null;
  doctorName?: string | null;
  restrictions?: string | null;
  notes?: string | null;
  cost?: number | null;
  invoiceNumber?: string | null;
  attachmentName?: string | null;
  attachmentData?: string | null;
}

/** mz/multicore/erp/modules/onlineshop/dto/SaveOnlineShopSettingsRequest.java */
export interface SaveOnlineShopSettingsRequest {
  enabled: boolean;
  publicCode?: string | null;
  pickupWarehouseIds?: number[] | null;
  deliveryZones?: OnlineShopDeliveryZoneDTO[] | null;
  contactPhone?: string | null;
  autoCancelDays?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/SaveOvertimeRateConfigRequest.java */
export interface SaveOvertimeRateConfigRequest {
  name?: string | null;
  effectiveFrom?: string | null;
  effectiveTo?: string | null;
  dayMultiplier?: number | null;
  nightMultiplier?: number | null;
  restDayMultiplier?: number | null;
  legalBasis?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/SavePayrollTaxConfigRequest.java */
export interface SavePayrollTaxConfigRequest {
  name?: string | null;
  effectiveFrom?: string | null;
  effectiveTo?: string | null;
  employeeInssRate?: number | null;
  employerInssRate?: number | null;
  legalBasis?: string | null;
  brackets?: BracketRequest[] | null;
  dependentReductions?: number[] | null;
}

/** mz/multicore/erp/modules/pricing/dto/SavePriceListItemRequest.java */
export interface SavePriceListItemRequest {
  companyId?: number | null;
  priceListId?: number | null;
  productId?: number | null;
  minQuantity?: number | null;
  price?: number | null;
}

/** mz/multicore/erp/modules/pricing/dto/SavePriceListRequest.java */
export interface SavePriceListRequest {
  id?: number | null;
  companyId?: number | null;
  code?: string | null;
  name?: string | null;
  description?: string | null;
  validFrom?: string | null;
  validTo?: string | null;
  active: boolean;
}

/** mz/multicore/erp/modules/productionplan/dto/SaveProductionPlanRequest.java */
export interface SaveProductionPlanRequest {
  companyId?: number | null;
  warehouseId?: number | null;
  planDate?: string | null;
  notes?: string | null;
  lines?: PlanLineRequest[] | null;
}

/** mz/multicore/erp/modules/units/dto/SaveProductUnitRequest.java */
export interface SaveProductUnitRequest {
  companyId?: number | null;
  productId?: number | null;
  unitCode?: string | null;
  factorToBase?: number | null;
  barcode?: string | null;
  sellable: boolean;
  purchasable: boolean;
  defaultSale: boolean;
  defaultPurchase: boolean;
}

/** mz/multicore/erp/modules/returnables/dto/SaveReturnableItemRequest.java */
export interface SaveReturnableItemRequest {
  companyId?: number | null;
  productId?: number | null;
  active: boolean;
}

/** mz/multicore/erp/modules/subscription/dto/SaveSubscriptionRequest.java */
export interface SaveSubscriptionRequest {
  plan?: string | null;
  monthlyPrice?: number | null;
  validUntil?: string | null;
}

/** mz/multicore/erp/modules/pos/scale/ScaleBarcode.java */
export interface ScaleBarcode {
  itemCode?: string | null;
  measure: number;
}

/** mz/multicore/erp/modules/comercial/dto/ScheduleDeliveryRequest.java */
export interface ScheduleDeliveryRequest {
  scheduledDate?: string | null;
  scheduledPeriod?: string | null;
  vehicleId?: number | null;
}

/** mz/multicore/erp/modules/weighbridge/dto/SecondWeighingRequest.java */
export interface SecondWeighingRequest {
  companyId?: number | null;
  weightKg?: number | null;
  fromScale: boolean;
  reference?: string | null;
}

/** mz/multicore/erp/modules/subscription/dto/SelfServiceSubscriptionPaymentRequest.java */
export interface SelfServiceSubscriptionPaymentRequest {
  plan?: string | null;
  months: number;
  paymentMethod?: string | null;
  phoneNumber?: string | null;
  reference?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/SendStatementEmailRequest.java */
export interface SendStatementEmailRequest {
  clientId?: number | null;
  recipientEmail?: string | null;
  subject?: string | null;
  messageNote?: string | null;
  startDate?: string | null;
  endDate?: string | null;
}

/** mz/multicore/erp/modules/customorders/dto/SendToPlanResultDTO.java */
export interface SendToPlanResultDTO {
  planned?: string[] | null;
  withoutRecipe?: string[] | null;
}

/** mz/multicore/erp/modules/printing/dto/SensitiveDocumentType.java */
export type SensitiveDocumentType = 'INVOICE' | 'RECEIPT' | 'CREDIT_NOTE' | 'DEBIT_NOTE' | 'DELIVERY_GUIDE' | 'REMITTANCE_GUIDE' | 'STOCK_TRANSFER' | 'STOCK_TRANSFER_PICKING' | 'ORDER' | 'ORDER_PICKING' | 'PAYSLIP' | 'EMPLOYMENT_CONTRACT' | 'TERMINATION_SETTLEMENT' | 'TERMINATION_CERTIFICATE' | 'STORE_VOUCHER' | 'POS_Z_REPORT';
export const SensitiveDocumentTypeValues = ['INVOICE', 'RECEIPT', 'CREDIT_NOTE', 'DEBIT_NOTE', 'DELIVERY_GUIDE', 'REMITTANCE_GUIDE', 'STOCK_TRANSFER', 'STOCK_TRANSFER_PICKING', 'ORDER', 'ORDER_PICKING', 'PAYSLIP', 'EMPLOYMENT_CONTRACT', 'TERMINATION_SETTLEMENT', 'TERMINATION_CERTIFICATE', 'STORE_VOUCHER', 'POS_Z_REPORT'] as const;

/** mz/multicore/erp/architecture/version/ServerVersionDTO.java */
export interface ServerVersionDTO {
  serverVersion?: string | null;
  minClientVersion?: string | null;
}

/** mz/multicore/erp/modules/units/dto/SetBaseUnitRequest.java */
export interface SetBaseUnitRequest {
  companyId?: number | null;
  productId?: number | null;
  unitCode?: string | null;
}

/** mz/multicore/erp/modules/variants/dto/SetFamilyPriceRequest.java */
export interface SetFamilyPriceRequest {
  companyId?: number | null;
  unitPrice?: number | null;
}

/** mz/multicore/erp/modules/users/dto/UserSecurityRequestsDTOs.java */
export interface SetManagerPinRequest {
  pin?: string | null;
}

/** mz/multicore/erp/modules/onlineshop/dto/SetOnlineShopPublicationRequest.java */
export interface SetOnlineShopPublicationRequest {
  published?: boolean | null;
}

/** mz/multicore/erp/modules/consignment/dto/SettleConsignmentRequest.java */
export interface SettleConsignmentRequest {
  companyId?: number | null;
  lines?: SettleLineRequest[] | null;
}

/** mz/multicore/erp/modules/consignment/dto/SettleLineRequest.java */
export interface SettleLineRequest {
  lineId?: number | null;
  returned?: number | null;
  damaged?: number | null;
}

/** mz/multicore/erp/architecture/quantity/LogisticsLoadCalculator.java */
export interface Share {
  lineWeightKg?: number | null;
  quantityPercentage?: number | null;
  weightPercentage?: number | null;
}

/** mz/multicore/erp/modules/pos/dto/ShiftHandoverRequest.java */
export interface ShiftHandoverRequest {
  sessionId?: number | null;
  outgoingOperator?: string | null;
  incomingOperator?: string | null;
  countedCash?: number | null;
  cashBreakdownJson?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/ShiftReconciliationDTO.java */
export interface ShiftReconciliationDTO {
  id?: number | null;
  sessionId?: number | null;
  outgoingOperator?: string | null;
  incomingOperator?: string | null;
  reconciledAt?: string | null;
  expectedCash?: number | null;
  countedCash?: number | null;
  difference?: number | null;
  cashBreakdownJson?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/SiteReturnDTO.java */
export interface SiteReturnDTO {
  id?: number | null;
  guideId?: number | null;
  guideNumber?: string | null;
  status?: string | null;
  statusLabel?: string | null;
  reason?: string | null;
  registeredAt?: string | null;
  registeredBy?: string | null;
  receivedAt?: string | null;
  receivedBy?: string | null;
  cancelReason?: string | null;
  cancelledAt?: string | null;
  cancelledBy?: string | null;
  creditNoteId?: number | null;
  creditNoteNumber?: string | null;
  creditNoteIssue?: string | null;
  lines?: SiteReturnLineDTO[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/SiteReturnLineDTO.java */
export interface SiteReturnLineDTO {
  guideLineId?: number | null;
  productId?: number | null;
  productName?: string | null;
  batchNumber?: string | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/comercial/dto/SiteReturnLineRequest.java */
export interface SiteReturnLineRequest {
  guideLineId?: number | null;
  quantity?: number | null;
}

/** mz/multicore/erp/modules/inventory/dto/StockAlertDTO.java */
export interface StockAlertDTO {
  productId?: number | null;
  sku?: string | null;
  name?: string | null;
  currentStock?: number | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/StockDTO.java */
export interface StockDTO {
  id?: number | null;
  productId?: number | null;
  sku?: string | null;
  reference?: string | null;
  barcode?: string | null;
  productName?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  quantity?: number | null;
  minStock?: number | null;
  categoryName?: string | null;
  unitPrice?: number | null;
  unitsPerBox: number;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  tracksExpiry: boolean;
}

/** mz/multicore/erp/modules/inventory/dto/StockMovementDTO.java */
export interface StockMovementDTO {
  id?: number | null;
  productId?: number | null;
  productName?: string | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  quantity?: number | null;
  movementType?: string | null;
  batchNumber?: string | null;
  serialNumber?: string | null;
  description?: string | null;
  movementDate?: string | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/StockTransferDTO.java */
export interface StockTransferDTO {
  id?: number | null;
  transferNumber?: string | null;
  transferDate?: string | null;
  companyId?: number | null;
  originWarehouseId?: number | null;
  originWarehouseName?: string | null;
  destinationWarehouseId?: number | null;
  destinationWarehouseName?: string | null;
  status?: string | null;
  responsible?: string | null;
  vehicle?: string | null;
  notes?: string | null;
  approvedBy?: string | null;
  approvedAt?: string | null;
  rejectionReason?: string | null;
  lines?: StockTransferLineDTO[] | null;
  orderId?: number | null;
  orderNumber?: string | null;
  driverName?: string | null;
  vehiclePlate?: string | null;
  version?: number | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  requiresReceipt: boolean;
  dispatchedAt?: string | null;
  receivedBy?: string | null;
  receivedAt?: string | null;
  receiptNotes?: string | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/StockTransferLineDTO.java */
export interface StockTransferLineDTO {
  id?: number | null;
  productId?: number | null;
  productSku?: string | null;
  reference?: string | null;
  barcode?: string | null;
  productName?: string | null;
  quantity?: number | null;
  batchNumber?: string | null;
  packagesPerBox?: number | null;
  unitsPerPackage?: number | null;
  unitPrice?: number | null;
  taxRate?: number | null;
  receivedQuantity?: number | null;
  returnedQuantity?: number | null;
  discrepancyReason?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/StockValuationDTO.java */
export interface StockValuationDTO {
  totalAtCost?: number | null;
}

/** mz/multicore/erp/modules/inventory/dto/StockWasteDTO.java */
export interface StockWasteDTO {
  id?: number | null;
  companyId?: number | null;
  warehouseId?: number | null;
  warehouseName?: string | null;
  productId?: number | null;
  productSku?: string | null;
  productName?: string | null;
  batchId?: number | null;
  batchNumber?: string | null;
  quantity?: number | null;
  unitCost?: number | null;
  totalCost?: number | null;
  reason?: WasteReason | null;
  status?: WasteStatus | null;
  notes?: string | null;
  registeredBy?: string | null;
  approvedBy?: string | null;
  createdAt?: string | null;
  approvedAt?: string | null;
  stockMovementId?: number | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
}

/** mz/multicore/erp/modules/monitoring/dto/StorageHealthDTO.java */
export interface StorageHealthDTO {
  totalBytes: number;
  freeBytes: number;
  usedBytes: number;
  usedPercent: number;
  storagePath?: string | null;
}

/** mz/multicore/erp/modules/reports/dto/StoreDashboardDTO.java */
export interface StoreDashboardDTO {
  date?: string | null;
  salesToday?: SalesSummaryDTO | null;
  topProductsToday?: TopProductDTO[] | null;
  lowStockAlerts?: LowStockAlertDTO[] | null;
  pendingApprovals: number;
  unpaidInvoicesAmount?: number | null;
  openTillSessions?: OpenTillSessionDTO[] | null;
}

/** mz/multicore/erp/modules/pos/dto/StoreVoucherDTO.java */
export interface StoreVoucherDTO {
  id?: number | null;
  code?: string | null;
  initialAmount?: number | null;
  remainingAmount?: number | null;
  companyId?: number | null;
  clientId?: number | null;
  clientName?: string | null;
  creditNoteId?: number | null;
  creditNoteNumber?: string | null;
  issuedAt?: string | null;
  expiresAt?: string | null;
  status?: string | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/subscription/dto/SubscriptionDTO.java */
export interface SubscriptionDTO {
  companyId?: number | null;
  companyName?: string | null;
  companyActive: boolean;
  hasSubscription: boolean;
  plan?: string | null;
  planLabel?: string | null;
  status?: string | null;
  statusLabel?: string | null;
  startDate?: string | null;
  validUntil?: string | null;
  monthlyPrice?: number | null;
  paymentCount: number;
}

/** mz/multicore/erp/modules/subscription/dto/SubscriptionNoticeDTO.java */
export interface SubscriptionNoticeDTO {
  sent: boolean;
  recipient?: string | null;
  message?: string | null;
}

/** mz/multicore/erp/modules/subscription/dto/SubscriptionPaymentDTO.java */
export interface SubscriptionPaymentDTO {
  id?: number | null;
  amount?: number | null;
  method?: string | null;
  methodLabel?: string | null;
  paidAt?: string | null;
  periodStart?: string | null;
  periodEnd?: string | null;
  reference?: string | null;
  paymentDetails?: string | null;
  note?: string | null;
}

/** mz/multicore/erp/modules/subscription/dto/SubscriptionPaymentResultDTO.java */
export interface SubscriptionPaymentResultDTO {
  success: boolean;
  message?: string | null;
  transactionId?: string | null;
  subscription?: MySubscriptionDTO | null;
}

/** mz/multicore/erp/modules/subscription/dto/SubscriptionPlanDetailDTO.java */
export interface SubscriptionPlanDetailDTO {
  plan?: string | null;
  label?: string | null;
  monthlyPrice?: number | null;
  description?: string | null;
}

/** mz/multicore/erp/modules/monitoring/dto/SubsystemStatusDTO.java */
export interface SubsystemStatusDTO {
  name?: string | null;
  status?: string | null;
  latencyMs: number;
  details?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/SupplierAgingDTO.java */
export interface SupplierAgingDTO {
  supplierId?: number | null;
  supplierName?: string | null;
  supplierTaxId?: string | null;
  corrente?: number | null;
  ate30?: number | null;
  de31a60?: number | null;
  de61a90?: number | null;
  maisDe90?: number | null;
  total?: number | null;
  overdue?: number | null;
  oldestDueDate?: string | null;
  maxDaysOverdue: number;
}

/** mz/multicore/erp/modules/purchases/dto/SupplierDiscrepancyDTO.java */
export interface SupplierDiscrepancyDTO {
  supplierId?: number | null;
  supplierName?: string | null;
  occurrences: number;
  damagedQuantity?: number | null;
  missingQuantity?: number | null;
  damagedAmount?: number | null;
  missingAmount?: number | null;
  totalAmount?: number | null;
  openAmount?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/SupplierDTO.java */
export interface SupplierDTO {
  id?: number | null;
  name?: string | null;
  taxId?: string | null;
  email?: string | null;
  address?: string | null;
  phone?: string | null;
  contactPerson?: string | null;
  active: boolean;
  companyId?: number | null;
  version?: number | null;
  paymentTermDays: number;
}

/** mz/multicore/erp/modules/purchases/dto/SupplierInvoiceInput.java */
export interface SupplierInvoiceInput {
  number?: string | null;
  date?: string | null;
  dueDate?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/SupplierReturnDTO.java */
export interface SupplierReturnDTO {
  id?: number | null;
  returnNumber?: string | null;
  purchaseId?: number | null;
  purchaseNumber?: string | null;
  supplierName?: string | null;
  returnDate?: string | null;
  netAmount?: number | null;
  taxAmount?: number | null;
  totalAmount?: number | null;
  reason?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/SupplierStatementDTO.java */
export interface SupplierStatementDTO {
  supplierId?: number | null;
  supplierName?: string | null;
  supplierTaxId?: string | null;
  address?: string | null;
  email?: string | null;
  phone?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  openingBalance?: number | null;
  totalDebits?: number | null;
  totalCredits?: number | null;
  closingBalance?: number | null;
  lines?: SupplierStatementLineDTO[] | null;
  outstandingByCurrency?: CurrencyBalanceDTO[] | null;
}

/** mz/multicore/erp/modules/purchases/dto/SupplierStatementLineDTO.java */
export interface SupplierStatementLineDTO {
  date?: string | null;
  documentType?: string | null;
  documentNumber?: string | null;
  description?: string | null;
  reference?: string | null;
  debit?: number | null;
  credit?: number | null;
  runningBalance?: number | null;
  businessUnitId?: number | null;
  businessUnitName?: string | null;
  currency?: string | null;
  exchangeRate?: number | null;
  documentAmount?: number | null;
}

/** mz/multicore/erp/modules/support/dto/CreateTicketRequest.java */
export interface SupportCreateTicketRequest {
  subject?: string | null;
  description?: string | null;
  priority?: string | null;
}

/** mz/multicore/erp/modules/support/dto/SupportMessageDTO.java */
export interface SupportMessageDTO {
  id?: number | null;
  author?: string | null;
  fromSuperAdmin: boolean;
  body?: string | null;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/support/dto/SupportTicketDTO.java */
export interface SupportSupportTicketDTO {
  id?: number | null;
  companyId?: number | null;
  companyName?: string | null;
  subject?: string | null;
  description?: string | null;
  status?: string | null;
  statusLabel?: string | null;
  priority?: string | null;
  priorityLabel?: string | null;
  assignee?: string | null;
  createdBy?: string | null;
  createdAt?: string | null;
  updatedAt?: string | null;
  messageCount: number;
}

/** mz/multicore/erp/modules/monitoring/dto/SystemAlertIncidentDTO.java */
export interface SystemAlertIncidentDTO {
  incidentId?: string | null;
  subsystem?: string | null;
  tenantName?: string | null;
  severity?: string | null;
  message?: string | null;
  timestamp?: string | null;
  resolved: boolean;
}

/** mz/multicore/erp/modules/monitoring/dto/SystemAlertTestResultDTO.java */
export interface SystemAlertTestResultDTO {
  channel?: string | null;
  success: boolean;
  message?: string | null;
  timestamp?: string | null;
}

/** mz/multicore/erp/modules/monitoring/dto/SystemDiagnosticsExportDTO.java */
export interface SystemDiagnosticsExportDTO {
  healthSnapshot?: SystemHealthDTO | null;
  runtimeEnvironment?: Record<string, string> | null;
  recentAuditHighlights?: string[] | null;
  generatedAt?: string | null;
  reportFormattedText?: string | null;
}

/** mz/multicore/erp/modules/monitoring/dto/SystemHealthDTO.java */
export interface SystemHealthDTO {
  overallStatus?: string | null;
  uptimeSeconds: number;
  serverVersion?: string | null;
  javaVersion?: string | null;
  osName?: string | null;
  database?: DatabaseHealthDTO | null;
  storage?: StorageHealthDTO | null;
  memory?: MemoryHealthDTO | null;
  threadPool?: ThreadPoolHealthDTO | null;
  subsystems?: SubsystemStatusDTO[] | null;
  timestamp?: string | null;
}

/** mz/multicore/erp/modules/printing/dto/TableExportRequest.java */
export interface TableExportRequest {
  title?: string | null;
  headers?: string[] | null;
  rows?: string[][] | null;
}

/** mz/multicore/erp/modules/fiscal/dto/TaxRateDTO.java */
export interface TaxRateDTO {
  id?: number | null;
  code?: string | null;
  name?: string | null;
  type?: string | null;
  rate?: number | null;
  legalBasis?: string | null;
  active: boolean;
}

/** mz/multicore/erp/modules/butchery/dto/TemplateLineRequest.java */
export interface TemplateLineRequest {
  productId?: number | null;
  expectedYieldPct?: number | null;
}

/** mz/multicore/erp/modules/monitoring/dto/TenantHealthDTO.java */
export interface TenantHealthDTO {
  companyId?: number | null;
  companyName?: string | null;
  companyNuit?: string | null;
  status?: string | null;
  activeUsers: number;
  lastBackupStatus?: string | null;
  pendingAnomaliesCount: number;
  lastActivityAt?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/TerminationDTO.java */
export interface TerminationDTO {
  id?: number | null;
  settlementNumber?: string | null;
  employeeId?: number | null;
  employeeName?: string | null;
  contractId?: number | null;
  contractNumber?: string | null;
  terminationDate?: string | null;
  reason?: string | null;
  reasonLabel?: string | null;
  noticeServed: boolean;
  totalEarnings?: number | null;
  totalDeductions?: number | null;
  netAmount?: number | null;
  status?: string | null;
  statusLabel?: string | null;
  paymentDate?: string | null;
  notes?: string | null;
  lines?: TerminationLineDTO[] | null;
  warnings?: string[] | null;
}

/** mz/multicore/erp/modules/hr/dto/TerminationDTO.java */
export interface TerminationLineDTO {
  description?: string | null;
  amount?: number | null;
  earning: boolean;
}

/** mz/multicore/erp/modules/hr/dto/ThirteenthMonthDTO.java */
export interface ThirteenthMonthDTO {
  year: number;
  total?: number | null;
  lines?: ThirteenthMonthLineDTO[] | null;
}

/** mz/multicore/erp/modules/hr/dto/ThirteenthMonthDTO.java */
export interface ThirteenthMonthLineDTO {
  employeeId?: number | null;
  employeeNumber?: string | null;
  employeeName?: string | null;
  baseSalary?: number | null;
  monthsWorked: number;
  amount?: number | null;
}

/** mz/multicore/erp/modules/monitoring/dto/ThreadPoolHealthDTO.java */
export interface ThreadPoolHealthDTO {
  liveThreads: number;
  peakThreads: number;
  totalStartedThreads: number;
  daemonThreads: number;
}

/** mz/multicore/erp/modules/pos/dto/TillMovementDTO.java */
export interface TillMovementDTO {
  id?: number | null;
  sessionId?: number | null;
  movementType?: string | null;
  amount?: number | null;
  description?: string | null;
  movementDate?: string | null;
}

/** mz/multicore/erp/modules/pos/dto/TillSessionDTO.java */
export interface TillSessionDTO {
  id?: number | null;
  operator?: string | null;
  currentOperator?: string | null;
  companyId?: number | null;
  openingBalance?: number | null;
  closingBalanceExpected?: number | null;
  closingBalanceReal?: number | null;
  difference?: number | null;
  openDate?: string | null;
  closeDate?: string | null;
  status?: string | null;
  closingNotes?: string | null;
  cashBreakdownJson?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/TimeEntryDTO.java */
export interface TimeEntryDTO {
  id?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  entryDate?: string | null;
  checkIn?: string | null;
  checkOut?: string | null;
  breakMinutes: number;
  workedHours?: number | null;
  crossesMidnight: boolean;
  source?: string | null;
  sourceLabel?: string | null;
  recordedBy?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/TimeSheetDTO.java */
export interface TimeSheetDTO {
  year: number;
  month: number;
  status?: string | null;
  statusLabel?: string | null;
  closed: boolean;
  closedBy?: string | null;
  lines?: TimeSheetLineDTO[] | null;
}

/** mz/multicore/erp/modules/hr/dto/TimeSheetDTO.java */
export interface TimeSheetLineDTO {
  employeeId?: number | null;
  employeeName?: string | null;
  expectedDays: number;
  workedDays: number;
  missingDays: number;
  expectedHours?: number | null;
  workedHours?: number | null;
  normalHours?: number | null;
  overtimeDayHours?: number | null;
  overtimeNightHours?: number | null;
  restDayHours?: number | null;
  lateArrivals: number;
}

/** mz/multicore/erp/modules/users/dto/UserSecurityRequestsDTOs.java */
export interface ToggleUserStatusRequest {
  active: boolean;
}

/** mz/multicore/erp/modules/reports/dto/TopProductDTO.java */
export interface TopProductDTO {
  productId?: number | null;
  sku?: string | null;
  name?: string | null;
  quantitySold?: number | null;
  revenue?: number | null;
}

/** mz/multicore/erp/modules/financeira/dto/TreasuryAccountDTO.java */
export interface TreasuryAccountDTO {
  id?: number | null;
  name?: string | null;
  accountNumber?: string | null;
  accountType?: TreasuryAccountType | null;
  balance?: number | null;
}

/** mz/multicore/erp/modules/financeira/model/TreasuryAccountType.java */
export type TreasuryAccountType = 'CASH' | 'BANK';
export const TreasuryAccountTypeValues = ['CASH', 'BANK'] as const;

/** mz/multicore/erp/modules/financeira/dto/TreasuryTransactionDTO.java */
export interface TreasuryTransactionDTO {
  id?: number | null;
  accountId?: number | null;
  accountName?: string | null;
  transactionType?: string | null;
  amount?: number | null;
  description?: string | null;
  transactionDate?: string | null;
}

/** mz/multicore/erp/modules/accounting/dto/TrialBalanceDTO.java */
export interface TrialBalanceDTO {
  from?: string | null;
  to?: string | null;
  lines?: TrialBalanceLineDTO[] | null;
  totalDebit?: number | null;
  totalCredit?: number | null;
  balanced: boolean;
}

/** mz/multicore/erp/modules/accounting/dto/TrialBalanceLineDTO.java */
export interface TrialBalanceLineDTO {
  accountCode?: string | null;
  accountName?: string | null;
  classLabel?: string | null;
  nature?: AccountNature | null;
  totalDebit?: number | null;
  totalCredit?: number | null;
  balance?: number | null;
}

/** mz/multicore/erp/architecture/security/dto/AuthDTOs.java */
export interface TwoFactorCodeRequest {
  code?: string | null;
}

/** mz/multicore/erp/architecture/security/dto/AuthDTOs.java */
export interface TwoFactorSetup {
  secret?: string | null;
  otpauthUri?: string | null;
}

/** mz/multicore/erp/modules/units/dto/UnitBarcodeItemDTO.java */
export interface UnitBarcodeItemDTO {
  item?: POSCatalogItemDTO | null;
  unitCode?: string | null;
  unitName?: string | null;
  factorToBase?: number | null;
}

/** mz/multicore/erp/modules/units/dto/UnitConversionDTO.java */
export interface UnitConversionDTO {
  productId?: number | null;
  unitCode?: string | null;
  quantity?: number | null;
  factorToBase?: number | null;
  baseUnitCode?: string | null;
  baseQuantity?: number | null;
}

/** mz/multicore/erp/modules/units/model/UnitDimension.java */
export type UnitDimension = 'COUNT' | 'MASS' | 'VOLUME' | 'LENGTH' | 'AREA' | 'PACKAGE';
export const UnitDimensionValues = ['COUNT', 'MASS', 'VOLUME', 'LENGTH', 'AREA', 'PACKAGE'] as const;

/** mz/multicore/erp/modules/units/dto/UnitOfMeasureDTO.java */
export interface UnitOfMeasureDTO {
  id?: number | null;
  code?: string | null;
  name?: string | null;
  symbol?: string | null;
  dimension?: string | null;
  dimensionLabel?: string | null;
  dimensionFactor?: number | null;
  decimals: number;
  system: boolean;
}

/** mz/multicore/erp/modules/approvals/dto/UpdateApprovalLimitsRequest.java */
export interface UpdateApprovalLimitsRequest {
  autoApproveLimit?: number | null;
  managerLimit?: number | null;
}

/** mz/multicore/erp/modules/purchases/dto/UpdateBusinessUnitRequest.java */
export interface UpdateBusinessUnitRequest {
  code?: string | null;
  name?: string | null;
  supplierId?: number | null;
  description?: string | null;
  active?: boolean | null;
}

/** mz/multicore/erp/modules/activity/dto/UpdateCompanyActivityRequest.java */
export interface UpdateCompanyActivityRequest {
  companyId?: number | null;
  profiles?: string[] | null;
  hiddenModules?: string[] | null;
}

/** mz/multicore/erp/modules/platform/dto/UpdateCompanyRequest.java */
export interface UpdateCompanyRequest {
  name?: string | null;
  email?: string | null;
  address?: string | null;
  phone?: string | null;
  profile?: CompanyProfile | null;
}

/** mz/multicore/erp/modules/authorization/dto/UpdateCompanyRoleRequest.java */
export interface UpdateCompanyRoleRequest {
  name?: string | null;
  permissions?: string[] | null;
}

/** mz/multicore/erp/modules/crm/dto/UpdateCrmSettingsRequest.java */
export interface UpdateCrmSettingsRequest {
  hourlyRate?: number | null;
}

/** mz/multicore/erp/modules/inventory/dto/UpdateInventoryItemCountRequest.java */
export interface UpdateInventoryItemCountRequest {
  itemId?: number | null;
  countedQuantity?: number | null;
  barcode?: string | null;
  incrementMode: boolean;
  notes?: string | null;
}

/** mz/multicore/erp/modules/comercial/dto/UpdateOrderRequest.java */
export interface UpdateOrderRequest {
  version?: number | null;
  clientId?: number | null;
  walkInName?: string | null;
  warehouseId?: number | null;
  destinationWarehouseId?: number | null;
  lines?: CreateInvoiceLineRequest[] | null;
  notes?: string | null;
  paymentTerms?: string | null;
}

/** mz/multicore/erp/modules/platform/dto/UpdatePlatformUserRequest.java */
export interface UpdatePlatformUserRequest {
  name?: string | null;
}

/** mz/multicore/erp/modules/purchases/dto/UpdatePurchaseOrderRequest.java */
export interface UpdatePurchaseOrderRequest {
  version?: number | null;
  supplierId?: number | null;
  warehouseId?: number | null;
  expectedDate?: string | null;
  notes?: string | null;
  lines?: CreatePurchaseOrderLineRequest[] | null;
}

/** mz/multicore/erp/modules/comercial/dto/UpdateQuotationRequest.java */
export interface UpdateQuotationRequest {
  version?: number | null;
  clientId?: number | null;
  walkInName?: string | null;
  warehouseId?: number | null;
  validityDays?: number | null;
  paymentTerms?: string | null;
  deliveryTerms?: string | null;
  deliveryDays?: number | null;
  notes?: string | null;
  lines?: CreateQuotationLineRequest[] | null;
}

/** mz/multicore/erp/modules/recurring/dto/UpdateRecurringAutoBillingRequest.java */
export interface UpdateRecurringAutoBillingRequest {
  enabled: boolean;
}

/** mz/multicore/erp/modules/performance/dto/UpdateSalesGoalRequest.java */
export interface UpdateSalesGoalRequest {
  name?: string | null;
  targetRevenue?: number | null;
  targetMargin?: number | null;
  targetMarginPct?: number | null;
  bonusType?: BonusType | null;
  bonusValue?: number | null;
  bonusCap?: number | null;
  autoApplyBonus?: boolean | null;
  status?: GoalStatus | null;
}

/** mz/multicore/erp/modules/fleet/dto/UpdateServicePlanRequest.java */
export interface UpdateServicePlanRequest {
  intervalKm?: number | null;
  intervalDays?: number | null;
}

/** mz/multicore/erp/modules/inventory/dto/UpdateStockTransferRequest.java */
export interface UpdateStockTransferRequest {
  version?: number | null;
  originWarehouseId?: number | null;
  destinationWarehouseId?: number | null;
  responsible?: string | null;
  vehicle?: string | null;
  notes?: string | null;
  lines?: CreateStockTransferLineRequest[] | null;
  driverName?: string | null;
  vehiclePlate?: string | null;
  requiresReceipt?: boolean | null;
}

/** mz/multicore/erp/modules/crm/dto/UpdateTicketRequest.java */
export interface UpdateTicketRequest {
  priority?: string | null;
  assignedTechnician?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/UpdateWarehouseRequest.java */
export interface UpdateWarehouseRequest {
  name?: string | null;
  warehouseNumber?: string | null;
  capacity?: number | null;
  location?: string | null;
  type?: WarehouseType | null;
  allowsSales: boolean;
  manager?: string | null;
  phone?: string | null;
}

/** mz/multicore/erp/modules/crm/dto/UpdateWorkSheetRequest.java */
export interface UpdateWorkSheetRequest {
  technicianName?: string | null;
  hoursWorked?: number | null;
  description?: string | null;
  partsUsed?: string | null;
  partsCost?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/UpsertEmployeeRequest.java */
export interface UpsertEmployeeRequest {
  employeeNumber?: string | null;
  name?: string | null;
  email?: string | null;
  phone?: string | null;
  photo?: string | null;
  taxId?: string | null;
  inssNumber?: string | null;
  dependentsCount: number;
  department?: string | null;
  role?: string | null;
  baseSalary?: number | null;
  hireDate?: string | null;
  contractEndDate?: string | null;
  username?: string | null;
  bankName?: string | null;
  bankAccount?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/VacationAllowanceDTO.java */
export interface VacationAllowanceDTO {
  vacationId?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  days: number;
  dailyRate?: number | null;
  amount?: number | null;
}

/** mz/multicore/erp/modules/hr/dto/VacationDecisionRequest.java */
export interface VacationDecisionRequest {
  approve?: boolean | null;
  rejectionReason?: string | null;
}

/** mz/multicore/erp/modules/hr/dto/VacationDTO.java */
export interface VacationDTO {
  id?: number | null;
  employeeId?: number | null;
  employeeName?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  totalDays: number;
  yearReference: number;
  status?: string | null;
  notes?: string | null;
  decisionBy?: string | null;
  decisionAt?: string | null;
  rejectionReason?: string | null;
}

/** mz/multicore/erp/modules/variants/dto/VariantDTO.java */
export interface VariantDTO {
  id?: number | null;
  productId?: number | null;
  sku?: string | null;
  name?: string | null;
  value1?: string | null;
  value2?: string | null;
  unitPrice?: number | null;
  stock?: number | null;
}

/** mz/multicore/erp/modules/variants/dto/VariantFamilyDTO.java */
export interface VariantFamilyDTO {
  id?: number | null;
  name?: string | null;
  skuPrefix?: string | null;
  attribute1?: string | null;
  attribute2?: string | null;
  templateProductId?: number | null;
  templateProductName?: string | null;
  active: boolean;
  totalStock?: number | null;
  variants?: VariantDTO[] | null;
}

/** mz/multicore/erp/modules/company/model/VatRegime.java */
export type VatRegime = 'NORMAL' | 'SIMPLIFIED' | 'EXEMPT' | 'ISPC';
export const VatRegimeValues = ['NORMAL', 'SIMPLIFIED', 'EXEMPT', 'ISPC'] as const;

/** mz/multicore/erp/modules/fleet/dto/VehicleDTO.java */
export interface VehicleDTO {
  id?: number | null;
  companyId?: number | null;
  licensePlate?: string | null;
  make?: string | null;
  model?: string | null;
  manufacturingYear: number;
  fuelType?: FuelType | null;
  status?: VehicleStatus | null;
  currentOdometerKm?: number | null;
  assignedDriverName?: string | null;
  insuranceExpiryDate?: string | null;
  inspectionExpiryDate?: string | null;
  averageFuelConsumptionKmPerLiter?: number | null;
}

/** mz/multicore/erp/modules/fleet/dto/VehicleMaintenanceDTO.java */
export interface VehicleMaintenanceDTO {
  id?: number | null;
  vehicleId?: number | null;
  licensePlate?: string | null;
  type?: MaintenanceType | null;
  typeLabel?: string | null;
  serviceDate?: string | null;
  odometerKm?: number | null;
  workshop?: string | null;
  description?: string | null;
  cost?: number | null;
  createdBy?: string | null;
}

/** mz/multicore/erp/modules/fleet/dto/VehicleServiceStatusDTO.java */
export interface VehicleServiceStatusDTO {
  vehicleId?: number | null;
  licensePlate?: string | null;
  vehicleName?: string | null;
  intervalKm?: number | null;
  intervalDays?: number | null;
  lastServiceDate?: string | null;
  lastServiceOdometerKm?: number | null;
  currentOdometerKm?: number | null;
  nextServiceKm?: number | null;
  nextServiceDate?: string | null;
  kmRemaining?: number | null;
  daysRemaining?: number | null;
  status?: string | null;
  statusLabel?: string | null;
}

/** mz/multicore/erp/modules/fleet/model/VehicleStatus.java */
export type VehicleStatus = 'OPERATIONAL' | 'MAINTENANCE' | 'INSPECTION' | 'OUT_OF_SERVICE' | 'SOLD';
export const VehicleStatusValues = ['OPERATIONAL', 'MAINTENANCE', 'INSPECTION', 'OUT_OF_SERVICE', 'SOLD'] as const;

/** mz/multicore/erp/modules/users/dto/UserSecurityRequestsDTOs.java */
export interface VerifyManagerPinRequest {
  pin?: string | null;
}

/** mz/multicore/erp/modules/users/dto/UserSecurityRequestsDTOs.java */
export interface VerifyManagerPinResponse {
  approved: boolean;
  managerName?: string | null;
  message?: string | null;
}

/** mz/multicore/erp/modules/crm/dto/VoidWorkSheetRequest.java */
export interface VoidWorkSheetRequest {
  reason?: string | null;
}

/** mz/multicore/erp/modules/inventory/dto/WarehouseDTO.java */
export interface WarehouseDTO {
  id?: number | null;
  name?: string | null;
  location?: string | null;
  warehouseNumber?: string | null;
  capacity?: number | null;
  companyId?: number | null;
  type?: WarehouseType | null;
  allowsSales: boolean;
  manager?: string | null;
  phone?: string | null;
  active: boolean;
}

/** mz/multicore/erp/modules/inventory/model/WarehouseType.java */
export type WarehouseType = 'STORE' | 'DEPOT' | 'CENTRAL' | 'TRANSIT';
export const WarehouseTypeValues = ['STORE', 'DEPOT', 'CENTRAL', 'TRANSIT'] as const;

/** mz/multicore/erp/modules/inventory/model/WasteReason.java */
export type WasteReason = 'EXPIRED' | 'DAMAGED' | 'COLD_CHAIN_FAILURE' | 'INTERNAL_CONSUMPTION' | 'THEFT_OR_SHRINKAGE' | 'OTHER';
export const WasteReasonValues = ['EXPIRED', 'DAMAGED', 'COLD_CHAIN_FAILURE', 'INTERNAL_CONSUMPTION', 'THEFT_OR_SHRINKAGE', 'OTHER'] as const;

/** mz/multicore/erp/modules/inventory/model/WasteStatus.java */
export type WasteStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED';
export const WasteStatusValues = ['PENDING_APPROVAL', 'APPROVED', 'REJECTED'] as const;

/** mz/multicore/erp/modules/inventory/dto/WasteSummaryDTO.java */
export interface WasteSummaryDTO {
  totalWasteCost?: number | null;
  totalWasteQuantity?: number | null;
  totalRecordsCount: number;
  totalRevenueInPeriod?: number | null;
  wasteRatePercentage?: number | null;
  costByReason?: Record<string, number> | null;
  costByCategory?: Record<string, number> | null;
}

/** mz/multicore/erp/modules/webhooks/dto/WebhookAlertDTO.java */
export interface WebhookAlertDTO {
  subscriptionId?: number | null;
  url?: string | null;
  consecutiveFailures: number;
  disabledAt?: string | null;
  message?: string | null;
}

/** mz/multicore/erp/modules/webhooks/dto/WebhookDeliveryDTO.java */
export interface WebhookDeliveryDTO {
  id?: number | null;
  eventId?: string | null;
  eventType?: string | null;
  status?: WebhookDeliveryStatus | null;
  attempts: number;
  lastHttpStatus?: number | null;
  lastDurationMs?: number | null;
  lastError?: string | null;
  nextAttemptAt?: string | null;
  createdAt?: string | null;
  deliveredAt?: string | null;
}

/** mz/multicore/erp/modules/webhooks/model/WebhookDeliveryStatus.java */
export type WebhookDeliveryStatus = 'PENDING' | 'DELIVERED' | 'FAILED';
export const WebhookDeliveryStatusValues = ['PENDING', 'DELIVERED', 'FAILED'] as const;

/** mz/multicore/erp/modules/webhooks/model/WebhookEventType.java */
export type WebhookEventType = 'INVOICE_ISSUED' | 'CREDIT_NOTE_ISSUED' | 'ORDER_STATUS_CHANGED' | 'STOCK_AVAILABILITY_CHANGED';
export const WebhookEventTypeValues = ['INVOICE_ISSUED', 'CREDIT_NOTE_ISSUED', 'ORDER_STATUS_CHANGED', 'STOCK_AVAILABILITY_CHANGED'] as const;

/** mz/multicore/erp/modules/webhooks/dto/WebhookSubscriptionDTO.java */
export interface WebhookSubscriptionDTO {
  id?: number | null;
  url?: string | null;
  events?: WebhookEventType[] | null;
  active: boolean;
  consecutiveFailures: number;
  createdAt?: string | null;
  createdBy?: string | null;
  autoDisabledAt?: string | null;
}

/** mz/multicore/erp/modules/weighbridge/model/WeighingDirection.java */
export type WeighingDirection = 'IN' | 'OUT';
export const WeighingDirectionValues = ['IN', 'OUT'] as const;

/** mz/multicore/erp/modules/weighbridge/model/WeighingStatus.java */
export type WeighingStatus = 'OPEN' | 'CLOSED';
export const WeighingStatusValues = ['OPEN', 'CLOSED'] as const;

/** mz/multicore/erp/modules/weighbridge/dto/WeighingTicketDTO.java */
export interface WeighingTicketDTO {
  id?: number | null;
  number?: string | null;
  status?: WeighingStatus | null;
  direction?: WeighingDirection | null;
  plate?: string | null;
  driver?: string | null;
  counterparty?: string | null;
  productId?: number | null;
  productName?: string | null;
  reference?: string | null;
  firstWeight?: number | null;
  firstAt?: string | null;
  secondWeight?: number | null;
  secondAt?: string | null;
  netWeight?: number | null;
  manual: boolean;
  notes?: string | null;
  createdBy?: string | null;
  closedBy?: string | null;
}

/** mz/multicore/erp/modules/fiscal/dto/WithholdingRecordDTO.java */
export interface WithholdingRecordDTO {
  id?: number | null;
  recordDate?: string | null;
  beneficiaryName?: string | null;
  beneficiaryTaxId?: string | null;
  serviceDescription?: string | null;
  baseAmount?: number | null;
  taxRate?: number | null;
  taxCategory?: string | null;
  withheldAmount?: number | null;
  netPaid?: number | null;
  status?: string | null;
  deliveredAt?: string | null;
}

/** mz/multicore/erp/modules/quality/dto/WorkerEquipmentAssignmentDTO.java */
export interface WorkerEquipmentAssignmentDTO {
  id?: number | null;
  companyId?: number | null;
  equipmentId?: number | null;
  equipmentCode?: string | null;
  equipmentName?: string | null;
  equipmentCategory?: EquipmentCategory | null;
  equipmentCategoryLabel?: string | null;
  employeeId?: number | null;
  employeeName?: string | null;
  employeeDepartment?: string | null;
  employeeRole?: string | null;
  assignedDate?: string | null;
  expiryDate?: string | null;
  daysUntilExpiry: number;
  quantity: number;
  sizeOrSpec?: string | null;
  serialNumber?: string | null;
  status?: AssignmentStatus | null;
  statusLabel?: string | null;
  notes?: string | null;
}

/** mz/multicore/erp/modules/crm/dto/WorkSheetDTO.java */
export interface WorkSheetDTO {
  id?: number | null;
  ticketId?: number | null;
  subject?: string | null;
  clientId?: number | null;
  clientName?: string | null;
  technicianName?: string | null;
  hoursWorked?: number | null;
  description?: string | null;
  partsUsed?: string | null;
  partsCost?: number | null;
  hourlyRate?: number | null;
  totalValue?: number | null;
  isBilled?: boolean | null;
  voided: boolean;
  voidReason?: string | null;
  createdAt?: string | null;
}

/** mz/multicore/erp/modules/expiry/dto/WriteOffExpiredRequest.java */
export interface WriteOffExpiredRequest {
  companyId?: number | null;
  batchId?: number | null;
  notes?: string | null;
  requestKey?: string | null;
}

