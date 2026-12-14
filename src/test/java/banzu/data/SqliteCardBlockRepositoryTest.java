package banzu.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.model.BlockCardService;
import banzu.model.CardBlock;
import banzu.model.CardState;
import banzu.model.FuelCard;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs the block SQL on a fresh copy of the sample database. */
class SqliteCardBlockRepositoryTest {

    private static final Path SCHEMA = Path.of("db", "schema.sql");
    private static final Path SAMPLE_DATA = Path.of("db", "sample_data.sql");
    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 12, 15, 9, 30, 0);

    private SqliteCardRepository cards;
    private SqliteCardBlockRepository blocks;

    @BeforeEach
    void buildDatabase(@TempDir Path folder) {
        DatabaseConnection database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("test.db"));
        database.runScript(SCHEMA);
        database.runScript(SAMPLE_DATA);
        cards = new SqliteCardRepository(database);
        blocks = new SqliteCardBlockRepository(database);
    }

    @Test
    void blockSavesStateAndReason() {
        FuelCard card = new FuelCard("C0000001", CardState.AVAILABLE);
        card.deactivate();
        CardBlock block = new CardBlock("C0000001", 2, CardBlock.Action.BLOCK, "Lost card", WHEN);

        blocks.save(card, block);

        assertEquals(CardState.DEACTIVATED, cards.findById("C0000001").orElseThrow().getState());
        assertEquals(List.of(block), blocks.findByCard("C0000001"));
    }

    // The real service with the real database: block then unblock, both reasons kept in order.
    @Test
    void blockThenUnblockKeepsBothReasons() {
        BlockCardService service = new BlockCardService(cards, blocks);

        service.block("C0000005", 2, "Stolen");
        service.unblock("C0000005", 3, "Owner found it");

        assertEquals(CardState.AVAILABLE, cards.findById("C0000005").orElseThrow().getState());
        List<CardBlock> history = blocks.findByCard("C0000005");
        assertEquals(List.of("Stolen", "Owner found it"), history.stream().map(CardBlock::reason).toList());
        assertEquals(3, history.get(1).supervisorId());
    }

    @Test
    void cardWithNoBlocksHasEmptyHistory() {
        assertTrue(blocks.findByCard("C0000002").isEmpty());
    }

    // Supervisor 999 doesn't exist, so the insert fails. The status change must be undone too.
    @Test
    void failedSaveLeavesCardAsItWas() {
        FuelCard card = new FuelCard("C0000001", CardState.AVAILABLE);
        card.deactivate();
        CardBlock block = new CardBlock("C0000001", 999, CardBlock.Action.BLOCK, "Lost card", WHEN);

        assertThrows(DatabaseException.class, () -> blocks.save(card, block));

        assertEquals(CardState.AVAILABLE, cards.findById("C0000001").orElseThrow().getState());
        assertTrue(blocks.findByCard("C0000001").isEmpty());
    }
}
