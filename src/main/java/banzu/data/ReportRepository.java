package banzu.data;

import banzu.model.Report;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Where the report numbers come from.
 *
 * <p>This is only the "plug", like CardRepository. SqliteReportRepository does
 * the real SQL, and ReportService can be tested with a fake one.</p>
 */
public interface ReportRepository {

    /**
     * Every override and every refused tap at one station on one day, oldest first (US7).
     *
     * @param stationId the station
     * @param date      the day
     * @return the summary lines; empty if nothing happened
     */
    List<Report.SummaryLine> findDailySummary(int stationId, LocalDate date);

    /**
     * Total IQD, number of fill-ups and average scan time for one station on one day (US13).
     *
     * @param stationId the station
     * @param date      the day
     * @return the totals; all 0 if there were no fill-ups
     */
    Report.DailyMoney findDailyMoney(int stationId, LocalDate date);

    /**
     * Total litres and IQD for every station in one month, for the government (US7).
     *
     * @param month the month, e.g. YearMonth.of(2026, 12)
     * @return one line per station, also stations with no fill-ups (0)
     */
    List<Report.StationTotal> findMonthlyTotals(YearMonth month);
}
