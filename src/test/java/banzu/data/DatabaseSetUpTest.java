package banzu.data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks the app builds banzu.db on first run, and leaves it alone after that. */
class DatabaseSetUpTest {

    private static final Path SCHEMA = Path.of("db", "schema.sql");
    private static final Path SAMPLE_DATA = Path.of("db", "sample_data.sql");

    private DatabaseConnection database;

    @BeforeEach
    void emptyFile(@TempDir Path folder) {
        database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("banzu.db"));
    }

    // A fresh clone has no banzu.db, so the first run has to build it, or no one can log in.
    @Test
    void firstRunBuildsTheDatabase() {
        assertTrue(database.setUpIfEmpty(SCHEMA, SAMPLE_DATA));
        assertTrue(new SqliteStaffRepository(database).findById(1).isPresent());
    }

    // The second run must not wipe what was saved since, like a removed worker.
    @Test
    void secondRunKeepsSavedChanges() {
        database.setUpIfEmpty(SCHEMA, SAMPLE_DATA);
        SqliteStaffRepository staff = new SqliteStaffRepository(database);
        staff.setActive(4, false);
        assertFalse(database.setUpIfEmpty(SCHEMA, SAMPLE_DATA));
        assertFalse(staff.findById(4).orElseThrow().isActive());
    }
}
