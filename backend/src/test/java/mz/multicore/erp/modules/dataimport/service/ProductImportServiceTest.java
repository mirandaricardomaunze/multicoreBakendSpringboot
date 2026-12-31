package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.comercial.dto.CreateProductRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.model.ProductCategory;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowStatus;
import mz.multicore.erp.modules.fiscal.model.TaxRate;
import mz.multicore.erp.modules.fiscal.model.TaxType;
import mz.multicore.erp.modules.fiscal.service.TaxRateLookup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * IMPORTACAO_DADOS_HARNESS — IMP-AR-01: the product's {@code iva} is the percentage or the code of an IVA rate
 * already existing in the active company; non-existent or ambiguous (two rates with the same percentage)
 * → {@code ERRO} on the {@code iva} column (SPEC §4.3).
 * IMP-AR-02: the {@code categoria} is matched by name, ignoring case/accents, among those of the active company;
 * a non-existent one is not an error, it is listed under "categorias a criar" and the preview does not save it (SPEC §4.3).
 * IMP-AR-03: SKU already in the system → {@code JÁ EXISTE}; barcode or reference of another product
 * → {@code ERRO}; SKU, barcode or reference repeated in the file → {@code ERRO} on both (§3.3/§4.3).
 */
class ProductImportServiceTest {

    private static final String HEADER =
            "sku;nome;preco_venda;iva;categoria;codigo_barras;referencia;preco_grosso;unidade;descricao";

    private static final long COMPANY_ID = 7L;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private final TaxRateLookup taxRateLookup = mock(TaxRateLookup.class);
    private final ProductLookup productLookup = mock(ProductLookup.class);
    private final ProductImportService service = new ProductImportService(validator, taxRateLookup, productLookup);
    private final List<TaxRate> companyRates = new ArrayList<>();
    private final List<ProductCategory> companyCategories = new ArrayList<>();

    @BeforeEach
    void activeCompany() {
        CurrentUserContext.setCurrentCompanyId(COMPANY_ID);
        companyRates.add(rate("IVA16", TaxType.IVA_STANDARD, "0.1600"));
        companyRates.add(rate("IVA5", TaxType.IVA_REDUCED, "0.0500"));
        when(taxRateLookup.listActiveForCompany(COMPANY_ID)).thenReturn(companyRates);
        companyCategories.add(category(31L, "MERC", "Mercearia"));
        companyCategories.add(category(32L, "HIG", "Higiene Pessoal"));
        when(productLookup.listCategoriesForCompany(COMPANY_ID)).thenReturn(companyCategories);
    }

    private static ProductCategory category(Long id, String code, String name) {
        ProductCategory category = new ProductCategory();
        category.setId(id);
        category.setCode(code);
        category.setName(name);
        return category;
    }

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    private static TaxRate rate(String code, TaxType type, String fraction) {
        TaxRate rate = new TaxRate();
        rate.setCode(code);
        rate.setName(code);
        rate.setType(type);
        rate.setRate(new BigDecimal(fraction));
        return rate;
    }

