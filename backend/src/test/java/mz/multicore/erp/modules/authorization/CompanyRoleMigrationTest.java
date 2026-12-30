package mz.multicore.erp.modules.authorization;

import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.CompanyRoleRules;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionCatalog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.Connection;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * PC-09: runs the real V190 and V191 scripts, which the suite otherwise never executes (H2 without Flyway), and stores
 * in them what the code can produce. H2 only imitates PostgreSQL; the real one is covered by PostgresSchemaParityHarnessTest.
 */
class CompanyRoleMigrationTest {
    private static final long COMPANY = 1;
    private static final long OTHER_COMPANY = 2;

    private SingleConnectionDataSource dataSource;
    private JdbcTemplate jdbc;

    @BeforeEach
    void migrate() throws SQLException {
        dataSource = new SingleConnectionDataSource("jdbc:h2:mem:company_roles_v190;MODE=PostgreSQL", true);
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE companies (id BIGINT PRIMARY KEY)");
        jdbc.update("INSERT INTO companies (id) VALUES (?), (?)", COMPANY, OTHER_COMPANY);
        runMigration();
    }

    @AfterEach
    void close() {
        dataSource.destroy();
    }

    @Test
    void pc09_storesEveryBaseRoleWithTheWholeCatalogue() {
        for (BuiltInRole baseRole : BuiltInRole.values()) {
            long roleId = insertRole(COMPANY, "From " + baseRole.name(), baseRole.name());
            for (Permission permission : PermissionCatalog.all()) {
                jdbc.update("INSERT INTO company_role_permissions (role_id, permission_key) VALUES (?, ?)",
                        roleId, permission.key());
            }
        }

        assertThat(count("company_role_permissions"))
                .isEqualTo(BuiltInRole.values().length * PermissionCatalog.all().size());
    }

    @Test
    void pc09_acceptsTheLongestNameAndRefusesAnUnknownBaseRole() {
        insertRole(COMPANY, "N".repeat(CompanyRoleRules.MAX_NAME_LENGTH), BuiltInRole.SELLER.name());

        assertThatThrownBy(() -> insertRole(COMPANY, "Unknown base", "SUPERVISOR"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void pc09_nameIsUniqueOnlyWithinTheCompany() {
        insertRole(COMPANY, "Returns seller", BuiltInRole.SELLER.name());
        insertRole(OTHER_COMPANY, "Returns seller", BuiltInRole.SELLER.name());

        assertThatThrownBy(() -> insertRole(COMPANY, "Returns seller", BuiltInRole.MANAGER.name()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void pc09_runningItAgainKeepsTheStoredRoles() throws SQLException {
        insertRole(COMPANY, "Returns seller", BuiltInRole.SELLER.name());

        runMigration();

        assertThat(count("company_roles")).isEqualTo(1);
    }

    @Test
    void pc05_existingUsersKeepTheirBaseRoleAndAnOwnRoleMustExist() throws SQLException {
        jdbc.execute("CREATE TABLE app_user_companies (user_id BIGINT, company_id BIGINT, role VARCHAR(30) NOT NULL)");
        jdbc.update("INSERT INTO app_user_companies (user_id, company_id, role) VALUES (1, ?, 'SELLER')", COMPANY);

        run("V191__user_company_role.sql");

        assertThat(jdbc.queryForMap("SELECT role, company_role_id FROM app_user_companies"))
                .containsEntry("role", "SELLER").containsEntry("company_role_id", null);
        long roleId = insertRole(COMPANY, "Returns seller", BuiltInRole.SELLER.name());
        jdbc.update("UPDATE app_user_companies SET company_role_id = ?", roleId);
        assertThatThrownBy(() -> jdbc.update("UPDATE app_user_companies SET company_role_id = ?", roleId + 1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void runMigration() throws SQLException {
        run("V190__company_roles.sql");
    }

    private void run(String script) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/" + script));
        }
    }

    private long insertRole(long companyId, String name, String baseRole) {
        jdbc.update("INSERT INTO company_roles (company_id, name, base_role, created_at) "
                + "VALUES (?, ?, ?, CURRENT_TIMESTAMP)", companyId, name, baseRole);
        return jdbc.queryForObject("SELECT MAX(id) FROM company_roles", Long.class);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
