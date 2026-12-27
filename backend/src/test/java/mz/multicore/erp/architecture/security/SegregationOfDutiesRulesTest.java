package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.exception.PermissionDeniedException;
import mz.multicore.erp.architecture.exception.SelfApprovalDeniedException;
import mz.multicore.erp.architecture.security.CurrentUserContext.UserSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * SD-02 (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.2): whoever creates a document does not approve it, except an
 * administrator. SD-07 (§3.3): a new approvable document joins the rule by implementing {@link ApprovableDocument}.
 * Exercises the pure rule, without Spring, HTTP or a database.
 */
class SegregationOfDutiesRulesTest {

    private static final String CREATOR = "maria.gestora";
    private static final UserSession CREATOR_AS_MANAGER = new UserSession(CREATOR, "MANAGER");
    private static final UserSession OTHER_MANAGER = new UserSession("joao.gestor", "MANAGER");
    private static final UserSession CREATOR_AS_ADMIN = new UserSession(CREATOR, "ADMIN");

    @Test
    void creatorWhoIsNotAdministratorIsRefusedWithTheSpecMessage() {
        assertThat(SegregationOfDuties.mayApprove(CREATOR, CREATOR_AS_MANAGER)).isFalse();
        assertThatThrownBy(() -> SegregationOfDuties.requireMayApprove(CREATOR, CREATOR_AS_MANAGER))
                .isInstanceOf(PermissionDeniedException.class)
                .hasMessage("Sem permissão. Não pode aprovar um documento que criou. "
                        + "Peça a outro Gestor ou a um Administrador.");
    }

    @Test
    void anotherManagerApproves() {
        assertAllowed(CREATOR, OTHER_MANAGER);
    }

    @Test
    void administratorAlwaysApproves() {
        assertAllowed(CREATOR, CREATOR_AS_ADMIN);
        assertAllowed("joao.gestor", CREATOR_AS_ADMIN);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "SYSTEM"})
    void legacyDocumentWithoutRealCreatorIsApprovable(String creator) {
        assertAllowed(creator, OTHER_MANAGER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"MARIA.GESTORA", " maria.gestora "})
    void spellingOfTheUsernameDoesNotBypassTheRule(String creator) {
        assertThat(SegregationOfDuties.mayApprove(creator, CREATOR_AS_MANAGER)).isFalse();
    }

    @Test
    void newApprovableDocumentJoinsTheRuleOnlyByImplementingThePort() {
        NewApprovableDocument document = new NewApprovableDocument();
        document.setCreatedBy(CREATOR);

        assertThatThrownBy(() -> SegregationOfDuties.requireMayApprove(document, CREATOR_AS_MANAGER))
                .isInstanceOf(SelfApprovalDeniedException.class);
        assertThatCode(() -> SegregationOfDuties.requireMayApprove(document, OTHER_MANAGER))
                .doesNotThrowAnyException();
        assertThatCode(() -> SegregationOfDuties.requireMayApprove(document, CREATOR_AS_ADMIN))
                .doesNotThrowAnyException();
    }

    private static void assertAllowed(String creator, UserSession approver) {
        assertThat(SegregationOfDuties.mayApprove(creator, approver)).isTrue();
        assertThatCode(() -> SegregationOfDuties.requireMayApprove(creator, approver)).doesNotThrowAnyException();
    }

    /** A document type the rule has never heard of; the entity base class already supplies the creator. */
    private static final class NewApprovableDocument extends BaseEntity implements ApprovableDocument {
    }
}
