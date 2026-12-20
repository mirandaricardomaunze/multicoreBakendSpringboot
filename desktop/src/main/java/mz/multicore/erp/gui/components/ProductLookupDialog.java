package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.modules.comercial.dto.ProductCategoryDTO;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;

import java.awt.Component;
import java.util.List;
import java.util.function.Consumer;

/**
 * Corporate modal dialog for searching and selecting products, with dual support:
 * <ul>
 *   <li>Local in-memory pagination for catalogues already downloaded;</li>
 *   <li>Asynchronous remote (server-side) pagination for large catalogues.</li>
 * </ul>
 */
public final class ProductLookupDialog {

    /** Asynchronous provider for searching and paginating items on the server. */
    @FunctionalInterface
    public interface ProductPageProvider {
        PageResponse<ProductDTO> fetchPage(String query, Long categoryId, int page, int size) throws Exception;
    }

    /** Category option for the remote filter selector. */
    public record CategoryOption(Long id, String name) {
        @Override
        public String toString() {
            return name == null ? "" : name;
        }
    }

    private ProductLookupDialog() {}

    // ==========================================
    // MÉTODOS LOCAIS (IN-MEMORY)
    // ==========================================

    /** Shows the dialog to select a single product from an in-memory list. */
    public static ProductDTO show(Component parent, List<ProductDTO> products) {
        List<ProductDTO> selected = ProductLookupLocalDialog.show(parent, products, false);
        return selected.isEmpty() ? null : selected.get(0);
    }

    /** Shows the dialog to select multiple products from an in-memory list. */
    public static List<ProductDTO> showMulti(Component parent, List<ProductDTO> products) {
        return ProductLookupLocalDialog.show(parent, products, true);
    }

    /** Shows the dialog for selection and passes the selected products to a consumer. */
    public static void show(Component parent, List<ProductDTO> products, Consumer<List<ProductDTO>> onSelected) {
        List<ProductDTO> selected = showMulti(parent, products);
        if (selected != null && !selected.isEmpty() && onSelected != null) {
            onSelected.accept(selected);
        }
    }

    // ==========================================
    // MÉTODOS REMOTOS (SERVER-SIDE PAGINATION)
    // ==========================================

    /** Shows the dialog with remote server-side search and pagination (single selection). */
    public static ProductDTO showRemote(Component parent, ProductPageProvider provider) {
        return showRemote(parent, provider, (List<CategoryOption>) null);
    }

    /** Shows the dialog with remote server-side search and pagination (single selection with categories). */
    public static ProductDTO showRemote(Component parent, ProductPageProvider provider, List<CategoryOption> categories) {
        List<ProductDTO> selected = ProductLookupRemoteDialog.show(parent, provider, categories, false);
        return selected.isEmpty() ? null : selected.get(0);
    }

    /** Shows the dialog with remote server-side search and pagination (single selection with ProductCategoryDTO). */
    public static ProductDTO showRemoteCategories(Component parent, ProductPageProvider provider, List<ProductCategoryDTO> categories) {
        return showRemote(parent, provider, ProductLookupTableHelper.toOptions(categories));
    }

    /** Shows the dialog with remote server-side search and pagination (multiple selection). */
    public static List<ProductDTO> showMultiRemote(Component parent, ProductPageProvider provider) {
        return showMultiRemote(parent, provider, (List<CategoryOption>) null);
    }

    /** Shows the dialog with remote server-side search and pagination (multiple selection with categories). */
    public static List<ProductDTO> showMultiRemote(Component parent, ProductPageProvider provider, List<CategoryOption> categories) {
        return ProductLookupRemoteDialog.show(parent, provider, categories, true);
    }

    /** Shows the dialog with remote server-side search and pagination (multiple selection with ProductCategoryDTO). */
    public static List<ProductDTO> showMultiRemoteCategories(Component parent, ProductPageProvider provider, List<ProductCategoryDTO> categories) {
        return showMultiRemote(parent, provider, ProductLookupTableHelper.toOptions(categories));
    }

    /** Exibe o diálogo com pesquisa remota e entrega os resultados seleccionados a um consumidor. */
    public static void showRemote(Component parent, ProductPageProvider provider, List<CategoryOption> categories, Consumer<List<ProductDTO>> onSelected) {
        List<ProductDTO> selected = showMultiRemote(parent, provider, categories);
        if (selected != null && !selected.isEmpty() && onSelected != null) {
            onSelected.accept(selected);
        }
    }
}
