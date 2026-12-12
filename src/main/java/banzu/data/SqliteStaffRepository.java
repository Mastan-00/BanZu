package banzu.data;

import banzu.model.Admin;
import banzu.model.Staff;
import banzu.model.StationWorker;
import banzu.model.Supervisor;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Reads staff accounts from the staff table in the database.
 *
 * <p>We look at the role column to decide which class to create, so the rest
 * of the app always gets a proper StationWorker, Supervisor or Admin.</p>
 */
public class SqliteStaffRepository implements StaffRepository {

    private static final String FIND =
            "SELECT name, role, pin_hash, active FROM staff WHERE staff_id = ?";
    private static final int ACTIVE = 1;

    private final DatabaseConnection database;

    /**
     * Creates the repository.
     *
     * @param database the database to read staff from
     */
    public SqliteStaffRepository(DatabaseConnection database) {
        this.database = database;
    }

    @Override
    public Optional<Staff> findById(int staffId) {
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(FIND)) {
            select.setInt(1, staffId);
            try (ResultSet row = select.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty(); // no one has this ID
                }
                return Optional.of(toStaff(staffId, row));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load staff member " + staffId, e);
        }
    }

    /** Builds the right kind of Staff from one row, based on its role. */
    private static Staff toStaff(int staffId, ResultSet row) throws SQLException {
        String name = row.getString("name");
        String pinHash = row.getString("pin_hash");
        boolean active = row.getInt("active") == ACTIVE;
        switch (row.getString("role")) {
            case Supervisor.ROLE:
                return new Supervisor(staffId, name, pinHash, active);
            case Admin.ROLE:
                return new Admin(staffId, name, pinHash, active);
            default:
                // The table only allows three roles, so if it isn't one of the others it's a worker.
                return new StationWorker(staffId, name, active);
        }
    }
}
