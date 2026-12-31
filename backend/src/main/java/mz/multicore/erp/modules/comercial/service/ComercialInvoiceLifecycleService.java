package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.events.InvoiceCancelledEvent;
import mz.multicore.erp.architecture.events.ReceiptCancelledEvent;
import mz.multicore.erp.architecture.events.SaleRegisteredEvent;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.paging.PageQuery;
import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.architecture.paging.PageResponseMapper;
import mz.multicore.erp.architecture.pricing.DiscountPercent;
import mz.multicore.erp.architecture.pricing.LineCalculator;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.advances.AdvancePayments;
import mz.multicore.erp.modules.approvals.service.ApprovalService;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.*;
import mz.multicore.erp.modules.comercial.model.*;
import mz.multicore.erp.modules.comercial.repository.*;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.financeira.service.FinanceService;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.service.WarehouseLookup;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;
import mz.multicore.erp.modules.purchases.model.BusinessUnit;
import mz.multicore.erp.modules.purchases.service.BusinessUnitLookup;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Lazy;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import mz.multicore.erp.modules.pricing.service.PriceResolutionService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Issues and cancels invoices: resolves prices, takes the stock out of the warehouse, numbers the document and
 * publishes the sale for treasury and accounting. Line discounts must be between 0 and 100 percent and an
 * invoice restricted to a business line only accepts that line's products. Cancelling an invoice billed from a
 * delivery guide does not return stock, because the goods were already delivered.
 */
@Component
public class ComercialInvoiceLifecycleService {

    private final InvoiceRepository invoiceRepository;
    private final ClientRepository clientRepository;
    private final ProductRepository productRepository;
    private final CompanyLookup companyLookup;
    private final WarehouseLookup warehouseLookup;
    private final InventoryService inventoryService;
    private final ReceiptRepository receiptRepository;
    private final FinanceService financeService;
    private final ApprovalService approvalService;
    private final WalkInClientProvider walkInClientProvider;
    private final DocumentNumberService documentNumberService;
    private final AuditLogService auditLogService;
    private final ReceivablesService receivablesService;
    private final ApplicationEventPublisher eventPublisher;
    private final BusinessUnitLookup businessUnitLookup;
    private final SaleStockIssuer saleStockIssuer;
    private final PriceResolutionService priceResolver;

    public ComercialInvoiceLifecycleService(
            InvoiceRepository invoiceRepository,
            ClientRepository clientRepository,
            ProductRepository productRepository,
            CompanyLookup companyLookup,
            WarehouseLookup warehouseLookup,
            @Lazy InventoryService inventoryService,
            ReceiptRepository receiptRepository,
            @Lazy FinanceService financeService,
            @Lazy ApprovalService approvalService,
            WalkInClientProvider walkInClientProvider,
            DocumentNumberService documentNumberService,
            AuditLogService auditLogService,
            ReceivablesService receivablesService,
            ApplicationEventPublisher eventPublisher,
            @Nullable BusinessUnitLookup businessUnitLookup, SaleStockIssuer saleStockIssuer,
            @Autowired(required = false) PriceResolutionService priceResolver) {
        this.invoiceRepository = invoiceRepository;
        this.clientRepository = clientRepository;
        this.productRepository = productRepository;
        this.companyLookup = companyLookup;
        this.warehouseLookup = warehouseLookup;
        this.inventoryService = inventoryService;
        this.receiptRepository = receiptRepository;
        this.financeService = financeService;
        this.approvalService = approvalService;
        this.walkInClientProvider = walkInClientProvider;
        this.documentNumberService = documentNumberService;
        this.auditLogService = auditLogService;
        this.receivablesService = receivablesService;
        this.eventPublisher = eventPublisher;
        this.businessUnitLookup = businessUnitLookup;
        this.saleStockIssuer = saleStockIssuer;
        this.priceResolver = priceResolver;
    }

