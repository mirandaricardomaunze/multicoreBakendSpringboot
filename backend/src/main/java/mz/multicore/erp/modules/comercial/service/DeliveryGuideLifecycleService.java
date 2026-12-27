package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.SegregationOfDuties;
import mz.multicore.erp.modules.audit.service.AuditTrail;
import mz.multicore.erp.modules.comercial.dto.DeliveryGuideDTO;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideLine;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideStatus;
import mz.multicore.erp.modules.comercial.model.OrderStatus;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.comercial.repository.OrderLineRepository;
import mz.multicore.erp.modules.comercial.repository.OrderRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static mz.multicore.erp.modules.comercial.service.DeliveryGuideQueryService.clientLabel;
import static mz.multicore.erp.modules.comercial.service.DeliveryGuideQueryService.toDTO;

/**
 * Approves, rejects and cancels delivery guides. Approval takes the stock out under a lock so two managers
 * cannot issue it twice; an approved guide can no longer be cancelled and a rejection requires a reason.
 */
@Service
public class DeliveryGuideLifecycleService {
    private final DeliveryGuideRepository guideRepository;
    private final OrderRepository orderRepository;
    private final InventoryService inventoryService;
    private final AuditTrail auditTrail;
    private final DeliveryGuideQueryService queryService;
    /** Null only in the legacy constructor of old tests; there are no reservations to respect then. */
    private final OrderLineRepository orderLineRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public DeliveryGuideLifecycleService(DeliveryGuideRepository guideRepository, OrderRepository orderRepository,
                                         InventoryService inventoryService, AuditTrail auditTrail,
                                         DeliveryGuideQueryService queryService, OrderLineRepository orderLineRepository) {
        this.orderLineRepository = orderLineRepository;
        this.guideRepository = guideRepository;
        this.orderRepository = orderRepository;
        this.inventoryService = inventoryService;
        this.auditTrail = auditTrail;
        this.queryService = queryService;
    }

    public DeliveryGuideLifecycleService(DeliveryGuideRepository guideRepository, OrderRepository orderRepository,
                                         InventoryService inventoryService, AuditTrail auditTrail,
                                         DeliveryGuideQueryService queryService) {
        this(guideRepository, orderRepository, inventoryService, auditTrail, queryService, null);
    }

    @Transactional
    public DeliveryGuideDTO approve(Long id) {
        PermissionGuard.requireManagerOrAdmin("aprovar ou rejeitar guias de remessa");
        // Bloquear antes de ler: dois gerentes a aprovar ao mesmo tempo tirariam o stock duas vezes.
        guideRepository.findForUpdate(id, CurrentUserContext.requireCurrentCompanyId());
        DeliveryGuide guide = requireDecidableGuide(id, "aprovadas");
        if (orderLineRepository != null) {
            OrderStockAvailability.require(null, guide.getWarehouse(), guide.getLines().stream()
                    .map(l -> new OrderStockAvailability.Outgoing(l.getProduct(), l.getQuantity())).toList(),
                    inventoryService, orderLineRepository);
        }

        for (DeliveryGuideLine line : guide.getLines()) {
            String origin = guide.getOrderNumber() == null
                    ? "Guia avulsa" : "Encomenda " + guide.getOrderNumber();
            String desc = String.format("Saída Guia %s (%s) - Cliente %s",
                    guide.getGuideNumber(), origin, clientLabel(guide));
            inventoryService.registerMovement(
                    line.getProduct(),
                    guide.getWarehouse(),
                    line.getQuantity().negate(),
                    "SALE",
                    line.getBatchNumber(),
                    line.getSerialNumber(),
                    desc
            );
        }

        guide.setStatus(DeliveryGuideStatus.APPROVED);
        guide.setApprovedBy(CurrentUserContext.getUsername());
        guide.setApprovedAt(LocalDateTime.now());
        DeliveryGuide saved = guideRepository.save(guide);

        if (saved.getOrderId() != null) markOrder(saved.getOrderId(), OrderStatus.GUIDED.name(), saved.getId());

        auditTrail.recordApproval("DELIVERY_GUIDE_APPROVE",
                "Guia de remessa " + saved.getGuideNumber() + " aprovada — stock expedido.", saved);
        return toDTO(saved);
    }

    @Transactional
    public DeliveryGuideDTO reject(Long id, String rejectionReason) {
        PermissionGuard.requireManagerOrAdmin("aprovar ou rejeitar guias de remessa");
        DeliveryGuide guide = requireDecidableGuide(id, "rejeitadas");
        if (rejectionReason == null || rejectionReason.isBlank()) {
            throw new BusinessRuleException("É obrigatório indicar o motivo da rejeição.");
        }
        guide.setStatus(DeliveryGuideStatus.REJECTED);
        guide.setRejectionReason(rejectionReason);
        guide.setApprovedBy(CurrentUserContext.getUsername());
        guide.setApprovedAt(LocalDateTime.now());
        DeliveryGuide saved = guideRepository.save(guide);

        if (saved.getOrderId() != null) releaseOrder(saved.getOrderId());

        auditTrail.logCurrent("DELIVERY_GUIDE_REJECT",
                "Guia de remessa " + saved.getGuideNumber() + " rejeitada. Motivo: " + rejectionReason);
        return toDTO(saved);
    }

    @Transactional
    public DeliveryGuideDTO cancel(Long id) {
        DeliveryGuide guide = queryService.load(id);
        if (guide.getStatus() == DeliveryGuideStatus.APPROVED) {
            throw new BusinessRuleException("Guias já aprovadas não podem ser canceladas — o stock já saiu.");
        }
        if (guide.getStatus() != DeliveryGuideStatus.PENDING_APPROVAL) {
            throw new BusinessRuleException(
                    "Apenas guias pendentes podem ser canceladas. Estado actual: " + guide.getStatus().getLabel());
        }
        guide.setStatus(DeliveryGuideStatus.CANCELLED);
        DeliveryGuide saved = guideRepository.save(guide);

        if (saved.getOrderId() != null) releaseOrder(saved.getOrderId());

        auditTrail.logCurrent("DELIVERY_GUIDE_CANCEL",
                "Guia de remessa " + saved.getGuideNumber() + " cancelada.");
        return toDTO(saved);
    }

    /** Guide awaiting approval that the current user may decide: never one they created, unless an administrator. */
    private DeliveryGuide requireDecidableGuide(Long id, String decision) {
        DeliveryGuide guide = queryService.load(id);
        if (guide.getStatus() != DeliveryGuideStatus.PENDING_APPROVAL) {
            throw new BusinessRuleException("Apenas guias pendentes podem ser " + decision + ". Estado actual: "
                    + guide.getStatus().getLabel());
        }
        SegregationOfDuties.requireMayApprove(guide, CurrentUserContext.getCurrentUser());
        return guide;
    }

    private void releaseOrder(Long orderId) {
        orderRepository.findById(orderId).ifPresent(order -> {
            order.setStatus(OrderStatus.PENDING.name());
            order.setDeliveryGuideId(null);
            orderRepository.save(order);
        });
    }

    private void markOrder(Long orderId, String status, Long guideId) {
        orderRepository.findById(orderId).ifPresent(order -> {
            order.setStatus(status);
            order.setDeliveryGuideId(guideId);
            orderRepository.save(order);
        });
    }
}
