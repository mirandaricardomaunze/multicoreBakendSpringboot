package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.gui.components.NotesArea;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.gui.components.DecimalField;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.QuantityField;
import mz.multicore.erp.gui.components.ProductSearchComboBox;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.modules.comercial.dto.ClientDTO;
import mz.multicore.erp.modules.comercial.dto.CreateQuotationLineRequest;
import mz.multicore.erp.modules.comercial.dto.CreateQuotationRequest;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;
import mz.multicore.erp.modules.comercial.dto.QuotationDTO;
import mz.multicore.erp.modules.comercial.model.QuotationValidity;
import mz.multicore.erp.modules.inventory.dto.WarehouseDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Quotation issuing form: header (customer, warehouse, validity, terms) and line
 * builder.
 *
 * <p>The draft shows prices only as a <b>preview</b>. The server prices from the
 * item — and the request sent ({@link CreateQuotationLineRequest}) does not even have a price
 * or VAT field through which this screen could disagree. See docs/COTACAO_SPEC.md §3.
 */
public final class QuotationEditorDialog {

    private final Component parent;
    private final ComercialApiClient apiClient;
    private final List<ClientDTO> clients;
    private final List<ProductDTO> products;
    private final List<WarehouseDTO> warehouses;

    private final List<CreateQuotationLineRequest> draftLines = new ArrayList<>();
    private BigDecimal draftTotal = BigDecimal.ZERO;

    private JComboBox<String> clientCombo;
    private JTextField walkInField;
    private JComboBox<String> warehouseCombo;
    private QuantityField validityField;
    private JTextField paymentTermsField;
    private JTextField deliveryTermsField;
    private JTextField deliveryDaysField;
    private JTextArea notesArea;

    private ProductSearchComboBox productCombo;
    private QuantityField quantityField;
    private DecimalField discountField;
    private DefaultTableModel linesModel;
    private JTable linesTable;
    private JLabel totalLabel;

    public QuotationEditorDialog(Component parent, ComercialApiClient apiClient,
                                 List<ClientDTO> clients, List<ProductDTO> products,
                                 List<WarehouseDTO> warehouses) {
        this.parent = parent;
        this.apiClient = apiClient;
        this.clients = clients;
        this.products = products;
        this.warehouses = warehouses;
    }

    /** Opens the form. Returns the created quotation, or {@code null} if the operator gave up. */
    public QuotationDTO open() {
        if (warehouses.isEmpty()) {
            showNotice(FeedbackType.WARNING, "Sem armazém disponível", "Registe ou active um armazém antes de emitir a cotação.");
            return null;
        }
        if (products.isEmpty()) {
            showNotice(FeedbackType.WARNING, "Sem produtos disponíveis", "Registe produtos antes de emitir a cotação.");
            return null;
        }

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setOpaque(false);
        content.add(buildHeaderForm(), BorderLayout.NORTH);
        content.add(buildLinesSection(), BorderLayout.CENTER);

        QuotationDTO[] created = new QuotationDTO[1];
        ModernFormDialog dialog = new ModernFormDialog(SwingUtilities.getWindowAncestor((JComponent) parent),
                "Nova Cotação", "fas-file-signature",
                "Proposta de preço ao cliente — não move stock nem cria dívida", content)
                .setConfirmButton("Emitir Cotação", "fas-file-signature")
                .setSize(1000, 760)
                .setOnSaveAsync(() -> {
                    CreateQuotationRequest request = buildRequest();
                    return () -> created[0] = apiClient.createQuotation(request);
                });

        return dialog.showDialog() ? created[0] : null;
    }

