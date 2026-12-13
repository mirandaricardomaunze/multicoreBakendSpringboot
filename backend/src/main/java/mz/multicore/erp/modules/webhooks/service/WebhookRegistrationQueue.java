package mz.multicore.erp.modules.webhooks.service;

import jakarta.annotation.PreDestroy;
import mz.multicore.erp.modules.webhooks.model.WebhookEventType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Records webhook deliveries on one background thread instead of the request thread (CG-14).
 *
 * <p>The after-commit listener still holds the business transaction's connection. Recording the delivery there
 * needs a second one ({@code REQUIRES_NEW}): with as many concurrent sales as pool connections, every request
 * waited for a connection held by another and all of them timed out after 10 s, other tenants included. Here only
 * this thread asks for that second connection, so the pool can never run dry because of webhooks.
 *
 * <p>Deliveries still queued when the process stops are lost, as before when the dispatch failed.
 */
@Component
public class WebhookRegistrationQueue {

    private static final Logger log = LoggerFactory.getLogger(WebhookRegistrationQueue.class);

    private final WebhookDeliveryService deliveries;
    private final WebhookDispatcher dispatcher;
    private final Executor executor;

    @Autowired
    public WebhookRegistrationQueue(WebhookDeliveryService deliveries, WebhookDispatcher dispatcher) {
        this(deliveries, dispatcher, Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "webhook-register");
            thread.setDaemon(true);
            return thread;
        }));
    }

    /** Tests pass {@code Runnable::run} to record synchronously. */
    WebhookRegistrationQueue(WebhookDeliveryService deliveries, WebhookDispatcher dispatcher, Executor executor) {
        this.deliveries = deliveries;
        this.dispatcher = dispatcher;
        this.executor = executor;
    }

    /** Queues one pending delivery per prepared event; each subscription fails on its own. */
    public void submit(WebhookEventType type, Long companyId, List<PreparedWebhookEvent> prepared) {
        if (prepared.isEmpty()) {
            return;
        }
        try {
            executor.execute(() -> prepared.forEach(event -> register(type, companyId, event)));
        } catch (RejectedExecutionException e) {
            log.warn("Webhook {} da empresa {} não foi registado: a aplicação está a parar.", type.code(), companyId);
        }
    }

    private void register(WebhookEventType type, Long companyId, PreparedWebhookEvent event) {
        try {
            dispatcher.dispatch(deliveries.registerPending(event));
        } catch (RuntimeException e) {
            log.warn("Webhook {} da empresa {} (subscrição {}) falhou ao registar ou despachar: {}", type.code(),
                    companyId, event.subscriptionId(), e.getClass().getSimpleName());
        }
    }

    @PreDestroy
    void shutdown() throws InterruptedException {
        if (executor instanceof ExecutorService service) {
            service.shutdown();
            service.awaitTermination(10, TimeUnit.SECONDS);
        }
    }
}
