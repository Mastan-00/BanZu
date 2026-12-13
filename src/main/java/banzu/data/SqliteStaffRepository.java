package banzu.data;

import banzu.model.Admin;
import banzu.model.Staff;
import banzu.model.StationWorker;
import banzu.model.Supervisor;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reads and saves staff accounts in the staff table.
 *
 * <p>We look at the role column to decide which class to create, so the rest
 * of the app always gets a proper StationWorker, Supervisor or Admin.</p>
 */
public class SqliteStaffRepository implements StaffRepository {

    private static final String COLUMNS = "SELECT staff_id, name, role, pin_hash, active FROM staff";
    private static final String FIND = COLUMNS + " WHERE staff_id = ?";
    private static final String FIND_ALL = COLUMNS + " ORDER BY staff_id";
    private static final String INSERT = "INSERT INTO staff (name, role, pin_hash, active) VALUES (?, ?, ?, 1)";
    private static final String UPDATE_PIN = "UPDATE staff SET pin_hash = ? WHERE staff_id = ?";
    private static final String UPDATE_ACTIVE = "UPDATE staff SET active = ? WHERE staff_id = ?";
    private static final int ACTIVE = 1;
    private static final int REMOVED = 0;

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
                return Optional.of(toStaff(row));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load staff member " + staffId, e);
        }
    }

    @Override
    public List<Staff> findAll() {
        List<Staff> everyone = new ArrayList<>();
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(FIND_ALL);
             ResultSet row = select.executeQuery()) {
            while (row.next()) {
                everyone.add(toStaff(row));
            }
            return everyone;
        } catch (SQLException e) {
            throw new DatabaseException("Could not load staff list", e);
        }
    }

    @Override
    public int add(String name, String role, String pinHash) {
        try (Connection connection = database.open();
             PreparedStatement insert = connection.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            insert.setString(1, name);
            insert.setString(2, role);
            insert.setString(3, pinHash);   // null for workers, which the table allows
            insert.executeUpdate();
            try (ResultSet keys = insert.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not add staff member " + name, e);
        }
    }

    @Override
    public void updatePinHash(int staffId, String pinHash) {
        try (Connection connection = database.open();
             PreparedStatement update = connection.prepareStatement(UPDATE_PIN)) {
            update.setString(1, pinHash);
            update.setInt(2, staffId);
            update.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Could not change the PIN of staff member " + staffId, e);
        }
    }

    @Override
    public void setActive(int staffId, boolean active) {
        try (Connection connection = database.open();
             PreparedStatement update = connection.prepareStatement(UPDATE_ACTIVE)) {
            update.setInt(1, active ? ACTIVE : REMOVED);
            update.setInt(2, staffId);
            update.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Could not update staff member " + staffId, e);
        }
    }

    /** Builds the right kind of Staff from one row, based on its role. */
    private static Staff toStaff(ResultSet row) throws SQLException {
        int staffId = row.getInt("staff_id");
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
