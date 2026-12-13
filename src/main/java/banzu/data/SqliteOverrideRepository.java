package banzu.data;

import banzu.model.SupervisorOverride;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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
    public int save(int fillUpId, SupervisorOverride override) {
        try (Connection connection = database.open();
             PreparedStatement insert = connection.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            insert.setInt(1, fillUpId);
            insert.setInt(2, override.supervisorId());
            insert.setString(3, override.reason());
            insert.setString(4, DatabaseConnection.toText(override.dateTime()));
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not save override for fill-up " + fillUpId, e);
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
}
