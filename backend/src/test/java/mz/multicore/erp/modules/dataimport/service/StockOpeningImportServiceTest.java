package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowStatus;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.service.AverageCostUpdater;
import mz.multicore.erp.modules.inventory.service.StockMovementLookup;
import mz.multicore.erp.modules.inventory.service.StockMovementService;
import mz.multicore.erp.modules.inventory.service.WarehouseLookup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * IMPORTACAO_DADOS_HARNESS — IMP-ST-01: in opening stock the SKU, warehouse, quantity and unit cost are
 * required; the product and warehouse must exist in the active company (warehouse by code or by name);
 * quantity &gt; 0 and cost &ge; 0; a perishable product without expiry, or with an already expired batch, is {@code ERRO} as in
 * manual entry; repeated SKU+warehouse+batch in the file is {@code ERRO} on both (SPEC §5.1, §3.3).
 * IMP-ST-02: a product that already has movements in the warehouse is {@code ERRO} ("use um ajuste"), so re-importing the
 * same file never duplicates stock (SPEC §5.1).
 * IMP-ST-03: each row saves an {@code ENTRY} movement with batch and expiry through the inventory ledger (balance and batch
 * rise through the ledger), after bringing the product's average cost to the file's unit cost; {@code ENTRY} does not generate an
 * accounting entry, and a file with any error saves nothing (SPEC §5.1, §3.1).
 */
class StockOpeningImportServiceTest {

    private static final String HEADER = "sku;armazem;quantidade;custo_unitario;lote;validade";
    private static final long COMPANY_ID = 7L;
    private static final String FUTURE = LocalDate.now().plusYears(1).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

    private final ProductLookup productLookup = mock(ProductLookup.class);
    private final WarehouseLookup warehouseLookup = mock(WarehouseLookup.class);
    private final StockMovementLookup movementLookup = mock(StockMovementLookup.class);
    private final StockOpeningImportService service =
            new StockOpeningImportService(productLookup, warehouseLookup, movementLookup);
    private final StockMovementService movementService = mock(StockMovementService.class);
    private final AverageCostUpdater averageCost = mock(AverageCostUpdater.class);
    private final StockOpeningWriter writer = new StockOpeningWriter(movementService, averageCost);

    private final Product rice = product(11L, "ART-001", "Arroz 5kg", false);
    private final Product milk = product(12L, "LEI-001", "Leite UHT", true);
    private final Warehouse store = warehouse(21L, "A01", "Loja Central");
    private final Warehouse depot = warehouse(22L, "A02", "Depósito Matola");

    @BeforeEach
    void activeCompany() {
        CurrentUserContext.setCurrentCompanyId(COMPANY_ID);
        when(productLookup.findBySkuForCompany(anyString(), eq(COMPANY_ID))).thenReturn(Optional.empty());
        when(productLookup.findBySkuForCompany(eq("ART-001"), eq(COMPANY_ID))).thenReturn(Optional.of(rice));
        when(productLookup.findBySkuForCompany(eq("LEI-001"), eq(COMPANY_ID))).thenReturn(Optional.of(milk));
        when(warehouseLookup.listForCompany(COMPANY_ID)).thenReturn(List.of(store, depot));
    }

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    private static Product product(Long id, String sku, String name, boolean tracksExpiry) {
        Product product = new Product();
        product.setId(id);
        product.setSku(sku);
        product.setName(name);
        product.setTracksExpiry(tracksExpiry);
        return product;
    }

    private static Warehouse warehouse(Long id, String number, String name) {
        Warehouse warehouse = new Warehouse();
        warehouse.setId(id);
        warehouse.setWarehouseNumber(number);
        warehouse.setName(name);
        return warehouse;
    }

