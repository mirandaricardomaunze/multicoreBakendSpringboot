package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.dto.CreateOrderRequest;
import mz.multicore.erp.modules.comercial.dto.OrderDTO;
import mz.multicore.erp.modules.comercial.model.ExternalOrderSource;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderKind;
import mz.multicore.erp.modules.comercial.repository.OrderLineRepository;
import mz.multicore.erp.modules.comercial.repository.OrderRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Orders from external systems (public API, online store - docs/API_PUBLICA_WEBHOOKS_SPEC.md §3.4): they are born as
 * {@link OrderKind#FORMAL_ORDER} with the desktop's rules and approval and, in addition, immediately reserve the available
 * stock - the online store cannot sell what is already promised to another order. Without free stock, nothing is
 * saved. The reservation is released on invoicing, cancellation or rejection, as with picking requests.
 */
@Service
@Transactional
public class ExternalOrderPlacementService {

    private final ComercialOrderLifecycleService orderLifecycleService;
    private final OrderRepository orderRepository;
    private final OrderLineRepository orderLineRepository;
    private final InventoryService inventoryService;

    public ExternalOrderPlacementService(ComercialOrderLifecycleService orderLifecycleService,
                                         OrderRepository orderRepository, OrderLineRepository orderLineRepository,
                                         @Lazy InventoryService inventoryService) {
        this.orderLifecycleService = orderLifecycleService;
        this.orderRepository = orderRepository;
        this.orderLineRepository = orderLineRepository;
        this.inventoryService = inventoryService;
    }

    /** @throws InsufficientStockException when the free stock of an item is not enough (the transaction is rolled back) */
    public OrderDTO placeReservedFormalOrder(CreateOrderRequest request, ExternalOrderSource source) {
        OrderDTO created = orderLifecycleService.createOrder(request, OrderKind.FORMAL_ORDER);
        Order order = orderRepository.findById(created.id()).orElseThrow();
        OrderStockAvailability.requireAndReserve(order, inventoryService, orderLineRepository);
        order.setOrigin(source.origin());
        order.setOriginName(source.originName());
        order.setExternalReference(source.externalReference());
        order.setIdempotencyKey(source.idempotencyKey());
        order.setRequestFingerprint(source.requestFingerprint());
        order.setContactPhone(source.contactPhone());
        order.setFulfilmentLabel(source.fulfilmentLabel());
        order.setDeliveryAddress(source.deliveryAddress());
        return orderLifecycleService.toDTO(orderRepository.save(order));
    }

    /** The external order already created with this idempotency key in the company (SPEC §3.4.2), if any. */
    @Transactional(readOnly = true)
    public Optional<PlacedExternalOrder> findPlaced(Long companyId, String idempotencyKey) {
        return orderRepository.findByCompanyIdAndIdempotencyKey(companyId, idempotencyKey)
                .map(order -> new PlacedExternalOrder(orderLifecycleService.toDTO(order), order.getRequestFingerprint()));
    }
}
