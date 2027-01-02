package mz.multicore.erp.gui.components;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Reusable form modal. Skeleton: header with title + content area
 * supplied by the caller + Cancelar/Gravar buttons.
 *
 * Typical use:
 * <pre>
 *   ModernFormDialog dlg = new ModernFormDialog(parent, "Novo Fornecedor", buildForm());
 *   dlg.setOnSave(() -> {
 *       // validate + persist; if it throws, the dialog stays open
 *       service.create(...);
 *   });
 *   if (dlg.showDialog()) {
 *       reloadTable();
 *   }
 * </pre>
 */
public class ModernFormDialog {

    private final Window parent;
    private final JDialog dialog;
    private final JPanel contentPanel;
    private final DialogContentPanel body;
    private final ModernButton saveBtn;
    private final ModernButton cancelBtn;
    private final JPanel buttonRow;
    private final InlineFeedbackPanel feedbackPanel;
    private Runnable onSave;
    private java.util.function.Supplier<java.util.concurrent.Callable<?>> asyncSaveFactory;
    private boolean saved = false;
    private static final int MIN_WIDTH = UIHelper.DIALOG_FORM_MIN_WIDTH + 70;
    private static final int MIN_HEIGHT = 320;

    public ModernFormDialog(Window parent, String title, JComponent content) {
        this(parent, title, null, null, content);
    }

    /**
     * Variant with an explicit header icon. {@code iconCode} is a FontAwesome code
     * (e.g. {@code "fas-file-invoice"}); if {@code null}, it is inferred from the title.
     */
    public ModernFormDialog(Window parent, String title, String iconCode, JComponent content) {
        this(parent, title, iconCode, null, content);
    }

