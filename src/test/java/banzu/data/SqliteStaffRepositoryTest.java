package banzu.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.model.PinHasher;
import banzu.model.Staff;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Reads staff from a fresh copy of the team database filled with the sample data. */
class SqliteStaffRepositoryTest {

    private DatabaseConnection database;
    private SqliteStaffRepository staff;

    @BeforeEach
    void buildDatabase(@TempDir Path folder) {
        database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("test.db"));
        database.runScript(Path.of("db", "schema.sql"));
        database.runScript(Path.of("db", "sample_data.sql"));
        staff = new SqliteStaffRepository(database);
    }

    // Each sample staff member should come back as the right class and with the right active flag.
    @ParameterizedTest(name = "staff {0} loads as {1}")
    @CsvSource({
        "1, ADMIN,      true",
        "2, SUPERVISOR, true",
        "4, WORKER,     true",
        "8, WORKER,     false"
    })
    void staffLoadAsTheRightRole(int staffId, String role, boolean active) {
        Staff loaded = staff.findById(staffId).orElseThrow();
        assertEquals(role, loaded.getRole());
        assertEquals(active, loaded.isActive());
    }

    @Test
    void unknownIdIsEmpty() {
        assertTrue(staff.findById(999).isEmpty());
    }

    @Test
    void findAllReturnsEveryoneInIdOrder() {
        List<Staff> everyone = staff.findAll();
        assertEquals(8, everyone.size());   // sample data: 1 admin, 2 supervisors, 5 workers
        assertEquals(1, everyone.get(0).getStaffId());
        assertEquals(8, everyone.get(7).getStaffId());
    }

    @Test
    void addedSupervisorIsSavedAndActive() {
        int newId = staff.add("New Supervisor", "SUPERVISOR", PinHasher.hash("4321"));
        Staff saved = staff.findById(newId).orElseThrow();
        assertEquals("SUPERVISOR", saved.getRole());
        assertTrue(saved.isActive());
        assertTrue(saved.checkPin("4321"));
    }

    @Test
    void addedWorkerHasNoPin() {
        int newId = staff.add("New Worker", "WORKER", null);
        assertNull(staff.findById(newId).orElseThrow().getPinHash());
    }

    // The table itself refuses a supervisor with no PIN, as a second safety net.
    @Test
    void supervisorWithoutPinIsRefusedByTheTable() {
        assertThrows(DatabaseException.class, () -> staff.add("No Pin", "SUPERVISOR", null));
    }

    @Test
    void newPinHashReplacesTheOldOne() {
        staff.updatePinHash(2, PinHasher.hash("7777"));
        assertTrue(staff.findById(2).orElseThrow().checkPin("7777"));
    }

    // US12 AC2: removing worker 4 turns them off, but their fill-ups are still in the table.
    @Test
    void removedWorkerKeepsTheirFillUps() throws SQLException {
        int before = countFillUpsBy(4);
        staff.setActive(4, false);
        assertFalse(staff.findById(4).orElseThrow().isActive());
        assertEquals(before, countFillUpsBy(4));
        assertTrue(before > 0);
    }

    /** Counts the fill-up rows saved by one worker. */
    private int countFillUpsBy(int workerId) throws SQLException {
        try (Connection connection = database.open();
             Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery("SELECT COUNT(*) FROM fill_up WHERE worker_id = " + workerId)) {
            row.next();
            return row.getInt(1);
        }
    }
}