    private JPanel buildHeaderForm() {
        clientCombo = new JComboBox<>();
        clientCombo.addItem("Consumidor Final (sem registo)");
        for (ClientDTO c : clients) {
            clientCombo.addItem(c.name() + " (" + c.taxId() + ")");
        }
        UIHelper.styleComboBox(clientCombo);

        walkInField = new JTextField();
        UIHelper.styleTextField(walkInField);
        walkInField.putClientProperty("JTextField.placeholderText", "Nome do comprador, se não for cliente registado");

        warehouseCombo = new JComboBox<>();
        for (WarehouseDTO w : warehouses) {
            warehouseCombo.addItem(w.name());
        }
        UIHelper.styleComboBox(warehouseCombo);

        validityField = new QuantityField(String.valueOf(QuotationValidity.DEFAULT_DAYS), true);
        UIHelper.styleTextField(validityField);

        paymentTermsField = new JTextField();
        UIHelper.styleTextField(paymentTermsField);
        paymentTermsField.putClientProperty("JTextField.placeholderText", "Ex.: 50% na encomenda, 50% na entrega");

        deliveryTermsField = new JTextField();
        UIHelper.styleTextField(deliveryTermsField);
        deliveryTermsField.putClientProperty("JTextField.placeholderText", "Ex.: 5 dias úteis após confirmação");

        // The days are what the system calculates (the order's delivery date, on conversion); the text
        // above is what the customer reads. See docs/ENCOMENDA_PROFISSIONAL_SPEC.md §P3.
        deliveryDaysField = new JTextField();
        UIHelper.styleTextField(deliveryDaysField);
        deliveryDaysField.putClientProperty("JTextField.placeholderText",
                "Dias após confirmação — vazio = sem data prometida");

        notesArea = new JTextArea();
        JScrollPane notesScroll = NotesArea.wrap(notesArea);

        return UIHelper.createDialogForm(
                "Cliente:", clientCombo,
                "Comprador (opcional):", walkInField,
                "Armazém:", warehouseCombo,
                "Validade (dias):", validityField,
                "Condições de pagamento:", paymentTermsField,
                "Prazo de entrega:", deliveryTermsField,
                "Entrega (dias):", deliveryDaysField,
                "Observações:", notesScroll
        );
    }

