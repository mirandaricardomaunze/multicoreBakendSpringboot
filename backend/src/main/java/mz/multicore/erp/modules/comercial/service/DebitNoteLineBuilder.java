package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.pricing.LineCalculator;
import mz.multicore.erp.modules.comercial.dto.CreateDebitNoteLineRequest;
import mz.multicore.erp.modules.comercial.model.DebitNote;
import mz.multicore.erp.modules.comercial.model.DebitNoteLine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Valida as linhas de uma nota de débito e calcula os seus totais. */
final class DebitNoteLineBuilder {

    private DebitNoteLineBuilder() {}

    /** VAT rates the company configured (decision 2026-12-03): a debit note uses one of them, exempt included. */
    static List<BigDecimal> configuredVatRates(List<mz.multicore.erp.modules.fiscal.model.TaxRate> rates) {
        return rates.stream().filter(r -> r.getType() != null && r.getType().name().startsWith("IVA_"))
                .map(mz.multicore.erp.modules.fiscal.model.TaxRate::getRate).toList();
    }

    static void addLines(DebitNote note, List<CreateDebitNoteLineRequest> requests) {
        addLines(note, requests, null);
    }

    /** {@code allowedRates} null skips the check (compositions without the tax lookup). */
    static void addLines(DebitNote note, List<CreateDebitNoteLineRequest> requests, List<BigDecimal> allowedRates) {
        BigDecimal totalBefore = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;

        for (CreateDebitNoteLineRequest lineReq : requests) {
            BigDecimal amount = lineReq.amount();
            BigDecimal taxRate = lineReq.taxRate() == null ? BigDecimal.ZERO : lineReq.taxRate();
            if (amount.signum() <= 0 || taxRate.compareTo(BigDecimal.ONE) >= 0) {
                throw new BusinessRuleException("Indique um valor positivo e a taxa de IVA em fracção (0,16 para 16%).");
            }
            if (allowedRates != null && allowedRates.stream().noneMatch(rate -> rate.compareTo(taxRate) == 0)) {
                throw new BusinessRuleException("A taxa de IVA " + mz.multicore.erp.architecture.format.DisplayNumbers.qty(taxRate.movePointRight(2))
                        + "% não está configurada na empresa. Use uma das taxas de IVA configuradas.");
            }
            LineCalculator.LineAmounts amounts =
                    LineCalculator.compute(amount, BigDecimal.ONE, BigDecimal.ZERO, taxRate);

            DebitNoteLine line = new DebitNoteLine();
            line.setDescription(lineReq.description());
            line.setAmount(amount);
            line.setTaxRate(taxRate);
            line.setLineTotal(amounts.total());
            note.addLine(line);

            totalBefore = totalBefore.add(amounts.net());
            totalTax = totalTax.add(amounts.tax());
        }

        note.setTotalBeforeTax(totalBefore.setScale(2, RoundingMode.HALF_UP));
        note.setTaxAmount(totalTax.setScale(2, RoundingMode.HALF_UP));
        note.setTotalAmount(totalBefore.add(totalTax).setScale(2, RoundingMode.HALF_UP));
    }
}
