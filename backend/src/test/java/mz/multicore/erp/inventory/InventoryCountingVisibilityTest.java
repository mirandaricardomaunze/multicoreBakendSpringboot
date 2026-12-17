package mz.multicore.erp.inventory;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.inventory.dto.CreateInventorySessionRequest;
import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.UpdateInventoryItemCountRequest;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import mz.multicore.erp.modules.inventory.service.InventoryPhysicalCountingService;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.printing.InventoryPhysicalCountingDocumentRenderer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * GOAL-020 · SPEC-ICF §4.2: whoever is not ADMIN/MANAGER receives expected, difference and impact empty
 * while the session is not closed; the rule lives on the server and the PDF dossier follows it.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InventoryCountingVisibilityTest {

    @Autowired private InventoryPhysicalCountingService countingService;
    @Autowired private InventoryPhysicalCountingDocumentRenderer documentRenderer;
    @Autowired private InventoryService inventoryService;
    @Autowired private ProductRepository productRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private InventoryPhysicalSessionRepository sessionRepository;

    private static final Path ROOT = Files.isDirectory(Path.of("backend"))
            ? Path.of("").toAbsolutePath().normalize()
            : Path.of("..").toAbsolutePath().normalize();

    private Company company;
    private Long companyId;
    private Warehouse warehouse;
    private Long sessionId;
    private Long itemId;

    @BeforeEach
    void setUp() {
        company = new Company();
        company.setName("Empresa Visibilidade Inventário");
        company.setTaxId("999111222");
        company = companyRepository.save(company);
        companyId = company.getId();
        CurrentUserContext.setCurrentCompanyId(companyId);
        actAs("ADMIN");

        warehouse = inventoryService.createWarehouse("Armazém V", "WH-V", BigDecimal.valueOf(1000), "Maputo", company);
        Product product = new Product();
        product.setName("Farinha 10kg");
        product.setSku("FAR-010");
        product.setBarcode("560555000111");
        product.setPurchasePrice(BigDecimal.valueOf(500));
        product.setUnitPrice(BigDecimal.valueOf(650));
        product.setStockTracked(true);
        product.getCompanies().add(company);
        product = productRepository.save(product);
        inventoryService.registerMovement(product, warehouse, BigDecimal.valueOf(10), "ENTRY", null, null, "Stock inicial");

        InventorySessionDTO session = countingService.createSession(
                new CreateInventorySessionRequest("Inventário visibilidade", false, null, warehouse.getId()), companyId);
        session = countingService.startCounting(session.id(), companyId);
        sessionId = session.id();
        itemId = session.items().get(0).id();
        countingService.recordCount(sessionId, new UpdateInventoryItemCountRequest(itemId, BigDecimal.valueOf(7), null, false, null), companyId);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void icf07_counterReceivesEmptySystemFiguresWhileSessionIsOpen() {
        actAs("SELLER");

        InventorySessionDTO session = countingService.getSessionById(sessionId, companyId);
        assertHidden(session);

        InventorySessionDTO afterCount = countingService.recordCount(sessionId,
                new UpdateInventoryItemCountRequest(itemId, BigDecimal.valueOf(8), null, false, null), companyId);
        assertHidden(afterCount);
        assertEquals(0, BigDecimal.valueOf(8).compareTo(afterCount.items().get(0).countedQuantity()),
                "Quem conta continua a ver o que contou.");

        countingService.listSessions(companyId).forEach(s -> {
            assertNull(s.totalSurplusValue());
            assertNull(s.totalDeficitValue());
            assertNull(s.netFinancialImpact());
        });
    }

    @Test
    void icf07_managerAndAdminAlwaysReceiveSystemFigures() {
        for (String role : new String[]{"MANAGER", "ADMIN"}) {
            actAs(role);
            InventorySessionDTO session = countingService.getSessionById(sessionId, companyId);
            InventoryItemDTO item = session.items().get(0);
            assertFalse(session.blindCounting(), role + " não deve receber a sessão como cega.");
            assertEquals(0, BigDecimal.TEN.compareTo(item.expectedQuantity()), role);
            assertEquals(0, BigDecimal.valueOf(-3).compareTo(item.difference()), role);
            assertEquals(0, BigDecimal.valueOf(-1500).compareTo(item.financialImpact()), role);
            assertEquals(0, BigDecimal.valueOf(1500).compareTo(session.totalDeficitValue()), role);
        }
    }

    @Test
    void icf07_everyoneReceivesTheResultOnceClosed() {
        countingService.closeAndAdjustStock(sessionId, companyId);
        actAs("SELLER");

        InventorySessionDTO session = countingService.getSessionById(sessionId, companyId);
        InventoryItemDTO item = session.items().get(0);
        assertFalse(session.blindCounting());
        assertEquals(0, BigDecimal.TEN.compareTo(item.expectedQuantity()));
        assertEquals(0, BigDecimal.valueOf(-3).compareTo(item.difference()));
        assertEquals(0, BigDecimal.valueOf(1500).compareTo(session.totalDeficitValue()));
    }

    @Test
    void icf07_dossierPdfFollowsTheSameRule() throws Exception {
        actAs("SELLER");
        String counterPdf = pdfText(countingService.getSessionById(sessionId, companyId));
        assertTrue(counterPdf.contains("***"), counterPdf);
        assertFalse(counterPdf.contains("1.500,00"), "O dossiê do contador não pode mostrar a falta em dinheiro: " + counterPdf);
        assertFalse(counterPdf.contains("null"), counterPdf);

        actAs("MANAGER");
        String managerPdf = pdfText(countingService.getSessionById(sessionId, companyId));
        assertTrue(managerPdf.contains("1.500,00"), managerPdf);
    }

    @Test
    void icf08_blindFlagFromOldClientsNoLongerDecides() {
        countingService.cancelSession(sessionId, companyId);
        InventorySessionDTO created = countingService.createSession(
                new CreateInventorySessionRequest("Pedido antigo com contagem cega", true, null, warehouse.getId()), companyId);

        assertFalse(sessionRepository.findById(created.id()).orElseThrow().isBlindCounting(),
                "A coluna blind_counting fica na base de dados mas já não é gravada a partir do pedido.");
        assertFalse(created.blindCounting(), "O gestor recebe a sessão aberta mesmo que o pedido peça contagem cega.");
        assertNotNull(created.items().get(0).expectedQuantity());

        countingService.startCounting(created.id(), companyId);
        actAs("SELLER");
        assertTrue(countingService.getSessionById(created.id(), companyId).blindCounting(),
                "Quem conta continua sem ver o sistema, decidido pelo perfil e não pela caixa.");
    }

    @Test
    void icf08_openingDialogHasNoBlindCountingCheckbox() throws Exception {
        String dialog = Files.readString(ROOT.resolve(
                "desktop/src/main/java/mz/multicore/erp/gui/inventory/PhysicalInventoryOperationsCoordinator.java"));
        assertFalse(dialog.contains("Contagem Cega"), "A caixa \"Activar Contagem Cega\" sai do diálogo de abertura.");
        assertFalse(dialog.contains("JCheckBox"), "O diálogo de abertura não tem caixas de escolha.");
    }

    private void assertHidden(InventorySessionDTO session) {
        assertTrue(session.blindCounting(), "A sessão deve chegar marcada como oculta a quem conta.");
        assertNull(session.totalSurplusValue());
        assertNull(session.totalDeficitValue());
        assertNull(session.netFinancialImpact());
        InventoryItemDTO item = session.items().get(0);
        assertNull(item.expectedQuantity());
        assertNull(item.difference());
        assertNull(item.financialImpact());
    }

    private String pdfText(InventorySessionDTO session) throws Exception {
        PdfReader reader = new PdfReader(documentRenderer.render(company, session));
        try {
            return new PdfTextExtractor(reader).getTextFromPage(1).replaceAll("\\s+", " ");
        } finally {
            reader.close();
        }
    }

    private static void actAs(String role) {
        CurrentUserContext.setCurrentUser(role.toLowerCase(), role);
    }
}
