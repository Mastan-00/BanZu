package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.ReportRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests ReportService with a fake ReportRepository, so no database is needed. */
class ReportServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);
    private static final YearMonth THIS_MONTH = YearMonth.from(TODAY);
    private static final int STATION = 1;

    private final FakeReports reports = new FakeReports();
    private final ReportService service = new ReportService(reports,
            Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));

    // ----- Which station, day and month are allowed -----

    @ParameterizedTest(name = "station {0} is refused")
    @ValueSource(ints = {ReportService.FIRST_STATION - 1, ReportService.LAST_STATION + 1, -1})
    void stationOutsideOneToFiveIsRefused(int station) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.dailyMoney(station, TODAY));
        assertEquals(ReportService.MSG_NO_STATION, error.getMessage());
    }

    @ParameterizedTest(name = "station {0} is allowed")
    @ValueSource(ints = {ReportService.FIRST_STATION, ReportService.LAST_STATION})
    void firstAndLastStationAreAllowed(int station) {
        service.dailyMoney(station, TODAY);
        assertEquals(station, reports.askedStation);
    }

    @Test
    void dayInTheFutureIsRefusedButTodayIsFine() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.dailySummary(STATION, TODAY.plusDays(1)));
        assertEquals(ReportService.MSG_FUTURE_DAY, error.getMessage());

        service.dailySummary(STATION, TODAY);
        assertEquals(TODAY, reports.askedDay);
    }

    @Test
    void monthInTheFutureIsRefusedButThisMonthIsFine() {
        assertThrows(IllegalArgumentException.class, () -> service.monthlyTotals(THIS_MONTH.plusMonths(1)));
        service.monthlyTotals(THIS_MONTH);
        assertEquals(THIS_MONTH, reports.askedMonth);
    }

    @Test
    void missingDayOrMonthIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> service.dailySummary(STATION, null));
        assertThrows(IllegalArgumentException.class, () -> service.monthlyCsv(null));
    }

    // ----- What comes back -----

    @Test
    void dailyReportsComeStraightFromTheRepository() {
        // TC5: an override and a refused tap; TC8: the totals the repository worked out.
        reports.summary = List.of(
                new Report.SummaryLine(TODAY.atTime(9, 0), "C0000003", 5, Report.OVERRIDE, "Ambulance"),
                new Report.SummaryLine(TODAY.atTime(14, 0), "C0000020", 4, Report.FLAG, "Card is not active"));
        reports.money = new Report.DailyMoney(STATION, TODAY, 37_500, 5, 4_200);

        assertSame(reports.summary, service.dailySummary(STATION, TODAY));
        assertSame(reports.money, service.dailyMoney(STATION, TODAY));
    }

    // ----- Government CSV -----

    @ParameterizedTest(name = "{0} stations with fuel")
    @ValueSource(ints = {0, 1, 5})
    void csvHasEveryStationAndTheRightTotal(int stationsWithFuel) {
        // Every station with fuel sold 20 litres for 15,000 IQD; the others sold nothing.
        for (int id = ReportService.FIRST_STATION; id <= ReportService.LAST_STATION; id++) {
            boolean sold = id <= stationsWithFuel;
            reports.totals.add(new Report.StationTotal(id, "Test Station " + id,
                    sold ? 20 : 0, sold ? 15_000 : 0));
        }

        String[] lines = service.monthlyCsv(THIS_MONTH).split("\n");

        assertEquals(ReportService.CSV_HEADER, lines[0]);
        assertEquals(ReportService.LAST_STATION + 2, lines.length); // header + every station + TOTAL
        assertEquals(String.format("TOTAL,,%d.00,%d", 20 * stationsWithFuel, 15_000 * stationsWithFuel),
                lines[lines.length - 1]);
    }

    @Test
    void csvLineShowsTheStationsNumbers() {
        reports.totals.add(new Report.StationTotal(2, "Test Station 2", 30.5, 22_875));
        assertTrue(service.monthlyCsv(THIS_MONTH).contains("\n2,Test Station 2,30.50,22875\n"));
    }

    @Test
    void bigMonthTotalDoesNotTurnNegative() {
        // Two stations together pass int's limit (2,147,483,647): the TOTAL must still be right.
        reports.totals.add(new Report.StationTotal(1, "Test Station 1", 50_000, 1_500_000_000L));
        reports.totals.add(new Report.StationTotal(2, "Test Station 2", 50_000, 1_500_000_000L));
        assertTrue(service.monthlyCsv(THIS_MONTH).endsWith("TOTAL,,100000.00,3000000000\n"));
    }

    @Test
    void missingStationNameLeavesTheColumnEmpty() {
        reports.totals.add(new Report.StationTotal(3, null, 10, 7_500));
        assertTrue(service.monthlyCsv(THIS_MONTH).contains("\n3,,10.00,7500\n"));
    }

    @Test
    void stationNameWithACommaStaysInOneColumn() {
        reports.totals.add(new Report.StationTotal(1, "Erbil, Road 60", 10, 7_500));
        assertTrue(service.monthlyCsv(THIS_MONTH).contains("\n1,\"Erbil, Road 60\",10.00,7500\n"));
    }

    /** Stand-in for Mastan's SQL: hands back whatever the test put in, and remembers what was asked. */
    private static class FakeReports implements ReportRepository {
        List<Report.SummaryLine> summary = List.of();
        Report.DailyMoney money;
        final List<Report.StationTotal> totals = new ArrayList<>();
        int askedStation;
        LocalDate askedDay;
        YearMonth askedMonth;

        @Override
        public List<Report.SummaryLine> findDailySummary(int stationId, LocalDate date) {
            askedStation = stationId;
            askedDay = date;
            return summary;
        }

        @Override
        public Report.DailyMoney findDailyMoney(int stationId, LocalDate date) {
            askedStation = stationId;
            askedDay = date;
            return money != null ? money : new Report.DailyMoney(stationId, date, 0, 0, 0);
        }

        @Override
        public List<Report.StationTotal> findMonthlyTotals(YearMonth month) {
            askedMonth = month;
            return totals;
        }
    }
}
