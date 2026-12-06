package mz.multicore.erp.desktop;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.desktop.client.AuthApiClient;
import mz.multicore.erp.desktop.client.LicenseApiClient;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;
import mz.multicore.erp.desktop.session.DesktopSessionStore;
import mz.multicore.erp.gui.LoginDialog;
import mz.multicore.erp.gui.LicenseAcceptanceDialog;
import mz.multicore.erp.gui.MainFrame;
import mz.multicore.erp.gui.components.UIHelper;
import org.springframework.context.ConfigurableApplicationContext;

import javax.swing.JFrame;
import java.awt.EventQueue;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class DesktopLauncher {

    private final ConfigurableApplicationContext context;
    private AuthApiClient authApiClient;
    private DesktopApiConfig apiConfig;
    private DesktopSession session;
    private MainFrame currentFrame;

    public DesktopLauncher(ConfigurableApplicationContext context) {
        this.context = context;
    }

    public void launch() {
        EventQueue.invokeLater(() -> {
            JFrame.setDefaultLookAndFeelDecorated(true);
            javax.swing.JDialog.setDefaultLookAndFeelDecorated(true);
            UIHelper.loadAndApplySavedTheme();

            apiConfig = DesktopApiConfig.from(context.getEnvironment());
            authApiClient = new AuthApiClient(apiConfig);

            // Trocar de tema reconstrói a janela já com a paleta nova (cobre ícones/pintura custom).
            UIHelper.onThemeChanged = () -> EventQueue.invokeLater(this::rebuildMainFrame);
            // Assinatura expirada com a app aberta → volta ao ecrã de login (re-login bloqueado).
            UIHelper.onForcedLogout = () -> EventQueue.invokeLater(this::logoutToLogin);
            // Sessão terminada no servidor (8 horas ou revogada) → avisa uma vez e volta ao login.
            mz.multicore.erp.desktop.client.SessionExpiry.onExpired(
                    () -> EventQueue.invokeLater(this::sessionExpiredToLogin));

            showLogin();
        });
    }

    /** Mostra a janela de login e, autenticado, prepara o contexto e abre a janela principal. */
    private void showLogin() {
        LoginDialog login = new LoginDialog(authApiClient, this::onAuthenticated);
        login.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        login.setExtendedState(JFrame.MAXIMIZED_BOTH);
        login.setVisible(true);
        login.toFront();
        login.requestFocus();
    }

    private void onAuthenticated(DesktopSession authenticatedSession) {
        this.session = authenticatedSession;
        if (session == null) {
            context.close();
            System.exit(0);
            return;
        }

        if (session.superAdmin()) {
            // Superadmin não tem empresa: corre com papel de plataforma e sem tenant activo.
            CurrentUserContext.setCurrentUser(session.username(), SignedInUser.SUPERADMIN);
        } else {
            if (session.companies().isEmpty()) {
                context.close();
                throw new IllegalStateException("O utilizador autenticado não possui acesso a nenhuma empresa.");
            }
            session.selectCompany(session.companies().get(0).id());
            CurrentUserContext.setCurrentUser(session.username(), session.activeRole());
            CurrentUserContext.setCurrentCompanyId(session.activeCompanyId());
        }
        context.getBean(DesktopSessionStore.class).setSession(session);

        if (!session.superAdmin() && !ensureLicenseAccepted()) {
            try {
                authApiClient.logout(session);
            } finally {
                context.getBean(DesktopSessionStore.class).clear();
                CurrentUserContext.clear();
            }
            session = null;
            showLogin();
            return;
        }

        // Arranque após login: tamanho e posição da última sessão; maximizada por omissão (docs/MEMORIA_ECRA_SPEC.md).
        showMainFrame(mz.multicore.erp.gui.components.WindowPrefs.savedBounds(),
                mz.multicore.erp.gui.components.WindowPrefs.savedState(), true);
    }

    private boolean ensureLicenseAccepted() {
        try {
            LicenseApiClient client = new LicenseApiClient(apiConfig, session);
            mz.multicore.erp.modules.licensing.dto.LicenseTermsDTO terms = client.currentTerms();
            if (terms != null && terms.accepted()) {
                return true;
            }
            LicenseAcceptanceDialog dialog = new LicenseAcceptanceDialog(client);
            dialog.setVisible(true);
            return dialog.isAccepted();
        } catch (Exception ignore) {
            return true;
        }
    }

    /**
     * Logout forçado (assinatura expirada/suspensa): invalida a sessão, fecha a janela sem encerrar a
     * app e volta ao ecrã de login — que recusa o re-login enquanto a assinatura não for regularizada.
     */
    private void logoutToLogin() {
        if (currentFrame != null) {
            try {
                authApiClient.logout(session);
            } catch (RuntimeException ignore) {
                // Melhor esforço: mesmo que a invalidação remota falhe, seguimos para o login.
            }
            context.getBean(DesktopSessionStore.class).clear();
            CurrentUserContext.clear();
            currentFrame.dispose(); // dispose programático → não dispara o fecho da app (windowClosing)
            currentFrame = null;
        }
        session = null;
        showLogin();
    }

    /** The server stopped accepting the session: explain why before showing the login screen again. */
    private void sessionExpiredToLogin() {
        if (currentFrame == null) {
            return;
        }
        mz.multicore.erp.gui.components.ModernMessageDialog.show(currentFrame,
                mz.multicore.erp.gui.components.FeedbackType.INFO, "Sessão terminada",
                "Por segurança, a sessão termina ao fim de 8 horas. Entre novamente para continuar.");
        logoutToLogin();
    }

    private void rebuildMainFrame() {
        // Preserva tamanho/posição E estado (maximizado/normal) ao reconstruir por troca de tema.
        java.awt.Rectangle bounds = currentFrame != null ? currentFrame.getBounds() : null;
        int extendedState = currentFrame != null ? currentFrame.getExtendedState() : java.awt.Frame.MAXIMIZED_BOTH;
        if (currentFrame != null) {
            currentFrame.dispose(); // dispose programático → não dispara o logout (que é em windowClosing)
        }
        showMainFrame(bounds, extendedState, false);
    }

    private void showMainFrame(java.awt.Rectangle bounds, int extendedState, boolean firstStart) {
        MainFrame mainFrame = context.getBean(MainFrame.class); // prototype → instância nova com o tema activo
        mainFrame.applyAuthenticatedUser(session.displayName(), session.activeRole());
        mainFrame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                mz.multicore.erp.gui.components.WindowPrefs.save(mainFrame);
                try {
                    authApiClient.logout(session);
                } finally {
                    context.getBean(DesktopSessionStore.class).clear();
                    CurrentUserContext.clear();
                    context.close();
                }
            }
        });
        if (bounds != null) {
            mainFrame.setBounds(bounds); // preserva tamanho/posição ao reconstruir
        }
        mainFrame.setExtendedState(extendedState); // maximizado no arranque; estado preservado na reconstrução
        currentFrame = mainFrame;
        mainFrame.setVisible(true);
        mainFrame.toFront();
        mainFrame.requestFocus();
        // Aviso de assinatura só no primeiro arranque, não na reconstrução por tema.
        if (firstStart) {
            java.awt.EventQueue.invokeLater(mainFrame::checkSubscriptionOnStartup);
        }
    }
}
