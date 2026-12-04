package mz.multicore.erp.desktop.client;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.purchases.dto.CreatePurchaseOrderRequest;
import mz.multicore.erp.modules.purchases.dto.CreatePurchaseRequest;
import mz.multicore.erp.modules.purchases.dto.CreateSupplierRequest;
import mz.multicore.erp.modules.purchases.dto.CreateLandedCostRequest;
import mz.multicore.erp.modules.purchases.dto.LandedCostDocumentDTO;
import mz.multicore.erp.modules.purchases.dto.LandedCostPreviewDTO;
import mz.multicore.erp.modules.purchases.dto.PayableDTO;
import mz.multicore.erp.modules.purchases.dto.PayablesAgingDTO;
import mz.multicore.erp.modules.purchases.dto.GoodsReceiptDiscrepancyDTO;
import mz.multicore.erp.modules.purchases.dto.ResolveDiscrepancyRequest;
import mz.multicore.erp.modules.purchases.dto.SupplierReturnDTO;
import mz.multicore.erp.modules.purchases.dto.PurchaseDTO;
import mz.multicore.erp.modules.purchases.dto.PurchaseOrderDTO;
import mz.multicore.erp.modules.purchases.dto.ReceivePurchaseOrderRequest;
import mz.multicore.erp.modules.purchases.dto.ReorderSuggestionDTO;
import mz.multicore.erp.modules.purchases.dto.SupplierDTO;
import mz.multicore.erp.modules.purchases.dto.UpdatePurchaseOrderRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Cliente HTTP para as compras ({@code /api/purchases}). Colapsa num só cliente os serviços que o
 * {@code ComprasPanel} usava em processo: compras, fornecedores, contas a pagar, encomendas a
 * fornecedor e sugestões de reposição. Espelha o padrão do {@link ComercialApiClient}.
 */
@Component
@Profile("desktop")
public class PurchaseApiClient {

    private final DesktopClientFactory clientFactory;

    public PurchaseApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    // ─── Compras ─────────────────────────────────────────────────────────────
    public List<PurchaseDTO> getPurchasesByCompany(Long companyId) {
        return clientFactory.authenticatedClient()
                .getList("/api/purchases?companyId=" + companyId, PurchaseDTO.class);
    }

    public PurchaseDTO createPurchase(CreatePurchaseRequest request) {
        return clientFactory.authenticatedClient().post("/api/purchases", request, PurchaseDTO.class);
    }

    // ─── Fornecedores ────────────────────────────────────────────────────────
    public List<SupplierDTO> getSuppliersByCompany(Long companyId) {
        return clientFactory.authenticatedClient()
                .getList("/api/purchases/suppliers?companyId=" + companyId, SupplierDTO.class);
    }

    public List<SupplierDTO> getSuppliers() {
        Long companyId = CurrentUserContext.findCurrentCompanyId();
        return companyId != null ? getSuppliersByCompany(companyId) : List.of();
    }

    public SupplierDTO createSupplier(CreateSupplierRequest request) {
        return clientFactory.authenticatedClient().post("/api/purchases/suppliers", request, SupplierDTO.class);
    }

    public SupplierDTO updateSupplier(Long id, CreateSupplierRequest request) {
        return clientFactory.authenticatedClient().put("/api/purchases/suppliers/" + id, request, SupplierDTO.class);
    }

    public SupplierDTO setSupplierActive(Long id, Long companyId, boolean value) {
        return clientFactory.authenticatedClient().patch(
                "/api/purchases/suppliers/" + id + "/active?companyId=" + companyId + "&value=" + value,
                null, SupplierDTO.class);
    }

    // ─── Contas a pagar ──────────────────────────────────────────────────────
    public List<PayableDTO> findPayablesByCompany(Long companyId) {
        return clientFactory.authenticatedClient()
                .getList("/api/purchases/payables?companyId=" + companyId, PayableDTO.class);
    }

    /** Divergências de recepção: só as por resolver, ou todas do período. */
    public List<GoodsReceiptDiscrepancyDTO> listDiscrepancies(boolean openOnly, java.time.LocalDate from, java.time.LocalDate to) {
        String path = openOnly ? "/api/purchases/discrepancies/open" : "/api/purchases/discrepancies?from=" + from + "&to=" + to;
        return clientFactory.authenticatedClient().getList(path, GoodsReceiptDiscrepancyDTO.class);
    }

    public GoodsReceiptDiscrepancyDTO resolveDiscrepancy(Long id, String resolutionNotes) {
        return clientFactory.authenticatedClient().post("/api/purchases/discrepancies/" + id + "/resolve",
                new ResolveDiscrepancyRequest(resolutionNotes), GoodsReceiptDiscrepancyDTO.class);
    }

    /** Devoluções a fornecedor (DF) da empresa. */
    public List<SupplierReturnDTO> listSupplierReturns(Long companyId) {
        return clientFactory.authenticatedClient().getList("/api/purchases/returns?companyId=" + companyId, SupplierReturnDTO.class);
    }

    /** Antiguidade das contas a pagar da empresa activa, por vencimento. */
    public PayablesAgingDTO getPayablesAging() {
        return clientFactory.authenticatedClient().get("/api/purchases/payables/aging", PayablesAgingDTO.class);
    }

    public PurchaseDTO registerSupplierPayment(Long id, BigDecimal amount, Long financeAccountId, String reference) {
        return registerSupplierPayment(id, amount, financeAccountId, reference, null);
    }

