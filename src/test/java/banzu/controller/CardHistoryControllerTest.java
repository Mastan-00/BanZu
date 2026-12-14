package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.controller.CardHistoryController.Result;
import banzu.controller.CardHistoryController.Row;
import banzu.data.CardRepository;
import banzu.data.DatabaseConnection;
import banzu.data.DatabaseException;
import banzu.data.FillUpRepository;
import banzu.data.OverrideRepository;
import banzu.data.SqliteCardRepository;
import banzu.data.SqliteFillUpRepository;
import banzu.data.SqliteOverrideRepository;
import banzu.model.CardHistoryService;
import banzu.model.CardState;
import banzu.model.FillUp;
import banzu.model.FuelCard;
import banzu.model.SupervisorOverride;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks what the card history screen will show, without any window. */
class CardHistoryControllerTest {

    private static final LocalDateTime MONDAY = LocalDateTime.of(2026, 12, 14, 10, 30, 15);
    private static final LocalDateTime LAST_WEEK = LocalDateTime.of(2026, 12, 7, 8, 5);
    private static final Duration NFR2_LIMIT = Duration.ofSeconds(3);

    private final Map<String, FuelCard> cards = new HashMap<>();
    private final Map<String, List<FillUp>> histories = new HashMap<>();
    private final Map<Integer, SupervisorOverride> overrides = new HashMap<>();
    private boolean databaseDown;
    private CardHistoryController controller;

    @BeforeEach
    void setUp() {
        controller = new CardHistoryController(
                new CardHistoryService(new FakeCards(), new FakeFillUps(), new FakeOverrides()));
    }

    // The status goes at the top, and every column is filled in, newest first.
    @Test
    void foundCardShowsStatusAndRowsNewestFirst() {
        cards.put("C0000003", new FuelCard("C0000003", CardState.AVAILABLE));
        FillUp newest = new FillUp(4, "C0000003", 2, 5, MONDAY, 15_000, 20.0);
        FillUp older = new FillUp(3, "C0000003", 2, 5, LAST_WEEK, 10_000, 13.5);
        histories.put("C0000003", List.of(newest, older));
        overrides.put(4, new SupervisorOverride("C0000003", 2, "Ambulance driver", MONDAY));

        Result result = controller.search("C0000003");

        assertEquals("Card C0000003: AVAILABLE", result.status());
        assertEquals("2 fill-ups, newest first.", result.message());
        assertEquals(List.of(new Row("2026-12-14", "10:30", 2, 5, 15_000, 20.0, "Yes"),
                new Row("2026-12-07", "08:05", 2, 5, 10_000, 13.5, "No")), result.rows());
    }

    // An empty box gives a message, not an error, and nothing is searched.
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void emptyBoxShowsMessage(String typed) {
        Result result = controller.search(typed);

        assertEquals("Please enter a card ID.", result.message());
        assertEquals("", result.status());
        assertTrue(result.rows().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"C9999999", "X0000001", "c9999999"})
    void unknownCardShowsNoCardFound(String typed) {
        Result result = controller.search(typed);

        assertEquals("No card found", result.message());
        assertEquals("", result.status());
        assertTrue(result.rows().isEmpty());
    }

    // A real card that never filled up still shows its status, with an empty table.
    @Test
    void cardWithNoFillUpsShowsStatusAndEmptyTable() {
        cards.put("C0000060", new FuelCard("C0000060", CardState.DEACTIVATED));

        Result result = controller.search(" c0000060 ");

        assertEquals("Card C0000060: DEACTIVATED", result.status());
        assertEquals("This card has no fill-ups yet.", result.message());
        assertTrue(result.rows().isEmpty());
    }

    @Test
    void databaseProblemShowsMessageInsteadOfCrashing() {
        databaseDown = true;

        Result result = controller.search("C0000001");

        assertEquals("Could not load the card history. Try again.", result.message());
        assertTrue(result.rows().isEmpty());
    }

    // One fill-up says "1 fill-up.", not "1 fill-ups".
    @Test
    void oneFillUpUsesSingularWord() {
        cards.put("C0000002", new FuelCard("C0000002", CardState.AVAILABLE));
        histories.put("C0000002", List.of(new FillUp(2, "C0000002", 1, 4, MONDAY, 15_000, 20.0)));

        assertEquals("1 fill-up.", controller.search("C0000002").message());
    }

    // The screen gets a copy, so it can't change the history by mistake.
    @Test
    void rowsCannotBeChanged() {
        cards.put("C0000001", new FuelCard("C0000001", CardState.AVAILABLE));
        histories.put("C0000001", List.of(new FillUp(1, "C0000001", 1, 4, MONDAY, 15_000, 20.0)));

        List<Row> rows = controller.search("C0000001").rows();

        assertThrows(UnsupportedOperationException.class, rows::clear);
    }

    // Same words as the other supervisor windows, so the supervisor knows to type instead.
    @Test
    void scannerMissingTellsSupervisorToType() {
        assertEquals("Scanner not connected. Type the card ID instead.", controller.scannerMissingMessage());
    }

    @Test
    void tappedCardIdIsTidied() {
        assertEquals("C0000010", controller.cardIDFromTap(" c0000010 "));
        assertEquals("", controller.cardIDFromTap(null));
    }

    // NFR2 / TC10: a search on the full sample database takes under 3 seconds.
    @Test
    void searchOnSampleDatabaseIsUnderThreeSeconds(@TempDir Path folder) {
        DatabaseConnection database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("test.db"));
        database.runScript(Path.of("db", "schema.sql"));
        database.runScript(Path.of("db", "sample_data.sql"));
        CardHistoryController real = new CardHistoryController(new CardHistoryService(
                new SqliteCardRepository(database), new SqliteFillUpRepository(database),
                new SqliteOverrideRepository(database)));

        Result result = assertTimeout(NFR2_LIMIT, () -> real.search("C0000003"));

        assertEquals(List.of("Yes", "No"), result.rows().stream().map(Row::override).toList());
    }

    /** Cards kept in a map instead of the database. */
    private class FakeCards implements CardRepository {
        @Override
        public Optional<FuelCard> findById(String cardID) {
            if (databaseDown) {
                throw new DatabaseException("Database is down", null);
            }
            return Optional.ofNullable(cards.get(cardID));
        }

        @Override
        public void updateState(FuelCard card) {
            throw new UnsupportedOperationException("The history screen never changes cards.");
        }
    }

    /** Fill-ups kept in a map instead of the database. */
    private class FakeFillUps implements FillUpRepository {
        @Override
        public int save(FillUp fillUp) {
            throw new UnsupportedOperationException("The history screen never saves fill-ups.");
        }

        @Override
        public Optional<FillUp> findLastForCard(String cardID) {
            throw new UnsupportedOperationException("The history screen only needs findByCard.");
        }

        @Override
        public List<FillUp> findByCard(String cardID) {
            return histories.getOrDefault(cardID, List.of());
        }
    }

    /** Overrides kept in a map, by fill-up ID. */
    private class FakeOverrides implements OverrideRepository {
        @Override
        public int saveWithFillUp(FillUp fillUp, SupervisorOverride override) {
            throw new UnsupportedOperationException("The history screen never saves overrides.");
        }

        @Override
        public Optional<SupervisorOverride> findByFillUp(int fillUpId) {
            return Optional.ofNullable(overrides.get(fillUpId));
        }
    }
}
