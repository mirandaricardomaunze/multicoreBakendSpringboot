package mz.multicore.erp.modules.comercial.dto;

/**
 * Whether the sales lists of the current user hold only the documents they created
 * (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7): the screens show a notice, and never filter by themselves.
 */
public record DocumentScopeDTO(boolean ownOnly) {}
