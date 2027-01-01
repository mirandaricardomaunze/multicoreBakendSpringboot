package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.gui.StockProductFormValidator.ProductFormData;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.comercial.dto.ProductCategoryDTO;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;
import mz.multicore.erp.modules.fiscal.dto.TaxRateDTO;

import javax.swing.*;
import java.util.List;

/**
 * Corporate modal dialogs for creating and editing items in the product catalogue.
 */
final class StockProductFormDialog {

    private StockProductFormDialog() {}

    static void showCreate(StockPanel owner, List<ProductCategoryDTO> categories, List<TaxRateDTO> vatRates) {
        JTextField skuField = FormControls.text(), referenceField = FormControls.text(), barcodeField = FormControls.text();
        JTextField nameField = FormControls.text(), salesPriceField = FormControls.text(), purchasePriceField = FormControls.text();
        JTextField minStockField = FormControls.text("0"), packagesPerBoxField = FormControls.text("1"), unitsPerPackageField = FormControls.text("1");
        JTextField unitsPerBoxField = FormControls.text("1"); unitsPerBoxField.setEditable(false);
        JTextField netWeightField = FormControls.text(), grossWeightField = FormControls.text();
        JTextField wholesalePriceField = FormControls.text(), wholesaleMinQtyField = FormControls.text(), descField = FormControls.text();
        JComboBox<String> categoryCombo = FormControls.combo();

        wholesalePriceField.putClientProperty("JTextField.placeholderText", "Opcional - preço ao grosso");
        wholesaleMinQtyField.putClientProperty("JTextField.placeholderText", "Qtd (unidades) a partir da qual aplica");
        StockProductFormBuilder.bindPackagingFields(packagesPerBoxField, unitsPerPackageField, unitsPerBoxField);

        categoryCombo.addItem("Sem categoria");
        for (var c : categories) categoryCombo.addItem(c.name() + "  (" + c.code() + ")");

        JComboBox<String> taxCombo = StockProductFormBuilder.vatComboWithStandardSelected(vatRates);

        final byte[][] imageHolder = {null};
        JPanel imagePanel = StockProductFormBuilder.createImageChooserPanel(owner, imageHolder); StockProductFormBuilder.PerishableField perishableBox = StockProductFormBuilder.perishableField(); // validade obrigatória se ligado
        OnlineShopPublishBox publishBox = OnlineShopPublishBox.forNewProduct(); // LO-UI-02: só depois de gravado

        JPanel dialogPanel = UIHelper.createDialogForm(
                "SKU / Código (Único):", skuField, "Referência:", referenceField, "Código de Barras:", barcodeField,
                "Nome do Produto:", nameField, "Categoria:", categoryCombo, "Taxa de IVA:", taxCombo,
                "Preço de Venda sem IVA (MT):", salesPriceField, "Preço de Compra (MT):", purchasePriceField, "Stock Mínimo:", minStockField,
                "Embalagens por Caixa:", packagesPerBoxField, "Unidades por Embalagem:", unitsPerPackageField,
                "Total de Unidades por Caixa:", unitsPerBoxField, "Peso líquido/unidade (kg):", netWeightField,
                "Peso bruto/unidade (kg):", grossWeightField, "Preço Grosso (MT):", wholesalePriceField,
                "Qtd mín. grosso:", wholesaleMinQtyField, "Validade:", perishableBox.component(), "Loja online:", publishBox.checkBox(),
                "Descrição:", descField, "Imagem (opcional):", imagePanel
        );

        ModernFormDialog dialog = new ModernFormDialog(UIHelper.mainWindow, "Registar Novo Produto", "fas-boxes",
                "Defina os dados e o IVA do artigo", dialogPanel).setConfirmButton("Registar Produto", "fas-save");

        final ProductDTO[] createdHolder = {null};
        dialog.setOnSaveAsync(() -> {
            ProductFormData data = StockProductFormValidator.validateForm(
                    skuField, referenceField, barcodeField, nameField, salesPriceField, purchasePriceField,
                    minStockField, packagesPerBoxField, unitsPerPackageField, descField, wholesalePriceField,
                    wholesaleMinQtyField, netWeightField, grossWeightField, categoryCombo, taxCombo, categories, vatRates);
            byte[] selectedImage = imageHolder[0]; boolean perishable = perishableBox.perishable(); Integer shelfLife = perishableBox.shelfLifeDays();

            return () -> {
                ProductDTO created = owner.comercialApiClient.createProduct(
                        data.sku(), data.reference(), data.barcode(), data.name(), data.salesPrice(), data.purchasePrice(),
                        data.minStock(), data.packaging().unitsPerBox(), data.packaging().packagesPerBox(), data.packaging().unitsPerPackage(),
                        data.categoryId(), "UNIT", true, data.taxRateId(), data.description(),
                        data.wholesalePrice(), data.wholesaleMinQty(), data.netWeightKg(), data.grossWeightKg(), null, perishable, shelfLife);
                if (selectedImage != null) owner.comercialApiClient.updateProductImage(created.id(), selectedImage);
                createdHolder[0] = created;
                return created;
            };
        });

        if (dialog.showDialog()) {
            owner.onPanelSelected();
            ProductDTO created = createdHolder[0];
            if (created != null && ModernMessageDialog.confirm(SwingUtilities.getWindowAncestor(owner), FeedbackType.INFO,
                    "Adicionar Stock Inicial", "Produto «" + created.name() + "» registado.\nDeseja adicionar stock inicial agora?", "Adicionar Stock")) {
                StockBatchEntryDialog.show(owner, created);
            }
        }
    }

