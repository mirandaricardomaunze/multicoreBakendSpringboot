package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Products already existing in the system with the file's keys (IMPORTACAO_DADOS_SPEC §4.3): an existing SKU
 * is {@code JÁ EXISTE}; a barcode or reference already used by <em>another</em> product (different SKU) is
 * {@code ERRO}, because all three are unique in the database. Pure class, no Spring.
 */
final class ImportProductKeys {

    private final Set<String> skus = new HashSet<>();
    private final Map<String, String> skuByBarcode = new HashMap<>();
    private final Map<String, String> skuByReference = new HashMap<>();

    ImportProductKeys(List<Product> existing) {
        for (Product product : existing) {
            skus.add(product.getSku());
            if (product.getBarcode() != null) {
                skuByBarcode.put(product.getBarcode(), product.getSku());
            }
            if (product.getReference() != null) {
                skuByReference.put(product.getReference(), product.getSku());
            }
        }
    }

    boolean skuExists(String sku) {
        return skus.contains(sku);
    }

    Optional<ImportRowDTO> foreignBarcode(int lineNumber, String sku, String barcode, String column) {
        return foreign(skuByBarcode, lineNumber, sku, barcode, column, "Código de barras");
    }

    Optional<ImportRowDTO> foreignReference(int lineNumber, String sku, String reference, String column) {
        return foreign(skuByReference, lineNumber, sku, reference, column, "Referência");
    }

    private static Optional<ImportRowDTO> foreign(Map<String, String> skuByKey, int lineNumber, String sku,
                                                  String key, String column, String label) {
        String owner = key == null ? null : skuByKey.get(key);
        if (owner == null || owner.equals(sku)) {
            return Optional.empty();
        }
        return Optional.of(ImportRowDTO.error(lineNumber, column,
                label + " " + key + " já pertence ao artigo " + owner + "."));
    }
}
