package mz.multicore.erp.modules.authorization.dto;

import java.util.List;

/**
 * Rows and columns of the permission matrix (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.6), in the order to show them.
 * The permission of a cell is {@code area.key + "." + action.key}.
 */
public record PermissionMatrixDTO(List<PermissionActionDTO> actions, List<PermissionAreaDTO> areas) {

    /** A column. */
    public record PermissionActionDTO(String key, String label) {
    }

    /**
     * A row.
     *
     * @param actions           keys of the actions that exist in the area; the other cells are empty
     * @param administratorOnly whether switching it on in a company role opens nothing
     */
    public record PermissionAreaDTO(String key, String label, List<String> actions, boolean administratorOnly) {
    }
}
