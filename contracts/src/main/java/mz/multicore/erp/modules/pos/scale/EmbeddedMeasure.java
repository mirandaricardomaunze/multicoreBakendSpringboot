package mz.multicore.erp.modules.pos.scale;

/**
 * What the scale label embeds in the variable-measure barcode:
 * the <b>weight</b> (the POS computes price = weight × price/kg) or the <b>total price</b> already
 * calculated by the scale (the POS derives weight = price ÷ price/kg).
 */
public enum EmbeddedMeasure {
    WEIGHT,
    PRICE
}
