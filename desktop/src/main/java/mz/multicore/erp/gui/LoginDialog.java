package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.version.ClientVersion;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.desktop.client.ApiClientException;
import mz.multicore.erp.desktop.client.AuthApiClient;
import mz.multicore.erp.desktop.client.DesktopApiClient;
import mz.multicore.erp.desktop.session.DesktopSession;
import mz.multicore.erp.gui.components.AboutDialog;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.ModernPanel;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/**
 * Janela em ecrã inteiro de autenticação do Multicore ERP.
 * Apresenta imagem de fundo corporativa escurecida e cartão centralizado
 * com uma única acção primária ("Entrar"); sair faz-se por Esc ou pelo link discreto.
 * Autentica contra a API do backend fora do EDT via SwingWorker.
 */
public class LoginDialog extends JFrame {

    private final AuthApiClient authApiClient;
    private final Consumer<DesktopSession> onAuthenticated;
    private final LoginCredentialsCard credentialsCard;

    private boolean busy = false;
    private DesktopSession authenticatedSession;

    public LoginDialog(AuthApiClient authApiClient) {
        this(authApiClient, null);
    }

    public LoginDialog(AuthApiClient authApiClient, Consumer<DesktopSession> onAuthenticated) {
        super("MULTICORE — Entrar");
        this.authApiClient = authApiClient;
        this.onAuthenticated = onAuthenticated;
        this.credentialsCard = new LoginCredentialsCard(this::tryLogin, this::onCancel);

        setType(Window.Type.NORMAL);
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setSize(1280, 800);
        setMinimumSize(new Dimension(800, 600));
        setLocationRelativeTo(null);
        setResizable(true);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setAlwaysOnTop(false);
        setIconImages(UIHelper.getAppIcons());
        getContentPane().setBackground(new Color(248, 250, 252));

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                toFront();
                requestFocus();
                credentialsCard.initialFocusTarget().requestFocusInWindow();
            }
        });

        LoginBackgroundPanel backgroundPanel = new LoginBackgroundPanel();
        backgroundPanel.setLayout(new BorderLayout());

        JScrollPane scrollPane = new JScrollPane(buildContent());
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        backgroundPanel.add(scrollPane, BorderLayout.CENTER);

        backgroundPanel.add(buildFooter(), BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(backgroundPanel, BorderLayout.CENTER);

        getRootPane().registerKeyboardAction(e -> onCancel(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    public DesktopSession getAuthenticatedSession() { return authenticatedSession; }
    JTextField getUsernameField() { return credentialsCard.getUsernameField(); }
    JPasswordField getPasswordField() { return credentialsCard.getPasswordField(); }
    JButton getTogglePasswordButton() { return credentialsCard.getTogglePasswordButton(); }
    public ModernButton getCancelButton() { return credentialsCard.getCancelButton(); }
    public ModernButton getLoginButton() { return credentialsCard.getLoginButton(); }
    JLabel getCapsLockWarning() { return credentialsCard.getCapsLockWarning(); }
    boolean isPasswordVisible() { return credentialsCard.isPasswordVisible(); }
    void togglePasswordVisibility() { credentialsCard.togglePasswordVisibility(); }
    public ModernPanel getCard() { return credentialsCard.getCard(); }
    void fillCredentials(String username, String password) { credentialsCard.fillCredentials(username, password); }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.CENTER));
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(Spacing.SM, Spacing.XL, Spacing.LG, Spacing.XL));

        JLabel info = new JLabel("Multicore ERP v" + ClientVersion.current() + " • Sistema Integrado de Gestão Empresarial • Moçambique");
        info.setFont(Typography.CAPTION);
        info.setForeground(UIHelper.withAlpha(Color.WHITE, 190));
        info.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        info.setToolTipText("Multicore ERP • Clique para ver detalhes e licença do sistema");
        info.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { AboutDialog.show(LoginDialog.this); }
        });
        footer.add(info);
        return footer;
    }

    private JPanel buildContent() {
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(Spacing.XL, Spacing.XL, Spacing.XL, Spacing.XL));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.gridy = 0; g.anchor = GridBagConstraints.CENTER;
        wrapper.add(credentialsCard.getCard(), g);
        SwingUtilities.invokeLater(() -> credentialsCard.initialFocusTarget().requestFocusInWindow());
        return wrapper;
    }

    public void onCancel() {
        dispose();
        if (getDefaultCloseOperation() == JFrame.EXIT_ON_CLOSE) {
            System.exit(0);
        }
    }

    private void tryLogin() {
        if (busy) return;
        String username = credentialsCard.getUsernameField().getText().trim();
        String password = new String(credentialsCard.getPasswordField().getPassword());
        if (username.isEmpty() || password.isEmpty()) {
            credentialsCard.setError("Indique utilizador e senha.");
            return;
        }

        setBusy(true);
        credentialsCard.setError(" ");
        new SwingWorker<DesktopSession, Void>() {
            @Override
            protected DesktopSession doInBackground() {
                return authApiClient.login(username, password, new LoginSecurityPrompts(LoginDialog.this));
            }

            @Override
            protected void done() {
                try {
                    authenticatedSession = get();
                    credentialsCard.rememberSuccessfulLogin();
                    if (onAuthenticated != null) {
                        onAuthenticated.accept(authenticatedSession);
                    }
                    dispose();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    setBusy(false);
                    credentialsCard.setError(loginFailureMessage(cause));
                    ClientUpdatePrompt.offerIfOutdated(LoginDialog.this, cause, authApiClient.apiConfig());
                    credentialsCard.getPasswordField().setText("");
                    credentialsCard.getPasswordField().requestFocusInWindow();
                }
            }
        }.execute();
    }

    /**
     * Só mostra mensagens escritas por nós (servidor ou cliente). Excepções técnicas do Java
     * trazem o endereço do servidor no texto ("Connection refused: host/porta") e ficam de fora.
     */
    static String loginFailureMessage(Throwable cause) {
        if (cause instanceof ApiClientException
                || cause instanceof IllegalStateException) {
            String message = cause.getMessage();
            if (message != null && !message.isBlank()) {
                return message;
            }
        }
        return DesktopApiClient.UNREACHABLE_MESSAGE;
    }

    private void setBusy(boolean value) {
        this.busy = value;
        credentialsCard.setBusy(value);
    }
}
