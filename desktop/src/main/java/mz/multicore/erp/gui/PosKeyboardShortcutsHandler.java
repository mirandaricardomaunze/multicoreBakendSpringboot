package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.FormControls;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.pricing.DiscountPercent;
import mz.multicore.erp.gui.components.DiscountField;
import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.ModernMessageDialog;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.gui.users.ManagerPinDialog;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;

/**
 * Gestor e vinculador central de atalhos rápidos de teclado do POS (F1 a F12, ESC, DELETE, +, -).
 */
public final class PosKeyboardShortcutsHandler {

    private PosKeyboardShortcutsHandler() {}

    /**
     * Installs the keyboard shortcuts on the POS panel and the cart table.
     */
    public static void install(POSPanel panel) {
        if (panel == null) return;

        InputMap input = panel.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        ActionMap actions = panel.getActionMap();

        // Teclas de Função Globais (F1 a F12)
        bind(input, actions, "posHelp", KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), () -> showHelp(panel));
        bind(input, actions, "posProductSearch", KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), () -> focusProductSearch(panel));
        bind(input, actions, "posBarcodeSearch", KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), () -> focusBarcode(panel));
        bind(input, actions, "posClientSearch", KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0), () -> focusClientSearch(panel));
        bind(input, actions, "posDiscount", KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), () -> applyDiscountPrompt(panel));
        bind(input, actions, "posEditQuantity", KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0), () -> editQuantity(panel));
        bind(input, actions, "posQuotation", KeyStroke.getKeyStroke(KeyEvent.VK_F7, 0), () -> openQuotationImport(panel));
        bind(input, actions, "posReturn", KeyStroke.getKeyStroke(KeyEvent.VK_F8, 0), () -> openReturn(panel));
        bind(input, actions, "posCashMove", KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), () -> manageCash(panel));
        bind(input, actions, "posCheckout", KeyStroke.getKeyStroke(KeyEvent.VK_F10, 0), () -> checkout(panel));
        bind(input, actions, "posToggleView", KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), () -> toggleView(panel));
        bind(input, actions, "posCloseSession", KeyStroke.getKeyStroke(KeyEvent.VK_F12, 0), () -> closeSession(panel));

        // Atalhos de Edição e Cancelamento
        bind(input, actions, "posCancelOrClear", KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), () -> cancelOrClear(panel));
        bind(input, actions, "posNewSale", KeyStroke.getKeyStroke(KeyEvent.VK_N, KeyEvent.CTRL_DOWN_MASK), () -> newSale(panel));
        bind(input, actions, "posSuspendSale", KeyStroke.getKeyStroke(KeyEvent.VK_S, KeyEvent.CTRL_DOWN_MASK), panel.suspendedSaleActions::suspendCurrentSale);
        bind(input, actions, "posResumeSale", KeyStroke.getKeyStroke(KeyEvent.VK_R, KeyEvent.CTRL_DOWN_MASK), panel.suspendedSaleActions::openResumeDialog);

        // Shortcuts restricted to focus on the cart table (they do not interfere with text fields)
        if (panel.cartTable != null) {
            InputMap tableInput = panel.cartTable.getInputMap(JComponent.WHEN_FOCUSED);
            ActionMap tableActions = panel.cartTable.getActionMap();

            bind(tableInput, tableActions, "posRemoveLine", KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), panel::removeFromCart);
            bind(tableInput, tableActions, "posIncreaseNumPad", KeyStroke.getKeyStroke(KeyEvent.VK_ADD, 0), () -> panel.changeSelectedQuantity(BigDecimal.ONE));
            bind(tableInput, tableActions, "posIncreasePlus", KeyStroke.getKeyStroke(KeyEvent.VK_PLUS, 0), () -> panel.changeSelectedQuantity(BigDecimal.ONE));
            bind(tableInput, tableActions, "posDecreaseNumPad", KeyStroke.getKeyStroke(KeyEvent.VK_SUBTRACT, 0), () -> panel.changeSelectedQuantity(BigDecimal.ONE.negate()));
            bind(tableInput, tableActions, "posDecreaseMinus", KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, 0), () -> panel.changeSelectedQuantity(BigDecimal.ONE.negate()));
        }
    }

    public static void showHelp(POSPanel panel) {
        PosShortcutHelpDialog.show(panel);
    }

    public static void focusProductSearch(POSPanel panel) {
        if (panel.productSearchField != null) {
            panel.productSearchField.requestFocusInWindow();
            panel.productSearchField.selectAll();
        }
    }

    public static void focusBarcode(POSPanel panel) {
        if (panel.barcodeField != null) {
            panel.barcodeField.requestFocusInWindow();
            panel.barcodeField.selectAll();
        }
    }

    public static void focusClientSearch(POSPanel panel) {
        if (panel.clientSearchField != null) {
            panel.clientSearchField.requestFocusInWindow();
            panel.clientSearchField.selectAll();
        }
    }

    public static void editQuantity(POSPanel panel) {
        panel.editSelectedCartQuantity();
    }

    public static void openQuotationImport(POSPanel panel) {
        if (panel != null && panel.quotationActions != null) {
            panel.quotationActions.openImportDialog();
        }
    }

    public static void openLoyalty(POSPanel panel) {
        panel.openLoyaltyDialog();
    }

    // Returns and cash movements are refused to a seller by the server (2026-12-26): F8/F9 do nothing for one.
    public static void openReturn(POSPanel panel) {
        if (SignedInUser.canChangeRecords()) panel.showReturnDialog();
    }

    public static void manageCash(POSPanel panel) {
        if (SignedInUser.canChangeRecords()) panel.manageCashMovements();
    }

    public static void checkout(POSPanel panel) {
        panel.runCheckout();
    }

    public static void toggleView(POSPanel panel) {
        panel.selectView(!panel.isHistoryView());
    }

    public static void closeSession(POSPanel panel) {
        panel.closeSession();
    }

    public static void newSale(POSPanel panel) {
        if (panel.cartItems.isEmpty()) {
            focusBarcode(panel);
            return;
        }
        cancelOrClear(panel);
    }

    public static void cancelOrClear(POSPanel panel) {
        if (panel.cartItems.isEmpty()) {
            focusBarcode(panel);
            return;
        }

        boolean clear = ModernMessageDialog.confirm(panel, FeedbackType.WARNING,
                "Cancelar Venda / Limpar Carrinho",
                "Deseja cancelar o atendimento actual e limpar o carrinho de compras?", "Limpar carrinho");

        if (clear) {
            panel.clearCart();
            ToastManager.show(panel, FeedbackType.INFO, "Venda cancelada e carrinho limpo.");
        }
    }

    /**
     * Applies a quick discount (%) to the selected line or to the cart.
     */
    public static void applyDiscountPrompt(POSPanel panel) {
        if (panel.cartItems.isEmpty()) {
            panel.showPosNotice(FeedbackType.WARNING, "Carrinho Vazio",
                    "Adicione artigos ao carrinho antes de aplicar descontos.");
            return;
        }

        int selectedView = panel.cartTable.getSelectedRow();
        if (selectedView < 0) {
            panel.showPosNotice(FeedbackType.WARNING, "Seleccione uma Linha",
                    "Escolha o artigo no carrinho para aplicar o desconto de linha.");
            return;
        }

        int selectedModel = panel.cartTable.convertRowIndexToModel(selectedView);
        if (selectedModel >= panel.cartItems.size()) return;

        POSPanel.CartItem item = panel.cartItems.get(selectedModel);

        DiscountField discountPercentField = new DiscountField(item.discount != null && item.discount.signum() > 0
                ? item.discount.stripTrailingZeros().toPlainString() : "0");

        JPanel form = UIHelper.createDialogForm(
                "Artigo:", readOnlyField(item.product.name()),
                "Preço Unitário:", readOnlyField(String.format("%,.2f MT", item.product.unitPrice())),
                "Desconto (%):", discountPercentField
        );

        boolean confirmed = new ModernFormDialog(UIHelper.mainWindow, "Aplicar Desconto de Linha (F5)",
                "fas-percent", "Introduza a percentagem de desconto a aplicar ao artigo", form)
                .setConfirmButton("Aplicar Desconto", "fas-check")
                .setOnSave(() -> {
                    BigDecimal percent;
                    try {
                        percent = parseDiscountPercent(discountPercentField.getText());
                    } catch (IllegalArgumentException invalid) {
                        throw FieldValidationException.of(discountPercentField, invalid.getMessage());
                    }
                    if (needsManagerPin(percent, CurrentUserContext.getRole()) && !authorizeDiscount(panel, percent)) {
                        throw FieldValidationException.of(discountPercentField, "Um desconto acima de 10% exige o PIN de um gerente.");
                    }
                    item.discount = percent;
                })
                .showDialog();

        if (confirmed) {
            panel.updateCartTotal(selectedModel);
            ToastManager.success(panel, "Desconto de " + DisplayNumbers.qty(item.discount) + "% aplicado a «"
                    + item.product.name() + "».");
        }
    }

    /** The server requires this authorization on the sale: the larger one is kept, because it applies to the whole cart. */
    private static boolean authorizeDiscount(POSPanel panel, BigDecimal percent) {
        return new ManagerPinDialog(panel, pin -> {
            var result = panel.posApiClient.authorizeDiscount(pin, percent);
            if (result.approved() && percent.compareTo(panel.authorizedDiscount) >= 0) {
                panel.discountAuthorization = result.token();
                panel.authorizedDiscount = percent;
            }
            return new ManagerPinDialog.PinResult(result.approved(), result.managerName(), result.message());
        }, "Desconto de " + percent + "%").showDialog();
    }

    /** The manager authorizes with their own session; the cashier needs the PIN above 10%. */
    static boolean needsManagerPin(BigDecimal percent, String role) {
        return percent.compareTo(BigDecimal.TEN) > 0 && !"MANAGER".equals(role) && !"ADMIN".equals(role);
    }

    /** A line discount is always a percentage: that is how LineCalculator and the backend read it. */
    static BigDecimal parseDiscountPercent(String rawText) {
        String text = rawText.trim().replace(',', '.').replace("%", "");
        BigDecimal percent;
        try {
            percent = new BigDecimal(text);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Introduza uma percentagem válida (ex: 5 ou 10).");
        }
        if (!DiscountPercent.isValid(percent)) {
            throw new IllegalArgumentException(DiscountPercent.OUT_OF_RANGE);
        }
        return percent;
    }

    private static JTextField readOnlyField(String text) {
        JTextField f = FormControls.text(text != null ? text : "");
        f.setEditable(false);
        return f;
    }

    private static void bind(InputMap input, ActionMap actions, String name, KeyStroke key, Runnable command) {
        input.put(key, name);
        actions.put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (command != null) command.run();
            }
        });
    }

    /** Testable, backward-compatible entry point to validate the mapping of a key to an action. */
    static void bindShortcut(InputMap input, ActionMap actions, String name,
                             KeyStroke key, Runnable command) {
        bind(input, actions, name, key, command);
    }
}
