package banzu.data;

import banzu.model.Report;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs the SQL behind the supervisor's three reports (US7, US13).
 * ReportService checks the station and date first; this class only asks the database.
 *
 * <p>Dates are stored as text like 2026-12-14T08:00:00, so "one day" means every row from
 * that day's 00:00 up to, but not including, the next day's 00:00. A month works the same way.</p>
 */
public class SqliteReportRepository implements ReportRepository {

    // Overrides and refused taps together, oldest first. An override's station comes from its fill-up.
    private static final String DAILY_SUMMARY =
            "SELECT o.date_time AS time, f.card_id, f.worker_id, '" + Report.OVERRIDE + "' AS kind, o.reason "
            + "FROM override o JOIN fill_up f ON f.fill_up_id = o.fill_up_id "
            + "WHERE f.station_id = ? AND o.date_time >= ? AND o.date_time < ? "
            + "UNION ALL "
            + "SELECT date_time, card_id, worker_id, '" + Report.FLAG + "', reason "
            + "FROM flag WHERE station_id = ? AND date_time >= ? AND date_time < ? "
            + "ORDER BY time";

    // COALESCE turns "no fill-ups" into 0 instead of NULL, so a quiet day shows zeros.
    private static final String DAILY_MONEY =
            "SELECT COALESCE(SUM(amount_iqd), 0) AS total_iqd, COUNT(*) AS fill_ups, "
            + "COALESCE(AVG(scan_ms), 0) AS average_scan_ms "
            + "FROM fill_up WHERE station_id = ? AND date_time >= ? AND date_time < ?";

    // The month check sits in the JOIN, not in WHERE, so the LEFT JOIN keeps stations
    // with no fill-ups that month. Their sums become 0 and every station gets a line.
    private static final String MONTHLY_TOTALS =
            "SELECT s.station_id, s.name, COALESCE(SUM(f.litres), 0) AS total_litres, "
            + "COALESCE(SUM(f.amount_iqd), 0) AS total_iqd "
            + "FROM station s LEFT JOIN fill_up f "
            + "ON f.station_id = s.station_id AND f.date_time >= ? AND f.date_time < ? "
            + "GROUP BY s.station_id, s.name ORDER BY s.station_id";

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
    public List<Report.SummaryLine> findDailySummary(int stationId, LocalDate date) {
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(DAILY_SUMMARY)) {
            int next = setStationAndDay(select, FIRST_PARAMETER, stationId, date); // the override half
            setStationAndDay(select, next, stationId, date);                        // the flag half
            try (ResultSet rows = select.executeQuery()) {
                List<Report.SummaryLine> lines = new ArrayList<>();
                while (rows.next()) {
                    lines.add(toSummaryLine(rows));
                }
                return lines;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load the daily summary for station " + stationId
                    + " on " + date, e);
        }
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
    public List<Report.StationTotal> findMonthlyTotals(YearMonth month) {
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(MONTHLY_TOTALS)) {
            setRange(select, FIRST_PARAMETER, month.atDay(1).atStartOfDay(),
                    month.plusMonths(1).atDay(1).atStartOfDay());
            try (ResultSet rows = select.executeQuery()) {
                List<Report.StationTotal> totals = new ArrayList<>();
                while (rows.next()) {
                    totals.add(toStationTotal(rows));
                }
                return totals;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load the monthly report for " + month, e);
        }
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

    /** Turns one row of the summary query into a line for the report. */
    private static Report.SummaryLine toSummaryLine(ResultSet row) throws SQLException {
        return new Report.SummaryLine(DatabaseConnection.toDateTime(row.getString("time")),
                row.getString("card_id"), row.getInt("worker_id"),
                row.getString("kind"), row.getString("reason"));
    }

    /** Turns one row of the monthly query into a station's line. IQD is read as a long, see StationTotal. */
    private static Report.StationTotal toStationTotal(ResultSet row) throws SQLException {
        return new Report.StationTotal(row.getInt("station_id"), row.getString("name"),
                row.getDouble("total_litres"), row.getLong("total_iqd"));
    }
}
