package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.comercial.dto.CreditNoteDTO;
import mz.multicore.erp.modules.comercial.dto.InvoiceDTO;
import mz.multicore.erp.modules.pos.dto.CashMovementRequest;
import mz.multicore.erp.modules.pos.dto.CloseSessionRequest;
import mz.multicore.erp.modules.pos.dto.OpenSessionRequest;
import mz.multicore.erp.modules.pos.dto.POSCheckoutRequest;
import mz.multicore.erp.modules.pos.dto.POSReturnRequest;
import mz.multicore.erp.modules.pos.dto.POSReturnResultDTO;
import mz.multicore.erp.modules.pos.dto.StoreVoucherDTO;
import mz.multicore.erp.modules.pos.dto.PosPaymentRequest;
import mz.multicore.erp.modules.pos.dto.TillMovementDTO;
import mz.multicore.erp.modules.pos.dto.TillSessionDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** HTTP client for the point of sale ({@code /api/pos}) + receipt/Z-close as PDF. */
@Component
@Profile("desktop")
public class POSApiClient {

    private final DesktopClientFactory clientFactory;

    public POSApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /** The operator's open cash session, or empty if there is none (server 204). */
    public Optional<TillSessionDTO> getActiveSession(String operator, Long companyId) {
        return Optional.ofNullable(clientFactory.authenticatedClient().get(
                "/api/pos/sessions/active?operator=" + enc(operator) + "&companyId=" + companyId,
                TillSessionDTO.class));
    }

    public TillSessionDTO openSession(String operator, BigDecimal openingBalance, Long companyId) {
        return clientFactory.authenticatedClient().post("/api/pos/sessions/open",
                new OpenSessionRequest(operator, openingBalance, companyId), TillSessionDTO.class);
    }

    public TillSessionDTO closeSession(Long sessionId, BigDecimal closingBalanceReal, Long depositAccountId) {
        return closeSession(sessionId, closingBalanceReal, depositAccountId, null, null);
    }

    public TillSessionDTO closeSession(Long sessionId, BigDecimal closingBalanceReal, Long depositAccountId, String notes, String cashBreakdownJson) {
        return clientFactory.authenticatedClient().post("/api/pos/sessions/" + sessionId + "/close",
                new CloseSessionRequest(closingBalanceReal, depositAccountId, notes, cashBreakdownJson), TillSessionDTO.class);
    }

    public TillMovementDTO addCashMovement(Long sessionId, String type, BigDecimal amount, String description) {
        return clientFactory.authenticatedClient().post("/api/pos/sessions/" + sessionId + "/movements",
                new CashMovementRequest(type, amount, description), TillMovementDTO.class);
    }

    /** Finalises the sale and returns the issued document (id, number and total for receipt/message). */
    public InvoiceDTO checkout(POSCheckoutRequest request) {
        return clientFactory.authenticatedClient().post("/api/pos/checkout", request, InvoiceDTO.class);
    }

    public POSReturnResultDTO returnSale(POSReturnRequest request) {
        return clientFactory.authenticatedClient().post("/api/pos/returns", request, POSReturnResultDTO.class);
    }

