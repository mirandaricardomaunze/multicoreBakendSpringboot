package mz.multicore.erp.modules.comercial.controller;

import mz.multicore.erp.modules.comercial.dto.DocumentScopeDTO;
import mz.multicore.erp.modules.comercial.service.DocumentScopeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/comercial/document-scope")
public class DocumentScopeController {

    private final DocumentScopeService documentScopeService;

    public DocumentScopeController(DocumentScopeService documentScopeService) {
        this.documentScopeService = documentScopeService;
    }

    @GetMapping
    public ResponseEntity<DocumentScopeDTO> current() {
        return ResponseEntity.ok(documentScopeService.current());
    }
}
