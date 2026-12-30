package mz.multicore.erp.modules.authorization.service;

import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO.PermissionActionDTO;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO.PermissionAreaDTO;
import mz.multicore.erp.modules.authorization.model.PermissionAction;
import mz.multicore.erp.modules.authorization.model.PermissionArea;
import org.springframework.stereotype.Service;

import java.util.Arrays;

/** Describes the permission catalogue to the screens, so that no screen keeps its own copy of areas and texts. */
@Service
public class PermissionMatrixService {

    public PermissionMatrixDTO describe() {
        PermissionGuard.requireAdmin("consultar os perfis");
        return new PermissionMatrixDTO(
                Arrays.stream(PermissionAction.values())
                        .map(action -> new PermissionActionDTO(action.key(), action.label())).toList(),
                Arrays.stream(PermissionArea.values()).map(PermissionMatrixService::toRow).toList());
    }

    private static PermissionAreaDTO toRow(PermissionArea area) {
        return new PermissionAreaDTO(area.key(), area.label(),
                area.actions().stream().map(PermissionAction::key).toList(), area.isAdministratorOnly());
    }
}
