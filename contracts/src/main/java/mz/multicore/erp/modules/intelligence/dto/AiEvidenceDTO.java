package mz.multicore.erp.modules.intelligence.dto;

import java.math.BigDecimal;

/** Aggregated metric that supports the assistant's answer. */
public record AiEvidenceDTO(String metric, String label, BigDecimal value, String period) {
}
