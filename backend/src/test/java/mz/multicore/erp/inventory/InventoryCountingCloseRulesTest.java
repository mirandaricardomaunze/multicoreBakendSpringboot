package mz.multicore.erp.inventory;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.inventory.dto.CreateInventorySessionRequest;
import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.UpdateInventoryItemCountRequest;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalItemRepository;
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

    private static final Path ROOT = Files.isDirectory(Path.of("backend"))
            ? Path.of("").toAbsolutePath().normalize()
            : Path.of("..").toAbsolutePath().normalize();

    private Long companyId;
    private Product rice;
    private Product sugar;
    private Product oil;

    @BeforeEach
    void setUp() {
        Company company = new Company();
        company.setName("Empresa Fecho Seguro");
        company.setTaxId("999333444");
        company = companyRepository.save(company);
        companyId = company.getId();
        CurrentUserContext.setCurrentCompanyId(companyId);
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");

        Warehouse warehouse = inventoryService.createWarehouse("Armazém F", "WH-F", BigDecimal.valueOf(1000), "Maputo", company);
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
        Path migrations = ROOT.resolve("backend/src/main/resources/db/migration");
        String sql;
        try (var files = Files.list(migrations)) {
            sql = files.filter(p -> p.getFileName().toString().contains("inventory_counted_mark"))
                    .findFirst()
                    .map(p -> {
                        try {
                            return Files.readString(p).toLowerCase();
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .orElseThrow(() -> new AssertionError("Falta a migração da marca contado."));
        }
        assertTrue(sql.contains("add column if not exists counted "), sql);
        assertTrue(sql.contains("counted_at") && sql.contains("counted_by"), sql);
        assertTrue(sql.contains("counted_quantity > 0") && sql.contains("notes is not null"),
                "Linhas existentes com contado > 0 ou notas ficam marcadas: " + sql);
    }

    private InventorySessionDTO openSession() {
        InventorySessionDTO session = countingService.createSession(
                new CreateInventorySessionRequest("Inventário fecho seguro", false, null), companyId);
        return countingService.startCounting(session.id(), companyId);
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
