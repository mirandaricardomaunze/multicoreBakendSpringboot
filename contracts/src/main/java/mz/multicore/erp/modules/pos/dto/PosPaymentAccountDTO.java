package mz.multicore.erp.modules.pos.dto;

import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;

/**
 * A treasury account the POS can send a card, transfer or mobile-money payment to. Name and type only: the balance
 * is management's, and a seller must still be able to pick the account to finish a sale.
 */
public record PosPaymentAccountDTO(Long id, String name, TreasuryAccountType accountType) {}
