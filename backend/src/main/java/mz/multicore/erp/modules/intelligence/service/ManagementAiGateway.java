package mz.multicore.erp.modules.intelligence.service;

import java.util.Optional;

/** Port to an external model. Never receives entities, tenant identifiers or PII. */
public interface ManagementAiGateway {
    Optional<String> answer(String question, ManagementAiContext context);
}
