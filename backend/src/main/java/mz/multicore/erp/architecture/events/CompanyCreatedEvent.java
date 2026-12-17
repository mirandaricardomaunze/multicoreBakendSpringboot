package mz.multicore.erp.architecture.events;

/** Fact emitted when a new company joins the platform. */
public record CompanyCreatedEvent(Long companyId) {}
