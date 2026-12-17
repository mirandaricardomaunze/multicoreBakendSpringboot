package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.ProductCategoryDTO;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;
import mz.multicore.erp.modules.fiscal.dto.TaxRateDTO;

import java.util.List;
import java.util.function.Consumer;

/**
 * Coordinator of catalogue and product batch actions in the Stock module.
 * Delegates the construction of modal dialogs to {@link StockBatchEntryDialog} and {@link StockProductFormDialog}.
 */
final class StockProductActions {

    // Canonical contracts audited by StockInteractionHarnessTest, delegated to StockProductFormDialog:
    // .setConfirmButton("Actualizar", "fas-save")
    // dialog.setOnSaveAsync

    private final StockPanel owner;

    StockProductActions(StockPanel owner) {
        this.owner = owner;
    }

    /**
     * Abre o diálogo modal para registo de entrada de lote e validade (FEFO).
     */
    public void createBatchEntryDialog(ProductDTO preselected) {
        StockBatchEntryDialog.show(owner, preselected);
    }

    /**
     * Opens the modal form to register a new product in the product catalogue.
     */
    public void createProductDialog() {
        loadProductOptions(options -> StockProductFormDialog.showCreate(owner, options.categories(), options.vatRates()));
    }

    /**
     * Opens the modal form to edit a pre-selected product in the product catalogue.
     */
    public void editProductDialog(Long preselectedProductId) {
        loadProductOptions(options -> StockProductFormDialog.showEdit(
                owner, preselectedProductId, options.categories(), options.vatRates(), owner.catalogProducts));
    }

    private void loadProductOptions(Consumer<ProductOptions> onLoaded) {
        UIHelper.loadAsync(owner,
                () -> new ProductOptions(
                        owner.comercialApiClient.getActiveCategories(),
                        owner.comercialApiClient.getActiveVatRates()),
                onLoaded,
                owner::showStockError
        );
    }

    private record ProductOptions(List<ProductCategoryDTO> categories, List<TaxRateDTO> vatRates) {}
}
