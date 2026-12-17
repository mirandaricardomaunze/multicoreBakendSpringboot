package mz.multicore.erp.modules.dataimport.controller;

import mz.multicore.erp.modules.dataimport.dto.ImportCommitResultDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportTemplateDTO;
import mz.multicore.erp.modules.dataimport.service.DataImportService;
import mz.multicore.erp.modules.dataimport.service.DataImportTemplateService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * CSV import of master data and opening balances (IMPORTACAO_DADOS_SPEC §3.1, §5); ADMIN only (see
 * {@code ApiRolePolicy}).
 * The file arrives as a binary body ({@code application/octet-stream} or {@code text/csv}).
 */
@RestController
@RequestMapping("/api/data-import")
public class DataImportController {

    private static final MediaType TEXT_CSV = MediaType.parseMediaType("text/csv; charset=UTF-8");
    private static final String CSV_UPLOAD = "text/csv";

    private final DataImportTemplateService templateService;
    private final DataImportService importService;

    public DataImportController(DataImportTemplateService templateService, DataImportService importService) {
        this.templateService = templateService;
        this.importService = importService;
    }

    /**
     * Modelo CSV da entidade ({@code clients}, {@code suppliers}, {@code products}, {@code opening-stock},
     * {@code opening-receivables}, {@code opening-payables}).
     */
    @GetMapping("/{entity}/template")
    public ResponseEntity<byte[]> template(@PathVariable String entity) {
        ImportTemplateDTO template = templateService.template(entity);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + template.fileName() + "\"")
                .contentType(TEXT_CSV)
                .body(template.content());
    }

    /** Classifies each row of the file without saving anything. */
    @PostMapping(value = "/{entity}/preview", consumes = {MediaType.APPLICATION_OCTET_STREAM_VALUE, CSV_UPLOAD})
    public ResponseEntity<ImportPreviewDTO> preview(@PathVariable String entity, @RequestBody byte[] content) {
        return ResponseEntity.ok(importService.preview(entity, content));
    }

    /**
     * Revalidates and saves everything in a single transaction; on any error it rejects the file and saves nothing.
     * {@code fileName} is the name of the file chosen by the user, used only for the audit trail.
     */
    @PostMapping(value = "/{entity}/commit", consumes = {MediaType.APPLICATION_OCTET_STREAM_VALUE, CSV_UPLOAD})
    public ResponseEntity<ImportCommitResultDTO> commit(@PathVariable String entity,
                                                        @RequestParam(required = false) String fileName,
                                                        @RequestBody byte[] content) {
        return ResponseEntity.ok(importService.commit(entity, fileName, content));
    }
}
