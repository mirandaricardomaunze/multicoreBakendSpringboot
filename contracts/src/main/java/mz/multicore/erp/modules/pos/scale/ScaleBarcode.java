package mz.multicore.erp.modules.pos.scale;

/**
 * Result of the syntactic reading of a scale label (variable-measure barcode):
 * the <b>item code</b> (PLU, as printed by the scale) and the raw embedded <b>measure</b>
 * ({@code measure}), in grams or cents depending on the configuration. Conversion
 * to kilos/meticais is done by the {@link ScaleBarcodeParser}.
 */
public record ScaleBarcode(String itemCode, long measure) {}
