package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;

/**
 * @param paymentTermsDays agreed payment term, in days (0 = cash payment)
 * @param creditLimit      ceiling on outstanding debt; {@code null} = no limit (free credit)
 * @param loyaltyPoints    points accumulated in the loyalty programme
 * @param code             loyalty card code / internal reference
 */
public record ClientDTO(
    Long id,
    String name,
    String taxId,
    String email,
    String address,
    int paymentTermsDays,
    BigDecimal creditLimit,
    BigDecimal loyaltyPoints,
    String code,
    Long version
) {
    public ClientDTO(Long id, String name, String taxId, String email, String address, int paymentTermsDays, BigDecimal creditLimit, BigDecimal loyaltyPoints, String code) {
        this(id, name, taxId, email, address, paymentTermsDays, creditLimit, loyaltyPoints, code, 0L);
    }

    public ClientDTO(Long id, String name, String taxId, String email, String address, int paymentTermsDays, BigDecimal creditLimit) {
        this(id, name, taxId, email, address, paymentTermsDays, creditLimit, BigDecimal.ZERO, null, 0L);
    }

    public String nuit() { return taxId; }

    @Override
    public String toString() {
        return name != null && !name.isBlank() ? name : "Cliente #" + id;
    }
}
