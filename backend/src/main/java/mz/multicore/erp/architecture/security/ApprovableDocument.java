package mz.multicore.erp.architecture.security;

/**
 * Port for documents subject to {@link SegregationOfDuties} (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.3). A new
 * approvable document implements it and the rule stays unchanged; entities already inherit the creator from
 * {@link mz.multicore.erp.architecture.BaseEntity}.
 */
public interface ApprovableDocument {

    /** Username of whoever created the document; {@code null} or {@link CreatorStamp#SYSTEM} when there is none. */
    String getCreatedBy();
}
