package mz.multicore.erp.desktop.client;

import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.modules.financeira.dto.PayInvoiceRequest;
import mz.multicore.erp.modules.financeira.dto.TreasuryAccountDTO;
import mz.multicore.erp.modules.financeira.dto.TreasuryTransactionDTO;
import mz.multicore.erp.modules.pos.dto.PosPaymentAccountDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * HTTP client for treasury ({@code /api/finance}). Mirrors the pattern of
 * {@link ComercialApiClient}: typed methods over the {@link DesktopClientFactory}.
 */
@Component
@Profile("desktop")
public class FinanceApiClient {

    private final DesktopClientFactory clientFactory;

    public FinanceApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /**
     * The accounts a POS payment can go to, readable by every sales role: name and type only, so the number and the
     * balance come back empty (they stay with management in Finanças).
     */
    public List<TreasuryAccountDTO> posPaymentAccounts() {
        return clientFactory.authenticatedClient().getList("/api/pos/payment-accounts", PosPaymentAccountDTO.class).stream()
                .map(a -> new TreasuryAccountDTO(a.id(), a.name(), null, a.accountType(), null)).toList();
    }

    public List<TreasuryAccountDTO> getAllAccounts() {
        return clientFactory.authenticatedClient().getList("/api/finance/accounts", TreasuryAccountDTO.class);
    }

    public List<TreasuryTransactionDTO> getAllTransactions() {
        return clientFactory.authenticatedClient().getList("/api/finance/transactions", TreasuryTransactionDTO.class);
    }

    public PageResponse<TreasuryTransactionDTO> getTransactionsPage(int page, int size) {
        return clientFactory.authenticatedClient().getGeneric(
                "/api/finance/transactions/page?page=" + page + "&size=" + size,
                PageResponse.class, TreasuryTransactionDTO.class);
    }

    public void payInvoice(Long invoiceId, Long accountId) {
        clientFactory.authenticatedClient().post("/api/finance/pay-invoice", new PayInvoiceRequest(invoiceId, accountId));
    }
}
