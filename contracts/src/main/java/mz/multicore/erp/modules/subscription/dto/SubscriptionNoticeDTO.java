package mz.multicore.erp.modules.subscription.dto;

/**
 * Resultado do aviso do plano enviado por email à empresa cliente. {@code recipient} é o endereço
 * usado (null quando a empresa não tem nenhum); {@code message} vai tal como está para o superadmin.
 */
public record SubscriptionNoticeDTO(
        boolean sent,
        String recipient,
        String message
) {}
