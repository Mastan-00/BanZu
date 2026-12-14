package banzu.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import banzu.model.CardState;
import banzu.model.FuelCard;
import java.nio.file.Path;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Teammate test on Diya's SqliteCardRepository: every block and unblock move
 * on a card has to survive a save and a fresh load from the real database.
 */
class CardLifeCycleSavingTest {

    private static final Path SCHEMA = Path.of("db", "schema.sql");
    private static final Path SAMPLE_DATA = Path.of("db", "sample_data.sql");

    private SqliteCardRepository cards;

    @BeforeEach
    void buildDatabase(@TempDir Path folder) {
        DatabaseConnection database = new DatabaseConnection("jdbc:sqlite:" + folder.resolve("test.db"));
        database.runScript(SCHEMA);
        database.runScript(SAMPLE_DATA);
        cards = new SqliteCardRepository(database);
    }

    /** Loads the card, which must be in the sample data. */
    private FuelCard load(String cardID) {
        return cards.findById(cardID).orElseThrow();
    }

    // Sample data: C0000010 AVAILABLE, C0000060 DEACTIVATED, C0000020 FLAGGED.
    @ParameterizedTest(name = "{0}: {1} -> {2} is saved")
    @CsvSource({
        "C0000010, deactivate,   DEACTIVATED",
        "C0000060, reactivate,   AVAILABLE",
        "C0000060, flag,         FLAGGED",
        "C0000020, flagReviewed, DEACTIVATED",
        "C0000060, cancel,       CANCELLED"
    })
    void moveIsSavedAndLoadedBack(String cardID, String move, CardState expected) {
        FuelCard card = load(cardID);

        moveFor(move).accept(card);
        cards.updateState(card);

        assertEquals(expected, load(cardID).getState()); // a fresh load, not the same object
    }

    // Once cancelled and saved, the card stays dead after a reload too.
    @Test
    void cancelledCardStillRefusesReactivateAfterReload() {
        FuelCard card = load("C0000060");
        card.cancel();
        cards.updateState(card);

        FuelCard reloaded = load("C0000060");

        assertThrows(IllegalStateException.class, reloaded::reactivate);
    }

    /** Turns the method name from the table into the call. */
    private static Consumer<FuelCard> moveFor(String move) {
        return switch (move) {
            case "deactivate" -> FuelCard::deactivate;
            case "reactivate" -> FuelCard::reactivate;
            case "flag" -> FuelCard::flag;
            case "flagReviewed" -> FuelCard::flagReviewed;
            case "cancel" -> FuelCard::cancel;
            default -> throw new IllegalArgumentException("Unknown move " + move);
        };
    }
}