    private ImportPreviewDTO preview(String... lines) {
        return service.preview(String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
    }

    private ImportRowDTO singleRow(String line) {
        ImportPreviewDTO preview = preview(HEADER, line);
        assertThat(preview.rows()).hasSize(1);
        return preview.rows().get(0);
    }

    private static void assertError(ImportRowDTO row, String column, String messagePart) {
        assertThat(row.status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(row.column()).isEqualTo(column);
        assertThat(row.message()).contains(messagePart);
    }

    @ParameterizedTest
    @ValueSource(strings = {"A01", "a01", "Loja Central", " loja central ", "Deposito Matola"})
    void warehouseByCodeOrNameIsNew(String warehouse) {
        ImportRowDTO row = singleRow("ART-001;" + warehouse + ";120;85,50;;");

        assertThat(row.status()).isEqualTo(ImportRowStatus.NOVO);
        assertThat(row.column()).isNull();
    }

    @Test
    void validLineCarriesProductWarehouseQuantityCostBatchAndExpiry() {
        ImportPlan<StockOpeningImportService.StockOpeningLine> plan = service.plan(
                String.join("\n", HEADER, "LEI-001;A02;1.200,5;42.75;L-2026-09;" + FUTURE)
                        .getBytes(StandardCharsets.UTF_8));

        StockOpeningImportService.StockOpeningLine line = plan.lines().get(0).item();
        assertThat(line.product()).isSameAs(milk);
        assertThat(line.warehouse()).isSameAs(depot);
        assertThat(line.quantity()).isEqualByComparingTo("1200.5");
        assertThat(line.unitCost()).isEqualByComparingTo("42.75");
        assertThat(line.batchNumber()).isEqualTo("L-2026-09");
        assertThat(line.expirationDate()).isEqualTo(LocalDate.now().plusYears(1));
    }

    @Test
    void zeroCostIsAccepted() {
        assertThat(singleRow("ART-001;A01;10;0;;").status()).isEqualTo(ImportRowStatus.NOVO);
    }

    @Test
    void missingRequiredValuesAreErrorsInTheirColumn() {
        assertError(singleRow(";A01;10;5;;"), "sku", "obrigatório");
        assertError(singleRow("ART-001;;10;5;;"), "armazem", "obrigatório");
        assertError(singleRow("ART-001;A01;;5;;"), "quantidade", "obrigatório");
        assertError(singleRow("ART-001;A01;10;;;"), "custo_unitario", "obrigatório");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-3", "0,00"})
    void quantityMustBePositive(String quantity) {
        assertError(singleRow("ART-001;A01;" + quantity + ";5;;"), "quantidade", "maior que zero");
    }

    @Test
    void negativeCostIsError() {
        assertError(singleRow("ART-001;A01;10;-0,01;;"), "custo_unitario", "negativo");
    }

    @Test
    void nonNumericValuesAreErrors() {
        assertError(singleRow("ART-001;A01;dez;5;;"), "quantidade", "não numérico");
        assertError(singleRow("ART-001;A01;10;abc;;"), "custo_unitario", "não numérico");
        assertError(singleRow("ART-001;A01;10;5;;31/02/2030"), "validade", "data inválida");
    }

    @Test
    void unknownProductAsksToImportProductsFirst() {
        assertError(singleRow("XYZ-999;A01;10;5;;"), "sku", "importe primeiro os artigos");
    }

    @Test
    void unknownWarehouseIsError() {
        assertError(singleRow("ART-001;Armazém Beira;10;5;;"), "armazem", "não existe");
    }

    @Test
    void ambiguousWarehouseNameIsError() {
        Warehouse twin = warehouse(23L, "A03", "Loja Central");
        when(warehouseLookup.listForCompany(COMPANY_ID)).thenReturn(List.of(store, depot, twin));

        assertError(singleRow("ART-001;Loja Central;10;5;;"), "armazem", "ambíguo");
        assertThat(singleRow("ART-001;A03;10;5;;").status()).isEqualTo(ImportRowStatus.NOVO);
    }

    @Test
    void perishableWithoutExpiryIsError() {
        assertError(singleRow("LEI-001;A01;10;5;L1;"), "validade", "perecível");
    }

    @Test
    void perishableWithFutureExpiryIsNew() {
        assertThat(singleRow("LEI-001;A01;10;5;L1;" + FUTURE).status()).isEqualTo(ImportRowStatus.NOVO);
    }

    @Test
    void expiredBatchIsError() {
        assertError(singleRow("LEI-001;A01;10;5;L1;01/01/2020"), "validade", "vencido");
    }

    @Test
    void sameSkuWarehouseAndBatchTwiceIsErrorInBothLines() {
        ImportPreviewDTO preview = preview(HEADER,
                "ART-001;A01;10;5;L1;",
                "ART-001;loja central;4;5;L1;",
                "ART-001;A01;4;5;L2;",
                "ART-001;A02;4;5;L1;");

        assertThat(preview.rows()).extracting(ImportRowDTO::status).containsExactly(
                ImportRowStatus.ERRO, ImportRowStatus.ERRO, ImportRowStatus.NOVO, ImportRowStatus.NOVO);
        assertThat(preview.rows().get(0).message()).contains("repetid").contains("2, 3");
    }

    @Test
    void productWithMovementsInWarehouseIsErrorAskingForAdjustment() {
        when(movementLookup.listProductIdsWithMovements(store.getId())).thenReturn(Set.of(rice.getId()));

        assertError(singleRow("ART-001;A01;10;5;;"), "armazem", "já tem stock neste armazém; use um ajuste");
        assertThat(singleRow("ART-001;A02;10;5;;").status()).isEqualTo(ImportRowStatus.NOVO);
        assertThat(singleRow("LEI-001;A01;10;5;L1;" + FUTURE).status()).isEqualTo(ImportRowStatus.NOVO);
    }

    @Test
    void reimportingTheSameFileAfterItWasRecordedNeverDuplicates() {
        String[] file = {HEADER, "ART-001;A01;10;5;;", "LEI-001;A02;3;8;L1;" + FUTURE};
        assertThat(preview(file).rows()).extracting(ImportRowDTO::status).containsOnly(ImportRowStatus.NOVO);

        when(movementLookup.listProductIdsWithMovements(anyLong())).thenReturn(Set.of(rice.getId(), milk.getId()));

        assertThat(preview(file).rows()).allSatisfy(row -> assertError(row, "armazem", "use um ajuste"));
    }

    @Test
    void movementsAreReadOncePerWarehouse() {
        preview(HEADER, "ART-001;A01;10;5;L1;", "LEI-001;loja central;4;5;L2;" + FUTURE, "ART-001;A01;4;5;L3;");

        verify(movementLookup, times(1)).listProductIdsWithMovements(store.getId());
    }

    private ImportPlan<StockOpeningImportService.StockOpeningLine> plan(String... lines) {
        return service.plan(String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
    }

    private static BigDecimal amount(String value) {
        return argThat(actual -> actual != null && actual.compareTo(new BigDecimal(value)) == 0);
    }

    @Test
    void eachLineEntersThroughTheLedgerAsEntryWithBatchAndExpiryAfterTheAverageCost() {
        writer.write(plan(HEADER, "LEI-001;A02;1.200,5;42,75;L-2026-09;" + FUTURE, "ART-001;A01;10;0;;"));

        InOrder ledger = inOrder(averageCost, movementService);
        ledger.verify(averageCost).beforeEntry(eq(milk), eq(depot), amount("1200.5"), amount("51321.375"));
        ledger.verify(movementService).registerMovement(eq(milk), eq(depot), amount("1200.5"), eq("ENTRY"),
                eq("L-2026-09"), eq(null), eq(StockOpeningWriter.DESCRIPTION), eq(LocalDate.now().plusYears(1)));
        ledger.verify(averageCost).beforeEntry(eq(rice), eq(store), amount("10"), amount("0"));
        ledger.verify(movementService).registerMovement(eq(rice), eq(store), amount("10"), eq("ENTRY"),
                eq(null), eq(null), eq(StockOpeningWriter.DESCRIPTION), eq(null));
        // no adjustment or other type of movement: ENTRY is not posted to accounting
        verifyNoMoreInteractions(movementService, averageCost);
    }

    @Test
    void writeReturnsTheClassificationOfTheRecordedFile() {
        ImportPreviewDTO written = writer.write(plan(HEADER, "ART-001;A01;10;5;;"));

        assertThat(written.rows()).extracting(ImportRowDTO::status).containsExactly(ImportRowStatus.NOVO);
    }

    @Test
    void fileWithAnyErrorRecordsNothing() {
        ImportPlan<StockOpeningImportService.StockOpeningLine> plan =
                plan(HEADER, "ART-001;A01;10;5;;", "XYZ-999;A01;10;5;;");

        assertThatThrownBy(() -> writer.write(plan))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("nada foi gravado");
        verifyNoInteractions(movementService, averageCost);
    }
}
