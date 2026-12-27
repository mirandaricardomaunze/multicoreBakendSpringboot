package mz.multicore.erp.modules.comercial.dto;

import mz.multicore.erp.modules.comercial.model.OrderKind;
import mz.multicore.erp.modules.comercial.model.OrderStatusLabel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record OrderDTO(
    Long id,
    String orderNumber,
    Long clientId,
    String clientName,
    String clientTaxId,
    String walkInName,
    BigDecimal totalBeforeTax,
    BigDecimal taxAmount,
    BigDecimal totalAmount,
    String status,
    Long invoiceId,
    List<OrderLineDTO> lines,
    LocalDateTime createdAt,
    LocalDateTime printedAt,
    int printCount,
    String lastPrintedBy,
    /** Order flow — decides document format, approval and circuit. */
    OrderKind kind,
    /** PT-MZ label of the flow, so the desktop does not translate on its own. */
    String kindLabel,
    /** Rótulo PT-MZ do estado — o desktop e o PDF nunca mostram a constante. */
    String statusLabel,
    /** Source quotation; null when the order did not come from any proposal. */
    Long quotationId,
    String quotationNumber,
    String paymentTerms,
    String deliveryTerms,
    LocalDate expectedDeliveryDate,
    /** Derived on the server — the desktop displays it, does not recompute it. */
    boolean deliveryOverdue,
    Long warehouseId,
    String warehouseName,
    /** Internal replenishment: which warehouse the goods go to, and the transfer that fulfils it. */
    Long destinationWarehouseId,
    String destinationWarehouseName,
    Long stockTransferId,
    String transferNumber,
    /** Optimistic version used to prevent an edit from overwriting changes made at another workstation. */
    long version,
    Long businessUnitId,
    String businessUnitName,
    String notes,
    /** Where it came in from: {@code DESKTOP}, {@code API} or {@code LOJA_ONLINE} (docs/LOJA_ONLINE_SPEC.md §3.5). */
    String origin,
    /** PT-MZ label of the source: "Desktop", "API · {key}" or "Loja online". */
    String originLabel,
    /** Contact phone left by an external system; null for desktop orders. */
    String contactPhone,
    /** Online store: "Levantamento — {store}" or "Entrega — {zone}"; null for the others. */
    String fulfilmentLabel,
    /** Online store: delivery address, only for home delivery. */
    String deliveryAddress,
    /** Whoever created the order, who may not approve it unless an administrator. */
    String createdBy
) {
    /** Backward-compatible constructor from before segregation of duties. */
    public OrderDTO(Long id, String orderNumber, Long clientId, String clientName, String clientTaxId,
                    String walkInName, BigDecimal totalBeforeTax, BigDecimal taxAmount, BigDecimal totalAmount,
                    String status, Long invoiceId, List<OrderLineDTO> lines, LocalDateTime createdAt,
                    LocalDateTime printedAt, int printCount, String lastPrintedBy,
                    OrderKind kind, String kindLabel, String statusLabel,
                    Long quotationId, String quotationNumber, String paymentTerms,
                    String deliveryTerms, LocalDate expectedDeliveryDate, boolean deliveryOverdue,
                    Long warehouseId, String warehouseName, Long destinationWarehouseId,
                    String destinationWarehouseName, Long stockTransferId, String transferNumber,
                    long version, Long businessUnitId, String businessUnitName, String notes,
                    String origin, String originLabel, String contactPhone, String fulfilmentLabel,
                    String deliveryAddress) {
        this(id, orderNumber, clientId, clientName, clientTaxId, walkInName, totalBeforeTax, taxAmount,
                totalAmount, status, invoiceId, lines, createdAt, printedAt, printCount, lastPrintedBy,
                kind, kindLabel, statusLabel, quotationId, quotationNumber, paymentTerms, deliveryTerms,
                expectedDeliveryDate, deliveryOverdue, warehouseId, warehouseName, destinationWarehouseId,
                destinationWarehouseName, stockTransferId, transferNumber, version, businessUnitId, businessUnitName,
                notes, origin, originLabel, contactPhone, fulfilmentLabel, deliveryAddress, null);
    }

    /** Backward-compatible 35-parameter constructor, with no source and no delivery (desktop order). */
    public OrderDTO(Long id, String orderNumber, Long clientId, String clientName, String clientTaxId,
                    String walkInName, BigDecimal totalBeforeTax, BigDecimal taxAmount, BigDecimal totalAmount,
                    String status, Long invoiceId, List<OrderLineDTO> lines, LocalDateTime createdAt,
                    LocalDateTime printedAt, int printCount, String lastPrintedBy,
                    OrderKind kind, String kindLabel, String statusLabel,
                    Long quotationId, String quotationNumber, String paymentTerms,
                    String deliveryTerms, LocalDate expectedDeliveryDate, boolean deliveryOverdue,
                    Long warehouseId, String warehouseName, Long destinationWarehouseId,
                    String destinationWarehouseName, Long stockTransferId, String transferNumber,
                    long version, Long businessUnitId, String businessUnitName, String notes) {
        this(id, orderNumber, clientId, clientName, clientTaxId, walkInName, totalBeforeTax, taxAmount,
                totalAmount, status, invoiceId, lines, createdAt, printedAt, printCount, lastPrintedBy,
                kind, kindLabel, statusLabel, quotationId, quotationNumber, paymentTerms, deliveryTerms,
                expectedDeliveryDate, deliveryOverdue, warehouseId, warehouseName, destinationWarehouseId,
                destinationWarehouseName, stockTransferId, transferNumber, version, businessUnitId, businessUnitName,
                notes, "DESKTOP", "Desktop", null, null, null);
    }

    /** Construtor retrocompatível de 34 parâmetros sem notes. */
    public OrderDTO(Long id, String orderNumber, Long clientId, String clientName, String clientTaxId,
                    String walkInName, BigDecimal totalBeforeTax, BigDecimal taxAmount, BigDecimal totalAmount,
                    String status, Long invoiceId, List<OrderLineDTO> lines, LocalDateTime createdAt,
                    LocalDateTime printedAt, int printCount, String lastPrintedBy,
                    OrderKind kind, String kindLabel, String statusLabel,
                    Long quotationId, String quotationNumber, String paymentTerms,
                    String deliveryTerms, LocalDate expectedDeliveryDate, boolean deliveryOverdue,
                    Long warehouseId, String warehouseName, Long destinationWarehouseId,
                    String destinationWarehouseName, Long stockTransferId, String transferNumber,
                    long version, Long businessUnitId, String businessUnitName) {
        this(id, orderNumber, clientId, clientName, clientTaxId, walkInName, totalBeforeTax, taxAmount,
                totalAmount, status, invoiceId, lines, createdAt, printedAt, printCount, lastPrintedBy,
                kind, kindLabel, statusLabel, quotationId, quotationNumber, paymentTerms, deliveryTerms,
                expectedDeliveryDate, deliveryOverdue, warehouseId, warehouseName, destinationWarehouseId,
                destinationWarehouseName, stockTransferId, transferNumber, version, businessUnitId, businessUnitName, null);
    }

    /** Construtor retrocompatível sem unidade de negócio. */
    public OrderDTO(Long id, String orderNumber, Long clientId, String clientName, String clientTaxId,
                    String walkInName, BigDecimal totalBeforeTax, BigDecimal taxAmount, BigDecimal totalAmount,
                    String status, Long invoiceId, List<OrderLineDTO> lines, LocalDateTime createdAt,
                    LocalDateTime printedAt, int printCount, String lastPrintedBy,
                    OrderKind kind, String kindLabel, String statusLabel,
                    Long quotationId, String quotationNumber, String paymentTerms,
                    String deliveryTerms, LocalDate expectedDeliveryDate, boolean deliveryOverdue,
                    Long warehouseId, String warehouseName, Long destinationWarehouseId,
                    String destinationWarehouseName, Long stockTransferId, String transferNumber,
                    long version) {
        this(id, orderNumber, clientId, clientName, clientTaxId, walkInName, totalBeforeTax, taxAmount,
                totalAmount, status, invoiceId, lines, createdAt, printedAt, printCount, lastPrintedBy,
                kind, kindLabel, statusLabel, quotationId, quotationNumber, paymentTerms, deliveryTerms,
                expectedDeliveryDate, deliveryOverdue, warehouseId, warehouseName, destinationWarehouseId,
                destinationWarehouseName, stockTransferId, transferNumber, version, null, null, null);
    }

    /** Backward-compatible constructor for callers that built the DTO before the flow existed. */
    public OrderDTO(Long id, String orderNumber, Long clientId, String clientName, String clientTaxId,
                    String walkInName, BigDecimal totalBeforeTax, BigDecimal taxAmount, BigDecimal totalAmount,
                    String status, Long invoiceId, List<OrderLineDTO> lines, LocalDateTime createdAt,
                    LocalDateTime printedAt, int printCount, String lastPrintedBy) {
        this(id, orderNumber, clientId, clientName, clientTaxId, walkInName, totalBeforeTax, taxAmount,
                totalAmount, status, invoiceId, lines, createdAt, printedAt, printCount, lastPrintedBy,
                OrderKind.FORMAL_ORDER, OrderKind.FORMAL_ORDER.label());
    }

    /** Backward-compatible constructor for callers that declare the flow but not the source/terms. */
    public OrderDTO(Long id, String orderNumber, Long clientId, String clientName, String clientTaxId,
                    String walkInName, BigDecimal totalBeforeTax, BigDecimal taxAmount, BigDecimal totalAmount,
                    String status, Long invoiceId, List<OrderLineDTO> lines, LocalDateTime createdAt,
                    LocalDateTime printedAt, int printCount, String lastPrintedBy,
                    OrderKind kind, String kindLabel) {
        this(id, orderNumber, clientId, clientName, clientTaxId, walkInName, totalBeforeTax, taxAmount,
                totalAmount, status, invoiceId, lines, createdAt, printedAt, printCount, lastPrintedBy,
                kind, kindLabel, OrderStatusLabel.of(status), null, null, null, null, null, false,
                null, null, null, null, null, null, 0L, null, null);
    }
}
