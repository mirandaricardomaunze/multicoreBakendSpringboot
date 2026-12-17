package mz.multicore.erp.gui.components;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Canonical engine for the customer loyalty programme and points redemption in the POS.
 */
public class LoyaltyEngine {

    /** 1 ponto gerado por cada 100 MT em compras. */
    public static final BigDecimal SPEND_PER_POINT = new BigDecimal("100.00");

    /** Each point is worth 1.00 MT of discount on the purchase. */
    public static final BigDecimal POINT_VALUE_MZN = new BigDecimal("1.00");

    public record RedemptionResult(
            BigDecimal pointsRedeemed,
            BigDecimal discountMzn,
            BigDecimal finalPayableAmount,
            BigDecimal remainingPoints
    ) {}

    /** Calculates the points earned on a sale based on the total paid. */
    public static BigDecimal calculateEarnedPoints(BigDecimal totalAmount) {
        if (totalAmount == null || totalAmount.compareTo(SPEND_PER_POINT) < 0) {
            return BigDecimal.ZERO.setScale(0, RoundingMode.DOWN);
        }
        return totalAmount.divideToIntegralValue(SPEND_PER_POINT).setScale(0, RoundingMode.DOWN);
    }

    /** Converte pontos em valor equivalente em Meticais. */
    public static BigDecimal pointsToValueMzn(BigDecimal points) {
        if (points == null || points.signum() <= 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return points.multiply(POINT_VALUE_MZN).setScale(2, RoundingMode.HALF_UP);
    }

    /** Calculates the maximum number of points that can be redeemed on this sale. */
    public static BigDecimal calculateMaxRedeemablePoints(BigDecimal availablePoints, BigDecimal saleTotal) {
        if (availablePoints == null || saleTotal == null || availablePoints.signum() <= 0 || saleTotal.signum() <= 0) {
            return BigDecimal.ZERO.setScale(0, RoundingMode.DOWN);
        }
        BigDecimal maxPointsBySale = saleTotal.divideToIntegralValue(POINT_VALUE_MZN);
        return availablePoints.min(maxPointsBySale).setScale(0, RoundingMode.DOWN);
    }

    /** Aplica o resgate de pontos, calculando o desconto, o novo total a pagar e o saldo remanescente. */
    public static RedemptionResult applyRedemption(BigDecimal availablePoints, BigDecimal saleTotal, BigDecimal pointsToRedeem) {
        if (availablePoints == null) availablePoints = BigDecimal.ZERO;
        if (saleTotal == null) saleTotal = BigDecimal.ZERO;
        if (pointsToRedeem == null || pointsToRedeem.signum() <= 0) {
            return new RedemptionResult(BigDecimal.ZERO, BigDecimal.ZERO, saleTotal, availablePoints);
        }

        BigDecimal maxPoints = calculateMaxRedeemablePoints(availablePoints, saleTotal);
        BigDecimal actualPoints = pointsToRedeem.min(maxPoints).setScale(0, RoundingMode.DOWN);
        BigDecimal discount = pointsToValueMzn(actualPoints);
        BigDecimal finalAmount = saleTotal.subtract(discount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal remaining = availablePoints.subtract(actualPoints).max(BigDecimal.ZERO);

        return new RedemptionResult(actualPoints, discount, finalAmount, remaining);
    }
}
