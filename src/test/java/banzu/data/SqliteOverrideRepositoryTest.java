package banzu.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.model.CardState;
import banzu.model.FillUp;
import banzu.model.OverrideService;
import banzu.model.SupervisorOverride;
import banzu.model.WeeklyCheckService;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs the override SQL on a fresh copy of the sample database, like SqliteRepositoryTest. */
class SqliteOverrideRepositoryTest {

    private static final Path SCHEMA = Path.of("db", "schema.sql");
    private static final Path SAMPLE_DATA = Path.of("db", "sample_data.sql");
    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 12, 15, 9, 30, 0);

    private DatabaseConnection database;
    private SqliteOverrideRepository overrides;
    private SqliteFillUpRepository fillUps;

    @BeforeEach
    void buildDatabase(@TempDir Path folder) {
        database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("test.db"));
        database.runScript(SCHEMA);
        database.runScript(SAMPLE_DATA);
        overrides = new SqliteOverrideRepository(database);
        fillUps = new SqliteFillUpRepository(database);
    }

    @Test
    void savedOverrideComesBackWithItsCard() {
        int fillUpId = fillUps.save(new FillUp("C0000050", 2, 5, WHEN, 7_500, 10.0));

        overrides.save(fillUpId, new SupervisorOverride("C0000050", 2, "Test reason", WHEN));
        SupervisorOverride loaded = overrides.findByFillUp(fillUpId).orElseThrow();

        assertEquals(new SupervisorOverride("C0000050", 2, "Test reason", WHEN), loaded);
    }

    @Test
    void sampleOverrideLoads() {
        // Fill-up 4 in the sample data is C0000003's overridden second use.
        SupervisorOverride sample = overrides.findByFillUp(4).orElseThrow();
        assertEquals("C0000003", sample.cardID());
        assertEquals(2, sample.supervisorId());
    }

    @Test
    void normalFillUpHasNoOverride() {
        assertTrue(overrides.findByFillUp(1).isEmpty());
    }

    @Test
    void overrideForMissingFillUpIsRefused() {
        // The foreign key stops an override that points at nothing.
        SupervisorOverride orphan = new SupervisorOverride("C0000050", 2, "Test reason", WHEN);
        assertThrows(DatabaseException.class, () -> overrides.save(999, orphan));
    }

    @Test
    void overrideNeverChangesTheCardTable() {
        SqliteCardRepository cards = new SqliteCardRepository(database);
        WeeklyCheckService weeklyCheck = new WeeklyCheckService(cards, fillUps, new SqliteFlagRepository(database));
        SupervisorOverride approved = new SupervisorOverride("C0000001", 2, "Test reason", LocalDateTime.now());
        OverrideService service = new OverrideService(new SqliteStaffRepository(database), weeklyCheck, fillUps, overrides);

        FillUp saved = service.saveFillUp(new FillUp("C0000001", 1, 4, LocalDateTime.now(), 7_500, 10.0), approved);

        assertTrue(overrides.findByFillUp(saved.getFillUpId()).isPresent());
        assertEquals(CardState.AVAILABLE, cards.findById("C0000001").orElseThrow().getState());
    }
}
