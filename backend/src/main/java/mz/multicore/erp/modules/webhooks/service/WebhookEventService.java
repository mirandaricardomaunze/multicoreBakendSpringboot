package mz.multicore.erp.modules.webhooks.service;

import mz.multicore.erp.architecture.events.CreditNoteApprovedEvent;
import mz.multicore.erp.architecture.events.OrderStatusChangedEvent;
import mz.multicore.erp.architecture.events.SaleRegisteredEvent;
import mz.multicore.erp.architecture.events.StockAvailabilityChangedEvent;
import mz.multicore.erp.modules.webhooks.model.WebhookEventType;
import mz.multicore.erp.modules.webhooks.model.WebhookSubscription;
import mz.multicore.erp.modules.webhooks.repository.WebhookSubscriptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Chooses who receives each webhook event and builds its body (docs/API_PUBLICA_WEBHOOKS_SPEC.md §4.2, §4.2.1,
 * WH-02): only <b>active</b> subscriptions of the event's company that chose that type. With nobody interested no body
 * is built; otherwise one body (same {@code id}) goes to each subscription. Called after the business commit
 * (WH-03), so it reads in a transaction of its own instead of joining the one that has just committed.
 */
@Service
public class WebhookEventService {

    private final WebhookSubscriptionRepository repository;
    private final WebhookDomainEventTranslator translator;
    private final WebhookEventFactory factory;

    /*
     * Choosing the subscriptions only reads, so it reuses the connection the business transaction still holds right
     * after its commit (SUPPORTS) instead of asking the pool for a second one. With REQUIRES_NEW every sale held two
     * connections at once, and from 20 concurrent tills on a 20-connection pool they all waited on each other until
     * the 10 s pool timeout (load test on the VPS, 2026-12-10). Writing the deliveries still opens its own
     * transaction (WebhookDeliveryService.registerPending), and only when some subscription is interested.
     */
    public WebhookEventService(WebhookSubscriptionRepository repository, WebhookDomainEventTranslator translator,
                               WebhookEventFactory factory) {
        this.repository = repository;
        this.translator = translator;
        this.factory = factory;
    }

    @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
    public List<PreparedWebhookEvent> prepare(SaleRegisteredEvent event) {
        return prepare(event.companyId(), WebhookEventType.INVOICE_ISSUED, () -> translator.invoiceIssued(event));
    }

    @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
    public List<PreparedWebhookEvent> prepare(CreditNoteApprovedEvent event) {
        return prepare(event.companyId(), WebhookEventType.CREDIT_NOTE_ISSUED,
                () -> translator.creditNoteIssued(event));
    }

    @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
    public List<PreparedWebhookEvent> prepare(OrderStatusChangedEvent event) {
        return prepare(event.companyId(), WebhookEventType.ORDER_STATUS_CHANGED,
                () -> translator.orderStatusChanged(event));
    }

    @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
    public List<PreparedWebhookEvent> prepare(StockAvailabilityChangedEvent event) {
        return prepare(event.companyId(), WebhookEventType.STOCK_AVAILABILITY_CHANGED,
                () -> translator.stockAvailabilityChanged(event));
    }

    private List<PreparedWebhookEvent> prepare(Long companyId, WebhookEventType type,
                                               Supplier<Optional<TranslatedWebhookEvent>> fact) {
        if (companyId == null) {
            return List.of();
        }
        List<WebhookSubscription> interested = repository.findByCompanyIdAndActiveTrue(companyId).stream()
                .filter(subscription -> subscription.getEvents().contains(type))
                .toList();
        if (interested.isEmpty()) {
            return List.of();
        }
        return fact.get()
                .map(translated -> factory.build(companyId, translated.occurredAt(), translated.data()))
                .map(payload -> interested.stream()
                        .map(subscription -> new PreparedWebhookEvent(subscription.getId(), subscription.getUrl(),
                                payload))
                        .toList())
                .orElse(List.of());
    }
}
