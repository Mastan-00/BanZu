package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.controller.BlockCardController.Result;
import banzu.data.CardBlockRepository;
import banzu.data.CardRepository;
import banzu.data.DatabaseException;
import banzu.model.BlockCardService;
import banzu.model.CardBlock;
import banzu.model.CardState;
import banzu.model.FuelCard;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks the messages the Block / unblock card screen shows. Runs without a screen. */
class BlockCardControllerTest {

    private static final int SUPERVISOR = 3;

    private final Map<String, FuelCard> cards = new HashMap<>();
    private final List<CardBlock> saved = new ArrayList<>();
    private boolean databaseDown;
    private BlockCardController controller;

    @BeforeEach
    void setUp() {
        cards.put("C0000001", new FuelCard("C0000001", CardState.AVAILABLE));
        cards.put("C0000020", new FuelCard("C0000020", CardState.DEACTIVATED));
        cards.put("C0000040", new FuelCard("C0000040", CardState.CANCELLED));
        cards.put("C0000060", new FuelCard("C0000060", CardState.FLAGGED));
        controller = new BlockCardController(new BlockCardService(new FakeCards(), new FakeBlocks()), SUPERVISOR);
    }

    @Test
    void blockShowsSuccessAndSavesSupervisor() {
        Result result = controller.block("C0000001", "Lost card");

        assertEquals(new Result(true, "Card C0000001 is now blocked."), result);
        assertEquals(SUPERVISOR, saved.get(0).supervisorId());
    }

    @Test
    void unblockShowsSuccess() {
        assertEquals(new Result(true, "Card C0000020 is unblocked and can fill up again."),
                controller.unblock("C0000020", "Card found"));
    }

    // Every refusal comes back as a message on the screen, never as a crash.
    @ParameterizedTest(name = "{0} {1} -> {3}")
    @CsvSource(delimiter = '|', value = {
        "block   | C0000001 | ''        | Please give a reason.",
        "block   | ''       | Lost card | Please type a card ID.",
        "block   | C1234567 | Lost card | There's no card with ID C1234567.",
        "block   | C0000040 | Lost card | Card C0000040 is cancelled for good, so it can't be changed.",
        "block   | C0000060 | Lost card | Card C0000060 is flagged. Review the flag first.",
        "unblock | C0000001 | Found     | Card C0000001 isn't blocked."
    })
    void refusalBecomesMessage(String button, String cardID, String reason, String message) {
        Result result = button.equals("block")
                ? controller.block(cardID, reason)
                : controller.unblock(cardID, reason);

        assertFalse(result.done());
        assertEquals(message, result.message());
        assertTrue(saved.isEmpty());
    }

    @Test
    void databaseProblemIsShownNotThrown() {
        databaseDown = true;

        Result result = controller.block("C0000001", "Lost card");

        assertEquals(new Result(false, BlockCardController.MSG_NOT_SAVED), result);
    }

    private class FakeCards implements CardRepository {
        @Override
        public Optional<FuelCard> findById(String cardID) {
            return Optional.ofNullable(cards.get(cardID)).map(c -> new FuelCard(c.getCardID(), c.getState()));
        }

        @Override
        public void updateState(FuelCard card) {
            throw new AssertionError("Not used by blocks.");
        }
    }

    // ----- Tapping a card on the scanner fills in the card ID -----

    @ParameterizedTest(name = "tap \"{0}\" -> {1}")
    @CsvSource({
        "C0000010, C0000010",
        "c0000010, C0000010",       // capitals, like a typed ID
        "' C0000060 ', C0000060",   // stray spaces from the serial line
        "AA969032, AA969032",       // a chip we don't know keeps its UID
    })
    void tappedCardGoesInTheBoxTidied(String tapped, String expected) {
        assertEquals(expected, controller.cardIDFromTap(tapped));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void emptyTapIsRefused(String tapped) {
        assertThrows(IllegalArgumentException.class, () -> controller.cardIDFromTap(tapped));
    }

    @Test
    void scannedMessageSaysWhatToDoNext() {
        assertEquals("Card C0000010 scanned. Type the reason, then press Block or Unblock.",
                controller.scannedMessage("C0000010"));
    }

    @Test
    void tappedCardCanThenBeBlocked() {
        String id = controller.cardIDFromTap(" c0000001 ");

        assertTrue(controller.block(id, "Stolen").done());
    }

    @Test
    void noScannerTellsTheSupervisorToType() {
        assertEquals("Scanner not connected. Type the card ID instead.",
                controller.scannerMissingMessage());
    }

    private class FakeBlocks implements CardBlockRepository {
        @Override
        public void save(FuelCard card, CardBlock block) {
            if (databaseDown) {
                throw new DatabaseException("Database is down", null);
            }
            cards.put(card.getCardID(), card);
            saved.add(block);
        }

        @Override
        public List<CardBlock> findByCard(String cardID) {
            return List.of();
        }
    }
}