    static void showEdit(StockPanel owner, Long preselectedProductId, List<ProductCategoryDTO> categories,
                         List<TaxRateDTO> vatRates, List<ProductDTO> products) {
        if (products.isEmpty()) {
            owner.showStockNotice(FeedbackType.WARNING, "Sem produtos", "Não existem produtos registados para editar.");
            return;
        }

        ProductSearchComboBox productCombo = new ProductSearchComboBox();
        JTextField skuField = FormControls.text(); skuField.setEditable(false);
        JTextField referenceField = FormControls.text(), barcodeField = FormControls.text(), nameField = FormControls.text();
        JTextField salesPriceField = FormControls.text(), purchasePriceField = FormControls.text(), minStockField = FormControls.text();
        JTextField packagesPerBoxField = FormControls.text(), unitsPerPackageField = FormControls.text(), unitsPerBoxField = FormControls.text();
        unitsPerBoxField.setEditable(false);
        JTextField netWeightField = FormControls.text(), grossWeightField = FormControls.text(), wholesalePriceField = FormControls.text();
        JTextField wholesaleMinQtyField = FormControls.text(), descField = FormControls.text();
        JComboBox<String> categoryCombo = FormControls.combo(), taxCombo = FormControls.combo();

        StockProductFormBuilder.bindPackagingFields(packagesPerBoxField, unitsPerPackageField, unitsPerBoxField);
        productCombo.setProducts(products);
        if (preselectedProductId != null) productCombo.selectProduct(preselectedProductId);

        categoryCombo.addItem("Sem categoria");
        for (var c : categories) categoryCombo.addItem(c.name() + "  (" + c.code() + ")");
        taxCombo.addItem("IVA Padrão (16%)");
        for (var r : vatRates) taxCombo.addItem(r.name());

        final byte[][] imageHolder = {null};
        JPanel imagePanel = StockProductFormBuilder.createImageChooserPanel(owner, imageHolder); StockProductFormBuilder.PerishableField perishableBox = StockProductFormBuilder.perishableField(); // validade obrigatória se ligado
        OnlineShopPublishBox publishBox = OnlineShopPublishBox.forProduct(owner.onlineShopApiClient); // LO-UI-02

        Runnable prefill = () -> {
            ProductDTO p = productCombo.selectedProduct();
            if (p == null) return;
            skuField.setText(p.sku()); referenceField.setText(p.reference() == null ? "" : p.reference()); barcodeField.setText(p.barcode() == null ? "" : p.barcode());
            nameField.setText(p.name()); salesPriceField.setText(p.unitPrice() == null ? "" : p.unitPrice().toPlainString());
            purchasePriceField.setText(p.purchasePrice() == null ? "0" : p.purchasePrice().toPlainString()); minStockField.setText(p.minStock() == null ? "0" : p.minStock().toPlainString());
            packagesPerBoxField.setText(String.valueOf(p.packagesPerBox())); unitsPerPackageField.setText(String.valueOf(p.unitsPerPackage())); unitsPerBoxField.setText(String.valueOf(p.unitsPerBox()));
            netWeightField.setText(p.netUnitWeightKg() == null ? "" : p.netUnitWeightKg().toPlainString()); grossWeightField.setText(p.grossUnitWeightKg() == null ? "" : p.grossUnitWeightKg().toPlainString());
            wholesalePriceField.setText(p.wholesalePrice() == null ? "" : p.wholesalePrice().toPlainString()); wholesaleMinQtyField.setText(p.wholesaleMinQty() == null ? "" : p.wholesaleMinQty().toPlainString());
            descField.setText(p.description() == null ? "" : p.description()); perishableBox.set(p.tracksExpiry(), p.shelfLifeDays());
            categoryCombo.setSelectedIndex(0);
            if (p.categoryId() != null) {
                for (int i = 0; i < categories.size(); i++) {
                    if (categories.get(i).id().equals(p.categoryId())) { categoryCombo.setSelectedIndex(i + 1); break; }
                }
            }
            taxCombo.setSelectedIndex(0);
            if (p.taxRateId() != null) {
                for (int i = 0; i < vatRates.size(); i++) {
                    if (vatRates.get(i).id().equals(p.taxRateId())) { taxCombo.setSelectedIndex(i + 1); break; }
                }
            }
            imageHolder[0] = null;
            publishBox.load(p.id());
        };
        productCombo.addActionListener(e -> prefill.run());
        prefill.run();

        JPanel dialogPanel = UIHelper.createDialogForm(
                "Produto a Editar:", productCombo, "SKU (Identificador único):", skuField, "Referência:", referenceField,
                "Código de Barras:", barcodeField, "Nome do Produto:", nameField, "Categoria:", categoryCombo,
                "Taxa de IVA:", taxCombo, "Preço de Venda sem IVA (MT):", salesPriceField, "Preço de Compra (MT):", purchasePriceField,
                "Stock Mínimo:", minStockField, "Embalagens por Caixa:", packagesPerBoxField, "Unidades por Embalagem:", unitsPerPackageField,
                "Total de Unidades por Caixa:", unitsPerBoxField, "Peso líquido/unidade (kg):", netWeightField,
                "Peso bruto/unidade (kg):", grossWeightField, "Preço Grosso (MT):", wholesalePriceField,
                "Qtd mín. grosso:", wholesaleMinQtyField, "Validade:", perishableBox.component(), "Loja online:", publishBox.checkBox(),
                "Descrição:", descField, "Nova Imagem (opcional):", imagePanel
        );

        ModernFormDialog dialog = new ModernFormDialog(UIHelper.mainWindow, "Editar Produto", "fas-edit",
                "Actualize os dados do artigo", dialogPanel).setConfirmButton("Actualizar", "fas-save");

        dialog.setOnSaveAsync(() -> {
            ProductDTO selected = productCombo.selectedProduct();
            if (selected == null) throw new BusinessRuleException("Seleccione um produto válido.");
            ProductFormData data = StockProductFormValidator.validateForm(
                    null, referenceField, barcodeField, nameField, salesPriceField, purchasePriceField,
                    minStockField, packagesPerBoxField, unitsPerPackageField, descField, wholesalePriceField,
                    wholesaleMinQtyField, netWeightField, grossWeightField, categoryCombo, taxCombo, categories, vatRates);
            byte[] selectedImage = imageHolder[0]; boolean perishable = perishableBox.perishable(); Integer shelfLife = perishableBox.shelfLifeDays();
            Runnable publishIfChanged = publishBox.pendingSave(selected.id());

            return () -> {
                owner.comercialApiClient.updateProduct(
                        selected.id(), data.reference(), data.barcode(), data.name(), data.salesPrice(), data.purchasePrice(),
                        data.minStock(), data.packaging().unitsPerBox(), data.packaging().packagesPerBox(), data.packaging().unitsPerPackage(),
                        data.categoryId(), selected.saleType() != null ? selected.saleType() : "UNIT", selected.stockTracked(), data.taxRateId(),
                        data.description(), data.wholesalePrice(), data.wholesaleMinQty(), data.netWeightKg(), data.grossWeightKg(), selected.businessUnitId(), perishable, shelfLife);
                if (selectedImage != null) owner.comercialApiClient.updateProductImage(selected.id(), selectedImage);
                publishIfChanged.run();
                return null;
            };
        });

        if (dialog.showDialog()) {
            owner.onPanelSelected();
            owner.showStockSuccess("Produto «" + nameField.getText().trim() + "» actualizado.");
        }
    }
}
