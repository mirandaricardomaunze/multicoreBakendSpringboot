package mz.multicore.erp.architecture;

import mz.multicore.erp.MulticoreApplication;
import mz.multicore.erp.modules.quality.dto.AssignmentStatus;
import mz.multicore.erp.modules.quality.repository.EquipmentRepository;
import mz.multicore.erp.modules.quality.repository.WorkerEquipmentAssignmentRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.sql.DriverManager;

import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Queries that only fail on PostgreSQL (production) and pass on H2 (development and the other tests): an untyped
 * null parameter or a paged JOIN FETCH without a count query. Runs inside scripts/verify-backup-restore.ps1,
 * against the temporary instance it creates. See docs/POSTGRES_QUERY_PARITY.md.
 */
@EnabledIfEnvironmentVariable(named = "MULTICORE_RESTORE_TEST_PORT", matches = "[0-9]+")
class PostgresQueryParityHarnessTest {

    private static final String DATABASE = "multicore_query_parity";
    private static ConfigurableApplicationContext application;

    @BeforeAll
    static void boot() throws Exception {
        String baseUrl = "jdbc:postgresql://127.0.0.1:" + System.getenv("MULTICORE_RESTORE_TEST_PORT") + "/";
        try (var connection = DriverManager.getConnection(baseUrl + "postgres", "restore_test", "");
             var statement = connection.createStatement()) {
            statement.executeUpdate("DROP DATABASE IF EXISTS " + DATABASE);
            statement.executeUpdate("CREATE DATABASE " + DATABASE);
        }
        application = new SpringApplicationBuilder(MulticoreApplication.class).run(
                "--server.address=127.0.0.1", "--server.port=0", "--spring.main.headless=true",
                "--spring.datasource.url=" + baseUrl + DATABASE, "--spring.datasource.username=restore_test",
                "--spring.datasource.password=", "--spring.datasource.driver-class-name=org.postgresql.Driver",
                "--spring.jpa.hibernate.ddl-auto=validate", "--spring.flyway.enabled=true",
                "--spring.h2.console.enabled=false", "--backup.schedule.enabled=false",
                "--app.seed-demo-data=false", "--app.superadmin.password=",
                "--logging.level.root=WARN", "--logging.level.org.hibernate.SQL=WARN");
    }

    @AfterAll
    static void close() {
        if (application != null) application.close();
    }

    @Test
    void pq01_qualitySearchesRunWithAndWithoutText() {
        var assignments = application.getBean(WorkerEquipmentAssignmentRepository.class);
        var equipments = application.getBean(EquipmentRepository.class);
        // A full first page, and a later page, make Spring Data run the count query as well.
        var firstPage = PageRequest.of(0, 1, Sort.by("assignedDate").descending());
        var laterPage = PageRequest.of(3, 25, Sort.by("assignedDate").descending());
        var byName = PageRequest.of(3, 25, Sort.by("name"));

        for (String search : new String[]{"", "luva"}) {
            assertThatCode(() -> assignments.searchAssignments(1L, null, null, search, firstPage)).doesNotThrowAnyException();
            assertThatCode(() -> assignments.searchAssignments(1L, AssignmentStatus.ACTIVE, 2L, search, laterPage))
                    .doesNotThrowAnyException();
            assertThatCode(() -> equipments.searchEquipments(1L, search, byName)).doesNotThrowAnyException();
        }
    }
}
