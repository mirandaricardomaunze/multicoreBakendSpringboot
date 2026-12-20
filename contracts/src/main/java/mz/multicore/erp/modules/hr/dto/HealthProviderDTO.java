package mz.multicore.erp.modules.hr.dto;

/**
 * Health provider available to assign to an exam.
 *
 * <p>It is a read of the <b>supplier register</b> — a clinic is someone who invoices the company,
 * and creating a second register for it just for HR would duplicate NUIT, contact and payment
 * history. What HR shows is the filtered list, not a copy of it.
 */
public record HealthProviderDTO(Long id, String name, String taxId) {}
