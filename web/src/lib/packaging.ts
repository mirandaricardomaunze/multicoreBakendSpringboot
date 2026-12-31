/**
 * Box composition and totals (docs/CADASTRO_POR_CAIXAS_SPEC.md §6). Mirrors PackagingComposition and
 * PackagingQuantity on the server, which validates and decides: the screens only show the sum.
 */
import type { ProductDTO } from '@/contracts/generated';

export interface PackagingEntry {
  boxes: number;
  packagesPerBox: number;
  unitsPerPackage: number;
  loosePackages: number;
  looseUnits: number;
}

/** Whole, non-negative number typed in a field; anything else counts as zero. */
export const wholeNumber = (text: string): number => {
  const value = Number.parseInt(text, 10);
  return Number.isFinite(value) && value > 0 ? value : 0;
};

/** The product's composition; older cards that only know units per box read as N × 1. */
export function compositionOf(product: Partial<Pick<ProductDTO, 'packagesPerBox' | 'unitsPerPackage' | 'unitsPerBox'>> | null | undefined): Pick<PackagingEntry, 'packagesPerBox' | 'unitsPerPackage'> {
  const packages = product?.packagesPerBox ?? 0, units = product?.unitsPerPackage ?? 0, perBox = product?.unitsPerBox ?? 1;
  return packages > 0 && units > 0 && packages * units === perBox
    ? { packagesPerBox: packages, unitsPerPackage: units }
    : { packagesPerBox: Math.max(1, perBox), unitsPerPackage: 1 };
}

export const unitsPerBox = (entry: PackagingEntry): number => entry.packagesPerBox * entry.unitsPerPackage;

export const totalUnits = (entry: PackagingEntry): number =>
  entry.boxes * unitsPerBox(entry) + entry.loosePackages * entry.unitsPerPackage + entry.looseUnits;

/** Splits a whole number of units into full boxes and loose packages and units, as PackagingQuantity.fromTotal. */
export function fromTotal(units: number, composition: Pick<PackagingEntry, 'packagesPerBox' | 'unitsPerPackage'>): PackagingEntry {
  const perBox = composition.packagesPerBox * composition.unitsPerPackage;
  const whole = Math.max(0, Math.floor(units));
  const rest = whole % perBox;
  return { ...composition, boxes: Math.floor(whole / perBox), loosePackages: Math.floor(rest / composition.unitsPerPackage), looseUnits: rest % composition.unitsPerPackage };
}

/** The first rule the entry breaks, with the server's own message, or null. */
export function packagingError(entry: PackagingEntry): string | null {
  if (entry.packagesPerBox <= 0) return 'As embalagens por caixa devem ser maiores que zero.';
  if (entry.unitsPerPackage <= 0) return 'As unidades por embalagem devem ser maiores que zero.';
  if (entry.loosePackages >= entry.packagesPerBox) return 'As embalagens soltas devem ser inferiores a uma caixa.';
  if (entry.looseUnits >= entry.unitsPerPackage) return 'As unidades soltas devem ser inferiores a uma embalagem.';
  if (totalUnits(entry) <= 0) return 'Indique uma quantidade maior que zero em caixas, embalagens e/ou unidades.';
  return null;
}
