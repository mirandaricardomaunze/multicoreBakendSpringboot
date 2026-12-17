package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.comercial.dto.ReprintAuthorizationRequest;
import mz.multicore.erp.modules.printing.dto.DocumentPrintStatusDTO;
import mz.multicore.erp.modules.printing.dto.SensitiveDocumentType;
import mz.multicore.erp.modules.printing.dto.TableExportRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * HTTP client for generic printouts ({@code /api/print}).
 *
 * <p>Currently serves the export of listings: the desktop sends what is on screen and receives the PDF already
 * with the company header — which only the server knows.</p>
 */
@Component
@Profile("desktop")
public class PrintApiClient {

    private final DesktopClientFactory clientFactory;

    public PrintApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /** Call <b>off the EDT</b>: it is network. */
    public byte[] renderTable(Long companyId, TableExportRequest request) {
        return clientFactory.authenticatedClient()
                .postForBytes("/api/print/table?companyId=" + companyId, request);
    }

    /** Issues the Official Depreciation and Amortisation Map (Modelo 22 Anexo D - Mozambique). */
    public byte[] renderAssetDepreciationMap(Long companyId, Integer fiscalYear) {
        String url = "/api/print/asset-depreciation-map?companyId=" + companyId
                + (fiscalYear != null ? "&fiscalYear=" + fiscalYear : "");
        return clientFactory.authenticatedClient().getBytes(url);
    }

    /** Issues the Valued Inventory Book at Year End (Código Comercial and PGC-NIRF). */
    public byte[] renderValuedInventoryBook(Long companyId, Integer fiscalYear) {
        String url = "/api/print/valued-inventory-book?companyId=" + companyId
                + (fiscalYear != null ? "&fiscalYear=" + fiscalYear : "");
        return clientFactory.authenticatedClient().getBytes(url);
    }

    /** Consultar antes de imprimir; nunca chamar no EDT. */
    public DocumentPrintStatusDTO getPrintStatus(SensitiveDocumentType type, Long documentId) {
        return clientFactory.authenticatedClient().get(
                "/api/print/status/" + type.name() + "/" + documentId,
                DocumentPrintStatusDTO.class);
    }

    /** Status of a page of documents, used by the traceability columns. */
    public java.util.List<DocumentPrintStatusDTO> getPrintStatuses(
            SensitiveDocumentType type, java.util.List<Long> documentIds) {
        if (documentIds == null || documentIds.isEmpty()) return java.util.List.of();
        String ids = documentIds.stream().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(","));
        return clientFactory.authenticatedClient().getList(
                "/api/print/status/" + type.name() + "?ids=" + ids,
                DocumentPrintStatusDTO.class);
    }

    /** Authorised reprint; the credentials are used by the server and never persisted. */
    public byte[] reprint(SensitiveDocumentType type, Long documentId,
                          ReprintAuthorizationRequest request) {
        return clientFactory.authenticatedClient().postForBytes(
                "/api/print/" + type.name() + "/" + documentId + "/reprint", request);
    }
}
