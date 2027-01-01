package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;
import mz.multicore.erp.modules.comercial.model.OrderKind;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;

/** Constrói a vista de listagem/editor de encomendas; o controlador permanece no painel comercial. */
final class CommercialOrdersView {
    private CommercialOrdersView() {}

    /** What changes when each route is chosen, stated before the operator chooses. */
    static String kindHint(OrderKind kind) {
        return CommercialOrderHeaderForm.kindHint(kind);
    }

    static JPanel create(ComercialPanel owner) {
        // A aba alterna lista <-> editor único; criar e actualizar nunca abrem formulário modal.
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(UIHelper.BG_DARK);
        panel.setBorder(new EmptyBorder(Spacing.XS, 0, 0, 0));

        // ===== EDITOR ÚNICO: inputs de cabeçalho agrupados em linha horizontal =====
        ModernPanel formCard = CommercialOrderHeaderForm.createHeaderCard(owner);

        // Editors reused only by the grid cells
        owner.orderProductCombo = new ProductSearchComboBox();
        owner.orderDiscountField = new DiscountField("0");
        owner.orderSerialField = new JTextField();
        UIHelper.styleTextField(owner.orderSerialField);

        ModernButton addLineBtn = UIHelper.createAddLineButton();
        addLineBtn.setText("Adicionar linha");

        // ===== Draft card: line table + total (separate from the form, same as Invoices) =====
        String[] lineCols = {"Produto", "Qtd", "Emb.", "Cx.", "% Cx.", "Peso kg", "% Qtd",
                "% Peso", "Preço Unit.", "Desc. %", "Série", "Total"};
        owner.orderLinesTableModel = new DefaultTableModel(lineCols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                // Only a manager discounts an order (decision 2027-01-01): a seller's "Desc. %" stays read-only.
                return owner.orderGridEditable && (c <= 3 || c == 10 || (c == 9 && mz.multicore.erp.desktop.session.SignedInUser.canChangeRecords()));
            }
        };
        owner.orderLinesTable = new JTable(owner.orderLinesTableModel);
        UIHelper.styleTable(owner.orderLinesTable);
        owner.orderLinesTable.getColumnModel().getColumn(0)
                .setCellEditor(ProductSearchComboBox.createTableCellEditor(owner.orderProductCombo));
        owner.orderLinesTable.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override protected void setValue(Object value) {
                setText(value instanceof ProductDTO product ? product.name() : "Pesquisar produto...");
            }
        });
        for (int column : java.util.List.of(1, 2, 3)) {
            owner.orderLinesTable.getColumnModel().getColumn(column)
                    .setCellEditor(new DefaultCellEditor(new QuantityField("0", false)));
            owner.orderLinesTable.getColumnModel().getColumn(column).setCellRenderer(TableCellRenderers.quantity());
        }
        owner.orderLinesTable.getColumnModel().getColumn(9)
                .setCellEditor(new DefaultCellEditor(owner.orderDiscountField));
        owner.orderLinesTable.getColumnModel().getColumn(10)
                .setCellEditor(new DefaultCellEditor(owner.orderSerialField));
        owner.orderLinesTable.getColumnModel().getColumn(8).setCellRenderer(TableCellRenderers.money());
        owner.orderLinesTable.getColumnModel().getColumn(11).setCellRenderer(TableCellRenderers.money());
        owner.orderLinesTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        owner.orderLinesTable.setSurrendersFocusOnKeystroke(true);
        owner.orderLinesTable.setToolTipText("Edite Produto, Qtd, Emb., Cx., desconto e série directamente.");
        owner.orderLinesTable.setFillsViewportHeight(true);
        owner.orderLinesTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        owner.orderLinesTable.getColumnModel().getColumn(0).setPreferredWidth(180);
        owner.orderLinesTable.getColumnModel().getColumn(1).setPreferredWidth(125);
        owner.orderLinesTable.getColumnModel().getColumn(2).setPreferredWidth(80);
        owner.orderLinesTable.getColumnModel().getColumn(3).setPreferredWidth(65);
        owner.orderLinesTable.getColumnModel().getColumn(4).setPreferredWidth(70);
        owner.orderLinesTable.getColumnModel().getColumn(5).setPreferredWidth(95);
        owner.orderLinesTable.getColumnModel().getColumn(6).setPreferredWidth(70);
        owner.orderLinesTable.getColumnModel().getColumn(7).setPreferredWidth(150);
        owner.orderLinesTable.getColumnModel().getColumn(8).setPreferredWidth(95);
        owner.orderLinesTable.getColumnModel().getColumn(9).setPreferredWidth(75);
        owner.orderLinesTable.getColumnModel().getColumn(10).setPreferredWidth(120);
        owner.orderLinesTable.getColumnModel().getColumn(11).setPreferredWidth(95);
        JScrollPane linesScroll = new JScrollPane(owner.orderLinesTable);
        UIHelper.styleScrollPane(linesScroll);
        linesScroll.setPreferredSize(new Dimension(0, 380));
        linesScroll.setMinimumSize(new Dimension(0, 260));

        owner.orderTotalLabel = new JLabel("Total Rascunho: 0,00 MT (incl. IVA)");
        owner.orderTotalLabel.setFont(Typography.EMPHASIS_BOLD);
        owner.orderTotalLabel.setForeground(Color.WHITE);
        owner.orderLoadLabel = new JLabel("Carga: 0.000 kg");
        owner.orderLoadLabel.setForeground(UIHelper.TEXT_MUTED);
        JPanel totalRow = new JPanel(new BorderLayout());
        totalRow.setOpaque(false);
        totalRow.setBorder(new EmptyBorder(Spacing.MD, 0, 0, 0));
        totalRow.add(owner.orderLoadLabel, BorderLayout.WEST);
        totalRow.add(owner.orderTotalLabel, BorderLayout.EAST);

        ModernPanel draftCard = new ModernPanel(16);
        draftCard.setLayout(new BorderLayout(0, 10));
        draftCard.setBorder(new EmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));
        draftCard.setPreferredSize(new Dimension(0, 520));
        JPanel emptyFilters = new JPanel();
        emptyFilters.setOpaque(false);
        ModernButton removeItemBtn = UIHelper.createDangerButton("Remover item");
        removeItemBtn.setIcon(UIHelper.icon("fas-trash-alt", 14));
        removeItemBtn.addActionListener(e -> owner.removeSelectedDraftOrderLine());
        ModernButton orderLookupBtn = UIHelper.createProductLookupButton(owner::openOrderProductLookup);
        JLabel lineHint = new JLabel("Edição directa na grelha ou leitura rápida de código de barras (F2).");
        lineHint.setForeground(UIHelper.TEXT_MUTED);
        owner.orderBarcodeField = new mz.multicore.erp.gui.components.BarcodeScanField(
                "Bipar código / SKU (F2)...", code -> CommercialOrderEditorActions.handleBarcodeScanned(owner, code));
        draftCard.add(UIHelper.tableCardTop("Itens da Encomenda", lineHint,
                owner.orderBarcodeField, orderLookupBtn, addLineBtn, removeItemBtn), BorderLayout.NORTH);
        draftCard.add(linesScroll, BorderLayout.CENTER);
        draftCard.add(totalRow, BorderLayout.SOUTH);

        // Conteúdo partilhado pelos modos criar e editar: cabeçalho (NORTH) + itens (CENTER).
        JPanel formContent = new JPanel(new BorderLayout(0, 12));
        formContent.setOpaque(false);
        formContent.add(formCard, BorderLayout.NORTH);
        formContent.add(draftCard, BorderLayout.CENTER);
        formContent.registerKeyboardAction(e -> {
            if (owner.orderBarcodeField != null && owner.orderBarcodeField.isEnabled()) {
                owner.orderBarcodeField.requestFocusInWindow();
                owner.orderBarcodeField.selectAll();
            }
        }, KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F2, 0), JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        owner.orderFormContent = formContent;

        // ===== TAB: actions, filters and list inside the same card =====
        ModernButton newOrderBtn = UIHelper.createSuccessButton("Novo Pedido de Cliente");
        newOrderBtn.setIcon(UIHelper.icon("fas-file-signature", 14));
        newOrderBtn.addActionListener(e -> owner.openOrderEditor());

        ModernPanel listCard = new ModernPanel(16);
        listCard.setLayout(new BorderLayout(0, 6));
        listCard.setBorder(new EmptyBorder(Spacing.SM, Spacing.MD, Spacing.SM, Spacing.MD));

        // New columns always go at the end, so as not to shift the indexes already used by the actions.
        String[] ordersCols = {"ID", "Nº Encomenda", "Cliente", "Estado", "Total", "Impressões", "Tipo",
                "Origem", "Entrega prevista", "Negócio"};
        owner.ordersTableModel = new DefaultTableModel(ordersCols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        owner.ordersTable = new JTable(owner.ordersTableModel);
        owner.ordersTable.putClientProperty(ClientTablePagination.DISABLED, Boolean.TRUE);
        UIHelper.styleTable(owner.ordersTable);
        UIHelper.ensureHeadersFit(owner.ordersTable);
        owner.ordersTable.getColumnModel().getColumn(3).setCellRenderer(TableCellRenderers.status());
        owner.ordersTable.getColumnModel().getColumn(4).setCellRenderer(TableCellRenderers.money());
        // A célula guarda o OrderKind; o renderer mostra o rótulo PT-MZ. Assim as acções lêem a
        // via em vez de a inferirem de um texto traduzido.
        owner.ordersTable.getColumnModel().getColumn(ComercialPanel.ORDERS_COL_KIND)
                .setCellRenderer(TableCellRenderers.orderKind());
        owner.ordersTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        owner.ordersTable.setFillsViewportHeight(true);

        // Hide ID column (col 0)
        owner.ordersTable.getColumnModel().getColumn(0).setMinWidth(0);
        owner.ordersTable.getColumnModel().getColumn(0).setMaxWidth(0);
        owner.ordersTable.getColumnModel().getColumn(0).setWidth(0);
        // Proportional widths — Swing distributes whatever is left over among the remaining space.
        owner.ordersTable.getColumnModel().getColumn(1).setPreferredWidth(100);  // Nº Encomenda
        owner.ordersTable.getColumnModel().getColumn(2).setPreferredWidth(170);  // Cliente
        owner.ordersTable.getColumnModel().getColumn(3).setPreferredWidth(75);   // Estado
        owner.ordersTable.getColumnModel().getColumn(4).setPreferredWidth(95);   // Total
        owner.ordersTable.getColumnModel().getColumn(5).setPreferredWidth(100);  // Impressões
        owner.ordersTable.getColumnModel().getColumn(ComercialPanel.ORDERS_COL_KIND)
                .setPreferredWidth(130);                                        // Tipo
        owner.ordersTable.getColumnModel().getColumn(ComercialPanel.ORDERS_COL_ORIGIN)
                .setPreferredWidth(110);                                        // Origem
        owner.ordersTable.getColumnModel().getColumn(ComercialPanel.ORDERS_COL_DELIVERY)
                .setPreferredWidth(130);                                        // Entrega prevista
        owner.ordersTable.getColumnModel().getColumn(9).setPreferredWidth(120);  // Negócio

        JScrollPane ordersScroll = new JScrollPane(owner.ordersTable);
        UIHelper.styleScrollPane(ordersScroll);

        JTextField ecSearch = TableFilter.searchField("Nº encomenda ou cliente…");
        owner.ecBusinessUnitCombo = TableFilter.combo("Todos os negócios", "—");
        if (owner.businessUnitsList != null) {
            for (mz.multicore.erp.modules.purchases.dto.BusinessUnitDTO bu : owner.businessUnitsList) {
                owner.ecBusinessUnitCombo.addItem(bu.name());
            }
        }
        JComboBox<String> ecEstado = TableFilter.combo("Todos os estados",
                "Pendente", "Pendente de aprovação", "Aguarda separação", "Em separação",
                "Separado", "Guia por aprovar", "Expedido por guia", "Faturado", "Cancelado");
        JComboBox<String> ecPeriodo = TableFilter.periodCombo();
        TableFilter.install(owner.ordersTable, ecSearch,
                java.util.List.of(
                        new TableFilter.ColumnFilter(owner.ecBusinessUnitCombo, 9),
                        new TableFilter.ColumnFilter(ecEstado, 3)),
                java.util.List.of(new TableFilter.PeriodFilter(ecPeriodo, ComercialPanel.ORDERS_COL_DELIVERY)));
        listCard.add(ordersScroll, BorderLayout.CENTER);
        TableQuickPeekController ordersPeek = UIHelper.installQuickPeek(owner.ordersTable, listCard);
        owner.ordersTable.putClientProperty("customDetailAction", (Runnable) owner::openSelectedOrderDetails);
        ordersPeek.setCustomPopulator((peekPanel, modelRow) -> {
            if (modelRow < 0 || modelRow >= owner.ordersTableModel.getRowCount()) return;
            Long orderId = (Long) owner.ordersTableModel.getValueAt(modelRow, 0);
            mz.multicore.erp.modules.comercial.dto.OrderDTO order = owner.findCachedOrder(orderId);
            if (order == null) {
                peekPanel.setTitle(String.valueOf(owner.ordersTableModel.getValueAt(modelRow, 1)));
                peekPanel.setSubtitle(String.valueOf(owner.ordersTableModel.getValueAt(modelRow, 2)));
                peekPanel.setStatus(UIHelper.humanStatus(String.valueOf(owner.ordersTableModel.getValueAt(modelRow, 3))), UIHelper.ACCENT_BLUE);
                return;
            }

            peekPanel.setTitle("Encomenda " + order.orderNumber());
            String sub = order.clientName();
            if (order.walkInName() != null && !order.walkInName().isBlank()) {
                sub += " (" + order.walkInName() + ")";
            }
            peekPanel.setSubtitle(sub);

            Color statusColor = "BILLED".equals(order.status()) ? UIHelper.APPROVED_GREEN
                    : "CANCELLED".equals(order.status()) ? UIHelper.REJECTED_RED
                    : "PENDING".equals(order.status()) ? UIHelper.PENDING_YELLOW : UIHelper.ACCENT_BLUE;
            peekPanel.setStatus(order.statusLabel() != null ? order.statusLabel() : UIHelper.humanStatus(order.status()), statusColor);

            java.util.List<QuickPeekPanel.PeekItem> items = new java.util.ArrayList<>();
            items.add(new QuickPeekPanel.PeekItem("Total da Encomenda", String.format("%.2f MT", order.totalAmount()), true));
            if (order.kindLabel() != null) {
                items.add(new QuickPeekPanel.PeekItem("Via / Tipo", order.kindLabel(), false));
            }
            if (order.warehouseName() != null) {
                items.add(new QuickPeekPanel.PeekItem("Armazém Origem", order.warehouseName(), false));
            }
            if (order.paymentTerms() != null) {
                items.add(new QuickPeekPanel.PeekItem("Termos de Pagamento", order.paymentTerms(), false));
            }
            if (order.expectedDeliveryDate() != null) {
                String deliv = order.expectedDeliveryDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
                if (order.deliveryOverdue()) deliv += " (em atraso)";
                items.add(new QuickPeekPanel.PeekItem("Entrega Prevista", deliv, false));
            }
            if (order.businessUnitName() != null && !order.businessUnitName().isBlank()) {
                items.add(new QuickPeekPanel.PeekItem("Linha de Negócio", order.businessUnitName(), false));
            }

            if (order.lines() != null && !order.lines().isEmpty()) {
                items.add(new QuickPeekPanel.PeekItem("— ARTIGOS DA ENCOMENDA —", DisplayCounts.of(order.lines().size(), "produto", "produtos"), false));
                for (var line : order.lines()) {
                    String lineDesc = DisplayNumbers.qty(line.quantity()) + " un. × " + DisplayNumbers.money(line.unitPrice()) + " MT";
                    if (line.batchNumber() != null && !line.batchNumber().isBlank() && !line.batchNumber().startsWith("LEGACY")) {
                        lineDesc += " [Lote: " + line.batchNumber() + "]";
                    }
                    items.add(new QuickPeekPanel.PeekItem(line.productName(), lineDesc + " = " + String.format("%.2f MT", line.lineTotal()), false));
                }
            }
            peekPanel.setItems(items);
        });
        ordersPeek.setOnOpenFullCallback(modelRow -> owner.openSelectedOrderDetails());

        ModernButton refreshBtn = UIHelper.createRefreshButton(owner::loadOrdersTable);

        ActionMenuButton moreBtn = UIHelper.createActionMenuButton("Mais acções")
                .addAction("Ver Ficha Completa", UIHelper.icon("fas-file-alt", 14, UIHelper.APPROVED_GREEN), owner::openSelectedOrderDetails)
                .addAction("Editar / Consultar", UIHelper.icon("fas-edit", 14, UIHelper.ACCENT_BLUE), owner::openSelectedOrderEditor)
                .addAction("Imprimir PDF", UIHelper.icon("fas-print", 14), owner::printSelectedOrder)
                .addAction("Ver histórico operacional", UIHelper.icon("fas-history", 14), owner::showSelectedOrderEvents);
        if (mz.multicore.erp.desktop.session.SignedInUser.isManagerOrAdmin()) {
            moreBtn.addAction("Gerar Ordem de Fabrico", UIHelper.icon("fas-industry", 14, UIHelper.ACCENT_CYAN), owner::generateProductionOrderFromSelectedOrder);
        }
        ActionMenuButton convertMenu = UIHelper.createActionMenuButton("Processo")
                .addAction("Marcar como separado", UIHelper.icon("fas-box-open", 14), owner::completeSelectedOrderSeparation)
                .addAction("Converter em Guia", UIHelper.icon("fas-truck", 14), owner::convertSelectedOrderToGuide)
                .addAction("Converter em Transferência", UIHelper.icon("fas-dolly", 14), owner::convertSelectedOrderToTransfer)
                .addAction("Cancelar Encomenda", UIHelper.icon("fas-ban", 14), owner::openCancelOrderDialog)
                .addAction("Faturar Encomenda", UIHelper.icon("fas-file-invoice-dollar", 14, UIHelper.APPROVED_GREEN), owner::billSelectedOrder);
        convertMenu.setIcon(UIHelper.icon("fas-exchange-alt", 14));
        convertMenu.setToolTipText("Separação, conversão ou cancelamento da encomenda seleccionada.");

        JPanel ecFilters = UIHelper.filterBar(
                new JComponent[]{ecSearch,
                        TableFilter.label("Negócio:"), owner.ecBusinessUnitCombo,
                        TableFilter.label("Estado:"), ecEstado,
                        TableFilter.label("Entrega:", "fas-calendar-alt"), ecPeriodo},
                null);
        ecFilters.setBorder(new EmptyBorder(0, 0, Spacing.SM, 0));
        owner.ordersTable.putClientProperty(ClientTablePagination.DISABLED, Boolean.TRUE);
        owner.ordersPager = new TablePager(owner::loadOrdersPage);
        listCard.add(owner.ordersPager, BorderLayout.SOUTH);
        // 2026-12-31: a seller invoices an approved order and converts it to a guide; the rest of the process is management's.
        listCard.add(OwnDocumentsNotice.above(UIHelper.tableCardTop(mz.multicore.erp.desktop.session.SignedInUser.isManagerOrAdmin()
                ? "Central de Pedidos e Separação" : "Central de Pedidos", ecFilters, refreshBtn, moreBtn,
                mz.multicore.erp.gui.components.SellerActions.keep(convertMenu, "Converter em Guia", "Faturar Encomenda"), newOrderBtn),
                () -> owner.comercialApiClient == null ? null : owner.comercialApiClient.getDocumentScope()), BorderLayout.NORTH);

        panel.add(listCard, BorderLayout.CENTER);

        // LISTENERS (double click and Enter on the table are already handled by the RowDetailsInspector via customDetailAction)
        UIHelper.installDocumentGridShortcuts(owner.orderLinesTable,
                owner::addDraftOrderLine, owner::removeSelectedDraftOrderLine, owner::saveOrderFromEditor,
                owner::openOrderProductLookup);
        addLineBtn.addActionListener(e -> owner.addDraftOrderLine());
        owner.orderLinesTableModel.addTableModelListener(event -> {
            if (owner.syncingOrderGrid || event.getFirstRow() < 0
                    || event.getType() != javax.swing.event.TableModelEvent.UPDATE) return;
            CommercialOrderEditorActions.syncLineFromGrid(owner, event.getFirstRow(), event.getColumn());
        });
        // Listeners de cabeçalho e controlo de dirty state (owner.markOrderEditorDirty()) configurados via CommercialOrderHeaderForm
        /*
         * Actions that do not apply to the selected row are DISABLED, not hidden.
         *
         * An order follows a single route: a customer sale ends in an invoice or delivery guide, while
         * internal replenishment ends in a transfer between warehouses. With everything always enabled, two
         * of the three buttons offered a path the server would refuse — the operator only found out
         * which by clicking. Disabling tells them beforehand, without removing the action from view (SCUI
         * harness rule: Faturar, Converter and Cancelar remain explicit).
         */
        Runnable syncOrderActions = () -> {
            int row = TableFilter.selectedModelRow(owner.ordersTable);
            OrderKind kind = null;
            if (row >= 0) {
                Object cell = owner.ordersTableModel.getValueAt(row, ComercialPanel.ORDERS_COL_KIND);
                kind = cell instanceof OrderKind k ? k : OrderKind.FORMAL_ORDER;
            }
            boolean replenishment = kind != null && kind.usesWarehouseTransfer();
            boolean sale = kind != null && !replenishment;

            convertMenu.setEnabled(row >= 0);
            convertMenu.setActionEnabled(0, row >= 0);
            convertMenu.setActionEnabled(1, sale);
            convertMenu.setActionEnabled(2, replenishment);
            convertMenu.setActionEnabled(3, row >= 0);
            convertMenu.setActionEnabled(4, sale);

            convertMenu.setToolTipText(sale ? "Criar uma Guia de Remessa a partir da encomenda seleccionada."
                    : replenishment ? "Criar a transferência entre armazéns que cumpre esta reposição."
                    : kind == null ? "Seleccione uma encomenda na tabela."
                    : "Opções de conversão para a encomenda seleccionada.");
        };
        owner.ordersTable.getSelectionModel()
                .addListSelectionListener(e -> syncOrderActions.run());
        syncOrderActions.run();

        // Documento em painel completo (substitui o modal): a aba alterna lista <-> editor.
        owner.orderEditor = new DocumentEditorHost(
                "Novo Pedido de Cliente", owner.orderFormContent,
                owner::saveOrderFromEditor,
                owner::backToOrdersList,
                owner::isOrderEditorDirty);
        owner.encomendasCards = new CardLayout();
        owner.encomendasHost = new JPanel(owner.encomendasCards);
        owner.encomendasHost.setOpaque(false);
        owner.encomendasHost.add(panel, "list");
        owner.encomendasHost.add(owner.orderEditor, "editor");
        return owner.encomendasHost;
    }

}
