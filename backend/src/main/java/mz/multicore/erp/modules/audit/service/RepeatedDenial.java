package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.architecture.events.PermissionDeniedEvent;

/**
 * One refusal ready for the audit trail.
 *
 * @param first       the refusal that opened the minute
 * @param repetitions how many times it was repeated within that minute, not counting the first
 */
record RepeatedDenial(PermissionDeniedEvent first, int repetitions) {

    RepeatedDenial repeated() {
        return new RepeatedDenial(first, repetitions + 1);
    }
}
