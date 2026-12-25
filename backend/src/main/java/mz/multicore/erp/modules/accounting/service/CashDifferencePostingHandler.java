package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.architecture.events.TillClosedWithDifferenceEvent;
import mz.multicore.erp.modules.accounting.model.JournalEntry;
import mz.multicore.erp.modules.accounting.model.JournalLine;
import mz.multicore.erp.modules.accounting.model.JournalSource;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static mz.multicore.erp.modules.accounting.service.PostingHelper.safe;

/**
 * Books the till difference found at close (decision 2026-12-25). A shortage debits 6801 Faltas de caixa and
 * credits 1101 Caixa geral; a surplus debits 1101 and credits 7501 Outros proveitos operacionais. Without it the
 * ledger kept the cash of the sales while the treasury received only the cash counted.
 *
 * <p>Runs in the close transaction: if the entry cannot be saved (a missing account), the close fails too.
 */
@Service
public class CashDifferencePostingHandler {

    private final PostingHelper postingHelper;
    private final JournalService journalService;

    public CashDifferencePostingHandler(PostingHelper postingHelper, JournalService journalService) {
        this.postingHelper = postingHelper;
        this.journalService = journalService;
    }

    @EventListener
    @Transactional
    public void onTillClosed(TillClosedWithDifferenceEvent event) {
        BigDecimal difference = safe(event.difference());
        if (difference.signum() == 0 || !postingHelper.canPost(event.companyId())) return;
        if (postingHelper.alreadyPosted(event.companyId(), JournalSource.TILL_CLOSE, event.sessionId())) return;

        BigDecimal amount = difference.abs();
        boolean shortage = difference.signum() < 0;
        JournalEntry entry = new JournalEntry();
        entry.setEntryDate(event.date() != null ? event.date() : LocalDate.now());
        entry.setDescription((shortage ? "Falta" : "Sobra") + " de caixa no fecho da sessão " + event.sessionId()
                + (event.operator() != null ? " (operador " + event.operator() + ")" : ""));
        entry.setSource(JournalSource.TILL_CLOSE);
        entry.setSourceDocumentId(event.sessionId());
        entry.setSourceDocumentNumber("SESSAO-" + event.sessionId());
        if (shortage) {
            entry.addLine(JournalLine.debit(postingHelper.account(event.companyId(), PgcNirfChart.FALTAS_CAIXA), amount, "Falta de caixa"));
            entry.addLine(JournalLine.credit(postingHelper.cashAccount(event.companyId(), true), amount, "Dinheiro em falta na gaveta"));
        } else {
            entry.addLine(JournalLine.debit(postingHelper.cashAccount(event.companyId(), true), amount, "Dinheiro a mais na gaveta"));
            entry.addLine(JournalLine.credit(postingHelper.account(event.companyId(), PgcNirfChart.OUTROS_PROVEITOS_OPERACIONAIS), amount, "Sobra de caixa"));
        }
        journalService.save(entry, event.companyId());
    }
}
