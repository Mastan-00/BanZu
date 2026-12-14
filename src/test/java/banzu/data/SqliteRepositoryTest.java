package banzu.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.model.CardState;
import banzu.model.FillUp;
import banzu.model.Flag;
import banzu.model.FuelCard;
import banzu.model.WeeklyCheckService;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Runs the real SQL against a fresh copy of our database for every test.
 * The copy lives in a temporary folder, so banzu.db is never touched.
 */
class SqliteRepositoryTest {

    private static final Path SCHEMA = Path.of("db", "schema.sql");
    private static final Path SAMPLE_DATA = Path.of("db", "sample_data.sql");
    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 12, 15, 9, 30, 0);

    private DatabaseConnection database;
    private SqliteCardRepository cards;
    private SqliteFillUpRepository fillUps;
    private SqliteFlagRepository flags;

    @BeforeEach
    void buildDatabase(@TempDir Path folder) {
        database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("test.db"));
        database.runScript(SCHEMA);
        database.runScript(SAMPLE_DATA);
        cards = new SqliteCardRepository(database);
        fillUps = new SqliteFillUpRepository(database);
        flags = new SqliteFlagRepository(database);
    }

    /** Small helper: runs a COUNT query and gives back the number. */
    private int count(String sql) throws SQLException {
        try (Connection connection = database.open();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getInt(1);
        }
    }

    // ----- Sample data (US15) -----

    @Test
    void sampleDataHas100CardsAnd5Stations() throws SQLException {
        assertEquals(100, count("SELECT COUNT(*) FROM card"));
        assertEquals(5, count("SELECT COUNT(*) FROM station"));
    }

    // ----- Cards -----

    @ParameterizedTest(name = "{0} loads as {1}")
    @CsvSource({
        "C0000001, AVAILABLE",
        "C0000020, FLAGGED",
        "C0000040, CANCELLED",
        "C0000060, DEACTIVATED"
    })
    void cardLoadsWithItsSavedState(String cardID, CardState expected) {
        FuelCard card = cards.findById(cardID).orElseThrow();
        assertEquals(expected, card.getState());
    }

    @Test
    void unknownCardIsEmpty() {
        assertTrue(cards.findById("X9999999").isEmpty());
    }

    @Test
    void newStateIsSaved() {
        FuelCard card = cards.findById("C0000010").orElseThrow();
        card.deactivate();

        cards.updateState(card);

        assertEquals(CardState.DEACTIVATED, cards.findById("C0000010").orElseThrow().getState());
    }

    @Test
    void weeklyStatesAreNeverStored() {
        // USED_THIS_WEEK is worked out from fill-ups, so the table refuses it.
        FuelCard used = new FuelCard("C0000010", CardState.USED_THIS_WEEK);
        assertThrows(DatabaseException.class, () -> cards.updateState(used));
    }

    // findByState: the sample data has one flagged card and three blocked ones.
    @ParameterizedTest(name = "{0} cards are {1}")
    @CsvSource({
        "FLAGGED, C0000020",
        "CANCELLED, C0000040",
        "DEACTIVATED, C0000060 C0000080 C0000100"
    })
    void findByStateGivesTheRightCards(CardState state, String expectedIds) {
        List<String> found = cards.findByState(state).stream().map(FuelCard::getCardID).toList();
        assertEquals(List.of(expectedIds.split(" ")), found);
    }

    @Test
    void reviewedCardLeavesTheFlaggedList() {
        FuelCard card = cards.findById("C0000020").orElseThrow();
        card.flagReviewed();

        cards.updateState(card);

        assertTrue(cards.findByState(CardState.FLAGGED).isEmpty());
        assertEquals(CardState.DEACTIVATED, cards.findById("C0000020").orElseThrow().getState());
    }

    // ----- Fill-ups -----

    @Test
    void savedFillUpComesBackTheSame() {
        FillUp fillUp = new FillUp("C0000050", 2, 5, WHEN, 22_500, 30.0);

        int id = fillUps.save(fillUp);
        FillUp loaded = fillUps.findLastForCard("C0000050").orElseThrow();

        assertEquals(id, loaded.getFillUpId());
        assertEquals(2, loaded.getStationId());
        assertEquals(5, loaded.getWorkerId());
        assertEquals(WHEN, loaded.getDateTime());
        assertEquals(22_500, loaded.getAmountIqd());
        assertEquals(30.0, loaded.getLitres());
    }

    @Test
    void lastFillUpIsTheNewestOne() {
        // C0000001 was used last week (id 10) and this week (id 1). This week wins.
        assertEquals(1, fillUps.findLastForCard("C0000001").orElseThrow().getFillUpId());
    }

    @Test
    void neverUsedCardHasNoLastFillUp() {
        assertTrue(fillUps.findLastForCard("C0000050").isEmpty());
    }

    @Test
    void databaseRefusesOverTheLimitEvenWithoutJava() {
        // Second safety net: the CHECK in the table stops 30,001 IQD.
        String sql = "INSERT INTO fill_up (card_id, station_id, worker_id, date_time, amount_iqd, litres) "
                + "VALUES ('C0000050', 1, 4, '2026-12-15T09:30:00', 30001, 40)";
        assertThrows(SQLException.class, () -> {
            try (Connection connection = database.open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate(sql);
            }
        });
    }

    // ----- Flags -----

    @Test
    void flagIsSaved() throws SQLException {
        flags.save(new Flag("X1234567", 3, 6, WHEN, "UNKNOWN"));
        assertEquals(3, count("SELECT COUNT(*) FROM flag"));
    }

    // ----- Teammate's module: WeeklyCheckService on the real database -----

    @Test
    void weeklyCheckWorksOnTheSampleData() {
        WeeklyCheckService service = new WeeklyCheckService(cards, fillUps, flags);

        assertFalse(service.check("C0000001"));   // used this week
        assertTrue(service.check("C0000006"));    // only used last week
        assertTrue(service.check("C0000009"));    // never used
        assertFalse(service.isActive("C0000020")); // flagged card is refused
    }
}
