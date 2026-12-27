package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.security.ApprovableDocument;
import mz.multicore.erp.modules.approvals.service.ApprovalCallback;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderStatus;
import mz.multicore.erp.modules.comercial.repository.OrderRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Connects the Approvals Engine to the order lifecycle. An order is born in
 * {@code PENDING_APPROVAL}; when approved it becomes {@code PENDING} (invoiceable via
 * {@code ComercialService.billOrder}); when rejected it becomes {@code CANCELLED}.
 * Stock is only moved at invoicing - approval does not touch inventory.
 */
@Component
public class OrderApprovalCallback implements ApprovalCallback {

    private final OrderRepository orderRepository;

    public OrderApprovalCallback(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public boolean supports(String documentType) {
        return "ORDER".equalsIgnoreCase(documentType);
    }

    @Override
    public Optional<ApprovableDocument> findApprovable(Long documentId) {
        return orderRepository.findById(documentId).map(ApprovableDocument.class::cast);
    }

    @Override
    @Transactional
    public void onApproved(Long documentId) {
        orderRepository.findById(documentId).ifPresent(order -> {
            // Only promotes orders still awaiting approval - never reopens one already invoiced.
            if (OrderStatus.is(order.getStatus(), OrderStatus.PENDING_APPROVAL)) {
                order.setStatus(OrderStatus.PENDING.name());
                orderRepository.save(order);
            }
        });
    }

    @Override
    @Transactional
    public void onRejected(Long documentId, String reason) {
        orderRepository.findById(documentId).ifPresent(order -> {
            if (OrderStatus.is(order.getStatus(), OrderStatus.PENDING_APPROVAL)) {
                order.setStatus(OrderStatus.CANCELLED.name());
                // API orders reserve at creation (API_PUBLICA_WEBHOOKS_SPEC §3.4.1): when rejected, release.
                order.releaseReservation();
                orderRepository.save(order);
            }
        });
    }
}
