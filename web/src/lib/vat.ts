/** IVA rules shared by every screen that shows a price (TaxRates.STANDARD_VAT in the desktop). */

/** Standard IVA, used when a product has no rate of its own. */
export const STANDARD_VAT = 0.16;

/** The product's rate as a fraction (0.16), or the standard rate when it has none. */
export const effectiveTaxRate = (rate: number | null | undefined) => (rate == null ? STANDARD_VAT : Number(rate));

/** What the customer pays: stored prices exclude IVA and the rate goes on top. */
export const withVat = (price: number, rate: number | null | undefined) => Math.round(price * (1 + effectiveTaxRate(rate)) * 100) / 100;
