package banzu.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.model.FillUp;
import banzu.model.Flag;
import banzu.model.Report;
import banzu.model.SupervisorOverride;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Runs the report SQL on a fresh copy of the sample database (US7, US13).
 * The sample data is always this week and last week, so the tests add their own rows
 * on a quiet day in 2020 and know exactly what should come back.
 */
class SqliteReportRepositoryTest {

    private static final Path SCHEMA = Path.of("db", "schema.sql");
    private static final Path SAMPLE_DATA = Path.of("db", "sample_data.sql");
    private static final LocalDate QUIET_DAY = LocalDate.of(2020, 1, 6);
    private static final YearMonth QUIET_MONTH = YearMonth.from(QUIET_DAY);
    private static final int STATION = 1;
    private static final int OTHER_STATION = 2;
    private static final int STATION_COUNT = 5;   // the sample data has 5 stations
    private static final String CARD = "C0000050"; // a sample card with no fill-ups of its own
    private static final int WORKER = 4;
    private static final int SUPERVISOR = 2;
    private static final int AMOUNT_IQD = 7_500;
    private static final double LITRES = 10.0;
    private static final int NO_SCAN_TIME = 0;

    private DatabaseConnection database;
    private SqliteReportRepository reports;

    @BeforeEach
    void buildDatabase(@TempDir Path folder) {
        database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("test.db"));
        database.runScript(SCHEMA);
        database.runScript(SAMPLE_DATA);
        reports = new SqliteReportRepository(database);
    }

    // ----- Daily money report (US13, TC8) -----

    // Guideline test, 0 / 1 / many: the total is the sum of every fill-up that day, and 0 on a quiet day.
    @ParameterizedTest(name = "{0} fill-ups")
    @ValueSource(ints = {0, 1, 5})
    void dailyMoneyAddsUpEveryFillUp(int fillUps) throws SQLException {
        for (int hour = 0; hour < fillUps; hour++) {
            addFillUp(STATION, QUIET_DAY.atTime(hour, 0), NO_SCAN_TIME);
        }

        Report.DailyMoney money = reports.findDailyMoney(STATION, QUIET_DAY);

        assertEquals(fillUps * AMOUNT_IQD, money.totalIqd());
        assertEquals(fillUps, money.fillUpCount());
    }

    // Guideline test, boundary: 23:59:59 is still the same day, midnight is the next one.
    @Test
    void dailyMoneyCountsOnlyThatStationAndDay() throws SQLException {
        addFillUp(STATION, QUIET_DAY.atTime(LocalTime.MAX.withNano(0)), NO_SCAN_TIME);
        addFillUp(STATION, QUIET_DAY.plusDays(1).atStartOfDay(), NO_SCAN_TIME);
        addFillUp(OTHER_STATION, QUIET_DAY.atTime(LocalTime.NOON), NO_SCAN_TIME);

        assertEquals(1, reports.findDailyMoney(STATION, QUIET_DAY).fillUpCount());
    }

    @Test
    void averageScanTimeIsTheMeanOfTheDay() throws SQLException {
        addFillUp(STATION, QUIET_DAY.atTime(LocalTime.NOON), 4_000);
        addFillUp(STATION, QUIET_DAY.atTime(LocalTime.NOON), 6_000);

        assertEquals(5_000.0, reports.findDailyMoney(STATION, QUIET_DAY).averageScanMs());
    }

    // Guideline test, error: a database without our tables gives the app's own exception.
    @Test
    void missingTablesGiveADatabaseException(@TempDir Path emptyFolder) {
        SqliteReportRepository broken = new SqliteReportRepository(
                new DatabaseConnection("jdbc:sqlite:" + emptyFolder.resolve("empty.db")));

        assertThrows(DatabaseException.class, () -> broken.findDailyMoney(STATION, QUIET_DAY));
    }

    // ----- Daily summary (US7, TC5) -----

    @Test
    void summaryListsOverridesAndRefusedTapsOldestFirst() {
        LocalDateTime morning = QUIET_DAY.atTime(9, 0);
        LocalDateTime afternoon = QUIET_DAY.atTime(14, 0);
        new SqliteFlagRepository(database).save(new Flag("C0000020", STATION, WORKER, afternoon, "DEACTIVATED"));
        new SqliteOverrideRepository(database).saveWithFillUp(
                new FillUp(CARD, STATION, WORKER, morning, AMOUNT_IQD, LITRES),
                new SupervisorOverride(CARD, SUPERVISOR, "Ambulance driver", morning));

        List<Report.SummaryLine> lines = reports.findDailySummary(STATION, QUIET_DAY);

        assertEquals(List.of(
                new Report.SummaryLine(morning, CARD, WORKER, Report.OVERRIDE, "Ambulance driver"),
                new Report.SummaryLine(afternoon, "C0000020", WORKER, Report.FLAG, "DEACTIVATED")), lines);
    }

    @Test
    void summaryLeavesOutOtherStationsAndDays() {
        SqliteFlagRepository flags = new SqliteFlagRepository(database);
        flags.save(new Flag("C0000020", OTHER_STATION, WORKER, QUIET_DAY.atTime(LocalTime.NOON), "DEACTIVATED"));
        flags.save(new Flag("C0000020", STATION, WORKER, QUIET_DAY.plusDays(1).atStartOfDay(), "DEACTIVATED"));

        assertTrue(reports.findDailySummary(STATION, QUIET_DAY).isEmpty());
    }

    // ----- Monthly government report (US7) -----

    @Test
    void monthlyReportHasEveryStationEvenWithNoFillUps() throws SQLException {
        addFillUp(STATION, QUIET_DAY.atTime(LocalTime.NOON), NO_SCAN_TIME);

        List<Report.StationTotal> totals = reports.findMonthlyTotals(QUIET_MONTH);

        assertEquals(STATION_COUNT, totals.size());
        assertEquals(new Report.StationTotal(OTHER_STATION, "Test Station 2", 0, 0), totals.get(OTHER_STATION - 1));
    }

    // Guideline test, boundary: the first second of the next month isn't counted.
    @Test
    void monthlyTotalsAddUpOnlyThatMonth() throws SQLException {
        addFillUp(STATION, QUIET_MONTH.atDay(1).atStartOfDay(), NO_SCAN_TIME);
        addFillUp(STATION, QUIET_MONTH.atEndOfMonth().atTime(LocalTime.MAX.withNano(0)), NO_SCAN_TIME);
        addFillUp(STATION, QUIET_MONTH.plusMonths(1).atDay(1).atStartOfDay(), NO_SCAN_TIME);

        Report.StationTotal first = reports.findMonthlyTotals(QUIET_MONTH).get(0);

        assertEquals(new Report.StationTotal(STATION, "Test Station 1", 2 * LITRES, 2L * AMOUNT_IQD), first);
    }

    /** Adds a fill-up straight into the table, so the test can set a scan time (the app doesn't measure it yet). */
    private void addFillUp(int stationId, LocalDateTime when, int scanMs) throws SQLException {
        try (Connection connection = database.open();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO fill_up (card_id, station_id, worker_id, date_time, amount_iqd, litres, scan_ms) "
                     + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            insert.setString(1, CARD);
            insert.setInt(2, stationId);
            insert.setInt(3, WORKER);
            insert.setString(4, DatabaseConnection.toText(when));
            insert.setInt(5, AMOUNT_IQD);
            insert.setDouble(6, LITRES);
            insert.setInt(7, scanMs);
            insert.executeUpdate();
        }
    }
}
