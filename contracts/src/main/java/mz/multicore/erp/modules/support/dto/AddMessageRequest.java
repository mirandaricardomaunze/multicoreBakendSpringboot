package mz.multicore.erp.modules.support.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

/** Nova mensagem numa conversa de assistência. */
public record AddMessageRequest(
        @NotBlank @Size(max = 10_000) String body
) {}
