package mz.multicore.erp.modules.inventory.dto;

import java.time.LocalDateTime;
import java.util.List;

public record StockTransferDTO(
        Long id,
        String transferNumber,
        LocalDateTime transferDate,
        Long companyId,
        Long originWarehouseId,
        String originWarehouseName,
        Long destinationWarehouseId,
        String destinationWarehouseName,
        String status,
        String responsible,
        String vehicle,
        String notes,
        String approvedBy,
        LocalDateTime approvedAt,
        String rejectionReason,
        List<StockTransferLineDTO> lines,
        /** Replenishment order linked to this transfer; null when it was made directly. */
        Long orderId,
        String orderNumber,
        String driverName,
        String vehiclePlate,
        Long version,
        Long businessUnitId,
        String businessUnitName,
        /** Requires receipt confirmation at the destination (stock in transit). */
        boolean requiresReceipt,
        /** Moment the goods left the origin (start of transit). */
        LocalDateTime dispatchedAt,
        String receivedBy,
        LocalDateTime receivedAt,
        String receiptNotes,
        /** Whoever created the transfer, who may not approve it unless an administrator. */
        String createdBy
) {
    /** Backward-compatible constructor from before segregation of duties. */
    public StockTransferDTO(Long id, String transferNumber, LocalDateTime transferDate, Long companyId,
                            Long originWarehouseId, String originWarehouseName, Long destinationWarehouseId,
                            String destinationWarehouseName, String status, String responsible, String vehicle,
                            String notes, String approvedBy, LocalDateTime approvedAt, String rejectionReason,
                            List<StockTransferLineDTO> lines, Long orderId, String orderNumber,
                            String driverName, String vehiclePlate, Long version,
                            Long businessUnitId, String businessUnitName, boolean requiresReceipt,
                            LocalDateTime dispatchedAt, String receivedBy, LocalDateTime receivedAt,
                            String receiptNotes) {
        this(id, transferNumber, transferDate, companyId, originWarehouseId, originWarehouseName,
                destinationWarehouseId, destinationWarehouseName, status, responsible, vehicle, notes,
                approvedBy, approvedAt, rejectionReason, lines, orderId, orderNumber, driverName,
                vehiclePlate, version, businessUnitId, businessUnitName, requiresReceipt, dispatchedAt,
                receivedBy, receivedAt, receiptNotes, null);
    }

    /** Construtor retrocompatível de 23 argumentos (anterior ao stock em trânsito). */
    public StockTransferDTO(Long id, String transferNumber, LocalDateTime transferDate, Long companyId,
                            Long originWarehouseId, String originWarehouseName, Long destinationWarehouseId,
                            String destinationWarehouseName, String status, String responsible, String vehicle,
                            String notes, String approvedBy, LocalDateTime approvedAt, String rejectionReason,
                            List<StockTransferLineDTO> lines, Long orderId, String orderNumber,
                            String driverName, String vehiclePlate, Long version,
                            Long businessUnitId, String businessUnitName) {
        this(id, transferNumber, transferDate, companyId, originWarehouseId, originWarehouseName,
                destinationWarehouseId, destinationWarehouseName, status, responsible, vehicle, notes,
                approvedBy, approvedAt, rejectionReason, lines, orderId, orderNumber, driverName,
                vehiclePlate, version, businessUnitId, businessUnitName, false, null, null, null, null);
    }

    /** Construtor retrocompatível para 21 argumentos (anterior a businessUnitId/businessUnitName). */
    public StockTransferDTO(Long id, String transferNumber, LocalDateTime transferDate, Long companyId,
                            Long originWarehouseId, String originWarehouseName, Long destinationWarehouseId,
                            String destinationWarehouseName, String status, String responsible, String vehicle,
                            String notes, String approvedBy, LocalDateTime approvedAt, String rejectionReason,
                            List<StockTransferLineDTO> lines, Long orderId, String orderNumber,
                            String driverName, String vehiclePlate, Long version) {
        this(id, transferNumber, transferDate, companyId, originWarehouseId, originWarehouseName,
                destinationWarehouseId, destinationWarehouseName, status, responsible, vehicle, notes,
                approvedBy, approvedAt, rejectionReason, lines, orderId, orderNumber, driverName,
                vehiclePlate, version, null, null);
    }

    /** Backward-compatible constructor for callers that built the DTO before internal replenishment existed. */
    public StockTransferDTO(Long id, String transferNumber, LocalDateTime transferDate, Long companyId,
                            Long originWarehouseId, String originWarehouseName, Long destinationWarehouseId,
                            String destinationWarehouseName, String status, String responsible, String vehicle,
                            String notes, String approvedBy, LocalDateTime approvedAt, String rejectionReason,
                            List<StockTransferLineDTO> lines) {
        this(id, transferNumber, transferDate, companyId, originWarehouseId, originWarehouseName,
                destinationWarehouseId, destinationWarehouseName, status, responsible, vehicle, notes,
                approvedBy, approvedAt, rejectionReason, lines, null, null, null, null, null);
    }

    /** Backward-compatible constructor supporting internal replenishment, without explicit transport fields. */
    public StockTransferDTO(Long id, String transferNumber, LocalDateTime transferDate, Long companyId,
                            Long originWarehouseId, String originWarehouseName, Long destinationWarehouseId,
                            String destinationWarehouseName, String status, String responsible, String vehicle,
                            String notes, String approvedBy, LocalDateTime approvedAt, String rejectionReason,
                            List<StockTransferLineDTO> lines, Long orderId, String orderNumber) {
        this(id, transferNumber, transferDate, companyId, originWarehouseId, originWarehouseName,
                destinationWarehouseId, destinationWarehouseName, status, responsible, vehicle, notes,
                approvedBy, approvedAt, rejectionReason, lines, orderId, orderNumber, null, null, null);
    }

    /** Backward-compatible constructor with explicit transport, from before optimistic locking. */
    public StockTransferDTO(Long id, String transferNumber, LocalDateTime transferDate, Long companyId,
                            Long originWarehouseId, String originWarehouseName, Long destinationWarehouseId,
                            String destinationWarehouseName, String status, String responsible, String vehicle,
                            String notes, String approvedBy, LocalDateTime approvedAt, String rejectionReason,
                            List<StockTransferLineDTO> lines, Long orderId, String orderNumber,
                            String driverName, String vehiclePlate) {
        this(id, transferNumber, transferDate, companyId, originWarehouseId, originWarehouseName,
                destinationWarehouseId, destinationWarehouseName, status, responsible, vehicle, notes,
                approvedBy, approvedAt, rejectionReason, lines, orderId, orderNumber, driverName,
                vehiclePlate, null);
    }
}
