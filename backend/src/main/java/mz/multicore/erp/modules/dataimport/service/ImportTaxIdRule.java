package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.validation.TaxIdValidator;
import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;

import java.util.Optional;

/**
 * The same NUIT check that manual registration performs before saving (IMPORTACAO_DADOS_SPEC §3.3),
 * translated into a row {@code ERRO}. Pure class, shared by clients and suppliers.
 */
final class ImportTaxIdRule {

    private ImportTaxIdRule() {
    }

    static Optional<ImportRowDTO> violation(int lineNumber, String taxId, String column) {
        try {
            TaxIdValidator.validate(taxId);
            return Optional.empty();
        } catch (BusinessRuleException invalidTaxId) {
            return Optional.of(ImportRowDTO.error(lineNumber, column, invalidTaxId.getMessage()));
        }
    }
}
