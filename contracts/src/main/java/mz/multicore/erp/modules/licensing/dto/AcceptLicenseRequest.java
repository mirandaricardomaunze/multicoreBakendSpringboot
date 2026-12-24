package mz.multicore.erp.modules.licensing.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

public record AcceptLicenseRequest(
        @NotBlank @Size(max = 255) String version,
        @NotBlank @Size(max = 64) String sha256,
        @AssertTrue(message = "Confirme que possui poderes para representar a empresa.") boolean authorizedRepresentative,
        @NotBlank @Size(max = 20_000) String declaration
) {
}
