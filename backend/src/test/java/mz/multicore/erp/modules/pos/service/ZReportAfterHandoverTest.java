package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.pos.model.PaymentMethod;
import mz.multicore.erp.modules.comercial.model.SalesChannel;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.pos.dto.PosZReportDTO;
import mz.multicore.erp.modules.pos.model.PaymentEntry;
import mz.multicore.erp.modules.pos.model.ShiftReconciliation;
import mz.multicore.erp.modules.pos.model.TillSession;
import mz.multicore.erp.modules.pos.repository.PaymentEntryRepository;
import mz.multicore.erp.modules.pos.repository.ShiftReconciliationRepository;
import mz.multicore.erp.modules.pos.repository.TillMovementRepository;
import mz.multicore.erp.modules.pos.repository.TillSessionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** After a shift handover the Z report counts the incoming operator's sales, and counts sales of every method. */
class ZReportAfterHandoverTest {

    @AfterEach
    void clear() {
        CurrentUserContext.clear();
    }

    @Test
    void cardSaleByTheIncomingOperator_isInTheZReport_andCounted() {
        CurrentUserContext.setCurrentCompanyId(1L);
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        Company company = new Company();
        company.setId(1L);
        TillSession session = new TillSession();
        session.setId(7L);
        session.setCompany(company);
        session.setOperator("ana");
        session.setCurrentOperator("bruno");
        session.setOpenDate(LocalDateTime.now().minusHours(8));
        session.setOpeningBalance(BigDecimal.ZERO);

        TillSessionRepository sessions = mock(TillSessionRepository.class);
        when(sessions.findById(7L)).thenReturn(Optional.of(session));
        ShiftReconciliationRepository handovers = mock(ShiftReconciliationRepository.class);
        ShiftReconciliation handover = new ShiftReconciliation();
        handover.setOutgoingOperator("ana");
        handover.setIncomingOperator("bruno");
        when(handovers.findByTillSessionIdOrderByReconciledAtAsc(7L)).thenReturn(List.of(handover));
        PaymentEntryRepository payments = mock(PaymentEntryRepository.class);
        when(payments.findByInvoiceCompanyIdAndPaidAtBetween(eq(1L), any(), any()))
                .thenReturn(List.of(card(101L, "bruno", "300.00"), card(102L, "carla-outra-caixa", "999.00")));

        PosZReportDTO z = new PosZReportCalculator(sessions, mock(TillMovementRepository.class), payments, handovers,
                mock(PosSessionAndShiftService.class), new TillVisibility(sessions, handovers)).buildZReport(7L);

        assertEquals(0, new BigDecimal("300.00").compareTo(z.cardSales()), "Venda do operador de entrada conta; a de outra caixa não.");
        assertEquals(1, z.saleCount(), "Uma venda com cartão também é uma venda.");
    }

    private static PaymentEntry card(Long invoiceId, String operator, String amount) {
        Invoice invoice = new Invoice();
        invoice.setId(invoiceId);
        invoice.setSalesChannel(SalesChannel.POS);
        invoice.setCreatedBy(operator);
        PaymentEntry entry = new PaymentEntry();
        entry.setInvoice(invoice);
        entry.setMethod(PaymentMethod.CARD);
        entry.setAmount(new BigDecimal(amount));
        return entry;
    }
}
