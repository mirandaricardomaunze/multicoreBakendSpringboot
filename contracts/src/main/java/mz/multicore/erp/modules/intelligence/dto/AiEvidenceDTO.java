package mz.multicore.erp.modules.intelligence.dto;


import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Aggregated metric that supports the assistant's answer. */
public record AiEvidenceDTO(@Size(max = 255) String metric, @Size(max = 255) String label, BigDecimal value, @Size(max = 255) String period) {
}
