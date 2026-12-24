package mz.multicore.erp.modules.publicapi.dto;


import jakarta.validation.constraints.Size;
import mz.multicore.erp.modules.publicapi.model.ApiKeyPermission;

import java.util.Set;

/** ADMIN request to create a public API key with a name (e.g. "Loja online") and its permissions. */
public record CreateApiKeyRequest(@Size(max = 255) String name, @Size(max = 2_000) Set<ApiKeyPermission> permissions) {
}
