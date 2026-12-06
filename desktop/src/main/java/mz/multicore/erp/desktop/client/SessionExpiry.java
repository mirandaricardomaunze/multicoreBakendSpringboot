package mz.multicore.erp.desktop.client;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Reports, once per token, that the server no longer accepts the signed-in session (HTTP 401).
 *
 * <p>Sessions expire after 8 hours. Without this hook every screen kept showing "O servidor recusou o pedido." and the
 * operator had no hint that signing in again fixed it. Several panels refresh at once, so the guard on the token keeps
 * the user from seeing one notice per request. See docs/SESSAO_EXPIRADA_SPEC.md.</p>
 */
public final class SessionExpiry {

    public static final String MESSAGE = "A sua sessão terminou. Entre novamente para continuar.";

    private static final AtomicReference<String> lastNotifiedToken = new AtomicReference<>();
    private static volatile Runnable listener;

    private SessionExpiry() {
    }

    /** Sets the action that returns the user to the login screen; {@code null} turns the hook off. */
    public static void onExpired(Runnable action) {
        listener = action;
        lastNotifiedToken.set(null);
    }

    /** Called by the HTTP layer when an authenticated request answered 401. */
    static void report(String token) {
        if (token == null) {
            return;
        }
        String previous = lastNotifiedToken.getAndSet(token);
        Runnable action = listener;
        if (!Objects.equals(previous, token) && action != null) {
            action.run();
        }
    }
}
