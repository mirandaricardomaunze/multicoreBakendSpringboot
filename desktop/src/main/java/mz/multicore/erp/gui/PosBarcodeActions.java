package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Leitura de códigos normais e etiquetas de balança. */
final class PosBarcodeActions {
    private final POSPanel owner;
    PosBarcodeActions(POSPanel owner) { this.owner = owner; }

    public void handleBarcodeScan() {
        String code = owner.barcodeField.getText() == null ? "" : owner.barcodeField.getText().trim();
        if (code.isEmpty()) return;

        // 1) Etiqueta de balança (código de barras de medida variável): resolve o artigo pelo PLU e
        //    adds to the cart already with the weight read. If it is not a scale label, the normal path follows.
        var scale = owner.scaleBarcodeParser.parse(code);
        if (scale.isPresent()) {
            handleScaleScan(scale.get());
            return;
        }

        Long warehouseId = owner.getSelectedWarehouseId();
        UIHelper.loadAsync(owner, () -> owner.comercialApiClient.findPOSCatalogItemByBarcode(code, warehouseId), item -> {
            if (item == null) {
                PosSectorPricing.addByUnitBarcode(owner, code, warehouseId, () -> showProductNotFound(code));
                return;
            }
            if (!item.sellable()) {
                showOutOfStock(item.product());
                return;
            }
            owner.registerSellableProduct(item.product());
            owner.addProductToCart(item.product());
            clearAndRefocus();
        }, error -> owner.showPosLoadError("produto pelo código de barras", error));
    }

    /**
     * Handles an already-parsed scale label: resolves the item by PLU (stored in the weighed product's
     * "Código de barras" field), calculates the quantity in kilos, either directly from the embedded
     * weight or derived from the total price when the scale embeds the price, and adds it to the cart.
     */
    private void handleScaleScan(mz.multicore.erp.modules.pos.scale.ScaleBarcode scale) {
        UIHelper.loadAsync(owner, () -> resolveWeighedProduct(scale.itemCode()), item -> {
            if (item == null) {
                showWeighedProductNotFound(scale.itemCode());
                return;
            }
            if (!item.sellable()) {
                showOutOfStock(item.product());
                return;
            }
            owner.registerSellableProduct(item.product());
            processScaleScan(scale, item.product());
        }, error -> owner.showPosLoadError("artigo pesado", error));
    }

    private void processScaleScan(mz.multicore.erp.modules.pos.scale.ScaleBarcode scale, ProductDTO product) {
        if (product == null) {
            return;
        }
        if (!"WEIGHT".equalsIgnoreCase(product.saleType())) {
            owner.showPosNotice(FeedbackType.WARNING, "Artigo sem venda ao peso",
                    "Defina o Tipo de Venda = Peso na ficha de '" + product.name() + "'.");
            owner.barcodeField.setText("");
            owner.barcodeField.requestFocusInWindow();
            return;
        }

        BigDecimal qtyKg;
        if (owner.scaleBarcodeParser.embedsPrice()) {
            BigDecimal unit = product.unitPrice();
            if (unit == null || unit.signum() <= 0) {
                owner.showPosNotice(FeedbackType.WARNING, "Preço por quilo em falta",
                        "O artigo '" + product.name() + "' não tem preço/kg definido.");
                owner.barcodeField.setText("");
                owner.barcodeField.requestFocusInWindow();
                return;
            }
            // Balança embute o preço já calculado → deriva o peso = preço ÷ preço/kg.
            qtyKg = owner.scaleBarcodeParser.priceMt(scale).divide(unit, 3, RoundingMode.HALF_UP);
        } else {
            qtyKg = owner.scaleBarcodeParser.weightKg(scale);
        }

        if (qtyKg.signum() <= 0) {
            owner.showPosNotice(FeedbackType.WARNING, "Peso inválido",
                    "A etiqueta da balança indica peso zero.");
            owner.barcodeField.setText("");
            owner.barcodeField.requestFocusInWindow();
            return;
        }

        addWeighedProductToCart(product, qtyKg);
        owner.barcodeField.setText("");
        owner.barcodeField.requestFocusInWindow();
    }

