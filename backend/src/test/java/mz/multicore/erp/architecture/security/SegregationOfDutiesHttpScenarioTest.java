package mz.multicore.erp.architecture.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.architecture.exception.SelfApprovalDeniedException;
import mz.multicore.erp.modules.performance.service.SalesGoalBonusApprovalService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Segregation of duties over HTTP (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3): the manager who created a document
 * neither approves nor rejects it; another manager does, and an administrator always may.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:segregation-of-duties;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SegregationOfDutiesHttpScenarioTest {

    private static final String COMPANY = "Multicore Matola Lda";
    private static final String CREATOR = "joao";
    private static final String OTHER_MANAGER = "maria";
    private static final String ADMIN = "ana";
    private static final String REFUSAL = "Sem permissão. Não pode aprovar um documento que criou. "
            + "Peça a outro Gestor ou a um Administrador.";
    private static final String APPROVE = "{\"comments\":\"Conferido\"}";
    private static final String REJECT = "{\"reason\":\"Preço errado\"}";
    /** The stocked product costs 400 MT, and waste above 2,500 MT needs approval. */
    private static final int WASTE_ABOVE_THRESHOLD = 10;
    private static final int WASTE_WITHIN_THRESHOLD = 5;

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SalesGoalBonusApprovalService bonusApprovals;

    @BeforeEach
    void theCompanyHasTwoManagers() {
        setRole(OTHER_MANAGER, "MANAGER");
    }

    @AfterEach
    void mariaIsAnEmployeeAgain() {
        setRole(OTHER_MANAGER, "EMPLOYEE");
    }

    // ─── SD-03: customer orders ───────────────────────────────────────────────

    @Test
    void anotherManagerApprovesTheOrderItsCreatorMayNot() throws Exception {
        long orderId = createOrder(CREATOR);

        assertRefused(send(post(order(orderId) + "/approve"), CREATOR, APPROVE));
        assertThat(orderStatus(orderId)).isEqualTo("PENDING_APPROVAL");

        ok(send(post(order(orderId) + "/approve"), OTHER_MANAGER, APPROVE));
        assertThat(orderStatus(orderId)).isEqualTo("PENDING");
    }

    @Test
    void anotherManagerRejectsTheOrderItsCreatorMayNot() throws Exception {
        long orderId = createOrder(CREATOR);

        assertRefused(send(post(order(orderId) + "/reject"), CREATOR, REJECT));
        assertThat(orderStatus(orderId)).isEqualTo("PENDING_APPROVAL");

        ok(send(post(order(orderId) + "/reject"), OTHER_MANAGER, REJECT));
        assertThat(orderStatus(orderId)).isEqualTo("CANCELLED");
    }

    @Test
    void anOrderWithoutApprovalRequestFollowsTheSameRule() throws Exception {
        long orderId = createOrder(CREATOR);
        jdbc.update("update approval_requests set status = 'REJECTED' where id = ?", approvalRequestOf("ORDER", orderId));

        assertRefused(send(post(order(orderId) + "/approve"), CREATOR, APPROVE));
        assertRefused(send(post(order(orderId) + "/reject"), CREATOR, REJECT));

        ok(send(post(order(orderId) + "/approve"), OTHER_MANAGER, APPROVE));
        assertThat(orderStatus(orderId)).isEqualTo("PENDING");
    }

    @Test
    void anAdministratorApprovesTheirOwnOrder() throws Exception {
        long orderId = createOrder(ADMIN);

        ok(send(post(order(orderId) + "/approve"), ADMIN, APPROVE));
        assertThat(orderStatus(orderId)).isEqualTo("PENDING");
    }

    /** The approvals screen decides the same order; an edit by a colleague does not make them its creator. */
    @Test
    void theApprovalsQueueDoesNotBypassTheOrderCreator() throws Exception {
        long orderId = createOrder(CREATOR);
        ok(send(put(order(orderId)), OTHER_MANAGER, """
                {"version":%d,"warehouseId":%d,"lines":[%s]}"""
                .formatted(orderVersion(orderId), warehouseId(), orderLine())));
        String request = approvalRequest("ORDER", orderId);

        assertRefused(send(post(request + "/approve"), CREATOR, APPROVE));
        assertRefused(send(post(request + "/reject"), CREATOR, APPROVE));
        assertThat(orderStatus(orderId)).isEqualTo("PENDING_APPROVAL");

        ok(send(post(request + "/approve"), ADMIN, APPROVE));
        assertThat(orderStatus(orderId)).isEqualTo("PENDING");
    }

    /** Above the amount approved automatically and within what a manager may approve. */
    private long createOrder(String username) throws Exception {
        JsonNode created = ok(send(post("/api/comercial/orders"), username, """
                {"walkInName":"Cliente de teste","companyId":%d,"warehouseId":%d,"lines":[%s]}"""
                .formatted(companyId(), warehouseId(), orderLine())));
        assertThat(created.get("status").asText()).isEqualTo("PENDING_APPROVAL");
        return created.get("id").asLong();
    }

    private String orderLine() throws Exception {
        long productId = ok(send(post("/api/comercial/products"), ADMIN, """
                {"sku":"SD-%d","name":"Gerador (teste)","unitPrice":100000,"purchasePrice":80000,"minStock":0,
                 "unitsPerBox":1,"saleType":"UNIT","stockTracked":true}""".formatted(System.nanoTime()))).get("id").asLong();
        return "{\"productId\":%d,\"quantity\":1,\"taxRate\":0.16,\"discountPercentage\":0}".formatted(productId);
    }

    private static String order(long orderId) {
        return "/api/comercial/orders/" + orderId;
    }

    private String orderStatus(long orderId) throws Exception {
        return ok(send(get(order(orderId)), ADMIN, null)).get("status").asText();
    }

    private long orderVersion(long orderId) throws Exception {
        return ok(send(get(order(orderId)), ADMIN, null)).get("version").asLong();
    }

    // ─── SD-04: credit notes, debit notes and delivery guides ─────────────────

    @Test
    void creditNotesAreDecidedByAnotherManager() throws Exception {
        assertDecidedByAnotherManager("/api/credit-notes/", this::createCreditNote);
    }

    @Test
    void debitNotesAreDecidedByAnotherManager() throws Exception {
        assertDecidedByAnotherManager("/api/debit-notes/", this::createDebitNote);
    }

    @Test
    void deliveryGuidesAreDecidedByAnotherManager() throws Exception {
        assertDecidedByAnotherManager("/api/comercial/delivery-guides/", this::createDeliveryGuide);
    }

    /** SPEC §3.5: the immediate approval of the return wizard no longer approves for a manager. */
    @Test
    void theReturnWizardLeavesTheManagersCreditNotePending() throws Exception {
        JsonNode result = returnThroughWizard(CREATOR);
        assertThat(result.get("status").asText()).isEqualTo("PENDING_APPROVAL");
        assertThat(result.get("message").asText()).contains("Falta ser aprovada por outro Gestor ou por um Administrador");

        String note = "/api/credit-notes/" + result.get("creditNoteId").asLong();
        assertRefused(send(post(note + "/approve"), CREATOR, "{}"));
        ok(send(post(note + "/approve"), OTHER_MANAGER, "{}"));
        assertThat(statusOf(note)).isEqualTo("APPROVED");
    }

    @Test
    void theReturnWizardStillApprovesForAnAdministrator() throws Exception {
        assertThat(returnThroughWizard(ADMIN).get("status").asText()).isEqualTo("APPROVED");
    }

    /** SPEC §3.5: the credit note is an automatic consequence of the POS return, which stays a single step. */
    @Test
    void aManagerStillReturnsAPosSaleInOneStep() throws Exception {
        long invoiceId = createInvoice();
        jdbc.update("update invoices set sales_channel = 'POS' where id = ?", invoiceId);

        JsonNode result = ok(send(post("/api/pos/returns"), CREATOR, """
                {"operator":"%s","companyId":%d,"invoiceId":%d,"warehouseId":%d,"reason":"Artigo trocado",
                 "refundMethod":"CREDIT","lines":[{"invoiceLineId":%d,"quantity":1}]}"""
                .formatted(CREATOR, companyId(), invoiceId, warehouseId(), invoiceLineOf(invoiceId))));

        assertThat(result.get("creditNote").get("status").asText()).isEqualTo("APPROVED");
    }

    /** SPEC §3.5: refunding an advance also stays a single step. */
    @Test
    void aManagerStillRefundsAnAdvanceInOneStep() throws Exception {
        long treasuryId = ok(send(get("/api/finance/accounts"), ADMIN, null)).get(0).get("id").asLong();
        long advanceId = ok(send(post("/api/advances"), CREATOR, """
                {"companyId":%d,"clientId":%d,"warehouseId":%d,"treasuryAccountId":%d,"paymentMethod":"CASH",
                 "amount":1160,"notes":"Sinal","requestKey":"sd04-%d"}"""
                .formatted(companyId(), createClient(), warehouseId(), treasuryId, System.nanoTime()))).get("id").asLong();

        JsonNode refunded = ok(send(post("/api/advances/" + advanceId + "/refund"), CREATOR,
                "{\"companyId\":%d,\"reason\":\"Cliente desistiu\"}".formatted(companyId())));

        assertThat(refunded.get("status").asText()).isEqualTo("REFUNDED");
    }

    @FunctionalInterface
    private interface DocumentFactory {
        long createAs(String username) throws Exception;
    }

    private void assertDecidedByAnotherManager(String path, DocumentFactory documents) throws Exception {
        assertDecidedByAnotherManager(path, "PENDING_APPROVAL", documents);
    }

    private void assertDecidedByAnotherManager(String path, String undecided, DocumentFactory documents) throws Exception {
        String approved = path + documents.createAs(CREATOR);
        assertRefused(send(post(approved + "/approve"), CREATOR, "{}"));
        assertThat(statusOf(approved)).isEqualTo(undecided);
        ok(send(post(approved + "/approve"), OTHER_MANAGER, "{}"));
        assertThat(statusOf(approved)).isEqualTo("APPROVED");

        String rejected = path + documents.createAs(CREATOR);
        String reason = "{\"rejectionReason\":\"Valor errado\"}";
        assertRefused(send(post(rejected + "/reject"), CREATOR, reason));
        assertThat(statusOf(rejected)).isEqualTo(undecided);
        ok(send(post(rejected + "/reject"), OTHER_MANAGER, reason));
        assertThat(statusOf(rejected)).isEqualTo("REJECTED");

        String own = path + documents.createAs(ADMIN);
        ok(send(post(own + "/approve"), ADMIN, "{}"));
        assertThat(statusOf(own)).isEqualTo("APPROVED");
    }

    private long createCreditNote(String username) throws Exception {
        long invoiceId = createInvoice();
        return ok(send(post("/api/credit-notes"), username, """
                {"invoiceId":%d,"reason":"RETURN","warehouseId":%d,"description":"Devolução",
                 "lines":[{"invoiceLineId":%d,"quantity":1}]}"""
                .formatted(invoiceId, warehouseId(), invoiceLineOf(invoiceId)))).get("id").asLong();
    }

    private long createDebitNote(String username) throws Exception {
        return ok(send(post("/api/debit-notes"), username, """
                {"invoiceId":%d,"reason":"FREIGHT","description":"Transporte",
                 "lines":[{"description":"Transporte","amount":100,"taxRate":0.16}]}"""
                .formatted(createInvoice()))).get("id").asLong();
    }

    private long createDeliveryGuide(String username) throws Exception {
        MvcResult created = send(post("/api/comercial/delivery-guides/standalone"), username, """
                {"clientId":%d,"warehouseId":%d,"responsible":"Motorista Jaime","vehicle":"AAA-123-MC",
                 "lines":[{"productId":%d,"quantity":1}]}"""
                .formatted(createClient(), warehouseId(), createStockedProduct()));
        assertThat(created.getResponse().getStatus()).as(body(created)).isEqualTo(201);
        return objectMapper.readTree(body(created)).get("id").asLong();
    }

    private JsonNode returnThroughWizard(String username) throws Exception {
        long invoiceId = createInvoice();
        return ok(send(post("/api/comercial/invoices/" + invoiceId + "/sales-return"), username, """
                {"invoiceId":%d,"reason":"RETURN","warehouseId":%d,"autoApprove":true,"description":"Devolução",
                 "lines":[{"invoiceLineId":%d,"quantity":1,"restock":true}]}"""
                .formatted(invoiceId, warehouseId(), invoiceLineOf(invoiceId))));
    }

    private long createInvoice() throws Exception {
        return ok(send(post("/api/comercial/invoices"), ADMIN, """
                {"clientId":%d,"companyId":%d,"warehouseId":%d,"lines":[{"productId":%d,"quantity":2,"taxRate":0.16}]}"""
                .formatted(createClient(), companyId(), warehouseId(), createStockedProduct()))).get("id").asLong();
    }

    private long invoiceLineOf(long invoiceId) throws Exception {
        return ok(send(get("/api/comercial/invoices/" + invoiceId + "/returnable-lines"), ADMIN, null))
                .get(0).get("invoiceLineId").asLong();
    }

    private long createClient() throws Exception {
        long taxId = 400_000_000L + Math.floorMod(System.nanoTime(), 99_999_999L);
        return ok(send(post("/api/comercial/clients"), ADMIN, """
                {"name":"Construtora %d","taxId":"%d","email":"obra%d@exemplo.co.mz","address":"Matola","paymentTermsDays":30}"""
                .formatted(taxId, taxId, taxId))).get("id").asLong();
    }

    private long createStockedProduct() throws Exception {
        long productId = ok(send(post("/api/comercial/products"), ADMIN, """
                {"sku":"SD04-%d","name":"Cimento (teste)","unitPrice":500,"purchasePrice":400,"minStock":0,
                 "unitsPerBox":1,"saleType":"UNIT","stockTracked":true}""".formatted(System.nanoTime()))).get("id").asLong();
        ok(send(post("/api/inventory/movements"), ADMIN, """
                {"productId":%d,"warehouseId":%d,"quantity":50,"movementType":"ENTRY"}"""
                .formatted(productId, warehouseId())));
        return productId;
    }

    // ─── SD-05: stock transfers, stock waste and bulk measurements ────────────

    @Test
    void stockTransfersAreDecidedByAnotherManager() throws Exception {
        assertDecidedByAnotherManager("/api/inventory/transfers/", "SEPARATED", this::createSeparatedTransfer);
    }

    /** The colleague who submits the transfer is the submitter of the request, but not its creator. */
    @Test
    void theApprovalsQueueDoesNotBypassTheTransferCreator() throws Exception {
        long transferId = createTransfer(CREATOR);
        String transfer = "/api/inventory/transfers/" + transferId;
        ok(send(post(transfer + "/submit"), OTHER_MANAGER, null));
        ok(send(post(transfer + "/complete-separation"), OTHER_MANAGER, null));
        String request = approvalRequest("STOCK_TRANSFER", transferId);

        assertRefused(send(post(request + "/approve"), CREATOR, APPROVE));
        assertRefused(send(post(request + "/reject"), CREATOR, APPROVE));
        assertThat(statusOf(transfer)).isEqualTo("SEPARATED");

        ok(send(post(request + "/approve"), ADMIN, APPROVE));
        assertThat(statusOf(transfer)).isEqualTo("APPROVED");
    }

    /** SPEC §3.5: above 2,500 MT the waste registered by a manager waits, and the stock with it. */
    @Test
    void wasteAboveTheThresholdIsDecidedByAnotherManager() throws Exception {
        long productId = createStockedProduct();
        long approved = registerWaste(CREATOR, productId, WASTE_ABOVE_THRESHOLD);
        assertThat(wasteStatus(approved)).isEqualTo("PENDING_APPROVAL");
        assertRefused(decideWaste(approved, CREATOR, true));
        assertThat(wasteStatus(approved)).isEqualTo("PENDING_APPROVAL");
        assertThat(stockOf(productId)).isEqualByComparingTo("50");
        ok(decideWaste(approved, OTHER_MANAGER, true));
        assertThat(wasteStatus(approved)).isEqualTo("APPROVED");
        assertThat(stockOf(productId)).isEqualByComparingTo("40");

        long rejected = registerWaste(CREATOR, productId, WASTE_ABOVE_THRESHOLD);
        assertRefused(decideWaste(rejected, CREATOR, false));
        assertThat(wasteStatus(rejected)).isEqualTo("PENDING_APPROVAL");
        ok(decideWaste(rejected, OTHER_MANAGER, false));
        assertThat(wasteStatus(rejected)).isEqualTo("REJECTED");
    }

    @Test
    void theApprovalsQueueDoesNotBypassTheWasteCreator() throws Exception {
        long wasteId = registerWaste(CREATOR, createStockedProduct(), WASTE_ABOVE_THRESHOLD);
        String request = approvalRequest("STOCK_WASTE", wasteId);

        assertRefused(send(post(request + "/approve"), CREATOR, APPROVE));
        assertRefused(send(post(request + "/reject"), CREATOR, APPROVE));
        assertThat(wasteStatus(wasteId)).isEqualTo("PENDING_APPROVAL");

        ok(send(post(request + "/approve"), OTHER_MANAGER, APPROVE));
        assertThat(wasteStatus(wasteId)).isEqualTo("APPROVED");
    }

    /** SPEC §3.5: the approval by value and the administrator's single step stay as they are. */
    @Test
    void smallWasteAndTheAdministratorsWasteStayASingleStep() throws Exception {
        long productId = createStockedProduct();

        assertThat(wasteStatus(registerWaste(CREATOR, productId, WASTE_WITHIN_THRESHOLD))).isEqualTo("APPROVED");
        assertThat(wasteStatus(registerWaste(ADMIN, productId, WASTE_ABOVE_THRESHOLD))).isEqualTo("APPROVED");
    }

    @Test
    void bulkMeasurementsAreDecidedByAnotherManager() throws Exception {
        long approved = measureBulkStock(CREATOR);
        assertRefused(decideMeasurement(approved, CREATOR, "approve"));
        assertThat(measurementStatus(approved)).isEqualTo("PENDING_APPROVAL");
        ok(decideMeasurement(approved, OTHER_MANAGER, "approve"));
        assertThat(measurementStatus(approved)).isEqualTo("APPLIED");

        long rejected = measureBulkStock(CREATOR);
        assertRefused(decideMeasurement(rejected, CREATOR, "reject"));
        assertThat(measurementStatus(rejected)).isEqualTo("PENDING_APPROVAL");
        ok(decideMeasurement(rejected, OTHER_MANAGER, "reject"));
        assertThat(measurementStatus(rejected)).isEqualTo("REJECTED");

        long own = measureBulkStock(ADMIN);
        ok(decideMeasurement(own, ADMIN, "approve"));
        assertThat(measurementStatus(own)).isEqualTo("APPLIED");
    }

    private long createTransfer(String username) throws Exception {
        return ok(send(post("/api/inventory/transfers"), username, """
                {"companyId":%d,"originWarehouseId":%d,"destinationWarehouseId":%d,"driverName":"Motorista Jaime",
                 "vehiclePlate":"AAA-123-MC","lines":[{"productId":%d,"quantity":1}]}"""
                .formatted(companyId(), warehouseId(), otherWarehouseId(), createStockedProduct()))).get("id").asLong();
    }

    private long createSeparatedTransfer(String username) throws Exception {
        long transferId = createTransfer(username);
        ok(send(post("/api/inventory/transfers/" + transferId + "/submit"), username, null));
        ok(send(post("/api/inventory/transfers/" + transferId + "/complete-separation"), username, null));
        return transferId;
    }

    private long registerWaste(String username, long productId, int quantity) throws Exception {
        return ok(send(post("/api/inventory/waste"), username, """
                {"companyId":%d,"warehouseId":%d,"productId":%d,"quantity":%d,"reason":"DAMAGED","notes":"Sacos rasgados"}"""
                .formatted(companyId(), warehouseId(), productId, quantity))).get("id").asLong();
    }

    private MvcResult decideWaste(long wasteId, String username, boolean approved) throws Exception {
        return send(post("/api/inventory/waste/" + wasteId + "/approve"), username,
                "{\"approved\":%s,\"notes\":\"Conferido\"}".formatted(approved));
    }

    private String wasteStatus(long wasteId) throws Exception {
        return statusInList("/api/inventory/waste?companyId=" + companyId(), wasteId);
    }

    private long measureBulkStock(String username) throws Exception {
        long productId = createStockedProduct();
        ok(send(put("/api/bulk-stock/settings"), ADMIN,
                "{\"companyId\":%d,\"productId\":%d,\"tolerancePercent\":5}".formatted(companyId(), productId)));
        return ok(send(post("/api/bulk-stock/measurements"), username, """
                {"companyId":%d,"productId":%d,"warehouseId":%d,"method":"DIRECT","quantity":30}"""
                .formatted(companyId(), productId, warehouseId()))).get("id").asLong();
    }

    private MvcResult decideMeasurement(long measurementId, String username, String decision) throws Exception {
        return send(post("/api/bulk-stock/measurements/" + measurementId + "/" + decision), username,
                "{\"companyId\":%d,\"reason\":\"Medir de novo\"}".formatted(companyId()));
    }

    private String measurementStatus(long measurementId) throws Exception {
        return statusInList("/api/bulk-stock/measurements?companyId=" + companyId(), measurementId);
    }

    private String statusInList(String path, long documentId) throws Exception {
        return rowOf(path, "id", documentId).get("status").asText();
    }

    private JsonNode rowOf(String path, String key, long value) throws Exception {
        for (JsonNode row : ok(send(get(path), ADMIN, null))) {
            if (row.get(key).asLong() == value) {
                return row;
            }
        }
        throw new AssertionError(key + " " + value + " is not listed in " + path);
    }

    private BigDecimal stockOf(long productId) {
        return jdbc.queryForObject("select quantity from stocks where product_id = ? and warehouse_id = ?",
                BigDecimal.class, productId, warehouseId());
    }

    private long otherWarehouseId() {
        return jdbc.queryForObject("select max(id) from warehouses where company_id = ?", Long.class, companyId());
    }

    // ─── SD-06: generic requests, payslips, bonuses, IRPS refunds, AI documents ─

    /** An expense claim does not expose its document to the queue, so the request itself carries the creator. */
    @Test
    void genericApprovalRequestsAreDecidedByAnotherManager() throws Exception {
        long approved = submitExpense(CREATOR);
        String request = approvalRequest("EXPENSE", approved);
        assertRefused(send(post(request + "/approve"), CREATOR, APPROVE));
        assertThat(expenseStatus(approved)).isEqualTo("PENDING_APPROVAL");
        ok(send(post(request + "/approve"), OTHER_MANAGER, APPROVE));
        assertThat(expenseStatus(approved)).isEqualTo("APPROVED");

        long rejected = submitExpense(CREATOR);
        request = approvalRequest("EXPENSE", rejected);
        assertRefused(send(post(request + "/reject"), CREATOR, APPROVE));
        assertThat(expenseStatus(rejected)).isEqualTo("PENDING_APPROVAL");
        ok(send(post(request + "/reject"), OTHER_MANAGER, APPROVE));
        assertThat(expenseStatus(rejected)).isEqualTo("REJECTED");

        long own = submitExpense(ADMIN);
        ok(send(post(approvalRequest("EXPENSE", own) + "/approve"), ADMIN, APPROVE));
        assertThat(expenseStatus(own)).isEqualTo("APPROVED");
    }

    @Test
    void payslipsAreApprovedByAnotherManager() throws Exception {
        long payslipId = createPayslip(CREATOR);
        assertRefused(send(post(payslip(payslipId) + "/approve"), CREATOR, null));
        assertThat(payslipStatus(payslipId)).isEqualTo("DRAFT");
        ok(send(post(payslip(payslipId) + "/approve"), OTHER_MANAGER, null));
        assertThat(payslipStatus(payslipId)).isEqualTo("APPROVED");

        long own = createPayslip(ADMIN);
        ok(send(post(payslip(own) + "/approve"), ADMIN, null));
        assertThat(payslipStatus(own)).isEqualTo("APPROVED");
    }

    /** The refund is calculated from a payslip, so whoever created that payslip does not approve it. */
    @Test
    void irpsRefundsAreApprovedByAnotherManager() throws Exception {
        long payslipId = createPayslipWithExcessIrps(CREATOR);
        assertRefused(approveIrpsRefund(payslipId, CREATOR));
        assertThat(irpsRefundsOf(payslipId)).isZero();
        ok(approveIrpsRefund(payslipId, OTHER_MANAGER));
        assertThat(irpsRefundsOf(payslipId)).isEqualTo(1);

        long own = createPayslipWithExcessIrps(ADMIN);
        ok(approveIrpsRefund(own, ADMIN));
        assertThat(irpsRefundsOf(own)).isEqualTo(1);
    }

    /** Only administrators reach the bonus endpoint today, so the manager's refusal is checked on the service. */
    @Test
    void bonusesFollowTheSameRule() throws Exception {
        long bonusId = createBonus(CREATOR);
        CurrentUserContext.setCurrentCompanyId(companyId());
        CurrentUserContext.setCurrentUser(CREATOR, "MANAGER");
        try {
            assertThatThrownBy(() -> bonusApprovals.approveBonus(bonusId, null))
                    .isInstanceOf(SelfApprovalDeniedException.class);
        } finally {
            CurrentUserContext.clear();
        }
        assertThat(bonusStatus(bonusId)).isEqualTo("PENDING");

        long own = createBonus(ADMIN);
        ok(send(post("/api/performance/bonuses/" + own + "/approve"), ADMIN, "{}"));
        assertThat(bonusStatus(own)).isEqualTo("APPROVED");
    }

    /** SPEC §3.2: an administrator decides every AI document, their own included; managers still decide none. */
    @Test
    void aiDocumentsAreDecidedByAnAdministratorEvenTheirOwn() throws Exception {
        String managers = submitAiDocument(CREATOR);
        assertThat(send(post(managers + "/approve"), CREATOR, null).getResponse().getStatus()).isEqualTo(403);
        assertThat(ok(send(post(managers + "/approve"), ADMIN, null)).get("status").asText()).isEqualTo("APROVADO");

        assertThat(ok(send(post(submitAiDocument(ADMIN) + "/approve"), ADMIN, null)).get("status").asText())
                .isEqualTo("APROVADO");
        assertThat(ok(send(post(submitAiDocument(ADMIN) + "/reject"), ADMIN, "{\"reason\":\"Rever dados\"}"))
                .get("status").asText()).isEqualTo("REJEITADO");
    }

    /** Above the amount approved automatically and within what a manager may approve. */
    private long submitExpense(String username) throws Exception {
        return ok(send(post("/api/hr/expenses"), username, """
                {"employeeId":%d,"amount":60000,"category":"Transporte","description":"Viagem a Nampula"}"""
                .formatted(createEmployee()))).get("id").asLong();
    }

    private String expenseStatus(long expenseId) throws Exception {
        return statusInList("/api/hr/expenses", expenseId);
    }

    private long createPayslip(String username) throws Exception {
        return ok(send(post("/api/hr/payslips"), username, """
                {"employeeId":%d,"year":2026,"month":3,"allowances":0,"overtime":0,"otherDeductions":0}"""
                .formatted(createEmployee()))).get("id").asLong();
    }

    /** Issued with the configuration that preceded the art. 65-A table, which withheld too much. */
    private long createPayslipWithExcessIrps(String username) throws Exception {
        long payslipId = createPayslip(username);
        jdbc.update("update payslips set tax_config_name = 'MZ IRPS/INSS - Configuração Inicial', status = 'APPROVED', "
                + "irps_deduction = irps_deduction + 1000 where id = ?", payslipId);
        return payslipId;
    }

    private MvcResult approveIrpsRefund(long payslipId, String username) throws Exception {
        return send(post("/api/hr/irps-regularization/approve"), username, "{\"payslipIds\":[%d]}".formatted(payslipId));
    }

    private int irpsRefundsOf(long payslipId) {
        return jdbc.queryForObject("select count(*) from irps_refunds where origin_payslip_id = ?", Integer.class, payslipId);
    }

    private static String payslip(long payslipId) {
        return "/api/hr/payslips/" + payslipId;
    }

    private String payslipStatus(long payslipId) throws Exception {
        return statusInList("/api/hr/payslips", payslipId);
    }

    private long createEmployee() throws Exception {
        long number = System.nanoTime();
        return ok(send(post("/api/hr/employees"), ADMIN, """
                {"employeeNumber":"SD06-%d","name":"Colaborador %d","email":"colaborador%d@exemplo.co.mz","dependentsCount":0,
                 "department":"Vendas","role":"Caixa","baseSalary":30000,"hireDate":"2025-01-01"}"""
                .formatted(number, number, number))).get("id").asLong();
    }

    private long createBonus(String creator) {
        String goal = "Meta " + System.nanoTime();
        jdbc.update("insert into sales_goals (company_id, name, period, period_start, period_end, scope, bonus_type, "
                + "bonus_value, status, auto_apply_bonus, created_at) values (?, ?, 'MONTHLY', '2026-03-01', '2026-03-31', "
                + "'COMPANY', 'FIXED', 1000, 'ACTIVE', true, current_timestamp)", companyId(), goal);
        jdbc.update("insert into sales_goal_bonuses (goal_id, company_id, calculated_amount, approved_amount, status, "
                + "created_at, created_by) select id, company_id, 1000, 0, 'PENDING', current_timestamp, ? "
                + "from sales_goals where name = ?", creator, goal);
        return jdbc.queryForObject("select b.id from sales_goal_bonuses b join sales_goals g on g.id = b.goal_id "
                + "where g.name = ?", Long.class, goal);
    }

    private String bonusStatus(long bonusId) {
        return jdbc.queryForObject("select status from sales_goal_bonuses where id = ?", String.class, bonusId);
    }

    private String submitAiDocument(String username) throws Exception {
        String document = "/api/intelligence/documents/" + ok(send(post("/api/intelligence/documents"), username, """
                {"documentType":"RELATORIO","title":"Vendas de Março","instructions":"Resumo das vendas de Março"}"""))
                .get("id").asLong();
        ok(send(post(document + "/submit"), username, null));
        return document;
    }

    // ─── SD-08: the audit names the creator and the approver ─────────────────

    @Test
    void theOrderAuditNamesCreatorAndApproverOnBothScreens() throws Exception {
        long approvedOnOrders = createOrder(CREATOR);
        assertApprovalAudited("ORDER_APPROVE", CREATOR, OTHER_MANAGER,
                () -> send(post(order(approvedOnOrders) + "/approve"), OTHER_MANAGER, APPROVE));

        String request = approvalRequest("ORDER", createOrder(CREATOR));
        assertApprovalAudited("APPROVAL_REQUEST_APPROVE", CREATOR, ADMIN,
                () -> send(post(request + "/approve"), ADMIN, APPROVE));
    }

    /** The audit follows the creator of the document, not whoever submitted it to the queue. */
    @Test
    void theQueueAuditNamesTheDocumentCreatorAndNotTheSubmitter() throws Exception {
        long transferId = createTransfer(CREATOR);
        String transfer = "/api/inventory/transfers/" + transferId;
        ok(send(post(transfer + "/submit"), OTHER_MANAGER, null));
        ok(send(post(transfer + "/complete-separation"), OTHER_MANAGER, null));
        String request = approvalRequest("STOCK_TRANSFER", transferId);

        assertApprovalAudited("STOCK_TRANSFER_APPROVE", CREATOR, ADMIN,
                () -> send(post(request + "/approve"), ADMIN, APPROVE));
        assertThat(lastAudit("APPROVAL_REQUEST_APPROVE")).endsWith("Criado por joao, aprovado por ana.");
    }

    @Test
    void theAuditOfNotesAndGuidesNamesCreatorAndApprover() throws Exception {
        assertDecisionAudited("CREDIT_NOTE_APPROVE", "/api/credit-notes/" + createCreditNote(CREATOR));
        assertDecisionAudited("DEBIT_NOTE_APPROVE", "/api/debit-notes/" + createDebitNote(CREATOR));
        assertDecisionAudited("DELIVERY_GUIDE_APPROVE", "/api/comercial/delivery-guides/" + createDeliveryGuide(CREATOR));
    }

    @Test
    void theAuditOfStockDocumentsNamesCreatorAndApprover() throws Exception {
        assertDecisionAudited("STOCK_TRANSFER_APPROVE", "/api/inventory/transfers/" + createSeparatedTransfer(CREATOR));
        long wasteId = registerWaste(CREATOR, createStockedProduct(), WASTE_ABOVE_THRESHOLD);
        assertApprovalAudited("STOCK_WASTE_APPROVE", CREATOR, OTHER_MANAGER,
                () -> decideWaste(wasteId, OTHER_MANAGER, true));
        long measurementId = measureBulkStock(CREATOR);
        assertApprovalAudited("BULK_MEASUREMENT_APPROVE", CREATOR, OTHER_MANAGER,
                () -> decideMeasurement(measurementId, OTHER_MANAGER, "approve"));
    }

    @Test
    void theAuditOfPayrollExpensesAndBonusesNamesCreatorAndApprover() throws Exception {
        assertDecisionAudited("APPROVAL_REQUEST_APPROVE", approvalRequest("EXPENSE", submitExpense(CREATOR)));
        assertDecisionAudited("PAYSLIP_APPROVE", payslip(createPayslip(CREATOR)));
        long payslipId = createPayslipWithExcessIrps(CREATOR);
        assertApprovalAudited("IRPS_REFUND_APPROVE", CREATOR, OTHER_MANAGER,
                () -> approveIrpsRefund(payslipId, OTHER_MANAGER));
        long bonusId = createBonus(CREATOR);
        assertApprovalAudited("BONUS_APPROVED", CREATOR, ADMIN,
                () -> send(post("/api/performance/bonuses/" + bonusId + "/approve"), ADMIN, "{}"));
    }

    @Test
    void theAuditOfAiDocumentsNamesCreatorAndApprover() throws Exception {
        String document = submitAiDocument(CREATOR);
        assertApprovalAudited("AI_DOCUMENT_APPROVED", CREATOR, ADMIN, () -> send(post(document + "/approve"), ADMIN, null));
    }

    /** SPEC §3.5: a single-step operation is not refused, so the audit is what shows that one person did both. */
    @Test
    void theAuditShowsWhenOnePersonCreatedAndApproved() throws Exception {
        long orderId = createOrder(ADMIN);
        assertApprovalAudited("ORDER_APPROVE", ADMIN, ADMIN, () -> send(post(order(orderId) + "/approve"), ADMIN, APPROVE));

        assertThat(returnThroughWizard(ADMIN).get("status").asText()).isEqualTo("APPROVED");
        assertThat(lastAudit("CREDIT_NOTE_APPROVE")).endsWith("Criado por ana, aprovado por ana.");
    }

    /** Legacy documents have no real creator; the audit says so instead of naming the system as a person. */
    @Test
    void theAuditSaysWhenTheCreatorIsUnknown() throws Exception {
        long measurementId = measureBulkStock(CREATOR);
        jdbc.update("update bulk_measurements set created_by = 'SYSTEM' where id = ?", measurementId);

        ok(decideMeasurement(measurementId, OTHER_MANAGER, "approve"));

        assertThat(lastAudit("BULK_MEASUREMENT_APPROVE")).endsWith("Criador não registado, aprovado por maria.");
    }

    @FunctionalInterface
    private interface Decision {
        MvcResult send() throws Exception;
    }

    private void assertDecisionAudited(String action, String documentPath) throws Exception {
        assertApprovalAudited(action, CREATOR, OTHER_MANAGER,
                () -> send(post(documentPath + "/approve"), OTHER_MANAGER, "{}"));
    }

    /** Exactly one entry per approval, under the approver's name, read as the audit screen reads it. */
    private void assertApprovalAudited(String action, String creator, String approver, Decision decision) throws Exception {
        int before = auditEntries(action);
        ok(decision.send());

        assertThat(auditEntries(action)).as(action).isEqualTo(before + 1);
        JsonNode entry = ok(send(get("/api/audit/logs/page").param("q", action), ADMIN, null)).get("items").get(0);
        assertThat(entry.get("action").asText()).isEqualTo(action);
        assertThat(entry.get("username").asText()).isEqualTo(approver);
        assertThat(entry.get("details").asText())
                .endsWith("Criado por " + creator + ", aprovado por " + approver + ".");
    }

    private int auditEntries(String action) {
        return jdbc.queryForObject("select count(*) from audit_logs where action = ?", Integer.class, action);
    }

    private String lastAudit(String action) {
        return jdbc.queryForObject("select details from audit_logs where id = (select max(id) from audit_logs "
                + "where action = ?)", String.class, action);
    }

    // ─── SD-UI-01, SD-UI-02: the screens receive the creator ──────────────────

    /** Without the creator the screens cannot explain why the approve button is disabled (SPEC §3.6). */
    @Test
    void theScreensReceiveTheCreatorOfEachDocument() throws Exception {
        assertCreatorShown(order(createOrder(CREATOR)));
        assertCreatorShown("/api/credit-notes/" + createCreditNote(CREATOR));
        assertCreatorShown("/api/debit-notes/" + createDebitNote(CREATOR));
        assertCreatorShown("/api/comercial/delivery-guides/" + createDeliveryGuide(CREATOR));
        assertCreatorShown("/api/inventory/transfers/" + createTransfer(CREATOR));
        long payslipId = createPayslipWithExcessIrps(CREATOR);
        assertCreatorShown(rowOf("/api/hr/payslips", "id", payslipId));
        assertCreatorShown(rowOf("/api/hr/irps-regularization", "payslipId", payslipId));
    }

    /** The queue shows the creator of the document, not the colleague who submitted it. */
    @Test
    void theApprovalsQueueShowsTheDocumentCreator() throws Exception {
        long transferId = createTransfer(CREATOR);
        ok(send(post("/api/inventory/transfers/" + transferId + "/submit"), OTHER_MANAGER, null));
        ok(send(post("/api/inventory/transfers/" + transferId + "/complete-separation"), OTHER_MANAGER, null));
        assertCreatorShown(pendingRequest("STOCK_TRANSFER", transferId));

        assertCreatorShown(pendingRequest("EXPENSE", submitExpense(CREATOR)));
    }

    private JsonNode pendingRequest(String documentType, long documentId) throws Exception {
        return rowOf("/api/approvals/pending", "id", approvalRequestOf(documentType, documentId));
    }

    private void assertCreatorShown(String documentPath) throws Exception {
        assertCreatorShown(ok(send(get(documentPath), ADMIN, null)));
    }

    private static void assertCreatorShown(JsonNode document) {
        assertThat(document.path("createdBy").asText()).as(document.toString()).isEqualTo(CREATOR);
    }

    // ─── Shared by every document type ────────────────────────────────────────

    private String approvalRequest(String documentType, long documentId) {
        return "/api/approvals/" + approvalRequestOf(documentType, documentId);
    }

    private long approvalRequestOf(String documentType, long documentId) {
        return jdbc.queryForObject("select id from approval_requests where document_type = ? and document_id = ? "
                + "and status = 'PENDING'", Long.class, documentType, documentId);
    }

    private String statusOf(String documentPath) throws Exception {
        return ok(send(get(documentPath), ADMIN, null)).get("status").asText();
    }

    private void assertRefused(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(403);
        assertThat(objectMapper.readTree(body(result)).get("message").asText()).isEqualTo(REFUSAL);
    }

    private JsonNode ok(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        return objectMapper.readTree(body(result));
    }

    private MvcResult send(MockHttpServletRequestBuilder request, String username, String json) throws Exception {
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mockMvc.perform(request.header("Authorization", "Bearer " + login(username))
                .header("X-Company-Id", String.valueOf(companyId()))).andReturn();
    }

    private String login(String username) throws Exception {
        PortalTwoFactorFixture.disable(jdbc, username);
        return ok(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"password\"}".formatted(username))).andReturn())
                .get("token").asText();
    }

    private static String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private void setRole(String username, String role) {
        jdbc.update("update app_user_companies set role = ? where company_id = ? and user_id = "
                + "(select id from app_users where username = ?)", role, companyId(), username);
    }

    private long companyId() {
        return jdbc.queryForObject("select id from companies where name = ?", Long.class, COMPANY);
    }

    private long warehouseId() {
        return jdbc.queryForObject("select min(id) from warehouses where company_id = ?", Long.class, companyId());
    }
}
