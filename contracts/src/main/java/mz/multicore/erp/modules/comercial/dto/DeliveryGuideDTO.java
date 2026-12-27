package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DeliveryGuideDTO(
        Long id,
        String guideNumber,
        LocalDateTime guideDate,
        Long companyId,
        Long orderId,
        String orderNumber,
        Long clientId,
        String clientName,
        Long warehouseId,
        String warehouseName,
        String status,
        BigDecimal totalAmount,
        String responsible,
        String vehicle,
        String notes,
        String approvedBy,
        LocalDateTime approvedAt,
        String rejectionReason,
        List<DeliveryGuideLineDTO> lines,
        Long businessUnitId,
        String businessUnitName,
        String invoiceNumber,
        /** Whoever created the guide, who may not approve it unless an administrator. */
        String createdBy
) {
    /** Backward-compatible constructor from before segregation of duties. */
    public DeliveryGuideDTO(Long id, String guideNumber, LocalDateTime guideDate, Long companyId,
                            Long orderId, String orderNumber, Long clientId, String clientName,
                            Long warehouseId, String warehouseName, String status, BigDecimal totalAmount,
                            String responsible, String vehicle, String notes, String approvedBy,
                            LocalDateTime approvedAt, String rejectionReason, List<DeliveryGuideLineDTO> lines,
                            Long businessUnitId, String businessUnitName, String invoiceNumber) {
        this(id, guideNumber, guideDate, companyId, orderId, orderNumber, clientId, clientName,
                warehouseId, warehouseName, status, totalAmount, responsible, vehicle, notes,
                approvedBy, approvedAt, rejectionReason, lines, businessUnitId, businessUnitName, invoiceNumber, null);
    }

    public DeliveryGuideDTO(Long id, String guideNumber, LocalDateTime guideDate, Long companyId,
                            Long orderId, String orderNumber, Long clientId, String clientName,
                            Long warehouseId, String warehouseName, String status, BigDecimal totalAmount,
                            String responsible, String vehicle, String notes, String approvedBy,
                            LocalDateTime approvedAt, String rejectionReason, List<DeliveryGuideLineDTO> lines,
                            Long businessUnitId, String businessUnitName) {
        this(id, guideNumber, guideDate, companyId, orderId, orderNumber, clientId, clientName,
                warehouseId, warehouseName, status, totalAmount, responsible, vehicle, notes,
                approvedBy, approvedAt, rejectionReason, lines, businessUnitId, businessUnitName, null);
    }

    public DeliveryGuideDTO(Long id, String guideNumber, LocalDateTime guideDate, Long companyId,
                            Long orderId, String orderNumber, Long clientId, String clientName,
                            Long warehouseId, String warehouseName, String status, BigDecimal totalAmount,
                            String responsible, String vehicle, String notes, String approvedBy,
                            LocalDateTime approvedAt, String rejectionReason, List<DeliveryGuideLineDTO> lines) {
        this(id, guideNumber, guideDate, companyId, orderId, orderNumber, clientId, clientName,
                warehouseId, warehouseName, status, totalAmount, responsible, vehicle, notes,
                approvedBy, approvedAt, rejectionReason, lines, null, null, null);
    }
}