    public void publishSale(Invoice invoice, BigDecimal amountPaidNow, boolean cashPayment) {
        BigDecimal cost = invoice.getLines().stream().map(InvoiceLine::lineCost).reduce(BigDecimal.ZERO, BigDecimal::add);
        eventPublisher.publishEvent(new SaleRegisteredEvent(
                invoice.getCompany().getId(), invoice.getId(), invoice.getInvoiceNumber(),
                invoice.issueDate() == null ? LocalDate.now() : invoice.issueDate(),
                invoice.getTotalBeforeTax(), invoice.getTaxAmount(), invoice.getTotalAmount(),
                cost, amountPaidNow, cashPayment, cashPayment ? amountPaidNow : BigDecimal.ZERO,
                invoice.getWarehouse() == null ? null : invoice.getWarehouse().getId()));
    }

    public InvoiceDTO createInvoice(CreateInvoiceRequest request) {
        CurrentUserContext.requireCompany(request.companyId());
        PermissionGuard.requireSeller("emitir fatura"); // 2026-12-31: a seller invoices (SellerInvoiceLimit)
        Client client = request.clientId() != null
                ? clientRepository.findByIdAndCompaniesId(request.clientId(), request.companyId())
                        .orElseThrow(() -> new BusinessRuleException("Cliente não encontrado."))
                : walkInClientProvider.getOrCreate();
        Company company = companyLookup.require(request.companyId());
        Warehouse warehouse = warehouseLookup.require(request.warehouseId());
        if (!request.companyId().equals(warehouse.getCompany().getId())) {
            throw new BusinessRuleException("O armazém não pertence à empresa activa.");
        }
        BusinessUnit restrictedBu = null;
        if (request.businessUnitId() != null && businessUnitLookup != null) {
            restrictedBu = businessUnitLookup.findForCompany(request.businessUnitId(), request.companyId())
                    .orElseThrow(() -> new BusinessRuleException("Linha de negócio restrita não encontrada."));
        }

        Invoice invoice = new Invoice();
        invoice.setClient(client);
        if (request.customerName() != null && !request.customerName().isBlank()) {
            invoice.setCustomerName(request.customerName().trim());
        }
        invoice.setCompany(company);
        invoice.setWarehouse(warehouse);
        if (restrictedBu != null) invoice.setBusinessUnit(restrictedBu);
        invoice.assignDueDate(LocalDate.now(), request.dueDate());

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;
        boolean hasHighDiscount = false;
        var pricing = PriceResolutionService.selectionFor(priceResolver, request.companyId(), client);

        for (CreateInvoiceLineRequest lineReq : request.lines()) {
            Product product = productRepository.findByIdAndCompaniesId(lineReq.productId(), request.companyId())
                    .orElseThrow(() -> new BusinessRuleException("Produto não encontrado ID: " + lineReq.productId()));
            if (restrictedBu != null) {
                var prodBu = product.getBusinessUnit();
                if (prodBu == null || !restrictedBu.getId().equals(prodBu.getId())) {
                    String prodBuName = prodBu != null ? prodBu.getName() : "Sem linha";
                    throw new BusinessRuleException("A fatura está restrita à linha de negócio '" + restrictedBu.getName()
                            + "' e não aceita o produto '" + product.getName()
                            + "' (pertencente a: " + prodBuName + "). Desmarque o filtro de negócio para emitir produtos mistos.");
                }
            }
            BigDecimal unitPrice = PriceResolutionService.unitPrice(priceResolver, pricing, product, lineReq.quantity(), lineReq.unitPrice());
            BigDecimal taxRate = product.effectiveTaxRate();
            InvoiceLine line = new InvoiceLine();
            line.setProduct(product);
            line.setQuantity(lineReq.quantity());
            line.setUnitPrice(unitPrice);
            line.setTaxRate(taxRate);
            BigDecimal discountPct = DiscountPercent.require(lineReq.discountPercentage());
            line.setDiscountPercentage(discountPct);
            if (discountPct.compareTo(BigDecimal.valueOf(10)) > 0) hasHighDiscount = true;
            line.setBatchNumber(lineReq.batchNumber());
            line.setSerialNumber(lineReq.serialNumber());
            line.setUnitCost(product.getPurchasePrice());

            LineCalculator.LineAmounts amounts = LineCalculator.compute(unitPrice, lineReq.quantity(), discountPct, taxRate);
            line.setLineTotal(amounts.total());
            invoice.addLine(line);
            subtotal = subtotal.add(amounts.net());
            totalTax = totalTax.add(amounts.tax());
        }

        invoice.setTotalBeforeTax(subtotal.setScale(2, RoundingMode.HALF_UP));
        invoice.setTaxAmount(totalTax.setScale(2, RoundingMode.HALF_UP));
        invoice.setTotalAmount(subtotal.add(totalTax).setScale(2, RoundingMode.HALF_UP));

        receivablesService.assertCreditAvailable(client, invoice.creditExposure());
        invoice.setCreatedBy(CurrentUserContext.getUsername());

        if (hasHighDiscount) {
            invoice.setStatus(InvoiceStatus.PENDING_DISCOUNT_APPROVAL);
            invoice = invoiceRepository.save(invoice);
            // Decision 2026-12-03: no FT number until approved, so a rejected invoice leaves no gap in the series.
            String approvalDesc = String.format("Fatura (rascunho #%d) para %s - Total: %s MT (Aprovação de Desconto Especial >10%%)",
                    invoice.getId(), client.getName(), invoice.getTotalAmount());
            approvalService.submitRequest("INVOICE", invoice.getId(), invoice.getTotalAmount(), approvalDesc, "MANAGER", false);
        } else if (SellerInvoiceLimit.approverFor(invoice.getTotalAmount()).isPresent()) {
            holdForApproval(invoice = invoiceRepository.save(invoice), client.getName());
        } else {
            invoice.setInvoiceNumber(documentNumberService.next(DocumentSeries.INVOICE));
            invoice.setStatus(InvoiceStatus.APPROVED);
            invoice = invoiceRepository.save(invoice);
            deductStockForInvoice(invoice);
            auditLogService.logCurrent("INVOICE_ISSUE", "Fatura " + invoice.getInvoiceNumber() + " emitida e aprovada para "
                    + client.getName() + ". Total: " + DisplayNumbers.money(invoice.getTotalAmount()) + " MT.");
            publishSale(invoice, BigDecimal.ZERO, false);
        }
        return toDTO(invoice);
    }

