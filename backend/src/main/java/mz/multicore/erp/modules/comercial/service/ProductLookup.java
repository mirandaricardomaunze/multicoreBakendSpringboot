package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.model.ProductCategory;
import mz.multicore.erp.modules.comercial.repository.ProductCategoryRepository;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Read port for products and categories for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * It is the only point through which a foreign module reads {@link Product} or {@link ProductCategory}; writes
 * go through {@link ProductCommandService}. The returned entities serve only for JPA relations inside
 * the backend and never leave to a Controller.
 * <p>
 * The {@code find*} methods return {@link Optional} for the consumer that needs to keep a specific
 * message already verified by tests; the {@code require*} methods use the normalised message.
 */
@Service
@Transactional(readOnly = true)
public class ProductLookup {

    static final String NOT_FOUND = "Produto não encontrado.";
    static final String CATEGORY_NOT_FOUND = "Categoria não encontrada.";

    private final ProductRepository productRepository;
    private final ProductCategoryRepository categoryRepository;

    public ProductLookup(ProductRepository productRepository, ProductCategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    // ---- Produtos -------------------------------------------------------------------------------

    /** Company product; {@code BusinessRuleException("Produto não encontrado.")} if it does not exist in it. */
    public Product requireForCompany(Long id, Long companyId) {
        return findForCompany(id, companyId).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    public Optional<Product> findForCompany(Long id, Long companyId) {
        return id == null ? Optional.empty() : productRepository.findByIdAndCompaniesId(id, companyId);
    }

    /** Product by id, without company filter (seeders, BOM, inherited breakages). */
    public Product require(Long id) {
        return find(id).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    public Optional<Product> find(Long id) {
        return id == null ? Optional.empty() : productRepository.findById(id);
    }

    /** Company products ordered by name. */
    public List<Product> listForCompany(Long companyId) {
        return productRepository.findDistinctByCompaniesIdOrderByName(companyId);
    }

    public Optional<Product> findBySkuForCompany(String sku, Long companyId) {
        return sku == null ? Optional.empty() : productRepository.findBySkuAndCompaniesId(sku, companyId);
    }

    /** SKU is unique across the database (product shared between companies). */
    public Optional<Product> findBySku(String sku) {
        return sku == null ? Optional.empty() : productRepository.findBySku(sku);
    }

    public Optional<Product> findByReferenceForCompany(String reference, Long companyId) {
        return reference == null ? Optional.empty()
                : productRepository.findByReferenceAndCompaniesId(reference, companyId);
    }

    public Optional<Product> findByBarcode(String barcode) {
        return barcode == null ? Optional.empty() : productRepository.findByBarcode(barcode);
    }

    public Optional<Product> findByBarcodeForCompany(String barcode, Long companyId) {
        return barcode == null ? Optional.empty()
                : productRepository.findByBarcodeAndCompaniesId(barcode, companyId);
    }

    /**
     * Items from any company with any of these SKUs, barcodes or references (all three are unique
     * across the database), without duplicates and in order of arrival. An empty or {@code null} set does not query the database.
     */
    public List<Product> findByAnyKey(Collection<String> skus, Collection<String> barcodes,
                                      Collection<String> references) {
        Map<Long, Product> found = new LinkedHashMap<>();
        Stream.of(
                        findByKeys(skus, productRepository::findBySkuIn),
                        findByKeys(barcodes, productRepository::findByBarcodeIn),
                        findByKeys(references, productRepository::findByReferenceIn))
                .flatMap(List::stream)
                .forEach(product -> found.putIfAbsent(product.getId(), product));
        return List.copyOf(found.values());
    }

    private static List<Product> findByKeys(Collection<String> keys,
                                            Function<Collection<String>, List<Product>> query) {
        return keys == null || keys.isEmpty() ? List.of() : query.apply(keys);
    }

    public List<Product> findAllById(Collection<Long> ids) {
        return ids == null || ids.isEmpty() ? List.of() : productRepository.findAllById(ids);
    }

    public long countByBusinessUnit(Long businessUnitId) {
        return productRepository.countByBusinessUnitId(businessUnitId);
    }

    // ---- Categorias -----------------------------------------------------------------------------

    /** Company category; {@code BusinessRuleException("Categoria não encontrada.")} if it does not exist in it. */
    public ProductCategory requireCategoryForCompany(Long id, Long companyId) {
        return findCategoryForCompany(id, companyId)
                .orElseThrow(() -> new BusinessRuleException(CATEGORY_NOT_FOUND));
    }

    public Optional<ProductCategory> findCategoryForCompany(Long id, Long companyId) {
        return id == null ? Optional.empty() : categoryRepository.findByIdAndCompaniesId(id, companyId);
    }

    /** Company categories (active and inactive), by name. */
    public List<ProductCategory> listCategoriesForCompany(Long companyId) {
        return companyId == null ? List.of() : categoryRepository.findDistinctByCompaniesIdOrderByNameAsc(companyId);
    }

    public List<ProductCategory> findAllCategories() {
        return categoryRepository.findAll();
    }

    public long countCategories() {
        return categoryRepository.count();
    }
}
