package mz.multicore.erp.desktop.session;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("desktop")
public class DesktopSessionStore {

    private volatile DesktopSession session;

    public DesktopSession requireSession() {
        if (session == null) {
            throw new IllegalStateException("Não existe uma sessão autenticada no desktop.");
        }
        return session;
    }

    /** Active company of the open session, or {@code null} before login; safe to call from background threads. */
    public Long findActiveCompanyId() {
        DesktopSession current = session;
        return current == null ? null : current.activeCompanyId();
    }

    public void setSession(DesktopSession session) {
        this.session = session;
    }

    public void clear() {
        session = null;
    }
}
