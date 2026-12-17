package mz.multicore.erp.modules.portal.dto;

import java.math.BigDecimal;

/** Sales made by a store/warehouse today and in the current month. */
public record PortalStoreSalesDTO(String store, BigDecimal today, BigDecimal month) {}
