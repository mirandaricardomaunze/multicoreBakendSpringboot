package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.modules.fiscal.dto.FiscalSalesExportDTO;
import mz.multicore.erp.modules.fiscal.dto.SaftValidationResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.time.LocalDate;
import java.util.List;

/**
 * Validates the SAF-T sales export against the <b>official XSD</b> (path in {@code fiscal.saft.xsd-path}).
 * The export follows the SAF-T <i>structure</i> but is only <b>certifiable</b> once validated against the AT-MZ
 * XSD — this service closes that step as soon as the XSD is provided. See {@code docs/FISCAL_SAFT_VALIDACAO_SPEC.md}.
 */
@Service
public class SaftValidationService {

    private final FiscalSalesExportService fiscalSalesExportService;
    private final String xsdPath;

    public SaftValidationService(FiscalSalesExportService fiscalSalesExportService,
                                 @Value("${fiscal.saft.xsd-path:}") String xsdPath) {
        this.fiscalSalesExportService = fiscalSalesExportService;
        this.xsdPath = xsdPath;
    }

    /** Generates the period's export and validates it against the configured XSD. */
    @Transactional(readOnly = true)
    public SaftValidationResult validateSalesExport(Long companyId, LocalDate from, LocalDate to) {
        FiscalSalesExportDTO export = fiscalSalesExportService.exportSales(companyId, from, to);
        return validateXml(export.xml());
    }

    /** Valida um XML SAF-T já gerado contra a XSD configurada. */
    public SaftValidationResult validateXml(String xml) {
        if (xsdPath == null || xsdPath.isBlank()) {
            return new SaftValidationResult(false, false, List.of(),
                    "XSD não configurada. Defina 'fiscal.saft.xsd-path' com a XSD oficial da AT-MZ para validar/certificar.");
        }
        File xsd = new File(xsdPath.trim());
        if (!xsd.isFile()) {
            return new SaftValidationResult(false, false, List.of(),
                    "XSD não encontrada em: " + xsdPath);
        }
        try {
            List<String> errors = SaftXsdValidator.validate(xml, xsd);
            boolean valid = errors.isEmpty();
            return new SaftValidationResult(true, valid, errors,
                    valid ? "SAF-T válido face à XSD." : DisplayCounts.of(errors.size(), "erro", "erros") + " de validação.");
        } catch (Exception e) {
            return new SaftValidationResult(true, false, List.of(String.valueOf(e.getMessage())),
                    "Falha ao validar contra a XSD: " + e.getMessage());
        }
    }
}
