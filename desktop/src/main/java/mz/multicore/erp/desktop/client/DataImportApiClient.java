package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.dataimport.dto.ImportCommitResultDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * HTTP client for CSV import of master data ({@code /api/data-import}, IMPORTACAO_DADOS_SPEC §3.1).
 * {@code entity} is {@code clients}, {@code suppliers} or {@code products}.
 */
@Component
@Profile("desktop")
public class DataImportApiClient {

    private static final String BASE = "/api/data-import/";

    private final DesktopClientFactory clientFactory;

    public DataImportApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /** CSV template of the entity (UTF-8 with BOM, {@code ;}, header only). */
    public byte[] template(String entity) {
        return clientFactory.authenticatedClient().getBytes(BASE + entity + "/template", "text/csv");
    }

    /** Classifies each row of the file without saving anything. */
    public ImportPreviewDTO preview(String entity, byte[] content) {
        return clientFactory.authenticatedClient().postBytes(BASE + entity + "/preview", content, ImportPreviewDTO.class);
    }

    /** Revalidates and saves everything in one transaction; on any error the server refuses and nothing is saved. */
    public ImportCommitResultDTO commit(String entity, String fileName, byte[] content) {
        String query = fileName == null ? "" : "?fileName=" + URLEncoder.encode(fileName, StandardCharsets.UTF_8);
        return clientFactory.authenticatedClient()
                .postBytes(BASE + entity + "/commit" + query, content, ImportCommitResultDTO.class);
    }
}
