package mz.multicore.erp.modules.pos.model;

/**
 * Payment methods accepted at the POS.
 * Electronic methods (CARD, BANK_TRANSFER, MPESA, EMOLA) go directly to the treasury
 * (not the cash drawer) and store the transaction reference.
 */
public enum PaymentMethod {
    CASH,            // Dinheiro
    CARD,            // Cartão (POS bancário)
    BANK_TRANSFER,   // Transferência
    MPESA,           // M-Pesa (Vodacom)
    EMOLA,           // e-Mola (Movitel)
    CREDIT,          // Fiado — cliente paga depois
    STORE_CREDIT     // Vale de compras / saldo gerado em devolução (Store Credit)
}
