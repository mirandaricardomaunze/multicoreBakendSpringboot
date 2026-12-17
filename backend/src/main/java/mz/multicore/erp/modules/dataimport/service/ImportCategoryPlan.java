package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.comercial.model.ProductCategory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Categories of a product import (IMPORTACAO_DADOS_SPEC §4.3): the {@code categoria} column is matched
 * by name, ignoring case and accents, among the active company's categories. A non-existent one is not an
 * error: it is recorded as "to be created" — once, with the spelling of the first row — and is only created on confirmation.
 * Pure class: receives the categories of the company already read through the commercial module's port; saves nothing.
 */
final class ImportCategoryPlan {

    private static final int MAX_CODE_LENGTH = 30;

    private final Map<String, ProductCategory> existingByName = new LinkedHashMap<>();
    private final Map<String, String> toCreateByName = new LinkedHashMap<>();

    ImportCategoryPlan(List<ProductCategory> companyCategories) {
        companyCategories.stream()
                .filter(category -> category.getName() != null)
                .forEach(category -> existingByName.putIfAbsent(ImportText.comparisonKey(category.getName()), category));
    }

    /** Company category with this name, if it exists. */
    Optional<ProductCategory> existing(String name) {
        return Optional.ofNullable(existingByName.get(ImportText.comparisonKey(name)));
    }

    /** Records the category of a valid row that does not exist in the company; repeats count once. */
    void requireCreation(String name) {
        String key = ImportText.comparisonKey(name);
        if (!existingByName.containsKey(key)) {
            toCreateByName.putIfAbsent(key, name.strip());
        }
    }

    /**
     * Code of the category created on confirmation: the name without accents, in upper case, with {@code _} in place of
     * spaces and symbols, up to 30 characters ({@code "Lacticínios Frescos"} → {@code LACTICINIOS_FRESCOS}).
     */
    static String codeFor(String name) {
        String code = ImportText.comparisonKey(name).toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (code.isEmpty()) {
            code = "CATEGORIA";
        }
        return code.length() > MAX_CODE_LENGTH ? code.substring(0, MAX_CODE_LENGTH) : code;
    }

    /** Names to create on confirmation, in the order they appear in the file. */
    List<String> toCreate() {
        return List.copyOf(toCreateByName.values());
    }
}
