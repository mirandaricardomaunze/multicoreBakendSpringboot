package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.modules.comercial.dto.InvoiceDTO;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** An invoice that waits for an approver is never announced as issued: it has no number and moves no stock yet. */
class PendingInvoiceNoticeTest {

    @Test
    void aSellersBigInvoiceSaysItWaitsAndHasNoNumberYet() {
        assertThat(PendingInvoiceNotice.of(invoice(null, InvoiceStatus.PENDING_APPROVAL)))
                .isEqualTo("Fatura acima do limite de aprovação automática: aguarda aprovação. "
                        + "Só recebe número e sai do stock depois de aprovada (58.000,00 MT).")
                .doesNotContain("null");
    }

    @Test
    void aBigDiscountSaysAManagerMustApproveIt() {
        assertThat(PendingInvoiceNotice.of(invoice(null, InvoiceStatus.PENDING_DISCOUNT_APPROVAL)))
                .startsWith("Fatura com desconto superior a 10%: aguarda a aprovação de um Gestor.");
    }

    @Test
    void anIssuedInvoiceNeedsNoNotice() {
        assertThat(PendingInvoiceNotice.of(invoice("FT-2027/1", InvoiceStatus.APPROVED))).isNull();
    }

    private static InvoiceDTO invoice(String number, InvoiceStatus status) {
        return new InvoiceDTO(7L, number, 1L, "Obra Matola", null,
                new BigDecimal("50000.00"), new BigDecimal("8000.00"), new BigDecimal("58000.00"), new BigDecimal("58000.00"),
                status, null, List.of(), LocalDateTime.of(2027, 1, 1, 10, 0), "carlos",
                null, 0, null, null, null, null);
    }
}