    /** Resolves the weighed item by PLU: tries the code as-is and then without leading zeros. */
    private mz.multicore.erp.modules.comercial.dto.POSCatalogItemDTO resolveWeighedProduct(String itemCode) {
        Long warehouseId = owner.getSelectedWarehouseId();
        var product = owner.comercialApiClient.findPOSCatalogItemByBarcode(itemCode, warehouseId);
        if (product == null) {
            String stripped = itemCode.replaceFirst("^0+", "");
            if (!stripped.isEmpty() && !stripped.equals(itemCode)) {
                product = owner.comercialApiClient.findPOSCatalogItemByBarcode(stripped, warehouseId);
            }
        }
        return product;
    }

    /**
     * Adds an item <b>sold by weight</b> with the quantity (kg) read from the scale. Merges with
     * an existing line for the same item (adds the weight), applies the best promotion for the quantity and
     * leaves the money calculation to the engine (price/kg × kg, VAT per unit), like any other line.
     */
    private void addWeighedProductToCart(ProductDTO product, BigDecimal qtyKg) {
        if (!owner.isProductSellable(product)) {
            owner.showPosNotice(FeedbackType.WARNING, "Sem stock",
                    "O artigo '" + product.name() + "' está esgotado e não pode ser adicionado.");
            return;
        }
        if (owner.activeSession == null) {
            owner.showPosNotice(FeedbackType.WARNING, "Caixa fechado",
                    "Abra o caixa antes de adicionar artigos.");
            return;
        }
        for (POSPanel.CartItem it : owner.cartItems) {
            if (it.serial == null && it.product.id().equals(product.id())) {
                it.scaleWeight = (it.scaleWeight == null ? it.qty : it.scaleWeight).add(qtyKg);
                it.qty = it.qty.add(qtyKg);
                owner.updateCartTotal();
                return;
            }
        }
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        UIHelper.loadAsync(owner,
                () -> owner.promotionApiClient.bestPromotion(
                        companyId, product.id(), product.categoryId(), qtyKg),
                promo -> {
                    BigDecimal discount = promo.map(p -> p.discountPercent()).orElse(BigDecimal.ZERO);
                    POSPanel.CartItem item = new POSPanel.CartItem(product, qtyKg, discount, null, null);
                    item.note = promo.map(p -> "Promo: " + p.name()).orElse("-");
                    item.scaleWeight = qtyKg;
                    owner.cartItems.add(item);
                    owner.updateCartTotal();
                }, error -> owner.showPosNotice(FeedbackType.ERROR,
                        "Não foi possível consultar promoções", error.getMessage()));
    }

    private void showProductNotFound(String code) {
        mz.multicore.erp.gui.pos.audio.PosAudioFeedbackEngine.getInstance().playAsync(mz.multicore.erp.gui.pos.audio.PosAudioFeedbackEngine.SoundEvent.ERROR);
        owner.showPosNotice(FeedbackType.WARNING, "Produto não encontrado",
                "Não existe produto com o código de barras '" + code + "'.");
        owner.barcodeField.selectAll();
        owner.barcodeField.requestFocusInWindow();
    }

    private void showWeighedProductNotFound(String code) {
        mz.multicore.erp.gui.pos.audio.PosAudioFeedbackEngine.getInstance().playAsync(mz.multicore.erp.gui.pos.audio.PosAudioFeedbackEngine.SoundEvent.ERROR);
        owner.showPosNotice(FeedbackType.WARNING, "Artigo pesado não encontrado",
                "Registe o PLU '" + code + "' no campo Código de barras do produto.");
        owner.barcodeField.selectAll();
        owner.barcodeField.requestFocusInWindow();
    }

    private void showOutOfStock(ProductDTO product) {
        mz.multicore.erp.gui.pos.audio.PosAudioFeedbackEngine.getInstance().playAsync(mz.multicore.erp.gui.pos.audio.PosAudioFeedbackEngine.SoundEvent.ERROR);
        owner.showPosNotice(FeedbackType.WARNING, "Sem stock",
                "O artigo '" + product.name() + "' está esgotado.");
        clearAndRefocus();
    }

    private void clearAndRefocus() {
        owner.barcodeField.setText("");
        owner.barcodeField.requestFocusInWindow();
    }

    // ─── Form-layout helpers ────────────────────────────────────────────────────

    /**
     * Panel to place inside a vertical {@link JScrollPane}: follows the viewport width
     * (no horizontal scroll) and only allows vertical scroll when the content is taller than the viewport
     * (otherwise it stretches to fill the height, so the table uses the available space).
     */
    private static final class VScrollPanel extends JPanel implements Scrollable {
        VScrollPanel(LayoutManager lm) { super(lm); setOpaque(false); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 100; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport vp && vp.getHeight() >= getPreferredSize().height;
        }
    }

}
