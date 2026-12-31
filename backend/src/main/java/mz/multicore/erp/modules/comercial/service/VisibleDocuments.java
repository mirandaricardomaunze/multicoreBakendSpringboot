package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.OwnDocumentsGuard;
import mz.multicore.erp.architecture.security.OwnDocumentsScope;
import mz.multicore.erp.modules.company.model.Company;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Limits customer orders and invoices to the ones the current user may see
 * (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7).
 */
final class VisibleDocuments {

    private VisibleDocuments() {
    }

    /** Document of the active company; one the current user may not see is as good as missing. */
    static <T extends BaseEntity> T require(Optional<T> found, Function<T, Company> company) {
        T document = found.orElseThrow(OwnDocumentsGuard::notFound);
        CurrentUserContext.requireCompany(company.apply(document).getId());
        OwnDocumentsGuard.requireVisible(document.getCreatedBy());
        return document;
    }

    /** Whether the current user may see this document; one they may not see must answer like a missing one. */
    static boolean isVisible(BaseEntity document) {
        return OwnDocumentsGuard.scope().includes(document.getCreatedBy());
    }

    static <T extends BaseEntity> List<T> of(List<T> documents) {
        OwnDocumentsScope scope = OwnDocumentsGuard.scope();
        return documents.stream().filter(document -> scope.includes(document.getCreatedBy())).toList();
    }

    /** Pages are filtered by the database, so that their totals count only what the user sees. */
    static <T extends BaseEntity> Page<T> page(Supplier<Page<T>> everything, Function<String, Page<T>> ofCreator) {
        OwnDocumentsScope scope = OwnDocumentsGuard.scope();
        return scope.includesEverything() ? everything.get() : ofCreator.apply(scope.ownCreator());
    }
}