    /** Consulta dados e saldo de um Vale de Compras (Store Voucher). */
    public Optional<StoreVoucherDTO> getVoucher(String code, Long companyId) {
        try {
            StoreVoucherDTO voucher = clientFactory.authenticatedClient().get(
                    "/api/pos/vouchers/" + enc(code.trim().toUpperCase()) + "?companyId=" + companyId,
                    StoreVoucherDTO.class);
            return Optional.ofNullable(voucher);
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    /** Talão térmico do Vale de Compras em PDF ({@code /api/print/pos-voucher/{voucherId}}). */
    public byte[] renderVoucher(Long voucherId) {
        return clientFactory.authenticatedClient().getBytes("/api/print/pos-voucher/" + voucherId);
    }

    /** Talão térmico do Vale de Compras por código em PDF ({@code /api/print/pos-voucher/code/{code}}). */
    public byte[] renderVoucherByCode(String code) {
        return clientFactory.authenticatedClient().getBytes("/api/print/pos-voucher/code/" + enc(code.trim().toUpperCase()));
    }

    /** Later payment (on credit) of an invoice in debt. */
    public void registerLatePayment(Long invoiceId, PosPaymentRequest request) {
        clientFactory.authenticatedClient().post("/api/pos/invoices/" + invoiceId + "/late-payment", request);
    }

    /** Amount tendered and change saved on each given sale. */
    public java.util.List<mz.multicore.erp.modules.pos.dto.PosSalePaymentSummaryDTO> getSalePaymentSummaries(
            java.util.List<Long> invoiceIds) {
        if (invoiceIds == null || invoiceIds.isEmpty()) return java.util.List.of();
        String ids = invoiceIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        return clientFactory.authenticatedClient().getList("/api/pos/sales/payments?invoiceIds=" + ids,
                mz.multicore.erp.modules.pos.dto.PosSalePaymentSummaryDTO.class);
    }

    /** Sale receipt as PDF ({@code /api/print/receipt/{invoiceId}}). */
    public byte[] renderReceipt(Long invoiceId) {
        return clientFactory.authenticatedClient().getBytes("/api/print/receipt/" + invoiceId);
    }

    /** Folha de fecho de caixa (relatório Z) em PDF ({@code /api/print/pos-z-report/{sessionId}}). */
    public byte[] renderZReport(Long sessionId) {
        return clientFactory.authenticatedClient().getBytes("/api/print/pos-z-report/" + sessionId);
    }

    /** Calculated data of a session's Z Report. */
    public mz.multicore.erp.modules.pos.dto.PosZReportDTO getZReport(Long sessionId) {
        return clientFactory.authenticatedClient().get("/api/pos/sessions/" + sessionId + "/z-report",
                mz.multicore.erp.modules.pos.dto.PosZReportDTO.class);
    }

    /** The current user's own sales since the till was opened; the Z report counts the whole till. */
    public mz.multicore.erp.modules.pos.dto.PosOwnSalesDTO getOwnSales(Long sessionId) {
        return clientFactory.authenticatedClient().get("/api/pos/sessions/" + sessionId + "/own-sales",
                mz.multicore.erp.modules.pos.dto.PosOwnSalesDTO.class);
    }

    /** History of the company's cash sessions. */
    public java.util.List<mz.multicore.erp.modules.pos.dto.PosSessionSummaryDTO> getSessionsHistory(Long companyId) {
        mz.multicore.erp.modules.pos.dto.PosSessionSummaryDTO[] arr = clientFactory.authenticatedClient().get(
                "/api/pos/sessions/history?companyId=" + companyId,
                mz.multicore.erp.modules.pos.dto.PosSessionSummaryDTO[].class);
        return arr != null ? java.util.Arrays.asList(arr) : java.util.Collections.emptyList();
    }

    /** Starts a Push USSD mobile payment request (M-Pesa or e-Mola). */
    public mz.multicore.erp.modules.pos.dto.MobilePaymentResponse initiateMobilePayment(
            mz.multicore.erp.modules.pos.dto.InitiateMobilePaymentRequest request) {
        return clientFactory.authenticatedClient().post("/api/pos/mobile-payment/initiate",
                request, mz.multicore.erp.modules.pos.dto.MobilePaymentResponse.class);
    }

    /** Consulta estado do pagamento móvel em processamento. */
    public mz.multicore.erp.modules.pos.dto.MobilePaymentStatusResponse getMobilePaymentStatus(
            String transactionId, Long companyId) {
        String url = "/api/pos/mobile-payment/" + enc(transactionId) + "/status"
                + (companyId != null ? "?companyId=" + companyId : "");
        return clientFactory.authenticatedClient().get(url, mz.multicore.erp.modules.pos.dto.MobilePaymentStatusResponse.class);
    }

    /** Exchanges a manager's PIN for a discount authorisation for the sale in progress. */
    public mz.multicore.erp.modules.pos.dto.DiscountAuthorizationDTOs.Response authorizeDiscount(String pin, BigDecimal percent) {
        return clientFactory.authenticatedClient().post("/api/pos/discount-authorization",
                new mz.multicore.erp.modules.pos.dto.DiscountAuthorizationDTOs.Request(pin, percent),
                mz.multicore.erp.modules.pos.dto.DiscountAuthorizationDTOs.Response.class);
    }

    /** Indica se o servidor aceita pagamento móvel simulado. */
    public mz.multicore.erp.modules.pos.dto.MobilePaymentAvailabilityDTO getMobilePaymentAvailability() {
        return clientFactory.authenticatedClient().get("/api/pos/mobile-payment/availability",
                mz.multicore.erp.modules.pos.dto.MobilePaymentAvailabilityDTO.class);
    }

    /** Forces completion for demonstration and test mode. */
    public mz.multicore.erp.modules.pos.dto.MobilePaymentStatusResponse simulateCompleteMobilePayment(
            String transactionId, Long companyId, boolean approve) {
        String url = "/api/pos/mobile-payment/" + enc(transactionId) + "/simulate-complete?approve=" + approve
                + (companyId != null ? "&companyId=" + companyId : "");
        return clientFactory.authenticatedClient().post(url, null, mz.multicore.erp.modules.pos.dto.MobilePaymentStatusResponse.class);
    }

    // ── Passagem de turno ─────────────────────────────────────────────────

    /** Realiza passagem de turno entre operadores na mesma sessão. */
    public mz.multicore.erp.modules.pos.dto.ShiftReconciliationDTO performShiftHandover(
            Long sessionId, mz.multicore.erp.modules.pos.dto.ShiftHandoverRequest request) {
        return clientFactory.authenticatedClient().post(
                "/api/pos/sessions/" + sessionId + "/shift-handover",
                request, mz.multicore.erp.modules.pos.dto.ShiftReconciliationDTO.class);
    }

    /** Lists the shift-handover reconciliations of a session. */
    public java.util.List<mz.multicore.erp.modules.pos.dto.ShiftReconciliationDTO> getShiftReconciliations(Long sessionId) {
        mz.multicore.erp.modules.pos.dto.ShiftReconciliationDTO[] arr = clientFactory.authenticatedClient().get(
                "/api/pos/sessions/" + sessionId + "/shift-reconciliations",
                mz.multicore.erp.modules.pos.dto.ShiftReconciliationDTO[].class);
        return arr != null ? java.util.Arrays.asList(arr) : java.util.Collections.emptyList();
    }

    private static String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
