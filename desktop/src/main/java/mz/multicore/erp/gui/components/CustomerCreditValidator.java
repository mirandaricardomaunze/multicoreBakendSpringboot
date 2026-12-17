package mz.multicore.erp.gui.components;

import mz.multicore.erp.modules.comercial.dto.ClientDTO;

import java.math.BigDecimal;

/**
 * Validador canónico de disponibilidade de crédito e risco de cliente.
 */
public final class CustomerCreditValidator {

    public enum CreditCheckStatus {
        APPROVED("Crédito aprovado"),
        BLOCKED_OVERDUE("Bloqueado: cliente possui faturas em mora vencidas"),
        BLOCKED_LIMIT_EXCEEDED("Bloqueado: limite de crédito excedido"),
        NO_CREDIT_ALLOWED("Cliente sem autorização para vendas a crédito");

        private final String message;
        CreditCheckStatus(String message) { this.message = message; }
        public String getMessage() { return message; }
    }

    public record CreditAssessment(
            CreditCheckStatus status,
            BigDecimal creditLimit,
            BigDecimal currentDebt,
            BigDecimal availableCredit,
            String details
    ) {
        public boolean isApproved() {
            return status == CreditCheckStatus.APPROVED;
        }
    }

    private CustomerCreditValidator() {}

    /**
     * Evaluates eligibility to grant credit for a new sale/order.
     *
     * @param creditLimit credit limit assigned to the customer (may be null if unlimited)
     * @param currentDebt customer's current total outstanding debt
     * @param newAmount amount of the new credit document to be issued
     * @param hasOverdue flag indicating whether there are overdue invoices in arrears
     * @return detailed assessment with status and balances
     */
    public static CreditAssessment evaluate(
            BigDecimal creditLimit,
            BigDecimal currentDebt,
            BigDecimal newAmount,
            boolean hasOverdue
    ) {
        BigDecimal debt = currentDebt != null ? currentDebt : BigDecimal.ZERO;
        BigDecimal amount = newAmount != null ? newAmount : BigDecimal.ZERO;

        if (hasOverdue) {
            BigDecimal available = creditLimit != null ? creditLimit.subtract(debt) : BigDecimal.ZERO;
            return new CreditAssessment(
                    CreditCheckStatus.BLOCKED_OVERDUE,
                    creditLimit, debt, available,
                    "Cliente tem faturas pendentes fora do prazo. Regularize os pagamentos em atraso antes de conceder novo crédito."
            );
        }

        if (creditLimit == null) {
            // Sem limite configurado = crédito flexível/ilimitado
            return new CreditAssessment(
                    CreditCheckStatus.APPROVED,
                    null, debt, BigDecimal.valueOf(Double.MAX_VALUE),
                    "Cliente com crédito flexível sem teto restritivo."
            );
        }

        if (creditLimit.compareTo(BigDecimal.ZERO) <= 0) {
            return new CreditAssessment(
                    CreditCheckStatus.NO_CREDIT_ALLOWED,
                    creditLimit, debt, BigDecimal.ZERO,
                    "Cliente configurado exclusivamente para pronto pagamento (limite de crédito 0,00 MT)."
            );
        }

        BigDecimal available = creditLimit.subtract(debt);
        BigDecimal projectedDebt = debt.add(amount);

        if (projectedDebt.compareTo(creditLimit) > 0) {
            return new CreditAssessment(
                    CreditCheckStatus.BLOCKED_LIMIT_EXCEEDED,
                    creditLimit, debt, available,
                    String.format("Limite de crédito excedido. Limite: %,.2f MT | Dívida actual: %,.2f MT | Disponível: %,.2f MT | Requerido: %,.2f MT.",
                            creditLimit, debt, available, amount)
            );
        }

        return new CreditAssessment(
                CreditCheckStatus.APPROVED,
                creditLimit, debt, available.subtract(amount),
                "Crédito disponível suficiente."
        );
    }

    /**
     * Preliminary validation in the interface before submitting a credit sale.
     * @param client selected customer (may be null)
     * @param saleAmount sale amount
     */
    public static CreditAssessment validateCreditPreFlight(ClientDTO client, BigDecimal saleAmount) {
        if (client == null) {
            return new CreditAssessment(
                    CreditCheckStatus.NO_CREDIT_ALLOWED,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    "Vendas a crédito exigem a selecção de um cliente registado."
            );
        }
        if (client.creditLimit() != null && client.creditLimit().compareTo(BigDecimal.ZERO) <= 0) {
            return new CreditAssessment(
                    CreditCheckStatus.NO_CREDIT_ALLOWED,
                    client.creditLimit(), BigDecimal.ZERO, BigDecimal.ZERO,
                    "O cliente '" + client.name() + "' não tem autorização para vendas a crédito (limite de 0,00 MT)."
            );
        }
        return evaluate(client.creditLimit(), BigDecimal.ZERO, saleAmount, false);
    }
}
