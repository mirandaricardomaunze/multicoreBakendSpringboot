package mz.multicore.erp.inventory;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.inventory.dto.CreateInventorySessionRequest;
import mz.multicore.erp.modules.inventory.dto.InventoryClosePreviewDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.UpdateInventoryItemCountRequest;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalItemRepository;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import mz.multicore.erp.modules.printing.InventoryPhysicalCountingDocumentRenderer;
import mz.multicore.erp.modules.inventory.service.InventoryCountingQueryService;
import mz.multicore.erp.modules.inventory.service.InventoryPhysicalCountingService;
import mz.multicore.erp.modules.inventory.service.InventoryService;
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
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * GOAL-021 · SPEC-ICF §5: o fecho do inventário só acerta o que foi contado.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InventoryCountingCloseRulesTest {

    @Autowired private InventoryPhysicalCountingService countingService;
    @Autowired private InventoryCountingQueryService queryService;
    @Autowired private InventoryService inventoryService;
    @Autowired private ProductRepository productRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private InventoryPhysicalItemRepository itemRepository;
    @Autowired private InventoryPhysicalSessionRepository sessionRepository;
    @Autowired private WarehouseRepository warehouseRepository;
    @Autowired private InventoryPhysicalCountingDocumentRenderer documentRenderer;

    private static final Path ROOT = Files.isDirectory(Path.of("backend"))
            ? Path.of("").toAbsolutePath().normalize()
            : Path.of("..").toAbsolutePath().normalize();

    private Company company;
    private Long companyId;
    private Warehouse warehouse;
    private Product rice;
    private Product sugar;
    private Product oil;

    @BeforeEach
    void setUp() {
        company = new Company();
        company.setName("Empresa Fecho Seguro");
        company.setTaxId("999333444");
        company = companyRepository.save(company);
        companyId = company.getId();
        CurrentUserContext.setCurrentCompanyId(companyId);
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");

        warehouse = inventoryService.createWarehouse("Armazém F", "WH-F", BigDecimal.valueOf(1000), "Maputo", company);
        rice = product(company, warehouse, "Arroz 5kg", "ARR-F", "560700000001", 10);
        sugar = product(company, warehouse, "Açúcar 1kg", "ACU-F", "560700000002", 6);
        oil = product(company, warehouse, "Óleo 1L", "OLE-F", "560700000003", 4);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void icf13_onlyCountedLinesAreAdjustedAndUncountedNeverTouchStock() {
        InventorySessionDTO session = openSession();
        Map<Long, InventoryItemDTO> items = byProduct(session);

        countingService.recordCount(session.id(),
                new UpdateInventoryItemCountRequest(items.get(rice.getId()).id(), BigDecimal.valueOf(8), null, false, null), companyId);

        countingService.closeAndAdjustStock(session.id(), companyId);

        assertStock(rice, 8);
        assertStock(sugar, 6);
        assertStock(oil, 4);
    }

    @Test
    void icf13_zeroIsAValidCountAndZeroesTheStock() {
        InventorySessionDTO session = openSession();
        Long sugarItem = byProduct(session).get(sugar.getId()).id();

        InventorySessionDTO afterCount = countingService.recordCount(session.id(),
                new UpdateInventoryItemCountRequest(sugarItem, BigDecimal.ZERO, null, false, null), companyId);
        assertTrue(byProduct(afterCount).get(sugar.getId()).counted(), "0 é uma contagem válida (\"não há nenhum\").");

        countingService.closeAndAdjustStock(session.id(), companyId);

        assertStock(sugar, 0);
        assertStock(rice, 10);
        assertStock(oil, 4);
    }

    @Test
    void icf13_countedMarkRecordsWhoAndWhenAndDrivesTheCountedKpi() {
        InventorySessionDTO session = openSession();
        assertEquals(0, session.itemsCounted(), "Ninguém contou ainda.");
        session.items().forEach(i -> assertFalse(i.counted(), "Linha nova fica por contar."));

        Long oilItem = byProduct(session).get(oil.getId()).id();
        InventorySessionDTO afterCount = countingService.recordCount(session.id(),
                new UpdateInventoryItemCountRequest(oilItem, BigDecimal.ZERO, null, false, null), companyId);

        assertEquals(1, afterCount.itemsCounted(), "\"Contados\" conta as linhas com a marca, mesmo com 0.");
        InventoryPhysicalItem stored = itemRepository.findById(oilItem).orElseThrow();
        assertTrue(stored.isCounted());
        assertNotNull(stored.getCountedAt());
        assertEquals("gestor", stored.getCountedBy());
    }

    @Test
    void icf13_migrationMarksExistingCountedLines() throws Exception {
        String sql = migration("inventory_counted_mark");
        assertTrue(sql.contains("add column if not exists counted "), sql);
        assertTrue(sql.contains("counted_at") && sql.contains("counted_by"), sql);
        assertTrue(sql.contains("counted_quantity > 0") && sql.contains("notes is not null"),
                "Linhas existentes com contado > 0 ou notas ficam marcadas: " + sql);
    }

    @Test
    void icf14_sessionRequiresAnActiveWarehouseOfTheCompany() {
        assertRefused("Escolha o armazém", () -> countingService.createSession(
                new CreateInventorySessionRequest("Sem armazém", false, null), companyId));

        Company other = new Company();
        other.setName("Outra Empresa");
        other.setTaxId("999333555");
        other = companyRepository.save(other);
        Warehouse foreign = inventoryService.createWarehouse("Armazém Alheio", "WH-X", BigDecimal.valueOf(100), "Beira", other);
        assertRefused("Armazém não encontrado", () -> createSession(foreign));

        Warehouse closed = inventoryService.createWarehouse("Armazém Fechado", "WH-C", BigDecimal.valueOf(100), "Maputo", company);
        closed.setActive(false);
        warehouseRepository.save(closed);
        assertRefused("inactivo", () -> createSession(closed));

        InventorySessionDTO session = createSession(warehouse);
        assertEquals(warehouse.getId(), session.warehouseId());
        assertEquals("Armazém F", session.warehouseName());
    }

    @Test
    void icf14_onlyOneOpenSessionPerWarehouse() {
        InventorySessionDTO draft = createSession(warehouse);
        assertRefused("Já existe um inventário aberto no armazém Armazém F", () -> createSession(warehouse));

        countingService.startCounting(draft.id(), companyId);
        assertRefused("Já existe um inventário aberto", () -> createSession(warehouse));

        Warehouse second = inventoryService.createWarehouse("Armazém G", "WH-G", BigDecimal.valueOf(100), "Matola", company);
        assertNotNull(createSession(second).id(), "Outro armazém pode ter o seu inventário ao mesmo tempo.");

        countingService.cancelSession(draft.id(), companyId);
        assertNotNull(createSession(warehouse).id(), "Depois de cancelada, o armazém pode abrir outro inventário.");
    }

    @Test
    void icf14_expectedAndAdjustmentsStayInTheSessionWarehouse() {
        Warehouse second = inventoryService.createWarehouse("Armazém G", "WH-G", BigDecimal.valueOf(100), "Matola", company);
        inventoryService.registerMovement(rice, second, BigDecimal.valueOf(5), "ENTRY", null, null, "Stock inicial G");

        InventorySessionDTO session = countingService.startCounting(createSession(warehouse).id(), companyId);
        InventoryItemDTO riceLine = byProduct(session).get(rice.getId());
        assertEquals(0, BigDecimal.TEN.compareTo(riceLine.expectedQuantity()), "Esperado = stock só do armazém F.");

        countingService.recordCount(session.id(),
                new UpdateInventoryItemCountRequest(riceLine.id(), BigDecimal.valueOf(8), null, false, null), companyId);
        countingService.closeAndAdjustStock(session.id(), companyId);

        assertEquals(0, BigDecimal.valueOf(8).compareTo(queryService.warehouseStock(rice.getId(), warehouse.getId())));
        assertEquals(0, BigDecimal.valueOf(5).compareTo(queryService.warehouseStock(rice.getId(), second.getId())),
                "O acerto não pode mexer noutro armazém.");
    }

    @Test
    void icf14_legacySessionWithoutWarehouseDoesNotCloseWithAdjustment() {
        InventorySessionDTO session = openSession();
        countingService.recordCount(session.id(), new UpdateInventoryItemCountRequest(
                byProduct(session).get(rice.getId()).id(), BigDecimal.valueOf(3), null, false, null), companyId);
        var legacy = sessionRepository.findById(session.id()).orElseThrow();
        legacy.setWarehouse(null);
        sessionRepository.saveAndFlush(legacy);

        assertRefused("Esta sessão foi aberta sem armazém. Cancele-a e abra outra escolhendo o armazém.",
                () -> countingService.closeAndAdjustStock(session.id(), companyId));
        assertStock(rice, 10);
        assertNotNull(countingService.cancelSession(session.id(), companyId), "A sessão antiga pode ser cancelada.");
    }

    @Test
    void icf14_dossierShowsTheWarehouse() throws Exception {
        InventorySessionDTO session = countingService.getSessionById(openSession().id(), companyId);
        PdfReader reader = new PdfReader(documentRenderer.render(company, session));
        try {
            String text = new PdfTextExtractor(reader).getTextFromPage(1).replaceAll("\\s+", " ");
            assertTrue(text.contains("Armazém: Armazém F"), text);
        } finally {
            reader.close();
        }
    }

    @Test
    void icf14_migrationAddsTheSessionWarehouse() throws Exception {
        String sql = migration("inventory_session_warehouse");
        assertTrue(sql.contains("alter table inventory_physical_sessions add column if not exists warehouse_id bigint"), sql);
        assertTrue(sql.contains("references warehouses"), sql);
    }

    @Test
    void icf15_settingTheCountFixesExpectedAtThatMoment() {
        InventorySessionDTO session = openSession();
        Long riceItem = byProduct(session).get(rice.getId()).id();
        sell(rice, 2);

        InventoryItemDTO line = byProduct(countingService.recordCount(session.id(),
                new UpdateInventoryItemCountRequest(riceItem, BigDecimal.valueOf(8), null, false, null), companyId))
                .get(rice.getId());

        assertEquals(0, BigDecimal.valueOf(8).compareTo(line.expectedQuantity()),
                "Esperado = stock do armazém no momento da contagem (vendeu-se 2 depois de abrir).");
        assertEquals(0, BigDecimal.ZERO.compareTo(line.difference()), "Sem diferença falsa por causa da venda.");

        countingService.closeAndAdjustStock(session.id(), companyId);
        assertStock(rice, 8);
    }

    @Test
    void icf15_saleAfterTheCountDoesNotSpoilTheResult() {
        InventorySessionDTO session = openSession();
        countingService.recordCount(session.id(), new UpdateInventoryItemCountRequest(
                byProduct(session).get(rice.getId()).id(), BigDecimal.valueOf(9), null, false, null), companyId);
        sell(rice, 3);

        countingService.closeAndAdjustStock(session.id(), companyId);

        assertStock(rice, 6);
    }

    @Test
    void icf15_incrementFixesExpectedOnTheFirstScanOnly() {
        InventorySessionDTO session = openSession();
        inventoryService.registerMovement(rice, warehouse, BigDecimal.valueOf(2), "ENTRY", null, null, "Entrada");

        InventoryItemDTO first = byProduct(countingService.recordCount(session.id(),
                new UpdateInventoryItemCountRequest(null, null, rice.getBarcode(), true, null), companyId))
                .get(rice.getId());
        assertEquals(0, BigDecimal.valueOf(12).compareTo(first.expectedQuantity()), "Fixado na primeira leitura.");

        inventoryService.registerMovement(rice, warehouse, BigDecimal.valueOf(3), "ENTRY", null, null, "Entrada");
        InventoryItemDTO second = byProduct(countingService.recordCount(session.id(),
                new UpdateInventoryItemCountRequest(null, null, rice.getBarcode(), true, null), companyId))
                .get(rice.getId());
        assertEquals(0, BigDecimal.valueOf(12).compareTo(second.expectedQuantity()), "Leituras seguintes não mexem no esperado.");
        assertEquals(0, BigDecimal.valueOf(2).compareTo(second.countedQuantity()));

        countingService.closeAndAdjustStock(session.id(), companyId);
        assertStock(rice, 5);
    }

    @Test
    void icf15_uncountedLineShowsTheCurrentWarehouseStockToTheManager() {
        InventorySessionDTO session = openSession();
        sell(sugar, 1);

        InventoryItemDTO sugarLine = byProduct(countingService.getSessionById(session.id(), companyId)).get(sugar.getId());

        assertFalse(sugarLine.counted());
        assertEquals(0, BigDecimal.valueOf(5).compareTo(sugarLine.expectedQuantity()),
                "Antes de contada, o esperado é o stock actual do armazém.");
    }

    private void sell(Product product, int quantity) {
        inventoryService.registerMovement(product, warehouse, BigDecimal.valueOf(quantity).negate(), "SALE", null, null, "Venda");
    }

    @Test
    void icf17_previewShowsExactlyWhatTheCloseWillDo() {
        InventorySessionDTO session = openSession();
        Map<Long, InventoryItemDTO> items = byProduct(session);
        countingService.recordCount(session.id(),
                new UpdateInventoryItemCountRequest(items.get(rice.getId()).id(), BigDecimal.valueOf(12), null, false, null), companyId);
        countingService.recordCount(session.id(),
                new UpdateInventoryItemCountRequest(items.get(sugar.getId()).id(), BigDecimal.valueOf(5), null, false, null), companyId);

        InventoryClosePreviewDTO preview = countingService.closePreview(session.id(), companyId);

        assertEquals(warehouse.getId(), preview.warehouseId());
        assertEquals(2, preview.countedLines());
        assertEquals(2, preview.adjustLines());
        assertEquals(1, preview.uncountedLines(), "O óleo não foi contado e não muda.");
        assertEquals(0, BigDecimal.valueOf(200).compareTo(preview.surplusValue()), "Arroz +2 × 100.");
        assertEquals(0, BigDecimal.valueOf(100).compareTo(preview.deficitValue()), "Açúcar −1 × 100.");
        assertEquals(0, BigDecimal.valueOf(100).compareTo(preview.netValue()));
        assertEquals(2, preview.lines().size());

        assertStock(rice, 10);
        assertStock(sugar, 6);

        InventorySessionDTO closed = countingService.closeAndAdjustStock(session.id(), companyId);

        assertStock(rice, 12);
        assertStock(sugar, 5);
        assertStock(oil, 4);
        assertEquals(0, preview.surplusValue().compareTo(closed.totalSurplusValue()));
        assertEquals(0, preview.deficitValue().compareTo(closed.totalDeficitValue()));
        assertEquals(0, preview.netValue().compareTo(closed.netFinancialImpact()));
    }

    @Test
    void icf17_countedLineWithoutDifferenceIsCountedButNotAdjusted() {
        InventorySessionDTO session = openSession();
        countingService.recordCount(session.id(), new UpdateInventoryItemCountRequest(
                byProduct(session).get(oil.getId()).id(), BigDecimal.valueOf(4), null, false, null), companyId);

        InventoryClosePreviewDTO preview = countingService.closePreview(session.id(), companyId);

        assertEquals(1, preview.countedLines());
        assertEquals(0, preview.adjustLines());
        assertTrue(preview.lines().isEmpty());
    }

    @Test
    void icf17_closeWithoutCountedLinesIsRefused() {
        InventorySessionDTO session = openSession();

        BusinessRuleException refused = assertThrows(BusinessRuleException.class,
                () -> countingService.closeAndAdjustStock(session.id(), companyId));

        assertEquals("Não há artigos contados para acertar.", refused.getMessage());
        assertEquals(0, countingService.closePreview(session.id(), companyId).countedLines());
        assertStock(rice, 10);
    }

    private InventorySessionDTO openSession() {
        return countingService.startCounting(createSession(warehouse).id(), companyId);
    }

    private InventorySessionDTO createSession(Warehouse target) {
        return countingService.createSession(
                new CreateInventorySessionRequest("Inventário fecho seguro", false, null, target.getId()), companyId);
    }

    private static void assertRefused(String message, Runnable action) {
        BusinessRuleException error = assertThrows(BusinessRuleException.class, action::run);
        assertTrue(error.getMessage().contains(message), error.getMessage());
    }

    private static String migration(String nameFragment) throws Exception {
        try (var files = Files.list(ROOT.resolve("backend/src/main/resources/db/migration"))) {
            Path file = files.filter(p -> p.getFileName().toString().contains(nameFragment))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Falta a migração " + nameFragment));
            return Files.readString(file).toLowerCase();
        }
    }

    private static Map<Long, InventoryItemDTO> byProduct(InventorySessionDTO session) {
        return session.items().stream().collect(Collectors.toMap(InventoryItemDTO::productId, Function.identity()));
    }

    private void assertStock(Product product, int expected) {
        assertEquals(0, BigDecimal.valueOf(expected).compareTo(queryService.calculateTotalStock(product.getId())),
                product.getName() + " devia ficar com " + expected);
    }

    private Product product(Company company, Warehouse warehouse, String name, String sku, String barcode, int stock) {
        Product product = new Product();
        product.setName(name);
        product.setSku(sku);
        product.setBarcode(barcode);
        product.setPurchasePrice(BigDecimal.valueOf(100));
        product.setUnitPrice(BigDecimal.valueOf(150));
        product.setStockTracked(true);
        product.getCompanies().add(company);
        product = productRepository.save(product);
        inventoryService.registerMovement(product, warehouse, BigDecimal.valueOf(stock), "ENTRY", null, null, "Stock inicial");
        return product;
    }
}
