package mz.multicore.erp.modules.portal.dto;

import java.time.LocalDateTime;

/** Open POS till: current operator and since when (the session does not yet store the store, SPEC §3.3). */
public record PortalOpenTillDTO(Long sessionId, String operator, LocalDateTime openedAt) {}
