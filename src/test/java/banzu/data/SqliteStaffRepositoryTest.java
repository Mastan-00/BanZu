package banzu.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.model.Staff;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Reads staff from a fresh copy of the team database filled with the sample data. */
class SqliteStaffRepositoryTest {

    private SqliteStaffRepository staff;

    @BeforeEach
    void buildDatabase(@TempDir Path folder) {
        DatabaseConnection database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("test.db"));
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
}
