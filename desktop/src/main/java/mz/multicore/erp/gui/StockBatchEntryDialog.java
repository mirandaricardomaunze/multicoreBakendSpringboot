package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;
import mz.multicore.erp.modules.inventory.dto.RegisterPackagedEntryRequest;
import mz.multicore.erp.modules.inventory.dto.WarehouseDTO;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Diálogo modal corporativo para registo de entrada de lote e validade (FEFO) de produto.
 */
final class StockBatchEntryDialog {

    private StockBatchEntryDialog() {}

    static void show(StockPanel owner, ProductDTO preselected) {
        List<ProductDTO> products = new ArrayList<>(owner.catalogProducts);
        if (products.isEmpty()) {
            owner.showStockNotice(FeedbackType.WARNING, "Produto necessário", "Registe primeiro um produto.");
            return;
        }
        if (owner.warehousesList.isEmpty()) {
            owner.showStockNotice(FeedbackType.WARNING, "Armazém necessário", "Registe primeiro um armazém.");
            return;
        }

        ProductSearchComboBox prodCombo = new ProductSearchComboBox();
        JComboBox<String> whCombo = new JComboBox<>();
        PackagingEntryPanel packaging = new PackagingEntryPanel();
        packaging.setCompositionEditable(mz.multicore.erp.desktop.session.SignedInUser.isManagerOrAdmin());
        DateField expirationField = new DateField();
        JTextField batchField = new JTextField();
        JTextField serialField = new JTextField();
        JTextField descField = new JTextField("Entrada de lote/validade");

        UIHelper.styleComboBox(whCombo);
        for (JTextField f : List.of(batchField, serialField, descField)) {
            UIHelper.styleTextField(f);
        }

        expirationField.putClientProperty("JTextField.placeholderText", "Opcional - deixe vazio se o produto não tem validade");
        batchField.putClientProperty("JTextField.placeholderText", "Opcional - gerado a partir da validade se vazio");
        serialField.putClientProperty("JTextField.placeholderText", "Opcional");

        prodCombo.setProducts(products);
        for (WarehouseDTO w : owner.warehousesList) whCombo.addItem(w.name());
        if (preselected != null) prodCombo.selectProduct(preselected.id());

        // A product chosen brings its own composition; the quantities typed so far stay.
        Runnable showComposition = () -> {
            ProductDTO product = prodCombo.selectedProduct();
            if (product != null) {
                packaging.showComposition(product.packagesPerBox(), product.unitsPerPackage(), product.unitsPerBox());
            }
        };
        prodCombo.addActionListener(e -> showComposition.run());
        showComposition.run();

        List<Object> rows = new ArrayList<>(List.of("Produto:", prodCombo, "Armazém:", whCombo));
        rows.addAll(List.of(packaging.formRows()));
        rows.addAll(List.of("Validade (yyyy-MM-dd):", expirationField, "Nº Lote:", batchField,
                "Nº Série:", serialField, "Descrição:", descField));
        JPanel dialogPanel = UIHelper.createDialogForm(rows.toArray());

        boolean confirmed = new ModernFormDialog(UIHelper.mainWindow, "Adicionar Lote / Validade", "fas-boxes",
                "Registe a entrada; a validade só é necessária para perecíveis (FEFO)", dialogPanel).showDialog();
        if (!confirmed) return;

        int whIdx = whCombo.getSelectedIndex();
        ProductDTO selectedDTO = prodCombo.selectedProduct();
        if (selectedDTO == null || whIdx < 0) return;

        java.util.Optional<String> invalid = packaging.error();
        if (invalid.isPresent()) {
            owner.showStockNotice(FeedbackType.ERROR, "Quantidade inválida", invalid.get());
            return;
        }

        // Expiry date only mandatory for perishable products; crockery, furniture and the like enter without an expiry date.
        String expRaw = expirationField.getText().trim();
        LocalDate expirationDate = null;
        if (expRaw.isEmpty() && selectedDTO.tracksExpiry()) {
            owner.showStockNotice(FeedbackType.ERROR, "Validade obrigatória",
                    "'" + selectedDTO.name() + "' é perecível. Introduza a validade no formato yyyy-MM-dd.");
            return;
        }
        if (!expRaw.isEmpty()) {
            try {
                expirationDate = LocalDate.parse(expRaw);
            } catch (DateTimeParseException ex) {
                owner.showStockNotice(FeedbackType.ERROR, "Validade inválida", "Use o formato yyyy-MM-dd, por exemplo 2027-12-31.");
                return;
            }
        }
        // O servidor recusa lotes vencidos (ProductBatchMutationService); avisar já aqui.
        if (expirationDate != null && expirationDate.isBefore(LocalDate.now())) {
            owner.showStockNotice(FeedbackType.ERROR, "Validade expirada",
                    "Não é possível dar entrada de um lote já vencido. Verifique a data de validade.");
            return;
        }

        String batch = batchField.getText().trim();
        if (batch.isEmpty()) batch = null;
        String serial = serialField.getText().trim();
        if (serial.isEmpty()) serial = null;
        String desc = descField.getText().trim();
        WarehouseDTO selectedWarehouse = owner.warehousesList.get(whIdx);

        RegisterPackagedEntryRequest request = new RegisterPackagedEntryRequest(
                selectedDTO.id(), selectedWarehouse.id(), packaging.boxes(), packaging.packagesPerBox(),
                packaging.unitsPerPackage(), packaging.loosePackages(), packaging.looseUnits(),
                batch, serial, desc, expirationDate, "MOVEMENT-" + java.util.UUID.randomUUID());
        UIHelper.runWithProgress(owner, "A registar entrada de lote…",
                () -> owner.inventoryApiClient.registerPackagedEntry(request), movement -> {
                    owner.showStockSuccess("Entrada de " + DisplayNumbers.qty(movement.quantity()) + " un de «"
                            + selectedDTO.name() + "» registada em " + selectedWarehouse.name() + ".");
                    owner.onPanelSelected();
                }, owner::showStockError);
    }
}
