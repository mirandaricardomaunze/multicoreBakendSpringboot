/** The single discount rule on the web (docs/DESCONTOS_SPEC.md): a percentage from 0 to 100, never negative. */
export const DISCOUNT_OUT_OF_RANGE = 'O desconto deve estar entre 0 e 100%.';

/** Text typed into a discount field: digits and a decimal separator only, so a minus sign never gets in. */
export const discountInput = (text: string): string => text.replace(/[^\d.,]/g, '');

/** An empty discount counts as no discount. */
export const isValidDiscount = (percent: number): boolean => Number.isFinite(percent) && percent >= 0 && percent <= 100;