    /** @param exchangeRate payment rate of a foreign purchase; null lets the backend propose it (SPEC FX §3.4). */
    public PurchaseDTO registerSupplierPayment(Long id, BigDecimal amount, Long financeAccountId, String reference,
                                               BigDecimal exchangeRate) {
        String path = "/api/purchases/" + id + "/pay?amount=" + amount + "&financeAccountId=" + financeAccountId;
        if (reference != null && !reference.isBlank()) {
            path += "&reference=" + URLEncoder.encode(reference, StandardCharsets.UTF_8);
        }
        if (exchangeRate != null) path += "&exchangeRate=" + exchangeRate.toPlainString();
        return clientFactory.authenticatedClient().post(path, null, PurchaseDTO.class);
    }

    /** Devolução de mercadoria ao fornecedor (nota DF). */
    public mz.multicore.erp.modules.purchases.dto.SupplierReturnDTO registerSupplierReturn(
            Long purchaseId, mz.multicore.erp.modules.purchases.dto.CreateSupplierReturnRequest request) {
        return clientFactory.authenticatedClient().post("/api/purchases/" + purchaseId + "/returns", request,
                mz.multicore.erp.modules.purchases.dto.SupplierReturnDTO.class);
    }

    /** Dinheiro devolvido pelo fornecedor depois de uma devolução de mercadoria já paga. */
    public PurchaseDTO registerSupplierRefund(Long purchaseId, BigDecimal amount, Long financeAccountId, String reference) {
        String path = "/api/purchases/" + purchaseId + "/supplier-refund?amount=" + amount + "&financeAccountId=" + financeAccountId;
        if (reference != null && !reference.isBlank()) path += "&reference=" + URLEncoder.encode(reference, StandardCharsets.UTF_8);
        return clientFactory.authenticatedClient().post(path, null, PurchaseDTO.class);
    }

    // ─── Custos de Importação (CI, SPEC FX §4) ───────────────────────────────
    /** Effect per purchase line, in base currency, without saving anything. */
    public LandedCostPreviewDTO previewLandedCost(CreateLandedCostRequest request) {
        return clientFactory.authenticatedClient()
                .post("/api/purchases/landed-costs/preview", request, LandedCostPreviewDTO.class);
    }

    /** Confirms the CI: document, supplier debts and average cost in one transaction. */
    public LandedCostDocumentDTO confirmLandedCost(CreateLandedCostRequest request) {
        return clientFactory.authenticatedClient()
                .post("/api/purchases/landed-costs", request, LandedCostDocumentDTO.class);
    }

    // ─── Encomendas a fornecedor ─────────────────────────────────────────────
    public List<PurchaseOrderDTO> findOrdersByCompany(Long companyId) {
        return clientFactory.authenticatedClient()
                .getList("/api/purchases/orders?companyId=" + companyId, PurchaseOrderDTO.class);
    }

    public PurchaseOrderDTO createOrder(CreatePurchaseOrderRequest request) {
        return clientFactory.authenticatedClient().post("/api/purchases/orders", request, PurchaseOrderDTO.class);
    }

    public PurchaseOrderDTO updateOrder(Long id, UpdatePurchaseOrderRequest request) {
        return clientFactory.authenticatedClient()
                .put("/api/purchases/orders/" + id, request, PurchaseOrderDTO.class);
    }

    public PurchaseOrderDTO receiveOrder(Long id) {
        return clientFactory.authenticatedClient()
                .post("/api/purchases/orders/" + id + "/receive", null, PurchaseOrderDTO.class);
    }

    public PurchaseOrderDTO receivePartial(Long id, ReceivePurchaseOrderRequest request) {
        return clientFactory.authenticatedClient()
                .post("/api/purchases/orders/" + id + "/receive-partial", request, PurchaseOrderDTO.class);
    }

    public PurchaseOrderDTO cancelOrder(Long id, String reason) {
        return clientFactory.authenticatedClient().post(
                "/api/purchases/orders/" + id + "/cancel?reason=" + URLEncoder.encode(reason, StandardCharsets.UTF_8),
                null, PurchaseOrderDTO.class);
    }

    // ─── Reposição automática ────────────────────────────────────────────────
    public List<ReorderSuggestionDTO> suggestions(Long companyId) {
        return clientFactory.authenticatedClient()
                .getList("/api/purchases/reorder-suggestions?companyId=" + companyId, ReorderSuggestionDTO.class);
    }

    // ─── Gestão de Negócios / Linhas de Distribuição ─────────────────────────
    public List<mz.multicore.erp.modules.purchases.dto.BusinessUnitDTO> getBusinessUnitsByCompany(Long companyId) {
        return clientFactory.authenticatedClient()
                .getList("/api/business-units?companyId=" + companyId, mz.multicore.erp.modules.purchases.dto.BusinessUnitDTO.class);
    }

    public List<mz.multicore.erp.modules.purchases.dto.BusinessUnitDTO> getActiveBusinessUnits(Long companyId) {
        return clientFactory.authenticatedClient()
                .getList("/api/business-units/active?companyId=" + companyId, mz.multicore.erp.modules.purchases.dto.BusinessUnitDTO.class);
    }

    public mz.multicore.erp.modules.purchases.dto.BusinessUnitDTO createBusinessUnit(mz.multicore.erp.modules.purchases.dto.CreateBusinessUnitRequest request) {
        return clientFactory.authenticatedClient().post("/api/business-units", request, mz.multicore.erp.modules.purchases.dto.BusinessUnitDTO.class);
    }

    public mz.multicore.erp.modules.purchases.dto.BusinessUnitDTO updateBusinessUnit(Long id, mz.multicore.erp.modules.purchases.dto.UpdateBusinessUnitRequest request) {
        return clientFactory.authenticatedClient().put("/api/business-units/" + id, request, mz.multicore.erp.modules.purchases.dto.BusinessUnitDTO.class);
    }

    public void toggleActiveBusinessUnit(Long id) {
        clientFactory.authenticatedClient().post("/api/business-units/" + id + "/toggle-active", null, Void.class);
    }
}