    private JPanel buildLinesSection() {
        JPanel section = new JPanel(new BorderLayout(0, 10));
        section.setOpaque(false);

        productCombo = new ProductSearchComboBox();
        productCombo.setProducts(products);

        quantityField = new QuantityField("1", true);
        UIHelper.styleTextField(quantityField);
        discountField = new DecimalField("0", 2, false);
        UIHelper.styleTextField(discountField);

        ModernButton addBtn = UIHelper.createSuccessButton("Adicionar Linha");
        addBtn.setIcon(UIHelper.icon("fas-plus", 14));
        addBtn.addActionListener(e -> addLine());

        ModernButton removeBtn = UIHelper.createDangerButton("Remover Linha");
        removeBtn.setIcon(UIHelper.icon("fas-trash", 14));
        removeBtn.addActionListener(e -> removeSelectedLine());

        JPanel lineForm = UIHelper.createDialogForm(
                "Produto:", productCombo,
                "Quantidade:", quantityField,
                "Desconto (%):", discountField
        );
        JPanel lineActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        lineActions.setOpaque(false);
        lineActions.add(removeBtn);
        lineActions.add(addBtn);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(lineForm, BorderLayout.CENTER);
        top.add(lineActions, BorderLayout.SOUTH);
        section.add(top, BorderLayout.NORTH);

        linesModel = new DefaultTableModel(
                new String[]{"Produto", "Qtd", "Preço Unit.", "Desc.", "Total (c/ IVA)"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        linesTable = new JTable(linesModel);
        UIHelper.styleTable(linesTable);
        UIHelper.ensureHeadersFit(linesTable);
        JScrollPane scroll = new JScrollPane(linesTable);
        UIHelper.styleScrollPane(scroll);
        scroll.setPreferredSize(new Dimension(900, 220));
        section.add(scroll, BorderLayout.CENTER);

        totalLabel = new JLabel("Total Rascunho: 0,00 MT (incl. IVA)");
        totalLabel.setBorder(new EmptyBorder(Spacing.XS, 0, 0, 0));
        JPanel totalRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        totalRow.setOpaque(false);
        totalRow.add(totalLabel);
        section.add(totalRow, BorderLayout.SOUTH);
        return section;
    }

    private void addLine() {
        ProductDTO product = productCombo.selectedProduct();
        if (product == null) {
            showNotice(FeedbackType.WARNING, "Produto necessário",
                    "Pesquise e seleccione um produto para adicionar.");
            return;
        }

        BigDecimal qty;
        try {
            qty = quantityField.value();
            if (qty.signum() <= 0) throw new NumberFormatException();
        } catch (RuntimeException e) {
            showNotice(FeedbackType.ERROR, "Quantidade inválida", "A quantidade deve ser um número superior a zero.");
            return;
        }

        BigDecimal discount;
        try {
            discount = discountField.value();
            if (discount.signum() < 0 || discount.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new NumberFormatException();
            }
        } catch (RuntimeException e) {
            showNotice(FeedbackType.ERROR, "Desconto inválido", "O desconto deve ser um número entre 0 e 100.");
            return;
        }

        draftLines.add(new CreateQuotationLineRequest(product.id(), qty, discount));

        // Preview only: the calculation that counts is the server's (LineCalculator on the price
        // efectivo e a taxa do artigo).
        BigDecimal unitPrice = product.unitPrice();
        BigDecimal net = unitPrice.multiply(qty);
        if (discount.signum() > 0) {
            net = net.subtract(net.multiply(discount.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP)));
        }
        BigDecimal total = net.add(net.multiply(product.effectiveTaxRate())).setScale(2, RoundingMode.HALF_UP);

        linesModel.addRow(new Object[]{
                product.name(), qty, unitPrice + " MT", discount + "%", total + " MT"});
        draftTotal = draftTotal.add(total);
        totalLabel.setText(String.format("Total Rascunho: %,.2f MT (incl. IVA)", draftTotal));

        quantityField.setText("1");
        discountField.setText("0");
    }

    private void removeSelectedLine() {
        int row = linesTable.getSelectedRow();
        if (row < 0) {
            showNotice(FeedbackType.WARNING, "Seleccione uma linha", "Escolha uma linha da cotação para remover.");
            return;
        }
        int modelRow = linesTable.convertRowIndexToModel(row);
        draftLines.remove(modelRow);
        linesModel.removeRow(modelRow);
        recomputeDraftTotal();
    }

    private void showNotice(FeedbackType type, String title, String message) {
        if (parent instanceof QuotationsPanel panel) panel.showNotice(type, title, message);
    }

    private void recomputeDraftTotal() {
        draftTotal = BigDecimal.ZERO;
        for (int row = 0; row < linesModel.getRowCount(); row++) {
            String cell = String.valueOf(linesModel.getValueAt(row, 4)).replace(" MT", "").trim();
            try {
                draftTotal = draftTotal.add(new BigDecimal(cell));
            } catch (NumberFormatException ignored) {
                // a tampered cell must not bring down the draft — the real total comes from the server
            }
        }
        totalLabel.setText(String.format("Total Rascunho: %,.2f MT (incl. IVA)", draftTotal));
    }

    /** Validates on the EDT and builds the request. Throws {@link RuntimeException} to keep the modal open. */
    private CreateQuotationRequest buildRequest() {
        if (draftLines.isEmpty()) {
            throw new RuntimeException("Adicione pelo menos uma linha à cotação.");
        }
        int whIdx = warehouseCombo.getSelectedIndex();
        if (whIdx < 0) {
            throw new RuntimeException("Seleccione o armazém.");
        }
        int validity;
        try {
            validity = validityField.value().intValueExact();
            if (validity <= 0) throw new NumberFormatException();
        } catch (RuntimeException e) {
            throw new RuntimeException("A validade deve ser um número inteiro de dias superior a zero.");
        }

        // Combo index 0 is "Consumidor Final" — no registered customer.
        int clientIdx = clientCombo.getSelectedIndex();
        Long clientId = clientIdx > 0 ? clients.get(clientIdx - 1).id() : null;

        // Empty is legitimate: a quotation with no promised delivery date. Only what is there has
        // to be a number — an "approximately 5" cannot silently become a promise.
        Integer deliveryDays = null;
        String rawDays = deliveryDaysField.getText();
        if (rawDays != null && !rawDays.isBlank()) {
            try {
                deliveryDays = Integer.valueOf(rawDays.trim());
            } catch (NumberFormatException ex) {
                throw new RuntimeException("Os dias de entrega devem ser um número inteiro.");
            }
            if (deliveryDays <= 0) {
                throw new RuntimeException("O prazo de entrega deve ser de pelo menos um dia.");
            }
        }

        return new CreateQuotationRequest(
                clientId,
                blankToNull(walkInField.getText()),
                CurrentUserContext.getCurrentCompanyId(),
                warehouses.get(whIdx).id(),
                validity,
                blankToNull(paymentTermsField.getText()),
                blankToNull(deliveryTermsField.getText()),
                deliveryDays,
                blankToNull(notesArea.getText()),
                new ArrayList<>(draftLines));
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
