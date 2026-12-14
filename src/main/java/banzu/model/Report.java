package banzu.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * The three BanZu reports (US7, US13), as small read-only records.
 * ReportRepository fills them from the database; the report screen only shows them.
 */
public final class Report {

    /** Kind of summary line: a supervisor let a card fill up twice this week. */
    public static final String OVERRIDE = "OVERRIDE";

    /** Kind of summary line: a blocked or unknown card was tapped and refused. */
    public static final String FLAG = "FLAG";

    // Only the records below are used, never a Report object itself.
    private Report() {
    }

    /**
     * One line of the supervisor's daily summary (US7, TC5).
     *
     * @param time     when it happened
     * @param cardID   the card that was tapped
     * @param workerId the worker on shift
     * @param kind     OVERRIDE or FLAG
     * @param reason   the supervisor's reason, or why the card was refused
     */
    public record SummaryLine(LocalDateTime time, String cardID, int workerId,
                              String kind, String reason) {
    }

    /**
     * Money and speed for one station on one day: the daily money report (US13, TC8).
     *
     * @param stationId     the station
     * @param date          the day
     * @param totalIqd      all the money taken that day
     * @param fillUpCount   how many fill-ups there were
     * @param averageScanMs average time from tap to save, in milliseconds
     */
    public record DailyMoney(int stationId, LocalDate date, int totalIqd,
                             int fillUpCount, double averageScanMs) {
    }

    /**
     * One station's line in the monthly government report (US7).
     *
     * @param stationId   the station
     * @param stationName the station's name
     * @param totalLitres all the fuel it gave out that month
     * @param totalIqd    all the money it took that month; a long, because a busy month
     *                    can pass int's limit of about 2.1 billion IQD
     */
    public record StationTotal(int stationId, String stationName, double totalLitres, long totalIqd) {
    }
}
