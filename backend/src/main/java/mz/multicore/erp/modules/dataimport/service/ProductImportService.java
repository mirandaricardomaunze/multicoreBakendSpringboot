package mz.multicore.erp.modules.dataimport.service;

import jakarta.validation.Validator;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.dto.CreateProductRequest;
import mz.multicore.erp.modules.comercial.model.ProductCategory;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowStatus;
import mz.multicore.erp.modules.fiscal.model.TaxRate;
import mz.multicore.erp.modules.fiscal.service.TaxRateLookup;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CSV import of products (IMPORTACAO_DADOS_SPEC §4.3). Each row is converted into the same
 * {@link CreateProductRequest} as manual registration and validated by the same rules; {@code iva} must
 * be an IVA rate that already exists in the active company, by percentage or by code; the {@code categoria}
 * is matched by name and, if it does not exist, is announced under "categorias a criar" (created only on confirmation).
 * A SKU already in the system is {@code JÁ EXISTE}; a barcode or reference of another product is {@code ERRO}.
 */
@Service
public class ProductImportService {

    static final String SKU = "sku";
    static final String NAME = "nome";
    static final String SALE_PRICE = "preco_venda";
    static final String VAT = "iva";
    static final String CATEGORY = "categoria";
    static final String BARCODE = "codigo_barras";
    static final String REFERENCE = "referencia";
    static final String WHOLESALE_PRICE = "preco_grosso";
    static final String UNIT = "unidade";
    static final String DESCRIPTION = "descricao";
    static final String PACKAGES_PER_BOX = "embalagens_por_caixa";
    static final String UNITS_PER_PACKAGE = "unidades_por_embalagem";

    static final List<String> REQUIRED_COLUMNS = List.of(SKU, NAME, SALE_PRICE, VAT, CATEGORY);
    static final List<String> OPTIONAL_COLUMNS =
            List.of(BARCODE, REFERENCE, WHOLESALE_PRICE, UNIT, DESCRIPTION, PACKAGES_PER_BOX, UNITS_PER_PACKAGE);
    private static final Map<String, String> COLUMN_BY_PROPERTY = columnByProperty();

    private final CsvImportReader reader = new CsvImportReader();
    private final ImportValueParser parser = new ImportValueParser();
    private final ImportRequestValidator requestValidator;
    private final TaxRateLookup taxRateLookup;
    private final ProductLookup productLookup;

    public ProductImportService(Validator validator, TaxRateLookup taxRateLookup, ProductLookup productLookup) {
        this.requestValidator = new ImportRequestValidator(validator);
        this.taxRateLookup = taxRateLookup;
        this.productLookup = productLookup;
    }

    /** Reads the file and classifies each row in the active company without saving anything (§3.1 step 2). */
    public ImportPreviewDTO preview(byte[] content) {
        return plan(content).preview();
    }

    /** Classification with the product of each valid row; basis for the preview and the confirmation. */
    ImportPlan<ProductLine> plan(byte[] content) {
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        CsvTable table = reader.read(content, REQUIRED_COLUMNS, OPTIONAL_COLUMNS);
        FileContext context = new FileContext(
                table,
                new ImportVatRateResolver(taxRateLookup.listActiveForCompany(companyId)),
                new ImportCategoryPlan(productLookup.listCategoriesForCompany(companyId)),
                new ImportProductKeys(productLookup.findByAnyKey(
                        valuesOf(table, SKU), valuesOf(table, BARCODE), valuesOf(table, REFERENCE))),
                duplicatesOf(table, SKU),
                duplicatesOf(table, BARCODE),
                duplicatesOf(table, REFERENCE));
        List<ImportPlan.Line<ProductLine>> lines = table.rows().stream()
                .map(row -> classify(context, row))
                .toList();
        return new ImportPlan<>(lines, table.header().extraColumns(), context.categories().toCreate());
    }

    /**
     * Order: values, manual-registration rules, keys repeated in the file, keys of another product and, finally,
     * the status. Only the category of a {@code NOVO} row goes into "categorias a criar"; nothing is saved.
     */
    private ImportPlan.Line<ProductLine> classify(FileContext context, CsvTable.Row row) {
        ProductLine product;
        try {
            product = toProductLine(context, row);
        } catch (ImportValueException invalidValue) {
            return ImportPlan.Line.error(
                    ImportRowDTO.error(row.number(), invalidValue.getColumn(), invalidValue.getMessage()));
        }
        int line = row.number();
        CreateProductRequest request = product.request();
        ImportProductKeys existing = context.existing();
        return requestValidator.firstViolation(line, request, COLUMN_BY_PROPERTY)
                .or(() -> context.skus().violation(line, request.sku(), SKU, "SKU repetido"))
                .or(() -> context.barcodes().violation(line, request.barcode(), BARCODE, "Código de barras repetido"))
                .or(() -> context.references().violation(line, request.reference(), REFERENCE, "Referência repetida"))
                .or(() -> existing.foreignBarcode(line, request.sku(), request.barcode(), BARCODE))
                .or(() -> existing.foreignReference(line, request.sku(), request.reference(), REFERENCE))
                .map(ImportPlan.Line::<ProductLine>error)
                .orElseGet(() -> {
                    if (existing.skuExists(request.sku())) {
                        // ignorado, nunca alterado
                        return new ImportPlan.Line<>(ImportRowDTO.of(line, ImportRowStatus.JA_EXISTE), product);
                    }
                    context.categories().requireCreation(product.category());
                    return new ImportPlan.Line<>(ImportRowDTO.of(line, ImportRowStatus.NOVO), product);
                });
    }

