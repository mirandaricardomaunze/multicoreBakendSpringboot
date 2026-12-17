package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.pricing.LineCalculator;
import mz.multicore.erp.architecture.quantity.LogisticsLoadCalculator;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.approvals.dto.ApprovalRequestDTO;
import mz.multicore.erp.modules.approvals.service.ApprovalService;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.*;
import mz.multicore.erp.modules.comercial.model.*;
import mz.multicore.erp.modules.comercial.repository.*;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.inventory.dto.StockTransferDTO;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.service.WarehouseLookup;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import mz.multicore.erp.modules.pricing.service.PriceResolutionService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Customer orders from creation to billing: risk evaluation and approval, protection against two terminals
 * editing the same order, cancellation, and billing of the whole order or of the quantities already picked.
 */
@Component
public class ComercialOrderLifecycleService {

    private final OrderRepository orderRepository;
    private final OrderLineRepository orderLineRepository;
    private final ClientRepository clientRepository;
    private final ProductRepository productRepository;
    private final CompanyLookup companyLookup;
    private final WarehouseLookup warehouseLookup;
    private final InventoryService inventoryService;
    private final InvoiceRepository invoiceRepository;
    private final ApprovalService approvalService;
    private final WalkInClientProvider walkInClientProvider;
    private final DocumentNumberService documentNumberService;
    private final AuditLogService auditLogService;
    private final ReceivablesService receivablesService;
    private final OrderRiskEvaluator orderRiskEvaluator;
    private final ComercialClientAndCreditService clientAndCreditService;
    private final ComercialInvoiceLifecycleService invoiceLifecycleService;
    private final PriceResolutionService priceResolver;
    /** Null in manual test assembly: there is no adjustment sheet to save then. */
    private final OrderSeparationAdjustmentService separationAdjustments;

    public ComercialOrderLifecycleService(
            OrderRepository orderRepository,
            OrderLineRepository orderLineRepository,
            ClientRepository clientRepository,
            ProductRepository productRepository,
            CompanyLookup companyLookup,
            WarehouseLookup warehouseLookup,
            @Lazy InventoryService inventoryService,
            InvoiceRepository invoiceRepository,
            @Lazy ApprovalService approvalService,
            WalkInClientProvider walkInClientProvider,
            DocumentNumberService documentNumberService,
            AuditLogService auditLogService,
            ReceivablesService receivablesService,
            OrderRiskEvaluator orderRiskEvaluator,
            ComercialClientAndCreditService clientAndCreditService,
            ComercialInvoiceLifecycleService invoiceLifecycleService,
            PriceResolutionService priceResolver,
            OrderSeparationAdjustmentService separationAdjustments) {
        this.separationAdjustments = separationAdjustments;
        this.priceResolver = priceResolver;
        this.orderRepository = orderRepository;
        this.orderLineRepository = orderLineRepository;
        this.clientRepository = clientRepository;
        this.productRepository = productRepository;
        this.companyLookup = companyLookup;
        this.warehouseLookup = warehouseLookup;
        this.inventoryService = inventoryService;
        this.invoiceRepository = invoiceRepository;
        this.approvalService = approvalService;
        this.walkInClientProvider = walkInClientProvider;
        this.documentNumberService = documentNumberService;
        this.auditLogService = auditLogService;
        this.receivablesService = receivablesService;
        this.orderRiskEvaluator = orderRiskEvaluator != null ? orderRiskEvaluator : new OrderRiskEvaluator(invoiceRepository);
        this.clientAndCreditService = clientAndCreditService;
        this.invoiceLifecycleService = invoiceLifecycleService;
    }

