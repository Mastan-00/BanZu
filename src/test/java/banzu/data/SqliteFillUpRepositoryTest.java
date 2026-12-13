package banzu.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.model.FillUp;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests the card history search, findByCard (US5, NFR2), on a fresh copy of our database. */
class SqliteFillUpRepositoryTest {

    private static final Path SCHEMA = Path.of("db", "schema.sql");
    private static final Path SAMPLE_DATA = Path.of("db", "sample_data.sql");
    private static final LocalDateTime WHEN = LocalDateTime.of(2025, 3, 10, 9, 30, 0);
    private static final long MAX_SEARCH_MS = 3_000; // NFR2: history search under 3 seconds
    private static final int BIG_TABLE_ROWS = 10_000;

    private DatabaseConnection database;
    private SqliteFillUpRepository fillUps;

    @BeforeEach
    void buildDatabase(@TempDir Path folder) {
        database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("test.db"));
        database.runScript(SCHEMA);
        database.runScript(SAMPLE_DATA);
        fillUps = new SqliteFillUpRepository(database);
    }

    // ----- What comes back -----

    @ParameterizedTest(name = "{0} has {1} fill-ups")
    @CsvSource({"C0000001, 2", "C0000003, 2", "C0000006, 1", "C0000050, 0"})
    void historyHasEveryFillUpOfTheCard(String cardID, int expected) {
        // From sample_data.sql: C0000001 was used last week and this week, C0000003 twice
        // this week (with an override), C0000006 last week only, C0000050 never.
        List<FillUp> history = fillUps.findByCard(cardID);
        assertEquals(expected, history.size());
        assertTrue(history.stream().allMatch(fillUp -> fillUp.getCardID().equals(cardID)));
    }

    @Test
    void historyIsNewestFirst() {
        List<FillUp> history = fillUps.findByCard("C0000001");
        assertTrue(history.get(0).getDateTime().isAfter(history.get(1).getDateTime()));
    }

    @Test
    void sameTimeShowsTheOneSavedLastFirst() {
        int first = fillUps.save(new FillUp("C0000050", 1, 4, WHEN, 7_500, 10));
        int second = fillUps.save(new FillUp("C0000050", 2, 5, WHEN, 15_000, 20));
        List<FillUp> history = fillUps.findByCard("C0000050");
        assertEquals(second, history.get(0).getFillUpId());
        assertEquals(first, history.get(1).getFillUpId());
    }

    @Test
    void savedFillUpComesBackWithEveryField() {
        int id = fillUps.save(new FillUp("C0000050", 3, 6, WHEN, 22_500, 30));
        FillUp found = fillUps.findByCard("C0000050").get(0);
        assertEquals(id, found.getFillUpId());
        assertEquals(3, found.getStationId());
        assertEquals(6, found.getWorkerId());
        assertEquals(WHEN, found.getDateTime());
        assertEquals(22_500, found.getAmountIqd());
        assertEquals(30, found.getLitres());
    }

    @ParameterizedTest
    @ValueSource(strings = {"C0000050", "X9999999"})
    void cardWithoutFillUpsGivesAnEmptyListNotNull(String cardID) {
        // A card that was never used, and a card that doesn't exist at all.
        List<FillUp> history = fillUps.findByCard(cardID);
        assertNotNull(history);
        assertTrue(history.isEmpty());
    }

    // ----- Errors -----

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void emptyCardIdIsRefusedWithAMessage(String cardID) {
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> fillUps.findByCard(cardID));
        assertEquals(SqliteFillUpRepository.MSG_NO_CARD_ID, error.getMessage());
    }

    // ----- Speed (NFR2, TC10) -----

    @Test
    void searchOnABigTableTakesUnderThreeSeconds() throws SQLException {
        addManyFillUps(BIG_TABLE_ROWS);
        long start = System.nanoTime();
        List<FillUp> history = fillUps.findByCard("C0000099");
        long tookMs = (System.nanoTime() - start) / 1_000_000;

        System.out.println("findByCard on " + BIG_TABLE_ROWS + " fill-ups took " + tookMs + " ms");
        assertEquals(BIG_TABLE_ROWS / 100, history.size());
        assertTrue(tookMs < MAX_SEARCH_MS, "took " + tookMs + " ms");
    }

    /**
     * Fills the table with many fill-ups spread over all 100 cards. One transaction
     * and a batch, so adding them is quick; only the search itself is timed.
     */
    private void addManyFillUps(int rows) throws SQLException {
        String sql = "INSERT INTO fill_up (card_id, station_id, worker_id, date_time, amount_iqd, litres) "
                + "VALUES (?, ?, 4, ?, 7500, 10)";
        try (Connection connection = database.open();
             PreparedStatement insert = connection.prepareStatement(sql)) {
            connection.setAutoCommit(false);
            for (int i = 0; i < rows; i++) {
                insert.setString(1, String.format("C%07d", i % 100 + 1));
                insert.setInt(2, i % 5 + 1);
                insert.setString(3, DatabaseConnection.toText(WHEN.minusHours(i)));
                insert.addBatch();
            }
            insert.executeBatch();
            connection.commit();
        }
    }
}
