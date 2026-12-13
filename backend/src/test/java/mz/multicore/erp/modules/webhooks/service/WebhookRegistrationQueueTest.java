package mz.multicore.erp.modules.webhooks.service;

import mz.multicore.erp.modules.webhooks.model.WebhookEventType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.*;

/** CG-14: the delivery is recorded off the request thread, so a sale never holds two pool connections. */
class WebhookRegistrationQueueTest {

    private final WebhookDeliveryService deliveries = mock(WebhookDeliveryService.class);
    private final List<Long> dispatched = new ArrayList<>();
    private final List<Runnable> queued = new ArrayList<>();
    private final WebhookRegistrationQueue queue = new WebhookRegistrationQueue(deliveries, dispatched::add, queued::add);

    private static PreparedWebhookEvent event(long subscriptionId) {
        return new PreparedWebhookEvent(subscriptionId, "https://loja.example.com/hooks",
                new WebhookEventPayload("evt_" + subscriptionId, WebhookEventType.INVOICE_ISSUED, "{}"));
    }

    @Test
    @DisplayName("CG-14: o pedido só enfileira; gravar e despachar acontece no fio da fila")
    void recordsOnlyWhenTheQueueRuns() {
        when(deliveries.registerPending(any())).thenReturn(10L, 11L);

        queue.submit(WebhookEventType.INVOICE_ISSUED, 1L, List.of(event(1), event(2)));

        verifyNoInteractions(deliveries);
        assertThat(queued).hasSize(1);
        queued.get(0).run();
        assertThat(dispatched).containsExactly(10L, 11L);
    }

    @Test
    @DisplayName("CG-14: uma subscrição que falha não impede as outras")
    void oneFailureDoesNotStopTheOthers() {
        when(deliveries.registerPending(any())).thenThrow(new IllegalStateException("pool")).thenReturn(21L);

        queue.submit(WebhookEventType.INVOICE_ISSUED, 1L, List.of(event(1), event(2)));
        queued.get(0).run();

        assertThat(dispatched).containsExactly(21L);
    }

    @Test
    @DisplayName("CG-14: sem subscrições interessadas não ocupa a fila")
    void nothingToRecord() {
        queue.submit(WebhookEventType.INVOICE_ISSUED, 1L, List.of());

        assertThat(queued).isEmpty();
    }

    @Test
    @DisplayName("CG-14: com a aplicação a parar, a venda não falha por causa do webhook")
    void rejectedWhileStopping() {
        WebhookRegistrationQueue stopping = new WebhookRegistrationQueue(deliveries, dispatched::add, task -> {
            throw new RejectedExecutionException("a parar");
        });

        assertThatCode(() -> stopping.submit(WebhookEventType.INVOICE_ISSUED, 1L, List.of(event(1))))
                .doesNotThrowAnyException();
    }
}