    /**
     * Full premium variant: icon (or inferred from the title) + optional subtitle in the header.
     */
    public ModernFormDialog(Window parent, String title, String iconCode, String subtitle, JComponent content) {
        this.parent = parent;
        this.dialog = new JDialog(parent, title, Dialog.ModalityType.APPLICATION_MODAL);
        dialog.getContentPane().setBackground(UIHelper.BG_DARK);
        String code = iconCode != null ? iconCode : UIHelper.iconForTitle(title);
        dialog.setIconImage(UIHelper.iconImage(code, 24, UIHelper.ACCENT_BLUE));

        JPanel main = new JPanel(new BorderLayout(0, 16));
        main.setBackground(UIHelper.BG_DARK);
        main.setBorder(new EmptyBorder(Spacing.XL, Spacing.XL, Spacing.XL, Spacing.XL));

        // Header premium — badge com ícone + título + subtítulo + divisória
        main.add(UIHelper.buildPremiumHeader(code, title, subtitle), BorderLayout.NORTH);

        // Content — sempre dentro de scroll vertical (modal responsivo: a tabela/campos
        // never push the dialog off the screen; a scrollbar appears when needed).
        contentPanel = new JPanel(new BorderLayout(0, 10));
        contentPanel.setBackground(UIHelper.BG_DARK);
        feedbackPanel = new InlineFeedbackPanel();
        contentPanel.add(feedbackPanel, BorderLayout.NORTH);
        body = new DialogContentPanel(content);
        JScrollPane contentScroll = new JScrollPane(body);
        contentScroll.setBorder(BorderFactory.createEmptyBorder());
        contentScroll.setOpaque(false);
        contentScroll.getViewport().setOpaque(false);
        contentScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        contentScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        contentScroll.getVerticalScrollBar().setUnitIncrement(16);
        contentPanel.add(contentScroll, BorderLayout.CENTER);
        main.add(contentPanel, BorderLayout.CENTER);

        // Buttons
        cancelBtn = ButtonStyles.cancelButton();
        cancelBtn.setPreferredSize(new Dimension(110, 38));
        cancelBtn.addActionListener(e -> dialog.dispose());

        saveBtn = ButtonStyles.main(UIHelper.createSuccessButton("Gravar"));
        saveBtn.setIcon(UIHelper.icon("fas-save", 14));
        saveBtn.setPreferredSize(new Dimension(150, 38));
        saveBtn.addActionListener(e -> attemptSave());

        buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttonRow.setOpaque(false);
        buttonRow.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIHelper.GRID),
                new EmptyBorder(Spacing.LG, 0, 0, 0)));
        buttonRow.add(cancelBtn);
        buttonRow.add(saveBtn);
        main.add(buttonRow, BorderLayout.SOUTH);

        dialog.add(main);
        dialog.pack();
        // Responsive: never larger than the main window; the scroll handles any excess. The modal is
        // bounded and centred inside the main window, so it never "leaves" it.
        Dimension area = UIHelper.mainArea().getSize();
        int maxW = (int) (area.width * 0.94);
        int maxH = (int) (area.height * 0.94);
        Dimension size = dialog.getSize();
        int w = Math.min(maxW, Math.max(MIN_WIDTH, size.width));
        int h = Math.min(maxH, Math.max(MIN_HEIGHT, size.height));
        dialog.setSize(w, h);
        dialog.setMinimumSize(new Dimension(Math.min(MIN_WIDTH, maxW), Math.min(MIN_HEIGHT, maxH)));
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.getRootPane().registerKeyboardAction(e -> {
                    if (saveBtn.getParent() != null && saveBtn.isVisible() && saveBtn.isEnabled()) attemptSave();
                }, KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_S,
                        java.awt.event.InputEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        UIHelper.containWithinMain(dialog);
    }

    public ModernFormDialog setOnSave(Runnable onSave) {
        this.onSave = onSave;
        this.asyncSaveFactory = null;
        return this;
    }

    /**
     * Saves off the EDT. The factory runs on the EDT to validate/capture the fields; the returned task
     * only makes the remote call. On error the modal stays open and the buttons are re-enabled.
     */
    public ModernFormDialog setOnSaveAsync(
            java.util.function.Supplier<java.util.concurrent.Callable<?>> asyncSaveFactory) {
        this.asyncSaveFactory = asyncSaveFactory;
        this.onSave = null;
        return this;
    }

    /**
     * Turns the modal into a **read-only inspector**: removes the "Gravar" button and "Cancelar" becomes
     * the single "Fechar" button. For viewing details without a save action.
     */
    public ModernFormDialog asReadOnly(String closeLabel) {
        buttonRow.remove(saveBtn);
        cancelBtn.setText(closeLabel == null ? "Fechar" : closeLabel);
        cancelBtn.setIcon(UIHelper.icon("fas-check", 14));
        cancelBtn.setPreferredSize(new Dimension(130, 38));
        buttonRow.revalidate();
        buttonRow.repaint();
        return this;
    }

    /**
     * Adds an extra action button to the footer (to the left of Cancelar/Gravar). The caller wires
     * the action and, if needed, closes the modal via {@link #close()}. E.g. "Rejeitar" in the
     * approval decision modal.
     */
    public ModernFormDialog addActionButton(ModernButton btn) {
        ButtonStyles.dialogExtra(btn);
        btn.setPreferredSize(new Dimension(130, 38));
        buttonRow.add(btn, 0);
        buttonRow.revalidate();
        buttonRow.repaint();
        return this;
    }

    /**
     * Adds a footer button right before the confirm button (after "Cancelar"), for actions that
     * move the form forward, like "Anterior"/"Seguinte" in a multi-step form.
     */
    public ModernFormDialog addActionButtonBeforeConfirm(ModernButton btn) {
        ButtonStyles.dialogExtra(btn);
        btn.setPreferredSize(new Dimension(130, 38));
        int index = java.util.Arrays.asList(buttonRow.getComponents()).indexOf(saveBtn);
        buttonRow.add(btn, index < 0 ? buttonRow.getComponentCount() : index);
        buttonRow.revalidate();
        buttonRow.repaint();
        return this;
    }

    /** Closes the modal programmatically (for extra actions that end the dialog). */
    public void close() {
        dialog.dispose();
    }

    /** Customises the confirm button (text + icon). Useful when "Gravar" is not the right action. */
    public ModernFormDialog setConfirmButton(String label, String iconCode) {
        saveBtn.setText(label);
        if (iconCode != null) {
            saveBtn.setIcon(UIHelper.icon(iconCode, 14));
        }
        return this;
    }

    /**
     * Shows or hides the confirm button. A multi-step form hides it until the last step; while
     * hidden, Ctrl+S and {@link #submit()} do nothing.
     */
    public ModernFormDialog setConfirmVisible(boolean visible) {
        saveBtn.setVisible(visible);
        buttonRow.revalidate();
        buttonRow.repaint();
        return this;
    }

    /** Disables the confirm button and shows why; Ctrl+S and {@link #submit()} do nothing. A null reason changes nothing. */
    public ModernFormDialog setConfirmBlocked(String reason) {
        if (reason == null) return this;
        saveBtn.setEnabled(false);
        saveBtn.setToolTipText(reason);
        feedbackPanel.show(FeedbackType.WARNING, "Precisa da decisão de outra pessoa", reason, null, null);
        return this;
    }

    /** Personaliza o botão de cancelamento (texto + ícone). */
    public ModernFormDialog setCancelButton(String label, String iconCode) {
        cancelBtn.setText(label);
        if (iconCode != null) {
            cancelBtn.setIcon(UIHelper.icon(iconCode, 14));
        }
        return this;
    }

    /**
     * Preferred size, bounded by the main window. It is never opened shorter than its fields (they were hidden
     * behind a scroll with the screen half empty); a table gives up the height it can, because it scrolls by itself.
     */
    public ModernFormDialog setSize(int width, int height) {
        Dimension area = UIHelper.mainArea().getSize();
        int w = Math.min((int) (area.width * 0.94), Math.max(MIN_WIDTH, width));
        int needed = Math.max(height, dialog.getPreferredSize().height - DialogContentPanel.shrinkableHeight(body));
        int h = Math.min((int) (area.height * 0.94), Math.max(MIN_HEIGHT, needed));
        dialog.setSize(w, h);
        UIHelper.containWithinMain(dialog);
        return this;
    }

    public Window getParentWindow() {
        return parent;
    }

    public JDialog getDialog() {
        return dialog;
    }

    /** Shows the dialog (blocking). Returns true if Gravar was triggered successfully. */
    public boolean showDialog() {
        Component oldGlassPane = null;
        boolean oldGlassVisible = false;
        RootPaneContainer rpc = (parent instanceof RootPaneContainer r) ? r : null;

        if (rpc != null) {
            oldGlassPane = rpc.getGlassPane();
            oldGlassVisible = oldGlassPane != null && oldGlassPane.isVisible();
            JPanel dimGlass = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    try {
                        g2.setColor(new Color(0, 0, 0, 95));
                        g2.fillRect(0, 0, getWidth(), getHeight());
                    } finally {
                        g2.dispose();
                    }
                }
            };
            dimGlass.setOpaque(false);
            rpc.setGlassPane(dimGlass);
            dimGlass.setVisible(true);
        }

        SwingUtilities.invokeLater(() -> focusFirstComponent(contentPanel));
        try {
            dialog.setVisible(true);
        } finally {
            if (rpc != null && oldGlassPane != null) {
                rpc.setGlassPane(oldGlassPane);
                oldGlassPane.setVisible(oldGlassVisible);
            }
        }
        return saved;
    }

    /**
     * Foca recursivamente o primeiro componente de entrada interactivo (campo de texto ou combo).
     */
    public static boolean focusFirstComponent(Component c) {
        if (c == null) return false;
        if (c instanceof javax.swing.text.JTextComponent tc) {
            if (tc.isEditable() && tc.isEnabled() && tc.isFocusable()) {
                tc.requestFocusInWindow();
                tc.selectAll();
                return true;
            }
        } else if (c instanceof JComboBox<?> combo) {
            if (combo.isEnabled() && combo.isFocusable()) {
                combo.requestFocusInWindow();
                return true;
            }
        }
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                if (focusFirstComponent(child)) return true;
            }
        }
        return false;
    }

    /** Runs the modal's confirmation programmatically (e.g. double-click or Enter on the table). */
    public void submit() {
        if (saveBtn != null && saveBtn.isVisible() && saveBtn.isEnabled() && saveBtn.getParent() != null) {
            attemptSave();
        }
    }

    private void attemptSave() {
        if (asyncSaveFactory != null) {
            try {
                java.util.concurrent.Callable<?> task = asyncSaveFactory.get();
                cancelBtn.setEnabled(false);
                UIHelper.submitAsync(saveBtn, task, ignored -> {
                    cancelBtn.setEnabled(true);
                    saved = true;
                    dialog.dispose();
                }, error -> {
                    cancelBtn.setEnabled(true);
                    showError(error);
                });
            } catch (RuntimeException ex) {
                showError(ex);
            }
            return;
        }
        if (onSave == null) {
            saved = true;
            dialog.dispose();
            return;
        }
        try {
            onSave.run();
            saved = true;
            dialog.dispose();
        } catch (RuntimeException ex) {
            showError(ex);
        }
    }

    private void showError(Throwable error) {
        String message = error == null || error.getMessage() == null || error.getMessage().isBlank()
                ? "Não foi possível concluir a operação. Tente novamente."
                : error.getMessage();
        // A field error is shown on the field itself; the banner only points at it.
        String title = FieldErrors.showIfField(error) ? "Corrija o campo assinalado" : "Não foi possível gravar";
        feedbackPanel.show(FeedbackType.ERROR, title, message, null, null);
        dialog.revalidate();
        dialog.repaint();
    }
}
