package banzu.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

/**
 * Opens connections to our SQLite database and can build it from the SQL scripts.
 * Every repository gets one of these, so they all talk to the same database file.
 */
public class DatabaseConnection {

    /** The real database file, next to the app. */
    public static final String DEFAULT_URL = "jdbc:sqlite:banzu.db";

    // Dates are saved as text like 2026-12-14T08:00:00, same as the sample data.
    // Fixed width, so sorting the text also sorts by time.
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final String url;

    /** Uses the real database file (banzu.db). */
    public DatabaseConnection() {
        this(DEFAULT_URL);
    }

    /**
     * Uses any SQLite database. Tests pass a temporary file here.
     *
     * @param url a JDBC address like "jdbc:sqlite:banzu.db"
     */
    public DatabaseConnection(String url) {
        this.url = url;
    }

    /**
     * Opens a new connection. Close it when you're done (use try-with-resources).
     *
     * @return an open connection with foreign keys switched on
     * @throws SQLException if the database can't be opened
     */
    public Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (Statement statement = connection.createStatement()) {
            // SQLite ignores foreign keys unless we ask for them on every connection.
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    /**
     * Runs a .sql file, e.g. db/schema.sql then db/sample_data.sql.
     *
     * @param script path to the .sql file
     */
    public void runScript(Path script) {
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            for (String sql : splitStatements(Files.readString(script))) {
                statement.execute(sql);
            }
        } catch (IOException | SQLException e) {
            throw new DatabaseException("Could not run " + script, e);
        }
    }

    /**
     * Builds the database from the scripts the first time the app runs.
     * A fresh clone has no banzu.db (git ignores *.db), so without this every login fails.
     *
     * @param schema the tables script, db/schema.sql
     * @param sampleData the test data script, db/sample_data.sql
     * @return true if the database was just built, false if it already had tables
     */
    public boolean setUpIfEmpty(Path schema, Path sampleData) {
        if (hasTables()) {
            return false;
        }
        runScript(schema);
        runScript(sampleData);
        return true;
    }

    /** Checks for the staff table, since a brand new SQLite file is completely empty. */
    private boolean hasTables() {
        try (Connection connection = open();
             Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery(
                     "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'staff'")) {
            return row.next();
        } catch (SQLException e) {
            throw new DatabaseException("Could not open the database", e);
        }
    }

    /**
     * Turns a date into the text we store.
     *
     * @param dateTime the date and time
     * @return text like "2026-12-14T08:00:00"
     */
    public static String toText(LocalDateTime dateTime) {
        return dateTime.format(DATE_TIME);
    }

    /**
     * Turns stored text back into a date.
     *
     * @param text text like "2026-12-14T08:00:00"
     * @return the date and time
     */
    public static LocalDateTime toDateTime(String text) {
        return LocalDateTime.parse(text, DATE_TIME);
    }

     /**
     * Drops "--" comments, then splits the script on ";" into single statements.
     * Kept simple on purpose: our .sql scripts must not have ";" or "--" inside
     * text values (like 'a;b'), or that value would be cut in two.
     */
    private static String[] splitStatements(String script) {
        String withoutComments = script.replaceAll("--[^\n]*", "");
        return Arrays.stream(withoutComments.split(";"))
                .map(String::strip)
                .filter(sql -> !sql.isEmpty())
                .toArray(String[]::new);
    }
}