    private ImportPreviewDTO preview(String... lines) {
        return service.preview(String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
    }

    private ImportRowDTO singleRow(String line) {
        ImportPreviewDTO preview = preview(HEADER, line);
        assertThat(preview.rows()).hasSize(1);
        return preview.rows().get(0);
    }

    private static String product(String iva) {
        return "ART-001;Arroz 5kg;350,00;" + iva + ";Mercearia;;;;;";
    }

    @ParameterizedTest
    @ValueSource(strings = {"16", "16,00", "16.0", "16%", "5", "IVA16", "iva5", " IVA16 "})
    void existingRateByPercentageOrCodeIsNew(String iva) {
        ImportRowDTO row = singleRow(product(iva));

        assertThat(row.status()).isEqualTo(ImportRowStatus.NOVO);
        assertThat(row.column()).isNull();
    }

    @Test
    void onlyRequiredColumnsAreEnough() {
        ImportPreviewDTO preview = preview("SKU;Nome;Preço_Venda;IVA;Categoria", "ART-001;Arroz;350;16;Mercearia");

        assertThat(preview.rows()).extracting(ImportRowDTO::status).containsExactly(ImportRowStatus.NOVO);
        assertThat(preview.hasErrors()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"17", "IVA99", "abc"})
    void unknownRateIsErrorInIvaColumn(String iva) {
        ImportRowDTO row = singleRow(product(iva));

        assertThat(row.status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(row.lineNumber()).isEqualTo(2);
        assertThat(row.column()).isEqualTo("iva");
        assertThat(row.message()).contains("IVA").contains(iva);
    }

    @Test
    void emptyRateIsErrorInIvaColumn() {
        ImportRowDTO row = singleRow(product(""));

        assertThat(row.status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(row.column()).isEqualTo("iva");
        assertThat(row.message()).contains("IVA");
    }

    @Test
    void ambiguousPercentageIsErrorButTheCodeResolvesIt() {
        companyRates.add(rate("IVA0", TaxType.IVA_ZERO, "0"));
        companyRates.add(rate("ISENTO", TaxType.IVA_EXEMPT, "0.0000"));

        ImportPreviewDTO preview = preview(HEADER, product("0"), product("ISENTO").replace("ART-001", "ART-002"));

        ImportRowDTO ambiguous = preview.rows().get(0);
        assertThat(ambiguous.status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(ambiguous.column()).isEqualTo("iva");
        assertThat(ambiguous.message()).contains("ambígu").contains("IVA0").contains("ISENTO");
        assertThat(preview.rows().get(1).status()).isEqualTo(ImportRowStatus.NOVO);
    }

    @Test
    void nonVatRatesOfTheCompanyAreNotAcceptedAsIva() {
        companyRates.add(rate("RF_SERV", TaxType.WITHHOLDING, "0.1000"));

        assertThat(singleRow(product("10")).status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(singleRow(product("RF_SERV")).status()).isEqualTo(ImportRowStatus.ERRO);
    }

    @Test
    void ratesOfOtherCompaniesAreNotConsulted() {
        when(taxRateLookup.listActiveForCompany(COMPANY_ID)).thenReturn(List.of());

        ImportRowDTO row = singleRow(product("16"));

        assertThat(row.status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(row.column()).isEqualTo("iva");
    }

    @Test
    void requiredValuesAndNumbersAreCheckedLikeTheManualForm() {
        ImportPreviewDTO preview = preview(HEADER,
                ";Arroz;350;16;Mercearia;;;;;",
                "ART-002;;350;16;Mercearia;;;;;",
                "ART-003;Arroz;caro;16;Mercearia;;;;;",
                "ART-004;Arroz;;16;Mercearia;;;;;");

        assertThat(preview.rows()).extracting(ImportRowDTO::column)
                .containsExactly("sku", "nome", "preco_venda", "preco_venda");
        assertThat(preview.rows()).extracting(ImportRowDTO::status).containsOnly(ImportRowStatus.ERRO);
    }

    @Test
    void missingIvaColumnRefusesTheWholeFile() {
        assertThatThrownBy(() -> preview("sku;nome;preco_venda;categoria", "ART-001;Arroz;350;Mercearia"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("iva");
    }

    @Test
    void previewRequiresAnActiveCompany() {
        CurrentUserContext.clear();

        assertThatThrownBy(() -> preview(HEADER, product("16")))
                .isInstanceOf(BusinessRuleException.class);
    }

    private static String product(String sku, String category) {
        return sku + ";Arroz 5kg;350,00;16;" + category + ";;;;;";
    }

    @ParameterizedTest
    @ValueSource(strings = {"Mercearia", "MERCEARIA", " mercearia ", "Mercéaria", "higiene pessoal"})
    void existingCategoryIsRecognisedByNameIgnoringCaseAndAccents(String category) {
        ImportPreviewDTO preview = preview(HEADER, product("ART-001", category));

        assertThat(preview.rows()).extracting(ImportRowDTO::status).containsExactly(ImportRowStatus.NOVO);
        assertThat(preview.categoriesToCreate()).isEmpty();
    }

    @Test
    void unknownCategoryIsListedOnceWithItsFirstSpellingAndIsNotAnError() {
        ImportPreviewDTO preview = preview(HEADER,
                product("ART-001", "Bebidas"),
                product("ART-002", "BEBIDAS"),
                product("ART-003", "Lacticínios"),
                product("ART-004", "lacticinios"),
                product("ART-005", "Mercearia"));

        assertThat(preview.rows()).extracting(ImportRowDTO::status).containsOnly(ImportRowStatus.NOVO);
        assertThat(preview.categoriesToCreate()).containsExactly("Bebidas", "Lacticínios");
        assertThat(preview.hasErrors()).isFalse();
    }

    @Test
    void previewOnlyReadsTheCategoriesOfTheActiveCompanyAndCreatesNothing() {
        preview(HEADER, product("ART-001", "Bebidas"));

        verify(productLookup).listCategoriesForCompany(COMPANY_ID);
        verify(productLookup).findByAnyKey(Set.of("ART-001"), Set.of(), Set.of());
        verifyNoMoreInteractions(productLookup);
    }

    @Test
    void categoryOfAnotherCompanyIsStillToBeCreated() {
        when(productLookup.listCategoriesForCompany(COMPANY_ID)).thenReturn(List.of());

        ImportPreviewDTO preview = preview(HEADER, product("ART-001", "Mercearia"));

        assertThat(preview.categoriesToCreate()).containsExactly("Mercearia");
    }

    @Test
    void categoryOfARowWithErrorsIsNotListedAndEmptyCategoryIsAnError() {
        ImportPreviewDTO preview = preview(HEADER,
                product("ART-001", "Bebidas").replace(";16;", ";17;"),
                product("ART-002", ""));

        assertThat(preview.rows()).extracting(ImportRowDTO::column).containsExactly("iva", "categoria");
        assertThat(preview.categoriesToCreate()).isEmpty();
    }

    // ---- IMP-AR-03: SKU existente, código de barras e referência únicos no sistema ----------------

    private static Product existingProduct(String sku, String barcode, String reference) {
        Product product = new Product();
        product.setSku(sku);
        product.setBarcode(barcode);
        product.setReference(reference);
        return product;
    }

    private void existingProducts(Product... products) {
        when(productLookup.findByAnyKey(any(), any(), any())).thenReturn(List.of(products));
    }

    private static String product(String sku, String barcode, String reference, String category) {
        return sku + ";Arroz 5kg;350,00;16;" + category + ";" + barcode + ";" + reference + ";;;";
    }

    @Test
    void existingSkuIsIgnoredAndItsCategoryIsNotCreated() {
        existingProducts(existingProduct("ART-001", null, null));

        ImportPreviewDTO preview = preview(HEADER, product("ART-001", "Bebidas"), product("ART-002", "Mercearia"));

        assertThat(preview.rows()).extracting(ImportRowDTO::status)
                .containsExactly(ImportRowStatus.JA_EXISTE, ImportRowStatus.NOVO);
        assertThat(preview.rows().get(0).column()).isNull();
        assertThat(preview.categoriesToCreate()).isEmpty();
        assertThat(preview.hasErrors()).isFalse();
    }

    @Test
    void lookupReceivesTheSkusBarcodesAndReferencesOfTheFileOnce() {
        preview(HEADER,
                product("ART-001", "600100", "REF-1", "Mercearia"),
                product("ART-002", "", " REF-2 ", "Mercearia"));

        verify(productLookup).findByAnyKey(
                Set.of("ART-001", "ART-002"), Set.of("600100"), Set.of("REF-1", "REF-2"));
    }

    @Test
    void barcodeOfAnotherArticleIsAnErrorInItsColumn() {
        existingProducts(existingProduct("ART-900", "600100", null));

        ImportRowDTO row = singleRow(product("ART-001", "600100", "", "Mercearia"));

        assertThat(row.status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(row.column()).isEqualTo("codigo_barras");
        assertThat(row.message()).contains("600100").contains("ART-900");
    }

    @Test
    void referenceOfAnotherArticleIsAnErrorInItsColumn() {
        existingProducts(existingProduct("ART-900", null, "REF-1"));

        ImportRowDTO row = singleRow(product("ART-001", "", "REF-1", "Mercearia"));

        assertThat(row.status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(row.column()).isEqualTo("referencia");
        assertThat(row.message()).contains("REF-1").contains("ART-900");
    }

    @Test
    void barcodeAndReferenceOfTheSameArticleAreNotAConflict() {
        existingProducts(existingProduct("ART-001", "600100", "REF-1"));

        ImportRowDTO row = singleRow(product("ART-001", "600100", "REF-1", "Mercearia"));

        assertThat(row.status()).isEqualTo(ImportRowStatus.JA_EXISTE);
    }

    @Test
    void foreignBarcodeIsAnErrorEvenWhenTheSkuAlreadyExists() {
        existingProducts(existingProduct("ART-001", null, null), existingProduct("ART-900", "600100", null));

        ImportRowDTO row = singleRow(product("ART-001", "600100", "", "Mercearia"));

        assertThat(row.status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(row.column()).isEqualTo("codigo_barras");
    }

    @Test
    void repeatedSkuInTheFileIsAnErrorInBothLines() {
        ImportPreviewDTO preview = preview(HEADER,
                product("ART-001", "Mercearia"), product("ART-002", "Mercearia"), product("ART-001", "Bebidas"));

        assertThat(preview.rows()).extracting(ImportRowDTO::status)
                .containsExactly(ImportRowStatus.ERRO, ImportRowStatus.NOVO, ImportRowStatus.ERRO);
        assertThat(preview.rows().get(0).column()).isEqualTo("sku");
        assertThat(preview.rows().get(0).message()).contains("SKU repetido").contains("2, 4");
        assertThat(preview.categoriesToCreate()).isEmpty();
    }

    @Test
    void repeatedBarcodeOrReferenceInTheFileIsAnErrorInBothLines() {
        ImportPreviewDTO preview = preview(HEADER,
                product("ART-001", "600100", "", "Mercearia"),
                product("ART-002", "600100", "", "Mercearia"),
                product("ART-003", "", "REF-1", "Mercearia"),
                product("ART-004", "", "REF-1", "Mercearia"));

        assertThat(preview.rows()).extracting(ImportRowDTO::column)
                .containsExactly("codigo_barras", "codigo_barras", "referencia", "referencia");
        assertThat(preview.rows().get(0).message()).contains("Código de barras repetido").contains("2, 3");
        assertThat(preview.rows().get(2).message()).contains("Referência repetida").contains("4, 5");
    }

    @Test
    void clientAndSupplierPreviewsHaveNoCategoriesToCreate() {
        assertThat(new ImportPreviewDTO(List.of(), List.of()).categoriesToCreate()).isEmpty();
    }

    /** CADASTRO_POR_CAIXAS_SPEC §6.3: the file may bring the box composition; the units per box are derived. */
    @Test
    void theBoxCompositionComesFromTheFile() {
        String header = HEADER + ";embalagens_por_caixa;unidades_por_embalagem";
        ImportPlan<ProductImportService.ProductLine> plan = service.plan(String.join("\n", header,
                "ART-001;Arroz;350;16;Mercearia;;;;;;6;12",
                "ART-002;Sal;20;16;Mercearia;;;;;;;").getBytes(StandardCharsets.UTF_8));

        CreateProductRequest boxed = plan.lines().get(0).item().request();
        assertThat(List.of(boxed.packagesPerBox(), boxed.unitsPerPackage(), boxed.unitsPerBox())).containsExactly(6, 12, 72);
        CreateProductRequest single = plan.lines().get(1).item().request();
        assertThat(single.unitsPerBox()).isEqualTo(1);
        assertThat(single.packagesPerBox()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"6;", ";12", "0;12", "6;1,5", "-6;12"})
    void anIncompleteOrInvalidCompositionIsARowError(String composition) {
        ImportPreviewDTO preview = preview(HEADER + ";embalagens_por_caixa;unidades_por_embalagem",
                "ART-001;Arroz;350;16;Mercearia;;;;;;" + composition);

        assertThat(preview.rows().get(0).status()).isEqualTo(ImportRowStatus.ERRO);
        assertThat(preview.rows().get(0).message()).containsAnyOf("embalagens por caixa", "número inteiro maior que zero");
    }
}