    public OrderDTO createOrder(CreateOrderRequest request, OrderKind kind) {
        PermissionGuard.requireSeller("registar encomenda de cliente");
        CurrentUserContext.requireCompany(request.companyId());
        Client client = request.clientId() != null
                ? clientRepository.findByIdAndCompaniesId(request.clientId(), request.companyId())
                        .orElseThrow(() -> new BusinessRuleException("Cliente não encontrado."))
                : walkInClientProvider.getOrCreate();
        Company company = companyLookup.require(request.companyId());
        Warehouse warehouse = requireActiveWarehouse(request.warehouseId(), request.companyId(), "Armazém");
        Warehouse destination = resolveDestination(request.companyId(), request.destinationWarehouseId(), kind, warehouse);
        List<OrderLine> lines = buildOrderLines(request.companyId(), client, request.lines());
        clientAndCreditService.validatePaymentTermsForClient(client, request.paymentTerms(), request.companyId());
        return placeOrder(company, client, warehouse, destination, request.walkInName(), lines, kind, request.agreedTerms());
    }

    public OrderDTO updateOrder(Long orderId, UpdateOrderRequest request) {
        PermissionGuard.requireSeller("actualizar encomenda");
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessRuleException("Encomenda não encontrada."));
        Long companyId = order.getCompany().getId();
        CurrentUserContext.requireCompany(companyId);
        boolean amendingSeparation = OrderStatus.isAmendableInSeparation(order.getStatus());
        if (amendingSeparation) PermissionGuard.requireManagerOrAdmin("alterar encomenda já em separação");
        else requireEditableOrder(order);
        if (request.version() == null || request.version() != order.getVersion()) {
            throw new BusinessRuleException("A encomenda foi alterada noutro posto. Actualize a lista e tente novamente.");
        }
        Client client = request.clientId() == null
                ? walkInClientProvider.getOrCreate()
                : clientRepository.findByIdAndCompaniesId(request.clientId(), companyId)
                        .orElseThrow(() -> new BusinessRuleException("Cliente não encontrado."));
        Warehouse warehouse = requireActiveWarehouse(request.warehouseId(), companyId, "Armazém");
         OrderKind kind = OrderKind.orDefault(order.getKind());
        Warehouse destination = resolveDestination(companyId, request.destinationWarehouseId(), kind, warehouse);
        List<OrderLine> replacement = buildOrderLines(companyId, client, request.lines());
        OrderSeparationAmendment amendment = amendingSeparation ? OrderSeparationAmendment.snapshot(order, warehouse) : null;
        if (order.isReservationActive()) {
            revalidateReservation(order, warehouse, replacement);
            replacement.forEach(line -> line.setReservedQuantity(line.getQuantity()));
        }
        order.setClient(client);
        order.setWalkInName(cleanWalkInName(request.walkInName()));
        order.setWarehouse(warehouse);
        order.setDestinationWarehouse(destination);
        String paymentTerms = request.paymentTerms() != null ? request.paymentTerms() : order.getPaymentTerms();
        clientAndCreditService.validatePaymentTermsForClient(client, paymentTerms, companyId);
        order.setPaymentTerms(paymentTerms);
        order.setNotes(request.notes());
        String previousStatus = order.getStatus();
        List<OrderSeparationAmendment.Change> changes = amendment == null ? List.of() : amendment.applyTo(order, replacement);
        order.getLines().clear();
        replacement.forEach(order::addLine);
        recalculateOrderTotals(order);
        if (kind.requiresApproval() && !amendingSeparation) {
            approvalService.cancelPendingForDocument("ORDER", order.getId(), "Substituído por uma nova versão da encomenda.");
            order.setStatus(OrderStatus.PENDING_APPROVAL.name());
        }
        order = orderRepository.saveAndFlush(order);
        if (kind.requiresApproval() && !amendingSeparation) submitForApproval(order);
        if (!changes.isEmpty() && separationAdjustments != null) separationAdjustments.record(order, previousStatus, changes);
        auditLogService.logCurrent("ORDER_UPDATE", "Encomenda " + order.getOrderNumber() + " actualizada com "
                + DisplayCounts.of(order.getLines().size(), "linha", "linhas") + (amendingSeparation ? " depois de entrar em separação." : "."));
        return toDTO(order);
    }

    private void requireEditableOrder(Order order) {
        if (!OrderStatus.isEditable(order.getStatus())) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber() + " está em \""
                    + OrderStatusLabel.of(order.getStatus()) + "\" e já não pode ser alterada.");
        }
    }

    private List<OrderLine> buildOrderLines(Long companyId, Client client, List<CreateInvoiceLineRequest> requests) {
        var pricing = PriceResolutionService.selectionFor(priceResolver, companyId, client);
        if (requests == null || requests.isEmpty()) {
            throw new BusinessRuleException("A encomenda deve conter pelo menos uma linha.");
        }
        List<OrderLine> lines = new ArrayList<>();
        for (CreateInvoiceLineRequest request : requests) {
            if (request.quantity() == null || request.quantity().signum() <= 0) {
                throw new BusinessRuleException("A quantidade da linha deve ser positiva.");
            }
            BigDecimal discount = request.discountPercentage() == null ? BigDecimal.ZERO : request.discountPercentage();
            if (discount.signum() < 0 || discount.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new BusinessRuleException("O desconto da linha deve estar entre 0 e 100 por cento.");
            }
            Product product = productRepository.findByIdAndCompaniesId(request.productId(), companyId)
                    .orElseThrow(() -> new BusinessRuleException("Produto não encontrado ID: " + request.productId()));
            BigDecimal unitPrice = PriceResolutionService.unitPrice(priceResolver, pricing, product, request.quantity());
            BigDecimal taxRate = product.effectiveTaxRate();
            LineCalculator.LineAmounts amounts = LineCalculator.compute(unitPrice, request.quantity(), discount, taxRate);
            OrderLine line = new OrderLine();
            line.setProduct(product);
            line.setQuantity(request.quantity());
            line.setUnitPrice(unitPrice);
            line.setTaxRate(taxRate);
            line.setDiscountPercentage(discount);
            line.setBatchNumber(request.batchNumber());
            line.setSerialNumber(request.serialNumber());
            line.setLineTotal(amounts.total());
            lines.add(line);
        }
        return lines;
    }

    private void recalculateOrderTotals(Order order) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;
        for (OrderLine line : order.getLines()) {
            LineCalculator.LineAmounts amounts = LineCalculator.compute(
                    line.getUnitPrice(), line.getQuantity(), line.getDiscountPercentage(), line.getTaxRate());
            line.setLineTotal(amounts.total());
            subtotal = subtotal.add(amounts.net());
            totalTax = totalTax.add(amounts.tax());
        }
        order.setTotalBeforeTax(subtotal.setScale(2, RoundingMode.HALF_UP));
        order.setTaxAmount(totalTax.setScale(2, RoundingMode.HALF_UP));
        order.setTotalAmount(subtotal.add(totalTax).setScale(2, RoundingMode.HALF_UP));
    }

    private String cleanWalkInName(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void revalidateReservation(Order order, Warehouse targetWarehouse, List<OrderLine> replacement) {
        Long previousWarehouseId = order.getWarehouse().getId();
        Map<Long, BigDecimal> previousByProduct = new HashMap<>();
        if (previousWarehouseId.equals(targetWarehouse.getId())) {
            for (OrderLine line : order.getLines()) {
                previousByProduct.merge(line.getProduct().getId(), line.getReservedQuantity(), BigDecimal::add);
            }
        }
        Map<Long, BigDecimal> requestedByProduct = new HashMap<>();
        Map<Long, Product> products = new HashMap<>();
        for (OrderLine line : replacement) {
            Long productId = line.getProduct().getId();
            requestedByProduct.merge(productId, line.getQuantity(), BigDecimal::add);
            products.put(productId, line.getProduct());
        }
        for (var entry : requestedByProduct.entrySet()) {
            Long productId = entry.getKey();
            BigDecimal physical = inventoryService.lockAndGetPhysicalQuantity(productId, targetWarehouse.getId());
            BigDecimal active = orderLineRepository.sumActiveReservations(productId, targetWarehouse.getId());
            BigDecimal available = physical.subtract(active).add(previousByProduct.getOrDefault(productId, BigDecimal.ZERO));
            if (available.compareTo(entry.getValue()) < 0) {
                throw new BusinessRuleException("Stock disponível insuficiente para " + products.get(productId).getName() + ".");
            }
        }
    }

    public OrderDTO placeOrder(Company company, Client client, Warehouse warehouse, Warehouse destination,
                               String walkInName, List<OrderLine> lines, OrderKind kind, OrderTerms terms) {
        OrderTerms agreed = OrderTerms.orNone(terms);
        Order order = new Order();
        order.setClient(client);
        order.setCompany(company);
        order.setWarehouse(warehouse);
        order.setDestinationWarehouse(destination);
        order.setKind(kind);
        order.setQuotationId(agreed.quotationId());
        order.setQuotationNumber(agreed.quotationNumber());
        order.setPaymentTerms(agreed.paymentTerms());
        order.setDeliveryTerms(agreed.deliveryTerms());
        order.setNotes(agreed.notes());
        order.assignExpectedDelivery(LocalDate.now(), agreed.deliveryDays());
        order.setStatus((kind.requiresApproval() ? OrderStatus.PENDING_APPROVAL : OrderStatus.PENDING).name());
        if (walkInName != null && !walkInName.isBlank()) order.setWalkInName(walkInName.trim());

        lines.forEach(order::addLine);
        recalculateOrderTotals(order);
        order.setOrderNumber(documentNumberService.next(DocumentSeries.ORDER));
        order.setCreatedBy(CurrentUserContext.getUsername());
        order = orderRepository.save(order);

        if (kind.requiresApproval()) submitForApproval(order);
        return toDTO(order);
    }

    /** A discount above 10% always requires a manager, as on the direct invoice, regardless of the amount. */
    private void submitForApproval(Order order) {
        OrderRiskAssessment assessment = orderRiskEvaluator.evaluate(
                order, order.getCompany() != null ? order.getCompany().getId() : CurrentUserContext.getCurrentCompanyId());
        boolean highDiscount = order.getLines().stream().anyMatch(line -> line.getDiscountPercentage() != null
                && line.getDiscountPercentage().compareTo(BigDecimal.TEN) > 0);
        if (highDiscount) {
            approvalService.submitRequest("ORDER", order.getId(), order.getTotalAmount(),
                    assessment.description() + " (Desconto especial >10%)", "MANAGER", false);
        } else {
            approvalService.submitRequest("ORDER", order.getId(), order.getTotalAmount(), assessment.description());
        }
    }

    /**
     * Direct invoicing ({@code POST /orders/{id}/bill}). A picking request does not go through here:
     * it is invoiced at the end of the circuit, with a manager profile, status {@code INVOICED} and the event stored.
     */
    public InvoiceDTO billOrder(Long orderId) {
        PermissionGuard.requireSeller("faturar encomenda");
        Order order = lockOrder(orderId);
        OrderKind kind = OrderKind.orDefault(order.getKind());
        if (kind.usesSeparationFlow() && kind.isBillable()) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber() + " é um pedido de separação: "
                    + "fatura-se no circuito de separação, depois da conferência no armazém.");
        }
        return bill(order);
    }

    /** Invoicing at the end of the picking circuit. The caller has already validated profile and status. */
    public InvoiceDTO billSeparatedOrder(Long orderId) {
        PermissionGuard.requireManagerOrAdmin("faturar pedido separado");
        return bill(lockOrder(orderId));
    }

    private Order lockOrder(Long orderId) {
        Order order = orderRepository.findForUpdate(orderId, CurrentUserContext.requireCurrentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Encomenda não encontrada."));
        CurrentUserContext.requireCompany(order.getCompany().getId());
        return order;
    }

    private InvoiceDTO bill(Order order) {
        if (order.getInvoiceId() != null || OrderStatus.isBilled(order.getStatus())) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber() + " já foi faturada anteriormente"
                    + (order.getInvoiceId() != null ? " (Fatura ID: " + order.getInvoiceId() + ")" : "")
                    + ". Não é permitido faturar a mesma encomenda novamente.");
        }
        if (!OrderKind.orDefault(order.getKind()).isBillable()) {
            throw new BusinessRuleException("Não é possível facturar a encomenda " + order.getOrderNumber()
                    + ": é uma reposição interna, mercadoria que muda de armazém dentro da empresa. "
                    + "Não há cliente a quem cobrar — o que a cumpre é a transferência entre armazéns.");
        }
        if (!OrderStatus.is(order.getStatus(), OrderStatus.PENDING, OrderStatus.SEPARATED)) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber() + " está em \""
                    + OrderStatusLabel.of(order.getStatus()) + "\": só se fatura o que está por faturar ou separado.");
        }
        List<OrderLine> billableLines = order.getLines().stream().filter(line -> billedQuantity(order, line).signum() > 0).toList();
        if (billableLines.isEmpty()) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber() + " não tem artigos separados para faturar.");
        }
        Invoice invoice = OrderInvoiceDraft.of(order, billableLines, line -> billedQuantity(order, line));
        if (!creditDecidedOnApproval(order)) receivablesService.assertCreditAvailable(order.getClient(), invoice.getTotalAmount());
        LocalDate explicitDueDate = clientAndCreditService.resolveDueDateFromTerms(order.getPaymentTerms(), LocalDate.now(), order.getClient());
        invoice.assignDueDate(LocalDate.now(), explicitDueDate);
        invoice.setCreatedBy(CurrentUserContext.getUsername() != null ? CurrentUserContext.getUsername() : "SYSTEM");
        OrderStockAvailability.require(order, order.getWarehouse(), invoice.getLines().stream()
                .map(l -> new OrderStockAvailability.Outgoing(l.getProduct(), l.getQuantity())).toList(), inventoryService, orderLineRepository);
        invoice.setInvoiceNumber(documentNumberService.next(DocumentSeries.INVOICE));
        for (InvoiceLine line : invoice.getLines()) {
            String desc = String.format("Saída Fatura %s (Encomenda %s) - Cliente %s",
                    invoice.getInvoiceNumber(), order.getOrderNumber(), order.getClient().getName());
            inventoryService.registerMovement(line.getProduct(), order.getWarehouse(),
                    line.getQuantity().negate(), "SALE", line.getBatchNumber(), line.getSerialNumber(), desc);
        }

        invoice = invoiceRepository.save(invoice);
        invoiceLifecycleService.publishSale(invoice, BigDecimal.ZERO, false);
        order.setStatus(OrderStatus.BILLED.name());
        order.setInvoiceId(invoice.getId());
        order.setReservationActive(false);
        orderRepository.save(order);
        return invoiceLifecycleService.toDTO(invoice);
    }

    /**
     * A4 order whose last approval was by a manager or ADMIN: the credit excess was already
     * decided there, within the authority limits of {@link OrderRiskEvaluator}, and the invoice does not undo it. The Green
     * Lane (automatic approval) and picking requests remain bound to the limit.
     */
    private boolean creditDecidedOnApproval(Order order) {
        return OrderKind.orDefault(order.getKind()).requiresApproval() && approvalService.wasApprovedByPerson("ORDER", order.getId());
    }

    /** After checking, only what the warehouse actually picked is invoiced. */
    private static BigDecimal billedQuantity(Order order, OrderLine line) {
        return OrderStatus.is(order.getStatus(), OrderStatus.SEPARATED) ? line.getSeparatedQuantity() : line.getQuantity();
    }

    public List<OrderDTO> getOrdersByCompany(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return orderRepository.findByCompanyId(companyId).stream().map(this::toDTO).collect(Collectors.toList());
    }

    public List<OrderDTO> searchCancellableOrders(String query) {
        return search(Arrays.stream(OrderStatus.values())
                .filter(status -> OrderStatus.isCancellable(status.name())).map(Enum::name).toList(), query);
    }

    public void cancelOrder(Long orderId, String reason) {
        PermissionGuard.requireManagerOrAdmin("cancelar encomenda");
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("É necessário indicar o motivo do cancelamento.");
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessRuleException("Encomenda não encontrada."));
        CurrentUserContext.requireCompany(order.getCompany().getId());
        if (OrderStatus.isBilled(order.getStatus())) {
            throw new BusinessRuleException("Encomenda já faturada — anule a fatura associada.");
        }
        if (OrderStatus.is(order.getStatus(), OrderStatus.CANCELLED)) {
            throw new BusinessRuleException("Esta encomenda já se encontra cancelada.");
        }
        if (!OrderStatus.isCancellable(order.getStatus())) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber() + " está em \""
                    + OrderStatusLabel.of(order.getStatus()) + "\" e já não pode ser cancelada: "
                    + "trate primeiro a guia ou a transferência associada.");
        }
        approvalService.cancelPendingForDocument("ORDER", order.getId(), reason);
        order.setStatus(OrderStatus.CANCELLED.name());
        order.releaseReservation();
        orderRepository.save(order);
        auditLogService.logCurrent("ORDER_CANCEL", "Encomenda " + order.getOrderNumber() + " cancelada. Motivo: " + reason);
    }

    public OrderDTO approveOrder(Long orderId, String comments) {
        PermissionGuard.requireManagerOrAdmin("aprovar encomenda");
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessRuleException("Encomenda não encontrada."));
        CurrentUserContext.requireCompany(order.getCompany().getId());
        if (!OrderStatus.is(order.getStatus(), OrderStatus.PENDING_APPROVAL)) {
            throw new BusinessRuleException("Apenas encomendas no estado \"Pendente de Aprovação\" podem ser aprovadas. Estado actual: "
                    + OrderStatusLabel.of(order.getStatus()) + ".");
        }
        Long reqId = approvalService.findPendingRequestId("ORDER", orderId).orElse(null);
        if (reqId != null) {
            approvalService.approveRequest(reqId, comments != null && !comments.isBlank() ? comments : "Aprovado via Central Comercial.");
        } else {
            order.setStatus(OrderStatus.PENDING.name());
            order = orderRepository.save(order);
        }
        auditLogService.logCurrent("ORDER_APPROVE",
                "Encomenda " + order.getOrderNumber() + " aprovada por " + CurrentUserContext.getUsername() + ".");
        return toDTO(orderRepository.findById(orderId).orElse(order));
    }

    public OrderDTO rejectOrder(Long orderId, String reason) {
        PermissionGuard.requireManagerOrAdmin("rejeitar encomenda");
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("É obrigatório indicar o motivo da rejeição da encomenda.");
        }
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessRuleException("Encomenda não encontrada."));
        CurrentUserContext.requireCompany(order.getCompany().getId());
        if (!OrderStatus.is(order.getStatus(), OrderStatus.PENDING_APPROVAL)) {
            throw new BusinessRuleException("Apenas encomendas no estado \"Pendente de Aprovação\" podem ser rejeitadas. Estado actual: "
                    + OrderStatusLabel.of(order.getStatus()) + ".");
        }
        Long reqId = approvalService.findPendingRequestId("ORDER", orderId).orElse(null);
        if (reqId != null) {
            approvalService.rejectRequest(reqId, reason);
        } else {
            order.setStatus(OrderStatus.CANCELLED.name());
            order = orderRepository.save(order);
        }
        auditLogService.logCurrent("ORDER_REJECT",
                "Encomenda " + order.getOrderNumber() + " rejeitada por " + CurrentUserContext.getUsername() + ". Motivo: " + reason);
        return toDTO(orderRepository.findById(orderId).orElse(order));
    }

    public List<OrderDTO> getPendingOrdersByCompany(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return orderRepository.findByCompanyIdAndStatusAndInvoiceIdIsNull(companyId, OrderStatus.PENDING.name())
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    public List<OrderDTO> searchPendingOrders(String query) {
        return search(List.of(OrderStatus.PENDING.name()), query);
    }

    /** Searches in the database, not in memory: a company with years of orders does not load everything. */
    private List<OrderDTO> search(List<String> statuses, String query) {
        String term = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return orderRepository.searchOpen(CurrentUserContext.requireCurrentCompanyId(), statuses, term)
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    private Warehouse resolveDestination(Long companyId, Long destinationWarehouseId, OrderKind kind, Warehouse origin) {
        if (!kind.requiresDestinationWarehouse()) return null;
        if (destinationWarehouseId == null) {
            throw new BusinessRuleException("Indique o armazém de destino: uma reposição interna tem de dizer para que loja vai a mercadoria.");
        }
        if (destinationWarehouseId.equals(origin.getId())) {
            throw new BusinessRuleException("O armazém de destino tem de ser diferente do de origem.");
        }
        return requireActiveWarehouse(destinationWarehouseId, companyId, "Armazém de destino");
    }

    private Warehouse requireActiveWarehouse(Long warehouseId, Long companyId, String label) {
        Warehouse warehouse = warehouseLookup.find(warehouseId)
                .orElseThrow(() -> new BusinessRuleException(label + " não encontrado."));
        String lower = label.toLowerCase(Locale.ROOT);
        if (!companyId.equals(warehouse.getCompany().getId())) {
            throw new BusinessRuleException("O " + lower + " não pertence à empresa activa.");
        }
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("O " + lower + " " + warehouse.getName() + " está inactivo e não recebe encomendas.");
        }
        return warehouse;
    }

    public Order createReplenishmentRecord(StockTransferDTO transfer) {
        CurrentUserContext.requireCompany(transfer.companyId());
        Company company = companyLookup.require(transfer.companyId());
        Warehouse origin = warehouseLookup.find(transfer.originWarehouseId())
                .orElseThrow(() -> new BusinessRuleException("Armazém de origem não encontrado."));
        Warehouse destination = warehouseLookup.find(transfer.destinationWarehouseId())
                .orElseThrow(() -> new BusinessRuleException("Armazém de destino não encontrado."));

        Order order = new Order();
        order.setClient(walkInClientProvider.getOrCreate());
        order.setCompany(company);
        order.setWarehouse(origin);
        order.setDestinationWarehouse(destination);
        order.setKind(OrderKind.INTERNAL_REPLENISHMENT);
        order.setStatus(OrderStatus.TRANSFERRED.name());
        order.setStockTransferId(transfer.id());
        order.setTransferNumber(transfer.transferNumber());
        order.setOrderNumber(documentNumberService.next(DocumentSeries.ORDER));
        order.setCreatedBy(CurrentUserContext.getUsername());

        for (var transferLine : transfer.lines()) {
            Product product = productRepository.findByIdAndCompaniesId(transferLine.productId(), transfer.companyId())
                    .orElseThrow(() -> new BusinessRuleException("Produto não encontrado ID: " + transferLine.productId()));
            BigDecimal unitPrice = product.effectiveUnitPrice(transferLine.quantity());
            BigDecimal taxRate = product.effectiveTaxRate();
            OrderLine line = new OrderLine();
            line.setProduct(product);
            line.setQuantity(transferLine.quantity());
            line.setUnitPrice(unitPrice);
            line.setTaxRate(taxRate);
            line.setDiscountPercentage(BigDecimal.ZERO);
            line.setBatchNumber(transferLine.batchNumber());
            order.addLine(line);
        }
        recalculateOrderTotals(order);
        return orderRepository.save(order);
    }

    public OrderDTO toDTO(Order order) {
        var logistics = LogisticsLoadCalculator.calculate(order.getLines().stream()
                .map(line -> new LogisticsLoadCalculator.Input(line.getQuantity(), line.getProduct().getGrossUnitWeightKg())).toList());
        List<OrderLineDTO> lines = IntStream.range(0, order.getLines().size()).mapToObj(index -> {
            OrderLine line = order.getLines().get(index);
            var share = logistics.get(index);
            return new OrderLineDTO(
                    line.getId(), line.getProduct().getId(), line.getProduct().getName(), line.getProduct().getSku(),
                    line.getQuantity(), line.getUnitPrice(), line.getTaxRate(), line.getLineTotal(),
                    line.getDiscountPercentage(), line.getBatchNumber(), line.getSerialNumber(),
                    Math.max(1, line.getProduct().getUnitsPerBox()),
                    line.getProduct().getNetUnitWeightKg(), line.getProduct().getGrossUnitWeightKg(),
                    share.lineWeightKg(), share.quantityPercentage(), share.weightPercentage());
        }).toList();
        return new OrderDTO(
                order.getId(), order.getOrderNumber(),
                order.getClient().getId(), order.getClient().getName(), order.getClient().getTaxId(),
                order.getWalkInName(), order.getTotalBeforeTax(), order.getTaxAmount(), order.getTotalAmount(),
                order.getStatus(), order.getInvoiceId(), lines,
                order.getCreatedAt() != null ? order.getCreatedAt() : LocalDateTime.now(),
                order.getPrintedAt(), order.getPrintCount(), order.getLastPrintedBy(),
                OrderKind.orDefault(order.getKind()), OrderKind.orDefault(order.getKind()).label(),
                OrderStatusLabel.of(order.getStatus()),
                order.getQuotationId(), order.getQuotationNumber(),
                order.getPaymentTerms(), order.getDeliveryTerms(), order.getExpectedDeliveryDate(),
                order.isDeliveryOverdue(LocalDate.now()),
                order.getWarehouse() == null ? null : order.getWarehouse().getId(),
                order.getWarehouse() == null ? null : order.getWarehouse().getName(),
                order.getDestinationWarehouse() == null ? null : order.getDestinationWarehouse().getId(),
                order.getDestinationWarehouse() == null ? null : order.getDestinationWarehouse().getName(),
                order.getStockTransferId(), order.getTransferNumber(), order.getVersion(),
                order.getBusinessUnit() == null ? null : order.getBusinessUnit().getId(),
                order.getBusinessUnit() == null ? null : order.getBusinessUnit().getName(),
                order.getNotes(),
                originOrDesktop(order).name(), OrderOrigin.label(order.getOrigin(), order.getOriginName()),
                order.getContactPhone(), order.getFulfilmentLabel(), order.getDeliveryAddress());
    }

    private static OrderOrigin originOrDesktop(Order order) {
        return order.getOrigin() == null ? OrderOrigin.DESKTOP : order.getOrigin();
    }

    public OrderDTO getOrderById(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessRuleException("Encomenda não encontrada."));
        CurrentUserContext.requireCompany(order.getCompany().getId());
        order.getLines().size();
        return toDTO(order);
    }

    public OrderDTO markOrderPrinted(Long orderId, String operator) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessRuleException("Encomenda não encontrada."));
        CurrentUserContext.requireCompany(order.getCompany().getId());
        order.setPrintCount(order.getPrintCount() + 1);
        order.setPrintedAt(LocalDateTime.now());
        order.setLastPrintedBy(operator == null || operator.isBlank() ? "SYSTEM" : operator);
        return toDTO(orderRepository.save(order));
    }
}