    /** Also used by special-discount approval: the same stock-out, with the same reservation check. */
    void deductStockForInvoice(Invoice invoice) {
        saleStockIssuer.issue(invoice, invoice.getWarehouse(),
                String.format("Saída Fatura %s - Cliente %s", invoice.getInvoiceNumber(), invoice.getClient().getName()));
    }

    public void cancelInvoice(Long invoiceId, String reason) {
        PermissionGuard.requireManagerOrAdmin("anular fatura");
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("É necessário indicar o motivo da anulação.");
        }
        Invoice invoice = invoiceRepository.lockByIdAndCompanyId(invoiceId, CurrentUserContext.requireCurrentCompanyId())
                .filter(VisibleDocuments::isVisible)
                .orElseThrow(() -> new BusinessRuleException("Fatura não encontrada."));
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BusinessRuleException("Esta fatura já se encontra anulada.");
        }
        boolean realisedSale = invoice.getStatus().isRealisedSale();
        if (realisedSale && invoice.getSalesChannel() == SalesChannel.POS) {
            throw new BusinessRuleException("A venda de balcão " + invoice.getInvoiceNumber()
                    + " não se anula aqui: faça a devolução no POS (F8), que repõe a caixa e o stock.");
        }
        if (invoice.getNoteAdjustment() != null && invoice.getNoteAdjustment().signum() != 0) {
            throw new BusinessRuleException("A fatura " + invoice.getInvoiceNumber()
                    + " tem notas de crédito ou de débito aprovadas e não pode ser anulada.");
        }
        // On a guide invoice the goods remain delivered: cancellation does not restore stock.
        if (realisedSale && invoice.getDeliveryGuideId() == null) {
            invoice.getLines().forEach(line -> {
                String desc = String.format("Estorno Fatura %s - Motivo: %s", invoice.getInvoiceNumber(), reason);
                inventoryService.registerMovement(line.getProduct(), invoice.getWarehouse(), line.getQuantity(),
                        "REVERSAL", line.getBatchNumber(), line.getSerialNumber(), desc);
            });
        }
        List<Receipt> receipts = receiptRepository.findByInvoiceIdAndCompanyId(invoiceId, CurrentUserContext.getCurrentCompanyId())
                .stream().filter(r -> !"CANCELLED".equals(r.getStatus())).toList();
        // Same rule as cancelling the offset receipt: that money never entered the till, so there is nothing to refund.
        if (receipts.stream().anyMatch(r -> AdvancePayments.isOffsetPayment(r.getPaymentMethod()))) throw new BusinessRuleException(
                "A fatura " + invoice.getInvoiceNumber() + " liquidou um adiantamento e não pode ser anulada: emita uma nota de crédito.");
        for (Receipt r : receipts) {
            r.setStatus("CANCELLED");
            r.setCancellationReason("Fatura anulada: " + reason);
            receiptRepository.save(r);
            String description = "Estorno automático por Fatura Anulada " + invoice.getInvoiceNumber();
            financeService.registerTransaction(r.getTreasuryAccount().getId(), "CREDIT", r.getAmountPaid(), description);
            eventPublisher.publishEvent(new ReceiptCancelledEvent(
                    invoice.getCompany().getId(), r.getId(), r.getReceiptNumber(), LocalDate.now(), r.getReceiptDate().toLocalDate()));
        }
        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoice.setCancellationReason(reason);
        invoiceRepository.save(invoice);
        // Close any pending approval so it leaves the approvers' queue instead of being approved later.
        if (approvalService != null) approvalService.cancelPendingForDocument("INVOICE", invoice.getId(), "Fatura anulada: " + reason);
        if (realisedSale) {
            eventPublisher.publishEvent(new InvoiceCancelledEvent(
                    invoice.getCompany().getId(), invoice.getId(), invoice.getInvoiceNumber(), LocalDate.now(), invoice.issueDate()));
        }
        auditLogService.logCurrent("INVOICE_CANCEL", "Fatura " + invoice.getInvoiceNumber() + " anulada. Motivo: " + reason);
    }

    public InvoiceDTO createInvoiceFromQuotation(Quotation quotation) {
        CurrentUserContext.requireCompany(quotation.getCompany().getId());
        Client client = quotation.getClient();
        if (client != null) receivablesService.assertCreditAvailable(client, quotation.getTotalAmount());

        Invoice invoice = new Invoice();
        invoice.setClient(client);
        invoice.setCompany(quotation.getCompany());
        invoice.setWarehouse(quotation.getWarehouse());
        invoice.setCustomerName(quotation.clientLabel());
        invoice.assignDueDate(LocalDate.now(), null);
        invoice.setSalesChannel(SalesChannel.MANUAL);
        invoice.setStatus(InvoiceStatus.APPROVED);
        invoice.setTotalBeforeTax(quotation.getTotalBeforeTax());
        invoice.setTaxAmount(quotation.getTaxAmount());
        invoice.setTotalAmount(quotation.getTotalAmount());
        invoice.setCreatedBy(CurrentUserContext.getUsername() != null ? CurrentUserContext.getUsername() : "SYSTEM");
        boolean held = SellerInvoiceLimit.approverFor(invoice.getTotalAmount()).isPresent();
        if (!held) invoice.setInvoiceNumber(documentNumberService.next(DocumentSeries.INVOICE));

        for (QuotationLine quotedLine : quotation.getLines()) {
            InvoiceLine invoiceLine = new InvoiceLine();
            invoiceLine.setProduct(quotedLine.getProduct());
            invoiceLine.setQuantity(quotedLine.getQuantity());
            invoiceLine.setUnitPrice(quotedLine.getUnitPrice());
            invoiceLine.setTaxRate(quotedLine.getTaxRate());
            invoiceLine.setDiscountPercentage(quotedLine.getDiscountPercentage());
            invoiceLine.setLineTotal(quotedLine.getLineTotal());
            invoiceLine.setUnitCost(quotedLine.getProduct().getPurchasePrice());
            invoice.addLine(invoiceLine);
        }
        if (held) {
            holdForApproval(invoice = invoiceRepository.save(invoice), quotation.clientLabel());
            return toDTO(invoice);
        }
        saleStockIssuer.issue(invoice, quotation.getWarehouse(), String.format("Saída Fatura %s (Cotação %s) - Cliente %s",
                invoice.getInvoiceNumber(), quotation.getQuotationNumber(), quotation.clientLabel()));
        invoice = invoiceRepository.save(invoice);
        publishSale(invoice, BigDecimal.ZERO, false);
        return toDTO(invoice);
    }

    /** SellerInvoiceLimit: no number and no stock-out until the approver decides (InvoiceApprovalCallback). */
    private void holdForApproval(Invoice invoice, String clientName) {
        invoice.setStatus(InvoiceStatus.PENDING_APPROVAL);
        invoiceRepository.save(invoice);
        approvalService.submitRequest("INVOICE", invoice.getId(), invoice.getTotalAmount(), String.format(
                "Fatura (rascunho #%d) para %s - Total: %s MT%s", invoice.getId(), clientName,
                invoice.getTotalAmount(), SellerInvoiceLimit.REASON),
                SellerInvoiceLimit.approverFor(invoice.getTotalAmount()).orElseThrow(), false);
    }

    public List<InvoiceDTO> getAllInvoices() {
        return visible(invoiceRepository.findByCompanyId(CurrentUserContext.getCurrentCompanyId()));
    }

    private List<InvoiceDTO> visible(List<Invoice> invoices) {
        return VisibleDocuments.of(invoices).stream().map(this::toDTO).toList();
    }

    public List<Receipt> getAllReceipts() {
        return receiptRepository.findByCompanyId(CurrentUserContext.getCurrentCompanyId());
    }

    public PageResponse<InvoiceDTO> getInvoicePage(Long companyId, Integer page, Integer size) {
        CurrentUserContext.requireCompany(companyId);
        return PageResponseMapper.from(VisibleDocuments.page(
                () -> invoiceRepository.findByCompanyIdOrderByCreatedAtDesc(companyId, PageQuery.of(page, size)),
                creator -> invoiceRepository.findPageByCompanyIdAndCreator(companyId, creator, PageQuery.of(page, size))), this::toDTO);
    }

    public PageResponse<InvoiceDTO> getPOSSalesPage(Long companyId, Integer page, Integer size, LocalDate from, LocalDate to) {
        CurrentUserContext.requireCompany(companyId);
        LocalDateTime fromDateTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toDateTime = to == null ? null : to.plusDays(1).atStartOfDay().minusNanos(1);
        return PageResponseMapper.from(VisibleDocuments.page(
                () -> invoiceRepository.findSalesPage(companyId, SalesChannel.POS, fromDateTime, toDateTime, PageQuery.of(page, size)),
                creator -> invoiceRepository.findSalesPageByCreator(companyId, SalesChannel.POS, creator, fromDateTime, toDateTime,
                        PageQuery.of(page, size))), this::toDTO);
    }

    public POSSalesSummaryDTO getPOSSalesSummary(Long companyId, LocalDate from, LocalDate to) {
        CurrentUserContext.requireCompany(companyId);
        LocalDateTime fromDateTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toDateTime = to == null ? null : to.plusDays(1).atStartOfDay().minusNanos(1);
        PosSalesTotals current = PosSalesTotals.visible(invoiceRepository, companyId, fromDateTime, toDateTime);
        if (from == null || to == null) {
            return new POSSalesSummaryDTO(current.count(), current.amount(), null, null, null, null);
        }
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate previousTo = from.minusDays(1);
        LocalDate previousFrom = previousTo.minusDays(days - 1);
        LocalDateTime previousFromDateTime = previousFrom.atStartOfDay();
        LocalDateTime previousToDateTime = previousTo.plusDays(1).atStartOfDay().minusNanos(1);
        PosSalesTotals previous = PosSalesTotals.visible(invoiceRepository, companyId, previousFromDateTime, previousToDateTime);
        return new POSSalesSummaryDTO(current.count(), current.amount(), previous.count(), previous.amount(),
                percentVariation(BigDecimal.valueOf(current.count()), BigDecimal.valueOf(previous.count())),
                percentVariation(current.amount(), previous.amount()));
    }

    public List<InvoiceDTO> getInvoicesByCompany(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return visible(invoiceRepository.findByCompanyId(companyId));
    }

    public List<InvoiceDTO> searchInvoices(String query) {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        return visible(invoiceRepository.findByCompanyId(companyId).stream()
                .filter(i -> matches(i.getInvoiceNumber(), query) || (i.getClient() != null && matches(i.getClient().getName(), query))).toList());
    }

    public List<InvoiceDTO> getPOSSalesByCompany(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return visible(invoiceRepository.findByCompanyIdAndSalesChannelOrderByCreatedAtDesc(companyId, SalesChannel.POS));
    }

    public List<InvoiceDTO> getOutstandingInvoicesByCompany(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return VisibleDocuments.of(invoiceRepository.findByCompanyId(companyId)).stream()
                .filter(i -> i.getStatus().isCollectable() && i.outstandingAmount().signum() > 0)
                .map(this::toDTO)
                .sorted(Comparator.comparingInt(InvoiceDTO::daysOverdue).reversed())
                .collect(Collectors.toList());
    }

    public List<ReceiptDTO> getReceiptsByCompany(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return receiptRepository.findByCompanyId(companyId).stream().map(this::toDTO).toList();
    }

    public ReceiptDTO toDTO(Receipt r) {
        Long buId = r.getInvoice() != null && r.getInvoice().getBusinessUnit() != null ? r.getInvoice().getBusinessUnit().getId() : null;
        String buName = r.getInvoice() != null && r.getInvoice().getBusinessUnit() != null ? r.getInvoice().getBusinessUnit().getName() : null;
        return new ReceiptDTO(
                r.getId(), r.getReceiptNumber(),
                r.getInvoice() != null ? r.getInvoice().getInvoiceNumber() : null,
                r.getInvoice() != null && r.getInvoice().getClient() != null ? r.getInvoice().getClient().getName() : null,
                r.getAmountPaid(), r.getPaymentMethod(), r.getStatus(), r.getReceiptDate(), buId, buName);
    }

    public InvoiceDTO toDTO(Invoice invoice) {
        List<InvoiceLineDTO> lines = invoice.getLines().stream().map(line -> new InvoiceLineDTO(
                line.getId(), line.getProduct().getId(), line.getProduct().getName(), line.getProduct().getSku(),
                line.getQuantity(), line.getUnitPrice(), line.getTaxRate(), line.getLineTotal(),
                line.getDiscountPercentage(), line.getBatchNumber(), line.getSerialNumber()
        )).collect(Collectors.toList());
        return new InvoiceDTO(
                invoice.getId(), invoice.getInvoiceNumber(),
                invoice.getClient().getId(), invoice.getClient().getName(), invoice.getClient().getTaxId(),
                invoice.getTotalBeforeTax(), invoice.getTaxAmount(), invoice.getTotalAmount(),
                invoice.getAmountPaid() != null ? invoice.getAmountPaid() : BigDecimal.ZERO,
                invoice.getStatus(), invoice.getRejectionReason(), lines,
                invoice.getCreatedAt() != null ? invoice.getCreatedAt() : LocalDateTime.now(),
                invoice.getCreatedBy(), invoice.effectiveDueDate(),
                invoice.daysOverdue(LocalDate.now()), invoice.agingBucket(LocalDate.now()),
                invoice.getBusinessUnit() != null ? invoice.getBusinessUnit().getId() : null,
                invoice.getBusinessUnit() != null ? invoice.getBusinessUnit().getName() : null,
                invoice.getCustomerName(), invoice.getNoteAdjustment());
    }

    static boolean matches(String haystack, String needle) {
        if (needle == null || needle.isBlank()) return true;
        if (haystack == null) return false;
        return haystack.toLowerCase(Locale.ROOT).contains(needle.trim().toLowerCase(Locale.ROOT));
    }

    private static BigDecimal percentVariation(BigDecimal current, BigDecimal previous) {
        BigDecimal safeCurrent = current == null ? BigDecimal.ZERO : current;
        BigDecimal safePrevious = previous == null ? BigDecimal.ZERO : previous;
        if (safePrevious.signum() == 0) return safeCurrent.signum() == 0 ? BigDecimal.ZERO : null;
        return safeCurrent.subtract(safePrevious).multiply(BigDecimal.valueOf(100)).divide(safePrevious, 1, RoundingMode.HALF_UP);
    }
}
