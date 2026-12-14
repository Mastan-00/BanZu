package banzu.model;

import banzu.data.ReportRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

/**
 * The supervisor's three reports (US7, US13). It checks what the supervisor picked,
 * asks ReportRepository for the numbers, and turns the monthly report into a CSV
 * file for the government. It never runs SQL itself.
 */
public class ReportService {

    /** Our 5 stations are numbered 1 to 5 (sample data). */
    public static final int FIRST_STATION = 1;
    public static final int LAST_STATION = 5;

    static final String MSG_NO_STATION =
            "Please choose a station from " + FIRST_STATION + " to " + LAST_STATION + ".";
    static final String MSG_NO_DATE = "Please choose a day.";
    static final String MSG_FUTURE_DAY = "That day hasn't happened yet.";
    static final String MSG_FUTURE_MONTH = "That month hasn't started yet.";

    /** First line of the government CSV file. */
    static final String CSV_HEADER = "station_id,station_name,total_litres,total_iqd";

    private final ReportRepository reports;
    private final Clock clock; // tests pass a fixed clock so "today" is whatever day we want

    /**
     * Makes the service with the real clock.
     *
     * @param reports where the numbers come from
     */
    public ReportService(ReportRepository reports) {
        this(reports, Clock.systemDefaultZone());
    }

    /**
     * Makes the service with a chosen clock, for tests.
     *
     * @param reports where the numbers come from
     * @param clock   says what "today" is
     */
    public ReportService(ReportRepository reports, Clock clock) {
        this.reports = reports;
        this.clock = clock;
    }

    /**
     * Every override and refused tap at one station on one day (US7, TC5).
     *
     * @param stationId the station, 1 to 5
     * @param date      the day, today or earlier
     * @return the lines, oldest first; empty on a quiet day
     * @throws IllegalArgumentException if the station or day isn't allowed
     */
    public List<Report.SummaryLine> dailySummary(int stationId, LocalDate date) {
        requireStation(stationId);
        requirePastDay(date);
        return reports.findDailySummary(stationId, date);
    }

    /**
     * Money, number of fill-ups and average scan time for one station on one day (US13, TC8).
     *
     * @param stationId the station, 1 to 5
     * @param date      the day, today or earlier
     * @return the totals; all 0 on a day with no fill-ups
     * @throws IllegalArgumentException if the station or day isn't allowed
     */
    public Report.DailyMoney dailyMoney(int stationId, LocalDate date) {
        requireStation(stationId);
        requirePastDay(date);
        return reports.findDailyMoney(stationId, date);
    }

    /**
     * Litres and IQD per station for one month: the government report (US7).
     *
     * @param month this month or earlier
     * @return one line per station, including stations with 0
     * @throws IllegalArgumentException if the month is missing or hasn't started
     */
    public List<Report.StationTotal> monthlyTotals(YearMonth month) {
        requirePastMonth(month);
        return reports.findMonthlyTotals(month);
    }

    /**
     * The government report as CSV text: a header, one line per station and a TOTAL line.
     * Saved by the report screen's "Export CSV" button.
     *
     * @param month this month or earlier
     * @return the file's contents
     * @throws IllegalArgumentException if the month is missing or hasn't started
     */
    public String monthlyCsv(YearMonth month) {
        List<Report.StationTotal> totals = monthlyTotals(month);
        StringBuilder csv = new StringBuilder(CSV_HEADER).append('\n');
        double allLitres = 0;
        long allIqd = 0; // long: the whole month can pass int's limit (review on #35)
        for (Report.StationTotal station : totals) {
            csv.append(station.stationId()).append(',')
                    .append(csvText(station.stationName())).append(',')
                    .append(litres(station.totalLitres())).append(',')
                    .append(station.totalIqd()).append('\n');
            allLitres += station.totalLitres();
            allIqd += station.totalIqd();
        }
        csv.append("TOTAL,,").append(litres(allLitres)).append(',').append(allIqd).append('\n');
        return csv.toString();
    }

    private void requireStation(int stationId) {
        if (stationId < FIRST_STATION || stationId > LAST_STATION) {
            throw new IllegalArgumentException(MSG_NO_STATION);
        }
    }

    private void requirePastDay(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException(MSG_NO_DATE);
        }
        if (date.isAfter(LocalDate.now(clock))) {
            throw new IllegalArgumentException(MSG_FUTURE_DAY);
        }
    }

    private void requirePastMonth(YearMonth month) {
        if (month == null) {
            throw new IllegalArgumentException(MSG_NO_DATE);
        }
        if (month.isAfter(YearMonth.now(clock))) {
            throw new IllegalArgumentException(MSG_FUTURE_MONTH);
        }
    }

    /** Litres with 2 decimals and a dot, whatever the computer's language is. */
    private static String litres(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /** Puts text in quotes if it has a comma or quote, so Excel keeps it in one column. */
    private static String csvText(String text) {
        if (text == null) {
            return ""; // a missing station name leaves the column empty instead of crashing
        }
        if (text.contains(",") || text.contains("\"")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
