package mz.multicore.erp.architecture.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mz.multicore.erp.modules.authorization.dto.CreateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.service.CompanyRoleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Seller visibility over HTTP (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7): a seller only finds the sales documents they
 * created, and a colleague's document answers exactly like one that does not exist.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:seller-visibility;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SellerVisibilityHttpScenarioTest {

    private static final String COMPANY = "Multicore Matola Lda";
    private static final String SELLER = "joao";
    private static final String OTHER_SELLER = "maria";
    private static final String ADMIN = "ana";
    private static final String NOT_FOUND = "Documento não encontrado.";
    private static final long MISSING_ID = 999_999L;
    private static final String QUOTATIONS = "/api/comercial/quotations";
    private static final String ORDERS = "/api/comercial/orders";
    private static final String CUSTOM_ORDERS = "/api/custom-orders";
    private static final String INVOICES = "/api/comercial/invoices";
    private static final String POS_SALES = "/api/comercial/pos-sales";
    private static final String PRINT = "/api/print/";
    private static final String TILLS = "/api/pos/sessions";
    private static final String TILL_NOT_FOUND = "Sessão de caixa não encontrada.";
    private static final String PROJECTS = "/api/projects";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CompanyRoleService companyRoles;

    @BeforeEach
    void theCompanyHasTwoSellers() {
        setRole(SELLER, "SELLER");
        setRole(OTHER_SELLER, "SELLER");
    }

    @AfterEach
    void theSeededRolesAreBack() {
        setRole(SELLER, "MANAGER");
        setRole(OTHER_SELLER, "EMPLOYEE");
        jdbc.update("delete from company_role_permissions");
        jdbc.update("delete from company_roles");
    }

    // ─── VS-02: quotations and customer orders ────────────────────────────────

    @Test
    @DisplayName("VS-02: as listas de cotações só têm as do Vendedor; o Administrador vê todas")
    void quotationListsHoldOnlyTheSellersOwn() throws Exception {
        long own = createQuotation(SELLER);
        long foreign = createQuotation(OTHER_SELLER);

        for (String list : List.of(QUOTATIONS + "?companyId=", QUOTATIONS + "/open?companyId=")) {
            assertSeesOnlyOwn(list + companyId(), own, foreign);
        }
    }

    @Test
    @DisplayName("VS-02: a cotação de outro Vendedor responde como se não existisse, ao abrir e ao converter")
    void aColleaguesQuotationDoesNotExist() throws Exception {
        long own = createQuotation(SELLER);
        long foreign = createQuotation(OTHER_SELLER);

        assertThat(ok(send(get(QUOTATIONS + "/" + own), SELLER, null)).get("id").asLong()).isEqualTo(own);
        assertThat(ok(send(get(QUOTATIONS + "/" + foreign), ADMIN, null)).get("id").asLong()).isEqualTo(foreign);

        assertSameAsMissing(id -> get(QUOTATIONS + "/" + id), foreign);
        assertSameAsMissing(id -> post(QUOTATIONS + "/" + id + "/convert"), foreign);
        assertThat(ok(send(get(QUOTATIONS + "/" + foreign), ADMIN, null)).get("status").asText()).isEqualTo("DRAFT");
    }

    @Test
    @DisplayName("VS-02: as listas e pesquisas de encomendas só têm as do Vendedor; o Administrador vê todas")
    void orderListsAndSearchesHoldOnlyTheSellersOwn() throws Exception {
        long own = createPendingOrder(SELLER);
        long foreign = createPendingOrder(OTHER_SELLER);

        for (String list : List.of(
                ORDERS + "?companyId=" + companyId(),
                ORDERS + "/page?size=200&companyId=" + companyId(),
                ORDERS + "/pending?companyId=" + companyId(),
                ORDERS + "/pending/search?query=",
                ORDERS + "/cancellable/search?query=")) {
            assertSeesOnlyOwn(list, own, foreign);
        }
        String foreignNumber = ok(send(get(ORDERS + "/" + foreign), ADMIN, null)).get("orderNumber").asText();
        assertThat(ids(ok(send(get(ORDERS + "/pending/search").param("query", foreignNumber), SELLER, null)))).isEmpty();
    }

    @Test
    @DisplayName("VS-02: a paginação das encomendas conta só as do Vendedor, qualquer que seja a escrita do nome")
    void orderPagesCountOnlyTheSellersOwn() throws Exception {
        long own = createPendingOrder(SELLER);
        createPendingOrder(OTHER_SELLER);
        jdbc.update("update customer_orders set created_by = ' JOAO ' where id = ?", own);

        JsonNode page = ok(send(get(ORDERS + "/page?size=1&companyId=" + companyId()), SELLER, null));

        Long expected = jdbc.queryForObject("select count(*) from customer_orders where company_id = ? "
                + "and lower(trim(created_by)) = 'joao'", Long.class, companyId());
        assertThat(page.get("totalElements").asLong()).isEqualTo(expected);
        assertThat(ids(page)).hasSize(1);
        assertSeesOnlyOwn(ORDERS + "?companyId=" + companyId(), own, MISSING_ID);
    }

    @Test
    @DisplayName("VS-02: a encomenda de outro Vendedor responde como se não existisse, no detalhe, na separação e no histórico")
    void aColleaguesOrderDoesNotExist() throws Exception {
        long own = createPendingOrder(SELLER);
        long foreign = createPendingOrder(OTHER_SELLER);

        for (String detail : List.of("", "/picking-details", "/events")) {
            ok(send(get(ORDERS + "/" + own + detail), SELLER, null));
            ok(send(get(ORDERS + "/" + foreign + detail), ADMIN, null));
            assertSameAsMissing(id -> get(ORDERS + "/" + id + detail), foreign);
        }
    }

    @Test
    @DisplayName("VS-02: documentos antigos sem criador real não aparecem ao Vendedor")
    void legacyDocumentsBelongToNobody() throws Exception {
        long order = createPendingOrder(SELLER);
        long quotation = createQuotation(SELLER);
        jdbc.update("update customer_orders set created_by = 'SYSTEM' where id = ?", order);
        jdbc.update("update quotations set created_by = 'SYSTEM' where id = ?", quotation);

        assertThat(ids(ok(send(get(ORDERS + "/page?size=200&companyId=" + companyId()), SELLER, null))))
                .doesNotContain(order);
        assertThat(ids(ok(send(get(QUOTATIONS + "?companyId=" + companyId()), SELLER, null)))).doesNotContain(quotation);
        assertSameAsMissing(id -> get(ORDERS + "/" + id), order);
        assertSameAsMissing(id -> get(QUOTATIONS + "/" + id), quotation);
    }

    @Test
    @DisplayName("VS-02: a agenda de encomendas com data só tem as do Vendedor, e a foto e a folha de outro não existem")
    void theDeliveryAgendaHoldsOnlyTheSellersOwn() throws Exception {
        long own = createPendingOrder(SELLER);
        long foreign = createPendingOrder(OTHER_SELLER);
        LocalDate delivery = LocalDate.now().plusDays(3);
        jdbc.update("update customer_orders set expected_delivery_date = ? where id in (?, ?)", delivery, own, foreign);
        String company = "?companyId=" + companyId();
        String agenda = CUSTOM_ORDERS + "/agenda" + company + "&from=" + delivery + "&to=" + delivery;

        assertThat(ids(ok(send(get(agenda), SELLER, null)), "orderId")).contains(own).doesNotContain(foreign);
        assertThat(ids(ok(send(get(agenda), ADMIN, null)), "orderId")).contains(own, foreign);
        assertThat(send(get(CUSTOM_ORDERS + "/" + own + "/sheet" + company), SELLER, null).getResponse().getStatus())
                .isEqualTo(200);
        for (String part : List.of("/image", "/sheet")) {
            assertSameAsMissing(id -> get(CUSTOM_ORDERS + "/" + id + part + company), foreign);
        }
    }

    // ─── VS-03: POS sales and invoices ────────────────────────────────────────

    @Test
    @DisplayName("VS-03: as listas e pesquisas de faturas e de vendas do POS só têm as do Vendedor; o Administrador vê todas")
    void invoiceAndPosSaleListsHoldOnlyTheSellersOwn() throws Exception {
        long own = sellAtThePos(SELLER);
        long foreign = sellAtThePos(OTHER_SELLER);
        String today = LocalDate.now().toString();

        for (String list : List.of(
                INVOICES,
                INVOICES + "?companyId=" + companyId(),
                INVOICES + "/page?size=200&companyId=" + companyId(),
                INVOICES + "/search?query=",
                POS_SALES + "?companyId=" + companyId(),
                POS_SALES + "/page?size=200&companyId=" + companyId(),
                POS_SALES + "/page?size=200&companyId=" + companyId() + "&from=" + today + "&to=" + today)) {
            assertSeesOnlyOwn(list, own, foreign);
        }
        String foreignNumber = ok(send(get(INVOICES + "/" + foreign), ADMIN, null)).get("invoiceNumber").asText();
        assertThat(ids(ok(send(get(INVOICES + "/search").param("query", foreignNumber), SELLER, null)))).isEmpty();
    }

    @Test
    @DisplayName("VS-03: a paginação das faturas e das vendas do POS conta só as do Vendedor, qualquer que seja a escrita do nome")
    void invoiceAndPosSalePagesCountOnlyTheSellersOwn() throws Exception {
        long own = sellAtThePos(SELLER);
        sellAtThePos(OTHER_SELLER);
        jdbc.update("update invoices set created_by = ' JOAO ' where id = ?", own);
        String ownInvoices = "select count(*) from invoices where company_id = ? and lower(trim(created_by)) = 'joao'";

        assertPageCounts(INVOICES, jdbc.queryForObject(ownInvoices, Long.class, companyId()));
        assertPageCounts(POS_SALES,
                jdbc.queryForObject(ownInvoices + " and sales_channel = 'POS'", Long.class, companyId()));
    }

    @Test
    @DisplayName("VS-03: as faturas por cobrar só têm as do Vendedor, e ele não recebe o pagamento da de outro")
    void aColleaguesUnpaidInvoiceIsNeitherListedNorPaid() throws Exception {
        long own = sellAtThePos(SELLER);
        long foreign = sellAtThePos(OTHER_SELLER);
        jdbc.update("update invoices set status = 'APPROVED', amount_paid = 0 where id in (?, ?)", own, foreign);

        assertSeesOnlyOwn(INVOICES + "/outstanding?companyId=" + companyId(), own, foreign);
        assertSameAsMissing(this::latePayment, foreign);
        assertThat(amountPaid(foreign)).isZero();
        assertThat(send(latePayment(own), SELLER, null).getResponse().getStatus()).isEqualTo(204);
        assertThat(amountPaid(own)).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    @DisplayName("VS-03: a fatura de outro Vendedor responde como se não existisse, no detalhe, nas prestações e nas linhas a devolver")
    void aColleaguesInvoiceDoesNotExist() throws Exception {
        long own = sellAtThePos(SELLER);
        long foreign = sellAtThePos(OTHER_SELLER);

        for (String detail : List.of("", "/installments", "/returnable-lines")) {
            ok(send(get(INVOICES + "/" + own + detail), SELLER, null));
            ok(send(get(INVOICES + "/" + foreign + detail), ADMIN, null));
            assertSameAsMissing(id -> get(INVOICES + "/" + id + detail), foreign);
        }
    }

    @Test
    @DisplayName("VS-03: o valor entregue e o troco só se consultam nas vendas do próprio Vendedor")
    void paymentsOfAColleaguesSaleAreLeftOut() throws Exception {
        long own = sellAtThePos(SELLER);
        long foreign = sellAtThePos(OTHER_SELLER);
        String payments = "/api/pos/sales/payments?invoiceIds=" + own + "," + foreign;

        assertThat(ids(ok(send(get(payments), SELLER, null)), "invoiceId")).containsExactly(own);
        assertThat(ids(ok(send(get(payments), ADMIN, null)), "invoiceId")).containsExactlyInAnyOrder(own, foreign);
    }

    @Test
    @DisplayName("VS-03: uma fatura antiga sem criador real não aparece ao Vendedor")
    void legacyInvoicesBelongToNobody() throws Exception {
        long invoice = sellAtThePos(SELLER);
        jdbc.update("update invoices set created_by = 'SYSTEM' where id = ?", invoice);

        for (String list : List.of(INVOICES, POS_SALES)) {
            assertThat(ids(ok(send(get(list + "/page?size=200&companyId=" + companyId()), SELLER, null))))
                    .doesNotContain(invoice);
        }
        assertSameAsMissing(id -> get(INVOICES + "/" + id), invoice);
    }

    // ─── VS-04: printing and PDF ──────────────────────────────────────────────

    @Test
    @DisplayName("VS-04: a fatura, o talão e a encomenda de outro Vendedor não se imprimem, nem depois de já impressos")
    void aColleaguesSensitiveDocumentIsNotPrinted() throws Exception {
        long ownSale = sellAtThePos(SELLER);
        long foreignSale = sellAtThePos(OTHER_SELLER);

        assertPrintsOnlyOwn("invoice/%d", ownSale, foreignSale);
        assertPrintsOnlyOwn("receipt/%d", ownSale, foreignSale);
        assertPrintsOnlyOwn("order/%d", createPendingOrder(SELLER), createPendingOrder(OTHER_SELLER));
        // The A4 and the thermal invoice share one print control, so the thermal one needs sales not printed yet.
        assertPrintsOnlyOwn("invoice/%d/thermal", sellAtThePos(SELLER), sellAtThePos(OTHER_SELLER));
    }

    @Test
    @DisplayName("VS-04: a cotação de outro Vendedor não se imprime, em A4 nem em talão")
    void aColleaguesQuotationIsNotPrinted() throws Exception {
        long own = createQuotation(SELLER);
        long foreign = createQuotation(OTHER_SELLER);

        assertPrintsOnlyOwn("quotation/%d", own, foreign);
        assertPrintsOnlyOwn("quotation/%d/thermal", own, foreign);
    }

    @Test
    @DisplayName("VS-04: o estado de impressão do documento de outro é igual ao de um que não existe")
    void thePrintStatusOfAColleaguesDocumentRevealsNothing() throws Exception {
        long ownSale = sellAtThePos(SELLER);
        long foreignSale = sellAtThePos(OTHER_SELLER);
        long foreignOrder = createPendingOrder(OTHER_SELLER);
        assertPdf("invoice/" + ownSale, SELLER);
        assertPdf("invoice/" + foreignSale, OTHER_SELLER);
        assertPdf("receipt/" + foreignSale, OTHER_SELLER);
        assertPdf("order/" + foreignOrder, OTHER_SELLER);

        assertThat(printCount("INVOICE", ownSale, SELLER)).isEqualTo(1);
        assertThat(printCount("INVOICE", foreignSale, ADMIN)).isEqualTo(1);
        assertThat(printCount("INVOICE", foreignSale, SELLER)).isZero();
        assertThat(printCount("RECEIPT", foreignSale, SELLER)).isZero();
        assertThat(printCount("ORDER", foreignOrder, SELLER)).isZero();

        String list = PRINT + "status/INVOICE?ids=" + ownSale + "," + foreignSale;
        assertThat(printCounts(list, SELLER)).containsExactly(1, 0);
        assertThat(printCounts(list, ADMIN)).containsExactly(1, 1);
    }

    @Test
    @DisplayName("VS-04: um documento antigo sem criador real não se imprime pelo Vendedor")
    void legacyDocumentsAreNotPrintedByTheSeller() throws Exception {
        long invoice = sellAtThePos(SELLER);
        long quotation = createQuotation(SELLER);
        jdbc.update("update invoices set created_by = 'SYSTEM' where id = ?", invoice);
        jdbc.update("update quotations set created_by = 'SYSTEM' where id = ?", quotation);

        assertSameAsMissing(id -> get(PRINT + "invoice/" + id), invoice);
        assertSameAsMissing(id -> get(PRINT + "quotation/" + id), quotation);
    }

    // ─── VS-05: totals and the seller's home screen ───────────────────────────

    @Test
    @DisplayName("VS-05: o resumo das vendas do POS, com a comparação, conta só as do Vendedor e bate com a lista dele")
    void thePosSalesSummaryCountsOnlyTheSellersOwn() throws Exception {
        LocalDate today = LocalDate.now();
        for (String username : List.of(SELLER, OTHER_SELLER)) {
            sellAtThePos(username);
            jdbc.update("update invoices set created_at = ? where id = ?", today.minusDays(1).atTime(12, 0), sellAtThePos(username));
        }
        String period = POS_SALES + "/summary?companyId=" + companyId() + "&from=" + today + "&to=" + today;

        assertSummary(ok(send(get(period), SELLER, null)), " and lower(trim(created_by)) = 'joao'");
        assertSummary(ok(send(get(period), ADMIN, null)), "");
        JsonNode always = ok(send(get(POS_SALES + "/summary?companyId=" + companyId()), SELLER, null));
        JsonNode list = ok(send(get(POS_SALES + "/page?size=1&companyId=" + companyId()), SELLER, null));
        assertThat(always.get("count").asLong()).isEqualTo(list.get("totalElements").asLong());
    }

    @Test
    @DisplayName("VS-05: as sessões, a caixa aberta e o histórico de fechos só têm as caixas do Vendedor; o Administrador vê todas")
    void tillListsHoldOnlyTheSellersOwn() throws Exception {
        long own = openTill(SELLER);
        long foreign = openTill(OTHER_SELLER);

        assertSeesOnlyOwn(TILLS + "?companyId=" + companyId(), own, foreign);
        String history = TILLS + "/history?companyId=" + companyId();
        assertThat(ids(ok(send(get(history), SELLER, null)), "sessionId")).contains(own).doesNotContain(foreign);
        assertThat(ids(ok(send(get(history), ADMIN, null)), "sessionId")).contains(own, foreign);
        String active = TILLS + "/active?companyId=" + companyId() + "&operator=";
        assertThat(ok(send(get(active + SELLER), SELLER, null)).get("id").asLong()).isEqualTo(own);
        assertThat(ok(send(get(active + OTHER_SELLER), ADMIN, null)).get("id").asLong()).isEqualTo(foreign);
        for (String operator : List.of(OTHER_SELLER, "ninguem")) {
            assertThat(send(get(active + operator), SELLER, null).getResponse().getStatus()).as(operator).isEqualTo(204);
        }
    }

    @Test
    @DisplayName("VS-05: o Z, os movimentos e as passagens de turno da caixa de outro respondem como os de uma que não existe")
    void aColleaguesTillDoesNotExist() throws Exception {
        long own = openTill(SELLER);
        long foreign = openTill(OTHER_SELLER);
        sellAtThePos(SELLER);
        sellAtThePos(OTHER_SELLER);

        for (String part : List.of("/z-report", "/z-report/pdf", "/shift-reconciliations", "/own-sales")) {
            assertThat(send(get(TILLS + "/" + own + part), SELLER, null).getResponse().getStatus()).as(part).isEqualTo(200);
            assertThat(send(get(TILLS + "/" + foreign + part), ADMIN, null).getResponse().getStatus()).as(part).isEqualTo(200);
            assertSameAsMissing(id -> get(TILLS + "/" + id + part), foreign, TILL_NOT_FOUND);
        }
        assertThat(ok(send(get(TILLS + "/" + own + "/movements"), SELLER, null))).hasSize(1);
        assertThat(ok(send(get(TILLS + "/" + foreign + "/movements"), ADMIN, null))).hasSize(1);
        for (long id : List.of(foreign, MISSING_ID)) {
            assertThat(ok(send(get(TILLS + "/" + id + "/movements"), SELLER, null))).isEmpty();
        }
        assertSameAsMissing(id -> handover(id, OTHER_SELLER, SELLER, 116), foreign, TILL_NOT_FOUND);
        assertSameAsMissing(id -> post(TILLS + "/" + id + "/close").contentType(MediaType.APPLICATION_JSON)
                .content("{\"closingBalanceReal\":116}"), foreign, TILL_NOT_FOUND);
    }

    @Test
    @DisplayName("VS-05: o Z da caixa de outro não se imprime e o estado de impressão dele nada revela")
    void aColleaguesZReportIsNotPrinted() throws Exception {
        long own = openTill(SELLER);
        long foreign = openTill(OTHER_SELLER);

        assertPrintsOnlyOwn("pos-z-report/%d", own, foreign);

        assertThat(printCount("POS_Z_REPORT", own, SELLER)).isEqualTo(1);
        assertThat(printCount("POS_Z_REPORT", foreign, ADMIN)).isEqualTo(1);
        assertThat(printCount("POS_Z_REPORT", foreign, SELLER)).isZero();
    }

    @Test
    @DisplayName("VS-05: na caixa partilhada o Z é inteiro, mas as vendas da sessão no painel são só as de cada um")
    void aSharedTillKeepsItsWholeZReportButSplitsTheSessionSales() throws Exception {
        long till = openTill(OTHER_SELLER);
        sellAtThePos(OTHER_SELLER);
        closeTillOf(SELLER);
        ok(send(handover(till, OTHER_SELLER, SELLER, 116), OTHER_SELLER, null));
        sellAtThePos(SELLER);
        sellAtThePos(SELLER);

        assertOwnSales(till, SELLER, 2, "232");
        assertOwnSales(till, OTHER_SELLER, 1, "116");
        for (String username : List.of(SELLER, OTHER_SELLER, ADMIN)) {
            JsonNode z = ok(send(get(TILLS + "/" + till + "/z-report"), username, null));
            assertThat(z.get("totalSales").decimalValue()).as(username).isEqualByComparingTo("348");
            assertThat(z.get("saleCount").asInt()).as(username).isEqualTo(3);
        }

        // Once handed on, only the handover itself says that the seller ran this till.
        closeTillOf(ADMIN);
        ok(send(handover(till, SELLER, ADMIN, 348), SELLER, null));
        assertThat(ids(ok(send(get(TILLS + "?companyId=" + companyId()), SELLER, null)))).contains(till);
        assertThat(ok(send(get(TILLS + "/" + till + "/shift-reconciliations"), SELLER, null))).hasSize(2);
        assertThat(ok(send(get(TILLS + "/" + till + "/movements"), SELLER, null))).hasSize(3);
        assertOwnSales(till, SELLER, 2, "232");
    }

    @Test
    @DisplayName("VS-05: a obra conta só as encomendas do Vendedor, e a fatura de um colega não aparece")
    void projectTotalsCountOnlyTheSellersOwn() throws Exception {
        long client = createClient();
        long project = ok(send(put(PROJECTS), ADMIN, projectOf(client, null))).get("id").asLong();
        long own = createOrderFor(client, SELLER, project);
        long foreign = createOrderFor(client, OTHER_SELLER, project);
        String company = "?companyId=" + companyId();
        String statement = PROJECTS + "/" + project + "/statement" + company;
        long invoice = ok(send(post(ORDERS + "/" + own + "/bill"), ADMIN, "")).get("id").asLong();

        JsonNode seen = ok(send(get(statement), SELLER, null));
        assertThat(ids(seen.get("lines"), "orderId")).containsExactly(own);
        assertThat(seen.get("lines").get(0).get("invoiceNumber").isNull()).isTrue();
        assertAmounts(seen, "116", "0");
        assertThat(seen.get("project").get("orderCount").asInt()).isEqualTo(1);
        JsonNode listed = ok(send(get(PROJECTS + company + "&clientId=" + client), SELLER, null)).get(0);
        assertThat(listed.get("orderCount").asInt()).isEqualTo(1);
        assertThat(listed.get("orderedTotal").decimalValue()).isEqualByComparingTo("116");
        assertThat(listed.get("outstanding").decimalValue()).isZero();

        jdbc.update("update invoices set created_by = ? where id = ?", SELLER, invoice);
        assertAmounts(ok(send(get(statement), SELLER, null)), "116", "116");
        JsonNode whole = ok(send(get(statement), ADMIN, null));
        assertThat(ids(whole.get("lines"), "orderId")).containsExactlyInAnyOrder(own, foreign);
        assertAmounts(whole, "232", "116");
    }

    @Test
    @DisplayName("VS-05: a obra da encomenda de outro responde como a de uma sem obra, mas a obra não muda de cliente")
    void theProjectOfAColleaguesOrderIsNotRevealed() throws Exception {
        long client = createClient();
        long project = ok(send(put(PROJECTS), ADMIN, projectOf(client, null))).get("id").asLong();
        long foreign = createOrderFor(client, OTHER_SELLER, project);
        String company = "?companyId=" + companyId();

        assertThat(ok(send(get(PROJECTS + "/orders/" + foreign + company), ADMIN, null)).get("id").asLong()).isEqualTo(project);
        for (long order : List.of(foreign, createPendingOrder(SELLER))) {
            assertThat(send(get(PROJECTS + "/orders/" + order + company), SELLER, null).getResponse().getStatus()).isEqualTo(204);
        }
        assertThat(ok(send(get(PROJECTS + "/" + project + "/statement" + company), SELLER, null)).get("lines")).isEmpty();
        assertThat(message(send(put(PROJECTS), ADMIN, projectOf(createClient(), project))))
                .isEqualTo("A obra já tem encomendas: não pode mudar de cliente.");
    }

    /** Today's figures and yesterday's, against what the database holds for the same owner. */
    // ─── VS-06: company roles and documents.viewAll ───────────────────────────

    @Test
    @DisplayName("VS-06: um perfil da empresa criado a partir do Vendedor só vê os seus; com documents.viewAll vê todos")
    void aCompanyRoleSeesEverythingOnlyWithViewAll() throws Exception {
        long own = sellAtThePos(SELLER);
        long foreign = sellAtThePos(OTHER_SELLER);
        Set<String> permissions = keysOf(BuiltInRole.SELLER);
        assignCompanyRole(SELLER, "Vendedor de loja", BuiltInRole.SELLER, permissions);

        assertThat(ids(ok(send(get(POS_SALES + "?companyId=" + companyId()), SELLER, null))))
                .contains(own).doesNotContain(foreign);
        assertSameAsMissing(id -> get(INVOICES + "/" + id), foreign);

        permissions.add("documents.viewAll");
        assignCompanyRole(SELLER, "Vendedor supervisor", BuiltInRole.SELLER, permissions);

        assertThat(ids(ok(send(get(POS_SALES + "?companyId=" + companyId()), SELLER, null)))).contains(own, foreign);
        ok(send(get(INVOICES + "/" + foreign), SELLER, null));
    }

    @Test
    @DisplayName("VS-06: sem documents.viewAll, um perfil com mais acções também não anula, recebe nem emite notas na fatura de outro")
    void aCompanyRoleWithoutViewAllDoesNotActOnAColleaguesInvoice() throws Exception {
        long foreign = sellAtThePos(OTHER_SELLER);
        jdbc.update("update invoices set status = 'APPROVED', amount_paid = 0 where id = ?", foreign);
        Set<String> permissions = keysOf(BuiltInRole.MANAGER);
        permissions.remove("documents.viewAll");
        assignCompanyRole(SELLER, "Gestor sem visão completa", BuiltInRole.MANAGER, permissions);
        long account = jdbc.queryForObject("select min(id) from treasury_accounts where company_id = ?", Long.class, companyId());

        List<RequestById> actions = List.of(
                id -> post(INVOICES + "/" + id + "/cancel").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Teste\"}"),
                id -> post(INVOICES + "/" + id + "/installments").contentType(MediaType.APPLICATION_JSON).content("""
                        {"invoiceId":%d,"numberOfInstallments":2,"intervalDays":30}""".formatted(id)),
                id -> post(INVOICES + "/" + id + "/installments/pay?amount=1&financeAccountId=" + account),
                id -> post("/api/comercial/receipts").contentType(MediaType.APPLICATION_JSON).content("""
                        {"invoiceId":%d,"treasuryAccountId":%d,"paymentMethod":"CASH","amountPaid":1}""".formatted(id, account)),
                id -> post("/api/credit-notes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"invoiceId":%d,"reason":"RETURN","lines":[{"invoiceLineId":1,"quantity":1}]}""".formatted(id)),
                id -> post("/api/debit-notes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"invoiceId":%d,"reason":"OTHER","lines":[{"description":"Portes","amount":1}]}""".formatted(id)));
        for (RequestById action : actions) {
            assertAnswersLikeMissing(action, foreign);
        }
        assertThat(jdbc.queryForObject("select status from invoices where id = ?", String.class, foreign)).isEqualTo("APPROVED");
        assertThat(amountPaid(foreign)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from credit_notes where invoice_id = ?", Long.class, foreign)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from debit_notes where invoice_id = ?", Long.class, foreign)).isZero();
    }

    @Test
    @DisplayName("VS-06: o Vendedor não liga a encomenda de outro a uma obra")
    void aColleaguesOrderIsNotAttachedToAProject() throws Exception {
        long client = createClient();
        long project = ok(send(put(PROJECTS), ADMIN, projectOf(client, null))).get("id").asLong();
        long foreign = ok(send(post(ORDERS), OTHER_SELLER, """
                {"clientId":%d,"companyId":%d,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":1,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(client, companyId(), warehouseId(), createProduct()))).get("id").asLong();

        assertAnswersLikeMissing(id -> put(PROJECTS + "/" + project + "/orders/" + id + "?companyId=" + companyId())
                .contentType(MediaType.APPLICATION_JSON).content("{}"), foreign);
        assertThat(jdbc.queryForObject("select count(*) from customer_project_orders where order_id = ?", Long.class, foreign))
                .isZero();
    }

    @Test
    @DisplayName("VS-UI-01/02: o servidor diz ao ecrã se o utilizador só vê os documentos que criou")
    void theServerTellsTheScreensWhetherOnlyOwnDocumentsAreShown() throws Exception {
        String scope = "/api/comercial/document-scope";
        assertThat(ok(send(get(scope), SELLER, null)).get("ownOnly").asBoolean()).isTrue();
        assertThat(ok(send(get(scope), ADMIN, null)).get("ownOnly").asBoolean()).isFalse();

        Set<String> permissions = keysOf(BuiltInRole.SELLER);
        permissions.add("documents.viewAll");
        assignCompanyRole(SELLER, "Vendedor supervisor", BuiltInRole.SELLER, permissions);
        assertThat(ok(send(get(scope), SELLER, null)).get("ownOnly").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("VS-04: o recibo (RC) da fatura de outro Vendedor não se imprime; o da sua imprime-se")
    void theReceiptOfAColleaguesInvoiceIsNotPrinted() throws Exception {
        long own = receiptOf(sellAtThePos(SELLER));
        long foreign = receiptOf(sellAtThePos(OTHER_SELLER));

        assertSameAsMissing(id -> get(PRINT + "receipt/document/" + id), foreign, "Recibo não encontrado.");
        assertPdf("receipt/document/" + foreign, ADMIN);
        assertPdf("receipt/document/" + own, SELLER);
    }

    /** A receipt the administrator issues for the invoice, which is still the invoice creator's document. */
    private long receiptOf(long invoiceId) throws Exception {
        jdbc.update("update invoices set status = 'APPROVED', amount_paid = 0 where id = ?", invoiceId);
        Long account = jdbc.queryForObject("select min(id) from treasury_accounts where company_id = ?", Long.class, companyId());
        return ok(send(post("/api/comercial/receipts"), ADMIN, """
                {"invoiceId":%d,"treasuryAccountId":%d,"paymentMethod":"CASH","amountPaid":1}""".formatted(invoiceId, account)))
                .get("id").asLong();
    }

    /** The message the seller gets is the one of an id that was never used, whatever the endpoint says for it. */
    private void assertAnswersLikeMissing(RequestById request, long foreignId) throws Exception {
        MvcResult missing = send(request.of(MISSING_ID), SELLER, null);
        assertSameAsMissing(request, foreignId, message(missing));
    }

    private void assignCompanyRole(String username, String name, BuiltInRole base, Set<String> permissions) {
        Long role = CurrentUserContext.runAsSystem(companyId(), () -> companyRoles.create(
                new CreateCompanyRoleRequest(name, base.name(), permissions)).id());
        jdbc.update("update app_user_companies set role = ?, company_role_id = ? where company_id = ? and user_id = "
                + "(select id from app_users where username = ?)", base.name(), role, companyId(), username);
    }

    private static Set<String> keysOf(BuiltInRole role) {
        return role.permissions().stream().map(Permission::key).collect(Collectors.toSet());
    }

    private void assertSummary(JsonNode summary, String owner) {
        String sales = " from invoices where company_id = ? and sales_channel = 'POS' and cast(created_at as date) = ?" + owner;
        LocalDate today = LocalDate.now();
        assertThat(summary.get("count").asLong()).isPositive()
                .isEqualTo(jdbc.queryForObject("select count(*)" + sales, Long.class, companyId(), today));
        assertThat(summary.get("totalAmount").decimalValue()).isEqualByComparingTo(
                jdbc.queryForObject("select sum(total_amount)" + sales, BigDecimal.class, companyId(), today));
        assertThat(summary.get("previousCount").asLong()).isPositive()
                .isEqualTo(jdbc.queryForObject("select count(*)" + sales, Long.class, companyId(), today.minusDays(1)));
        assertThat(summary.get("previousTotalAmount").decimalValue()).isEqualByComparingTo(
                jdbc.queryForObject("select sum(total_amount)" + sales, BigDecimal.class, companyId(), today.minusDays(1)));
    }

    private void assertOwnSales(long till, String username, long count, String total) throws Exception {
        JsonNode sales = ok(send(get(TILLS + "/" + till + "/own-sales"), username, null));
        assertThat(sales.get("saleCount").asLong()).as(username).isEqualTo(count);
        assertThat(sales.get("totalSales").decimalValue()).as(username).isEqualByComparingTo(total);
    }

    private static void assertAmounts(JsonNode statement, String ordered, String invoiced) {
        assertThat(statement.get("orderedTotal").decimalValue()).isEqualByComparingTo(ordered);
        assertThat(statement.get("invoicedTotal").decimalValue()).isEqualByComparingTo(invoiced);
        assertThat(statement.get("outstanding").decimalValue()).isEqualByComparingTo(invoiced);
    }

    /** A new empty till; the one another test left open is closed in the database, without a count. */
    private long openTill(String username) throws Exception {
        closeTillOf(username);
        return ok(send(post(TILLS + "/open"), username, """
                {"operator":"%s","openingBalance":0,"companyId":%d}""".formatted(username, companyId()))).get("id").asLong();
    }

    private void closeTillOf(String username) {
        jdbc.update("update till_sessions set status = 'CLOSED', close_date = now() where company_id = ? and status = 'OPEN' "
                + "and coalesce(current_operator, operator) = ?", companyId(), username);
    }

    private static MockHttpServletRequestBuilder handover(long till, String outgoing, String incoming, int counted) {
        return post(TILLS + "/" + till + "/shift-handover").contentType(MediaType.APPLICATION_JSON).content("""
                {"sessionId":%d,"outgoingOperator":"%s","incomingOperator":"%s","countedCash":%d}"""
                .formatted(till, outgoing, incoming, counted));
    }

    private String projectOf(long client, Long id) {
        return """
                {"id":%s,"companyId":%d,"clientId":%d,"name":"Obra de teste","active":true}""".formatted(id, companyId(), client);
    }

    private long createClient() throws Exception {
        String taxId = String.valueOf(ThreadLocalRandom.current().nextInt(100_000_000, 999_999_999));
        return ok(send(post("/api/comercial/clients"), ADMIN, """
                {"name":"Construtora %s","taxId":"%s","email":"obra%s@exemplo.co.mz","address":"Matola","paymentTermsDays":30}"""
                .formatted(taxId, taxId, taxId))).get("id").asLong();
    }

    /** An order of 116 MT with stock to bill it, linked to the project. */
    private long createOrderFor(long client, String username, long project) throws Exception {
        long product = createProduct();
        ok(send(post("/api/inventory/movements"), ADMIN, """
                {"productId":%d,"warehouseId":%d,"quantity":5,"movementType":"ENTRY"}""".formatted(product, warehouseId())));
        long order = ok(send(post(ORDERS), username, """
                {"clientId":%d,"companyId":%d,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":1,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(client, companyId(), warehouseId(), product))).get("id").asLong();
        jdbc.update("update customer_orders set status = 'PENDING' where id = ?", order);
        ok(send(put(PROJECTS + "/" + project + "/orders/" + order + "?companyId=" + companyId()), ADMIN, "{}"));
        return order;
    }

    /** The administrator prints the colleague's document in between: having been printed must not change the answer. */
    private void assertPrintsOnlyOwn(String document, long own, long foreign) throws Exception {
        RequestById print = id -> get(PRINT + document.formatted(id));
        assertSameAsMissing(print, foreign);
        assertPdf(document.formatted(foreign), ADMIN);
        assertSameAsMissing(print, foreign);
        assertPdf(document.formatted(own), SELLER);
    }

    private void assertPdf(String document, String username) throws Exception {
        MvcResult result = send(get(PRINT + document), username, null);
        assertThat(result.getResponse().getStatus()).as(document).isEqualTo(200);
        assertThat(result.getResponse().getContentType()).as(document).isEqualTo(MediaType.APPLICATION_PDF_VALUE);
    }

    private int printCount(String type, long id, String username) throws Exception {
        return ok(send(get(PRINT + "status/" + type + "/" + id), username, null)).get("printCount").asInt();
    }

    private List<Integer> printCounts(String list, String username) throws Exception {
        return StreamSupport.stream(ok(send(get(list), username, null)).spliterator(), false)
                .map(status -> status.get("printCount").asInt()).toList();
    }

    private void assertPageCounts(String list, long expected) throws Exception {
        JsonNode page = ok(send(get(list + "/page?size=1&companyId=" + companyId()), SELLER, null));
        assertThat(page.get("totalElements").asLong()).as(list).isEqualTo(expected);
        assertThat(ids(page)).hasSize(1);
    }

    private MockHttpServletRequestBuilder latePayment(long invoiceId) {
        Long account = jdbc.queryForObject("select min(id) from treasury_accounts where company_id = ?", Long.class, companyId());
        return post("/api/pos/invoices/" + invoiceId + "/late-payment").contentType(MediaType.APPLICATION_JSON).content("""
                {"method":"CARD","amount":1,"reference":"AUT-1","treasuryAccountId":%d}""".formatted(account));
    }

    private BigDecimal amountPaid(long invoiceId) {
        return jdbc.queryForObject("select amount_paid from invoices where id = ?", BigDecimal.class, invoiceId);
    }

    /** A cash sale by this operator, who opens the till first when it is still closed. */
    private long sellAtThePos(String username) throws Exception {
        String active = "/api/pos/sessions/active?operator=" + username + "&companyId=" + companyId();
        if (send(get(active), username, null).getResponse().getStatus() != 200) {
            ok(send(post("/api/pos/sessions/open"), username, """
                    {"operator":"%s","openingBalance":0,"companyId":%d}""".formatted(username, companyId())));
        }
        long product = createProduct();
        ok(send(post("/api/inventory/movements"), ADMIN, """
                {"productId":%d,"warehouseId":%d,"quantity":5,"movementType":"ENTRY"}""".formatted(product, warehouseId())));
        return ok(send(post("/api/pos/checkout"), username, """
                {"operator":"%s","companyId":%d,"walkInName":"Cliente de teste","warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":1,"discountPercentage":0}],
                 "payments":[{"method":"CASH","amount":116,"tenderedAmount":200}]}"""
                .formatted(username, companyId(), warehouseId(), product))).get("id").asLong();
    }

    private void assertSeesOnlyOwn(String list, long own, long foreign) throws Exception {
        assertThat(ids(ok(send(get(list), SELLER, null)))).as("seller: " + list).contains(own).doesNotContain(foreign);
        assertThat(ids(ok(send(get(list), ADMIN, null)))).as("administrator: " + list).contains(own);
        if (foreign != MISSING_ID) {
            assertThat(ids(ok(send(get(list), ADMIN, null)))).as("administrator: " + list).contains(foreign);
        }
    }

    /** Same status and message as an id that was never used, so the answer does not reveal that the document exists. */
    private void assertSameAsMissing(RequestById request, long foreignId) throws Exception {
        assertSameAsMissing(request, foreignId, NOT_FOUND);
    }

    private void assertSameAsMissing(RequestById request, long foreignId, String answer) throws Exception {
        MvcResult foreign = send(request.of(foreignId), SELLER, null);
        MvcResult missing = send(request.of(MISSING_ID), SELLER, null);
        assertThat(message(foreign)).isEqualTo(answer).isEqualTo(message(missing));
        assertThat(foreign.getResponse().getStatus()).isEqualTo(missing.getResponse().getStatus()).isBetween(400, 499);
    }

    private long createQuotation(String username) throws Exception {
        return ok(send(post(QUOTATIONS), username, """
                {"walkInName":"Cliente de teste","companyId":%d,"warehouseId":%d,"validityDays":30,
                 "lines":[{"productId":%d,"quantity":1,"discountPercentage":0}]}"""
                .formatted(companyId(), warehouseId(), createProduct()))).get("id").asLong();
    }

    /** Approved in the database: who approves is the subject of another test. */
    private long createPendingOrder(String username) throws Exception {
        long id = ok(send(post(ORDERS), username, """
                {"walkInName":"Cliente de teste","companyId":%d,"warehouseId":%d,
                 "lines":[{"productId":%d,"quantity":1,"taxRate":0.16,"discountPercentage":0}]}"""
                .formatted(companyId(), warehouseId(), createProduct()))).get("id").asLong();
        jdbc.update("update customer_orders set status = 'PENDING' where id = ?", id);
        return id;
    }

    private long createProduct() throws Exception {
        return ok(send(post("/api/comercial/products"), ADMIN, """
                {"sku":"VS-%d","name":"Artigo (teste)","unitPrice":100,"purchasePrice":80,"minStock":0,
                 "unitsPerBox":1,"saleType":"UNIT","stockTracked":true}""".formatted(System.nanoTime()))).get("id").asLong();
    }

    /** Ids of a plain list or of the items of a page. */
    private static List<Long> ids(JsonNode body) {
        return ids(body, "id");
    }

    private static List<Long> ids(JsonNode body, String idField) {
        JsonNode items = body.isArray() ? body : body.get("items");
        return StreamSupport.stream(items.spliterator(), false).map(item -> item.get(idField).asLong()).toList();
    }

    private void setRole(String username, String role) {
        jdbc.update("update app_user_companies set role = ?, company_role_id = null where company_id = ? and user_id = "
                + "(select id from app_users where username = ?)", role, companyId(), username);
    }

    private long companyId() {
        return jdbc.queryForObject("select id from companies where name = ?", Long.class, COMPANY);
    }

    private long warehouseId() {
        return jdbc.queryForObject("select min(id) from warehouses where company_id = ?", Long.class, companyId());
    }

    private MvcResult send(MockHttpServletRequestBuilder request, String username, String body) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request.header("Authorization", "Bearer " + login(username))
                .header("X-Company-Id", String.valueOf(companyId()))).andReturn();
    }

    private JsonNode ok(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(result.getResponse().getStatus()).as(body).isEqualTo(200);
        return objectMapper.readTree(body);
    }

    private String message(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("message").asText();
    }

    private String login(String username) throws Exception {
        PortalTwoFactorFixture.disable(jdbc, username);
        return objectMapper.readTree(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"password\"}".formatted(username)))
                .andReturn().getResponse().getContentAsString()).get("token").asText();
    }

    private interface RequestById {
        MockHttpServletRequestBuilder of(long id);
    }
}
