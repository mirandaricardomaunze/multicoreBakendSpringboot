package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.purchases.model.LandedCostAllocationMethod;
import mz.multicore.erp.modules.purchases.model.LandedCostCharge;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure calculation of import costs (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.2, §4.3): sums, in base
 * currency, what enters the item cost and what goes to deductible VAT. No state or persistence, so that the
 * preview and the confirmation use exactly the same arithmetic.
 */
public class LandedCostCalculator {

    private static final int MONEY_SCALE = 2;

    /** Totais em moeda base de um documento CI. */
    public record Totals(BigDecimal capitalizableCost, BigDecimal deductibleVat) {

        /** Total of the document's debts to suppliers, in base currency. */
        public BigDecimal payableTotal() {
            return capitalizableCost.add(deductibleVat);
        }
    }

    /**
     * Purchase line to receive cost: amount in base currency, received quantity and unit net weight
     * (may be missing, except for allocation by WEIGHT).
     */
    public record AllocationLine(Long lineId, BigDecimal baseLineValue, BigDecimal quantity,
                                 BigDecimal netUnitWeightKg) {

        BigDecimal basis(LandedCostAllocationMethod method) {
            return switch (method) {
                case VALOR -> orZero(baseLineValue);
                case QUANTIDADE -> orZero(quantity);
                case PESO -> {
                    if (netUnitWeightKg == null || netUnitWeightKg.signum() <= 0) {
                        throw new BusinessRuleException(
                                "Para repartir por peso, todas as linhas têm de ter o peso líquido do artigo.");
                    }
                    yield netUnitWeightKg.multiply(orZero(quantity));
                }
            };
        }

        private static BigDecimal orZero(BigDecimal value) {
            return value == null ? BigDecimal.ZERO : value;
        }
    }

    /** Cost share, in base currency, assigned to a purchase line. */
    public record Allocation(Long lineId, BigDecimal share) {
    }

    /**
     * Allocates {@code totalCost} across the lines, in proportion to the method's basis (VALUE by default), with
     * 2 decimals HALF_UP; the cent residue goes to the largest share, so the sum is exactly the total.
     */
    public List<Allocation> allocate(BigDecimal totalCost, LandedCostAllocationMethod method,
                                     List<AllocationLine> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new BusinessRuleException("Escolha pelo menos uma compra recebida com artigos para repartir o custo.");
        }
        LandedCostAllocationMethod effective = LandedCostAllocationMethod.orDefault(method);
        List<BigDecimal> bases = lines.stream().map(line -> line.basis(effective)).toList();
        BigDecimal totalBasis = bases.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalBasis.signum() <= 0) {
            throw new BusinessRuleException("Não há base para repartir o custo por "
                    + effective.label().toLowerCase() + ": as linhas somam zero.");
        }
        BigDecimal total = totalCost.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        List<BigDecimal> shares = new ArrayList<>(lines.size());
        for (BigDecimal basis : bases) {
            shares.add(total.multiply(basis).divide(totalBasis, MONEY_SCALE, RoundingMode.HALF_UP));
        }
        int largest = indexOfLargest(bases);
        BigDecimal residue = total.subtract(shares.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        shares.set(largest, shares.get(largest).add(residue));

        List<Allocation> allocations = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            allocations.add(new Allocation(lines.get(i).lineId(), shares.get(i)));
        }
        return List.copyOf(allocations);
    }

    /** Line with the largest share (the largest basis); on a tie, the first — so the residue is deterministic. */
    private static int indexOfLargest(List<BigDecimal> bases) {
        int largest = 0;
        for (int i = 1; i < bases.size(); i++) {
            if (bases.get(i).compareTo(bases.get(largest)) > 0) {
                largest = i;
            }
        }
        return largest;
    }

    /** Share of a line split between the stock that still exists and the already-sold part (COGS). */
    public record StockSplit(BigDecimal stockAmount, BigDecimal soldAmount) {
    }

    /**
     * Stock part = {@code C × min(1, S / Q)} (2 decimals HALF_UP, never negative); the rest of the share is the
     * already-sold part (§4.4). With no stock, or no received quantity, the whole share goes to COGS.
     */
    public StockSplit splitByStock(BigDecimal share, BigDecimal receivedQuantity, BigDecimal stockOnHand) {
        BigDecimal quota = share.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        BigDecimal stock = stockOnHand == null ? BigDecimal.ZERO : stockOnHand.max(BigDecimal.ZERO);
        if (receivedQuantity == null || receivedQuantity.signum() <= 0 || stock.signum() == 0) {
            return new StockSplit(BigDecimal.ZERO.setScale(MONEY_SCALE), quota);
        }
        BigDecimal stockAmount = stock.compareTo(receivedQuantity) >= 0
                ? quota
                : quota.multiply(stock).divide(receivedQuantity, MONEY_SCALE, RoundingMode.HALF_UP);
        return new StockSplit(stockAmount, quota.subtract(stockAmount));
    }

    public Totals totals(List<LandedCostCharge> charges) {
        BigDecimal cost = BigDecimal.ZERO.setScale(2);
        BigDecimal vat = BigDecimal.ZERO.setScale(2);
        for (LandedCostCharge charge : charges) {
            cost = cost.add(charge.baseCostAmount());
            vat = vat.add(charge.baseVatAmount());
        }
        return new Totals(cost, vat);
    }
}
