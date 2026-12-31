package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderEvent;
import mz.multicore.erp.modules.comercial.model.OrderSeparationAdjustment;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.OrderEventRepository;
import mz.multicore.erp.modules.comercial.repository.OrderRepository;
import mz.multicore.erp.modules.comercial.repository.OrderSeparationAdjustmentRepository;
import mz.multicore.erp.modules.printing.OrderSeparationAdjustmentSheetRenderer;
import mz.multicore.erp.modules.printing.OrderSeparationAdjustmentSheetRenderer.Row;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Records the changes made to orders that were already with the warehouse and prints the adjustment sheet
 * with the latest revision. See docs/ORDER_EDITOR_SPEC.md §Alteração em separação.
 */
@Service
public class OrderSeparationAdjustmentService {

    static final String EVENT_TYPE = "SEPARATION_AMENDED";

    private final OrderRepository orderRepository;
    private final OrderSeparationAdjustmentRepository adjustmentRepository;
    private final OrderEventRepository eventRepository;
    private final OrderSeparationAdjustmentSheetRenderer renderer;

    public OrderSeparationAdjustmentService(OrderRepository orderRepository,
                                            OrderSeparationAdjustmentRepository adjustmentRepository,
                                            OrderEventRepository eventRepository,
                                            OrderSeparationAdjustmentSheetRenderer renderer) {
        this.orderRepository = orderRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.eventRepository = eventRepository;
        this.renderer = renderer;
    }

    /** Saves the next revision and the order event. Called within the change's transaction. */
    void record(Order order, String previousStatus, List<OrderSeparationAmendment.Change> changes) {
        int revision = adjustmentRepository.findLatestRevision(order.getId()) + 1;
        String user = CurrentUserContext.getUsername();
        for (OrderSeparationAmendment.Change change : changes) {
            OrderSeparationAdjustment adjustment = new OrderSeparationAdjustment();
            adjustment.setOrder(order);
            adjustment.setRevision(revision);
            adjustment.setProduct(change.product());
            adjustment.setQuantityToPick(change.toPick());
            adjustment.setQuantityToReturn(change.toReturn());
            adjustment.setCreatedBy(user);
            adjustmentRepository.save(adjustment);
        }
        OrderEvent event = new OrderEvent();
        event.setOrder(order);
        event.setEventType(EVENT_TYPE);
        event.setPreviousStatus(previousStatus);
        event.setNewStatus(order.getStatus());
        event.setActorRole(CurrentUserContext.getRole());
        event.setDetails(truncate("Ajuste de separação n.º " + revision + ": " + describe(changes)));
        event.setCreatedBy(user);
        eventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public byte[] printLatest(Long orderId) {
        PermissionGuard.requireManagerOrAdmin("imprimir ajuste de separação");
        Order order = orderRepository.findById(orderId)
                .filter(VisibleDocuments::isVisible)
                .orElseThrow(() -> new BusinessRuleException("Encomenda não encontrada."));
        CurrentUserContext.requireCompany(order.getCompany().getId());
        int revision = adjustmentRepository.findLatestRevision(orderId);
        if (revision == 0) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber()
                    + " não foi alterada depois de entrar em separação: não há folha de ajuste para imprimir.");
        }
        List<OrderSeparationAdjustment> adjustments =
                adjustmentRepository.findByOrderIdAndRevisionOrderByIdAsc(orderId, revision);
        List<Row> rows = adjustments.stream().map(OrderSeparationAdjustmentService::toRow).toList();
        OrderSeparationAdjustment first = adjustments.get(0);
        return renderer.renderDocument(order, revision, first.getCreatedAt(), first.getCreatedBy(), rows);
    }

    private static Row toRow(OrderSeparationAdjustment adjustment) {
        Product product = adjustment.getProduct();
        return new Row(product.getReference(), product.getBarcode(), product.getName(),
                adjustment.getQuantityToPick(), adjustment.getQuantityToReturn());
    }

    private static String describe(List<OrderSeparationAmendment.Change> changes) {
        return changes.stream().map(change -> change.toPick().signum() > 0
                        ? "separar mais " + plain(change.toPick()) + " de " + change.product().getName()
                        : "devolver " + plain(change.toReturn()) + " de " + change.product().getName())
                .collect(Collectors.joining("; ")) + ".";
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static String truncate(String text) {
        return text.length() <= 1000 ? text : text.substring(0, 997) + "...";
    }
}
