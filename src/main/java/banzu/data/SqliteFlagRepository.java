package banzu.data;

import banzu.model.Flag;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Saves refused taps in the flag table, for the supervisor's daily summary. */
public class SqliteFlagRepository implements FlagRepository {

    private static final String INSERT =
            "INSERT INTO flag (card_id, station_id, worker_id, date_time, reason) VALUES (?, ?, ?, ?, ?)";

    private final DatabaseConnection database;

    /** @param database where to connect */
    public SqliteFlagRepository(DatabaseConnection database) {
        this.database = database;
    }

    @Override
    public void save(Flag flag) {
        try (Connection connection = database.open();
             PreparedStatement insert = connection.prepareStatement(INSERT)) {
            insert.setString(1, flag.cardID());
            insert.setInt(2, flag.stationId());
            insert.setInt(3, flag.workerId());
            insert.setString(4, DatabaseConnection.toText(flag.dateTime()));
            insert.setString(5, flag.reason());
            insert.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Could not save flag for card " + flag.cardID(), e);
        }
    }
}
