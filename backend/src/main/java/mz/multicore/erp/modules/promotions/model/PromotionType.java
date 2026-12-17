package mz.multicore.erp.modules.promotions.model;

/**
 * Store promotion type.
 *
 * <ul>
 *   <li>{@link #PERCENT} — percentage discount on the price (on a product or a category).</li>
 *   <li>{@link #BUY_X_GET_Y} — "buy X, pay for Y" (e.g. take 3, pay for 2) on a product.</li>
 * </ul>
 */
public enum PromotionType {
    PERCENT,
    BUY_X_GET_Y
}
