package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.dto.CreateDebitNoteLineRequest;
import mz.multicore.erp.modules.comercial.model.DebitNote;
import mz.multicore.erp.modules.fiscal.model.TaxRate;
import mz.multicore.erp.modules.fiscal.model.TaxType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Decision 2026-12-03: a debit note line uses one of the company's configured VAT rates (exempt included). */
class DebitNoteVatRateTest {

    private final List<BigDecimal> configured = DebitNoteLineBuilder.configuredVatRates(List.of(
            rate(TaxType.IVA_STANDARD, "0.1600"), rate(TaxType.IVA_EXEMPT, "0.0000"), rate(TaxType.WITHHOLDING, "0.1000")));

    @Test
    void configuredVatRates_areAccepted() {
        assertDoesNotThrow(() -> DebitNoteLineBuilder.addLines(new DebitNote(), List.of(line("0.16")), configured));
        assertDoesNotThrow(() -> DebitNoteLineBuilder.addLines(new DebitNote(), List.of(line("0")), configured));
    }

    @Test
    void unconfiguredRate_orAWithholdingRate_isRefused() {
        assertThrows(BusinessRuleException.class, () -> DebitNoteLineBuilder.addLines(new DebitNote(), List.of(line("0.17")), configured));
        assertThrows(BusinessRuleException.class, () -> DebitNoteLineBuilder.addLines(new DebitNote(), List.of(line("0.10")), configured),
                "Uma taxa de retenção não é IVA.");
    }

    private static CreateDebitNoteLineRequest line(String rate) {
        return new CreateDebitNoteLineRequest("Correcção de preço", new BigDecimal("100.00"), new BigDecimal(rate));
    }

    private static TaxRate rate(TaxType type, String value) {
        TaxRate rate = new TaxRate();
        rate.setType(type);
        rate.setRate(new BigDecimal(value));
        return rate;
    }
}
