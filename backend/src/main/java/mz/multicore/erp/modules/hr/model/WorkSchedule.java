package mz.multicore.erp.modules.hr.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Work schedule: how many hours are expected on each day of the week. See
 * docs/RH_COMPLETO_SPEC.md §B2.
 *
 * <p>It is <b>this</b> that turns entries into attendance. Without a schedule, "worked 6 hours" says
 * nothing; it could be one hour short or two over. The schedule says what was expected,
 * and it is by difference from it that lateness, overtime and absence arise.
 */
@Entity
@Table(name = "work_schedules")
@Getter
@Setter
public class WorkSchedule extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "monday_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal mondayHours = new BigDecimal("8.00");
    @Column(name = "tuesday_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal tuesdayHours = new BigDecimal("8.00");
    @Column(name = "wednesday_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal wednesdayHours = new BigDecimal("8.00");
    @Column(name = "thursday_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal thursdayHours = new BigDecimal("8.00");
    @Column(name = "friday_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal fridayHours = new BigDecimal("8.00");
    /** Zero means a rest day, and that is what makes an hour worked on it special. */
    @Column(name = "saturday_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal saturdayHours = BigDecimal.ZERO;
    @Column(name = "sunday_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal sundayHours = BigDecimal.ZERO;

    /**
     * Expected start time. Without it lateness cannot be calculated: "arrived late" only exists against
     * an expectation, and hours/day alone do not say when work starts.
     */
    @Column(name = "expected_start_time", nullable = false)
    private LocalTime expectedStartTime = LocalTime.of(8, 0);

    /** Minutes of lateness still tolerated. Above this, it is recorded lateness. */
    @Column(name = "late_tolerance_minutes", nullable = false)
    private int lateToleranceMinutes = 10;

    /**
     * Night work window. It is deliberately <b>data</b> and not a constant in the code: the interval
     * varies with the applicable convention, and the value to use must be confirmed with the company's
     * accountant (see §6 of the spec). What the system guarantees is the counting, not the choice of interval.
     */
    @Column(name = "night_start", nullable = false)
    private LocalTime nightStart = LocalTime.of(20, 0);
    @Column(name = "night_end", nullable = false)
    private LocalTime nightEnd = LocalTime.of(6, 0);

    /** Horas esperadas num dia da semana. Zero = dia de descanso. */
    public BigDecimal expectedHours(DayOfWeek day) {
        return switch (day) {
            case MONDAY -> mondayHours;
            case TUESDAY -> tuesdayHours;
            case WEDNESDAY -> wednesdayHours;
            case THURSDAY -> thursdayHours;
            case FRIDAY -> fridayHours;
            case SATURDAY -> saturdayHours;
            case SUNDAY -> sundayHours;
        };
    }

    /**
     * A day with no work scheduled. <b>Single source</b> of the question: it is what distinguishes normal
     * overtime from an hour worked on a rest day, which the law treats differently.
     */
    public boolean isRestDay(DayOfWeek day) {
        return expectedHours(day).signum() == 0;
    }

    /** The hour falls within the night window (which may cross midnight). */
    public boolean isNightHour(LocalTime time) {
        if (time == null) return false;
        if (nightStart.isBefore(nightEnd)) {
            return !time.isBefore(nightStart) && time.isBefore(nightEnd);
        }
        // Window crossing midnight: 20:00→06:00 means "after 20:00" or "before 06:00".
        return !time.isBefore(nightStart) || time.isBefore(nightEnd);
    }
}
