package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowStatus;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.service.StockMovementLookup;
import mz.multicore.erp.modules.inventory.service.WarehouseLookup;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * CSV import of opening stock (IMPORTACAO_DADOS_SPEC §5.1). Each row names a product (by SKU)
 * and a warehouse (by code or name) of the active company, the quantity (&gt; 0), the unit cost (&ge; 0) and,
 * optionally, the batch and expiry, with the manual-entry rules: a perishable product requires an expiry date and
 * an already expired batch is not accepted. The key is SKU + warehouse + batch: repeated in the file is {@code ERRO} on both.
 * A product that already has movements in the warehouse is {@code ERRO} ("use um ajuste"): re-importing never duplicates stock.
 */
@Service
public class StockOpeningImportService {

    static final String SKU = "sku";
    static final String WAREHOUSE = "armazem";
    static final String QUANTITY = "quantidade";
    static final String UNIT_COST = "custo_unitario";
    static final String BATCH = "lote";
    static final String EXPIRY = "validade";

    static final List<String> REQUIRED_COLUMNS = List.of(SKU, WAREHOUSE, QUANTITY, UNIT_COST);
    static final List<String> OPTIONAL_COLUMNS = List.of(BATCH, EXPIRY);
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CsvImportReader reader = new CsvImportReader();
    private final ImportValueParser parser = new ImportValueParser();
    private final ProductLookup productLookup;
    private final WarehouseLookup warehouseLookup;
    private final StockMovementLookup movementLookup;

    public StockOpeningImportService(ProductLookup productLookup, WarehouseLookup warehouseLookup,
                                     StockMovementLookup movementLookup) {
        this.productLookup = productLookup;
        this.warehouseLookup = warehouseLookup;
        this.movementLookup = movementLookup;
    }

    /** Reads the file and classifies each row in the active company without saving anything (§3.1 step 2). */
    public ImportPreviewDTO preview(byte[] content) {
        return plan(content).preview();
    }

    /** Classification with the entry for each valid row; basis for the preview and the confirmation. */
    ImportPlan<StockOpeningLine> plan(byte[] content) {
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        CsvTable table = reader.read(content, REQUIRED_COLUMNS, OPTIONAL_COLUMNS);
        FileContext context = new FileContext(table, companyId,
                new ImportWarehouseResolver(warehouseLookup.listForCompany(companyId)), new HashMap<>(),
                new HashMap<>());
        List<ImportPlan.Line<StockOpeningLine>> converted = table.rows().stream()
                .map(row -> convert(context, row))
                .toList();
        DuplicateKeys duplicates = DuplicateKeys.ofLines(converted, StockOpeningLine::key);
        List<ImportPlan.Line<StockOpeningLine>> lines = converted.stream()
                .map(line -> line.item() == null ? line : withDuplicateCheck(line, duplicates))
                .toList();
        return new ImportPlan<>(lines, table.header().extraColumns());
    }

    private static ImportPlan.Line<StockOpeningLine> withDuplicateCheck(ImportPlan.Line<StockOpeningLine> line,
                                                                       DuplicateKeys duplicates) {
        int number = line.row().lineNumber();
        return duplicates.violation(number, line.item().key(), SKU, "SKU, armazém e lote repetidos")
                .map(ImportPlan.Line::<StockOpeningLine>error)
                .orElse(line);
    }

    /** Values in template column order: the first problem in the row is the one reported. */
    private ImportPlan.Line<StockOpeningLine> convert(FileContext context, CsvTable.Row row) {
        try {
            StockOpeningLine line = toLine(context, row);
            return new ImportPlan.Line<>(ImportRowDTO.of(row.number(), ImportRowStatus.NOVO), line);
        } catch (ImportValueException invalidValue) {
            return ImportPlan.Line.error(
                    ImportRowDTO.error(row.number(), invalidValue.getColumn(), invalidValue.getMessage()));
        }
    }

    private StockOpeningLine toLine(FileContext context, CsvTable.Row row) {
        CsvTable table = context.table();
        int line = row.number();
        Product product = product(context, parser.requireText(table.value(row, SKU), line, SKU), line);
        Warehouse warehouse = context.warehouses().resolve(table.value(row, WAREHOUSE), line, WAREHOUSE);
        requireNoMovements(context, product, warehouse, line);
        BigDecimal quantity = parser.requireDecimal(table.value(row, QUANTITY), line, QUANTITY);
        if (quantity.signum() <= 0) {
            throw new ImportValueException(line, QUANTITY, "a quantidade tem de ser maior que zero.");
        }
        BigDecimal unitCost = parser.requireDecimal(table.value(row, UNIT_COST), line, UNIT_COST);
        if (unitCost.signum() < 0) {
            throw new ImportValueException(line, UNIT_COST, "o custo unitário não pode ser negativo.");
        }
        String batch = parser.parseText(table.value(row, BATCH));
        LocalDate expiry = parser.parseDate(table.value(row, EXPIRY), line, EXPIRY);
        requireValidExpiry(product, expiry, line);
        return new StockOpeningLine(product, warehouse, quantity, unitCost, batch, expiry);
    }

    private Product product(FileContext context, String sku, int line) {
        return context.productsBySku()
                .computeIfAbsent(sku, key -> productLookup.findBySkuForCompany(key, context.companyId()))
                .orElseThrow(() -> new ImportValueException(line, SKU, "o artigo «" + sku
                        + "» não existe na empresa; importe primeiro os artigos."));
    }

    /**
     * Opening stock only enters where the product has no movements yet; this way re-importing the same file never
     * duplicates stock (§5.1). Queries the ledger once per warehouse in the file.
     */
    private void requireNoMovements(FileContext context, Product product, Warehouse warehouse, int line) {
        Set<Long> productsWithMovements = context.productsWithMovementsByWarehouse().computeIfAbsent(
                warehouse.getId(), movementLookup::listProductIdsWithMovements);
        if (productsWithMovements.contains(product.getId())) {
            throw new ImportValueException(line, WAREHOUSE, "o artigo «" + product.getName()
                    + "» já tem stock neste armazém; use um ajuste.");
        }
    }

    /** Manual-entry rules: perishable requires an expiry date; an already expired batch is not accepted (§5.1). */
    private static void requireValidExpiry(Product product, LocalDate expiry, int line) {
        if (expiry == null && product.isTracksExpiry()) {
            throw new ImportValueException(line, EXPIRY, "o artigo «" + product.getName()
                    + "» é perecível: indique a validade do lote.");
        }
        if (expiry != null && expiry.isBefore(LocalDate.now())) {
            throw new ImportValueException(line, EXPIRY, "lote já vencido (validade "
                    + expiry.format(DISPLAY_DATE) + "); não é possível dar entrada de stock.");
        }
    }

    /**
     * Opening stock entry for a valid row. The entities serve only for writing through the inventory
     * port and never leave this module.
     */
    record StockOpeningLine(Product product, Warehouse warehouse, BigDecimal quantity, BigDecimal unitCost,
                            String batchNumber, LocalDate expirationDate) {

        /**
         * Key SKU + warehouse + batch (§5.1). The batch is compared as it is stored; an empty batch counts as the
         * same default batch.
         */
        String key() {
            return product.getId() + "|" + warehouse.getId() + "|" + (batchNumber == null ? "" : batchNumber);
        }
    }

    /** What the classification of each row needs to know about the whole file and the active company. */
    private record FileContext(CsvTable table, Long companyId, ImportWarehouseResolver warehouses,
                               Map<String, Optional<Product>> productsBySku,
                               Map<Long, Set<Long>> productsWithMovementsByWarehouse) {
    }
}
