package mz.multicore.erp.architecture.quantity;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

/** Immutable composition of a product's commercial case. */
public record PackagingComposition(int packagesPerBox, int unitsPerPackage, int unitsPerBox) {

    public static PackagingComposition of(int packagesPerBox, int unitsPerPackage) {
        if (packagesPerBox <= 0) {
            throw new BusinessRuleException("As embalagens por caixa devem ser maiores que zero.");
        }
        if (unitsPerPackage <= 0) {
            throw new BusinessRuleException("As unidades por embalagem devem ser maiores que zero.");
        }
        try {
            return new PackagingComposition(packagesPerBox, unitsPerPackage,
                    Math.multiplyExact(packagesPerBox, unitsPerPackage));
        } catch (ArithmeticException exception) {
            throw new BusinessRuleException("A composição da caixa excede a quantidade máxima permitida.");
        }
    }

    /** The composition a product card holds; older cards that only know the units per box read as N × 1. */
    public static PackagingComposition ofCard(int packagesPerBox, int unitsPerPackage, int unitsPerBox) {
        boolean composed = packagesPerBox > 0 && unitsPerPackage > 0
                && (long) packagesPerBox * unitsPerPackage == unitsPerBox;
        return composed ? of(packagesPerBox, unitsPerPackage) : legacy(unitsPerBox);
    }

    /** Compatibility with products and clients that only know units per case. */
    public static PackagingComposition legacy(int unitsPerBox) {
        return of(Math.max(1, unitsPerBox), 1);
    }
}