    /** Values in template column order: the first problem in the row is the one reported. */
    private ProductLine toProductLine(FileContext context, CsvTable.Row row) {
        CsvTable table = context.table();
        int line = row.number();
        String sku = requiredText(table, row, SKU);
        String name = requiredText(table, row, NAME);
        BigDecimal salePrice = requiredDecimal(table, row, SALE_PRICE);
        TaxRate vatRate = context.vatRates().resolve(table.value(row, VAT), line, VAT);
        String category = requiredText(table, row, CATEGORY);
        Long categoryId = context.categories().existing(category).map(ProductCategory::getId).orElse(null);
        BigDecimal wholesalePrice = parser.parseDecimal(table.value(row, WHOLESALE_PRICE), line, WHOLESALE_PRICE);
        Integer packagesPerBox = parser.parsePositiveWhole(table.value(row, PACKAGES_PER_BOX), line, PACKAGES_PER_BOX);
        Integer unitsPerPackage = parser.parsePositiveWhole(table.value(row, UNITS_PER_PACKAGE), line, UNITS_PER_PACKAGE);
        if ((packagesPerBox == null) != (unitsPerPackage == null)) {
            throw new ImportValueException(line, packagesPerBox == null ? PACKAGES_PER_BOX : UNITS_PER_PACKAGE,
                    "indique as embalagens por caixa e as unidades por embalagem, ou nenhuma das duas.");
        }
        int unitsPerBox = packagesPerBox == null ? 1 : Math.multiplyExact(packagesPerBox, unitsPerPackage);
        return new ProductLine(category, new CreateProductRequest(
                sku,
                parser.parseText(table.value(row, REFERENCE)),
                parser.parseText(table.value(row, BARCODE)),
                name,
                salePrice,
                null, null, unitsPerBox, packagesPerBox, unitsPerPackage, // §6.3: units per box always derived
                categoryId, // null: new category, created only on confirmation
                null, true,
                vatRate.getId(),
                parser.parseText(table.value(row, DESCRIPTION)),
                wholesalePrice,
                null, null, null));
    }

    /**
     * Converted row: the manual-registration request and the category name as it came in the file. With a new
     * category the request's {@code categoryId} is {@code null} until the confirmation creates it.
     */
    record ProductLine(String category, CreateProductRequest request) {

        /** The same request with the category created on confirmation. */
        CreateProductRequest withCategory(Long categoryId) {
            CreateProductRequest r = request;
            return new CreateProductRequest(r.sku(), r.reference(), r.barcode(), r.name(), r.unitPrice(),
                    r.purchasePrice(), r.minStock(), r.unitsPerBox(), r.packagesPerBox(), r.unitsPerPackage(),
                    categoryId, r.saleType(), r.stockTracked(), r.taxRateId(), r.description(), r.wholesalePrice(),
                    r.wholesaleMinQty(), r.netUnitWeightKg(), r.grossUnitWeightKg(), r.businessUnitId(),
                    r.tracksExpiry());
        }
    }

    /** What the classification of each row needs to know about the whole file and the active company. */
    private record FileContext(CsvTable table, ImportVatRateResolver vatRates, ImportCategoryPlan categories,
                               ImportProductKeys existing, DuplicateKeys skus, DuplicateKeys barcodes,
                               DuplicateKeys references) {
    }

    private Set<String> valuesOf(CsvTable table, String column) {
        return table.rows().stream()
                .map(row -> parser.parseText(table.value(row, column)))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private DuplicateKeys duplicatesOf(CsvTable table, String column) {
        return DuplicateKeys.of(table.rows(), row -> parser.parseText(table.value(row, column)));
    }

    private String requiredText(CsvTable table, CsvTable.Row row, String column) {
        return parser.requireText(table.value(row, column), row.number(), column);
    }

    private BigDecimal requiredDecimal(CsvTable table, CsvTable.Row row, String column) {
        return parser.requireDecimal(table.value(row, column), row.number(), column);
    }

    private static Map<String, String> columnByProperty() {
        Map<String, String> columns = new LinkedHashMap<>();
        columns.put("sku", SKU);
        columns.put("name", NAME);
        columns.put("unitPrice", SALE_PRICE);
        columns.put("taxRateId", VAT);
        columns.put("barcode", BARCODE);
        columns.put("reference", REFERENCE);
        columns.put("wholesalePrice", WHOLESALE_PRICE);
        columns.put("description", DESCRIPTION);
        columns.put("packagesPerBox", PACKAGES_PER_BOX);
        columns.put("unitsPerPackage", UNITS_PER_PACKAGE);
        return Collections.unmodifiableMap(columns); // keeps the template's column order
    }
}
