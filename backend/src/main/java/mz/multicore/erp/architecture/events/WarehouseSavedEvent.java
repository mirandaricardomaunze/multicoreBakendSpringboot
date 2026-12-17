package mz.multicore.erp.architecture.events;

/**
 * A warehouse was created or changed (name, number, status).
 *
 * <p><b>Why an event and not a direct call:</b> accounting already depends on inventory (stock
 * valuation); if inventory called accounting to create the warehouse's cost centre, it would close a cycle between the
 * two modules. Same pattern as {@link SaleRegisteredEvent}.
 *
 * <p>Spring's {@code @EventListener}s run synchronously and in the <b>same transaction</b>: the warehouse is not
 * saved without its cost centre (docs/CENTROS_CUSTO_ORCAMENTO_SPEC.md §3.1, CC-02).
 *
 * @param warehouseId     warehouse saved
 * @param companyId       company that owns the warehouse
 * @param warehouseNumber warehouse number/code (may be missing)
 * @param name            warehouse name
 * @param active          warehouse status
 */
public record WarehouseSavedEvent(Long warehouseId, Long companyId, String warehouseNumber, String name,
                                  boolean active) {}
