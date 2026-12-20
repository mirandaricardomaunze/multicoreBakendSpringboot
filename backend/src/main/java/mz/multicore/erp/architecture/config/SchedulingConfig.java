package mz.multicore.erp.architecture.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables cron scheduling ({@code @Scheduled}) in the application, used by the automatic physical
 * backup ({@code ScheduledBackupService}). The job itself only acts when
 * {@code backup.schedule.enabled=true} (desktop/prod profiles, PostgreSQL).
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
