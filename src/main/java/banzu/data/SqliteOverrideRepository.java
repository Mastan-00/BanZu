package banzu.data;

import banzu.model.FillUp;
import banzu.model.SupervisorOverride;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Saves and loads supervisor overrides in the override table.
 * The card ID isn't stored twice: it comes from the linked fill-up.
 */
public class SqliteOverrideRepository implements OverrideRepository {

    private static final String INSERT =
            "INSERT INTO override (fill_up_id, supervisor_id, reason, date_time) VALUES (?, ?, ?, ?)";

    private static final String FIND_BY_FILL_UP =
            "SELECT f.card_id, o.supervisor_id, o.reason, o.date_time "
            + "FROM override o JOIN fill_up f ON f.fill_up_id = o.fill_up_id "
            + "WHERE o.fill_up_id = ?";

    private final DatabaseConnection database;

    /** @param database where to connect */
    public SqliteOverrideRepository(DatabaseConnection database) {
        this.database = database;
    }

    @Override
    public int saveWithFillUp(FillUp fillUp, SupervisorOverride override) {
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false); // one transaction: both rows or neither
            try {
                int fillUpId = SqliteFillUpRepository.insert(connection, fillUp);
                insertOverride(connection, fillUpId, override);
                connection.commit();
                return fillUpId;
            } catch (SQLException e) {
                connection.rollback(); // something failed, so undo both rows
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not save override for card " + override.cardID(), e);
        }
    }

    @Override
    public Optional<SupervisorOverride> findByFillUp(int fillUpId) {
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(FIND_BY_FILL_UP)) {
            select.setInt(1, fillUpId);
            try (ResultSet row = select.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty(); // a normal fill-up, no override
                }
                return Optional.of(new SupervisorOverride(row.getString("card_id"), row.getInt("supervisor_id"),
                        row.getString("reason"), DatabaseConnection.toDateTime(row.getString("date_time"))));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load override for fill-up " + fillUpId, e);
        }
    }

    /** Inserts the override row, on the same connection as its fill-up. */
    private static void insertOverride(Connection connection, int fillUpId, SupervisorOverride override)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
            insert.setInt(1, fillUpId);
            insert.setInt(2, override.supervisorId());
            insert.setString(3, override.reason());
            insert.setString(4, DatabaseConnection.toText(override.dateTime()));
            insert.executeUpdate();
        }
    }
}
