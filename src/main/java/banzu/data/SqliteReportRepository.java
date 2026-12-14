package banzu.data;

import banzu.model.Report;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/**
 * Runs the SQL behind the supervisor's three reports (US7, US13).
 * ReportService checks the station and date first; this class only asks the database.
 *
 * <p>Dates are stored as text like 2026-12-14T08:00:00, so "one day" means every row from
 * that day's 00:00 up to, but not including, the next day's 00:00. A month works the same way.</p>
 */
public class SqliteReportRepository implements ReportRepository {

    // COALESCE turns "no fill-ups" into 0 instead of NULL, so a quiet day shows zeros.
    private static final String DAILY_MONEY =
            "SELECT COALESCE(SUM(amount_iqd), 0) AS total_iqd, COUNT(*) AS fill_ups, "
            + "COALESCE(AVG(scan_ms), 0) AS average_scan_ms "
            + "FROM fill_up WHERE station_id = ? AND date_time >= ? AND date_time < ?";

    private static final int FIRST_PARAMETER = 1; // JDBC counts the ? marks from 1

    private final DatabaseConnection database;

    /**
     * Makes the repository.
     *
     * @param database where to connect
     */
    public SqliteReportRepository(DatabaseConnection database) {
        this.database = database;
    }

    @Override
    public Report.DailyMoney findDailyMoney(int stationId, LocalDate date) {
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(DAILY_MONEY)) {
            setStationAndDay(select, FIRST_PARAMETER, stationId, date);
            try (ResultSet row = select.executeQuery()) {
                row.next(); // SUM and COUNT always give exactly one row, even on a day with no fill-ups
                return new Report.DailyMoney(stationId, date, row.getInt("total_iqd"),
                        row.getInt("fill_ups"), row.getDouble("average_scan_ms"));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load the daily money report for station " + stationId
                    + " on " + date, e);
        }
    }

    @Override
    public List<Report.SummaryLine> findDailySummary(int stationId, LocalDate date) {
        throw new UnsupportedOperationException("The daily summary isn't built yet");
    }

    @Override
    public List<Report.StationTotal> findMonthlyTotals(YearMonth month) {
        throw new UnsupportedOperationException("The monthly report isn't built yet");
    }

    /** Fills in "station = ? AND time >= ? AND time < ?" for one whole day. Returns the next ? number. */
    private static int setStationAndDay(PreparedStatement select, int index, int stationId, LocalDate day)
            throws SQLException {
        select.setInt(index, stationId);
        return setRange(select, index + 1, day.atStartOfDay(), day.plusDays(1).atStartOfDay());
    }

    /** Fills in "time >= ? AND time < ?". The end is left out, so midnight belongs to the next day. */
    private static int setRange(PreparedStatement select, int index, LocalDateTime from, LocalDateTime to)
            throws SQLException {
        select.setString(index, DatabaseConnection.toText(from));
        select.setString(index + 1, DatabaseConnection.toText(to));
        return index + 2;
    }
}
