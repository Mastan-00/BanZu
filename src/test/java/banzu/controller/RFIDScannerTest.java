package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import banzu.model.FillUp;
import banzu.model.FuelCard;
import banzu.model.WeeklyCheckService;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks reading a tap (US1) and the green or red answer (US14). */
class RFIDScannerTest {

    private static final String CARD_ID = "04A3B2C1";

    private final ByteArrayOutputStream sent = new ByteArrayOutputStream();
    private String message;
    private RFIDScanner.Status status;
    private FillUp lastFillUp;

    /** A scanner with one known card and fake database and USB link. */
    private RFIDScanner scanner(String input) {
        CardRepository cards = new CardRepository() {
            @Override
            public Optional<FuelCard> findById(String id) {
                return Optional.of(new FuelCard(id)).filter(card -> CARD_ID.equals(id));
            }

            @Override
            public void updateState(FuelCard card) {
                // nothing to save in this test
            }
        };
        FillUpRepository fillUps = new FillUpRepository() {
            @Override
            public int save(FillUp fillUp) {
                return 1;
            }

            @Override
            public Optional<FillUp> findLastForCard(String id) {
                return Optional.ofNullable(lastFillUp);
            }
            
        @Override
        public List<FillUp> findByCard(String cardID) {
            return List.of(); // not needed in these tests
        }
        };
        WeeklyCheckService check = new WeeklyCheckService(cards, fillUps, flag -> { });
        WorkerScreenController controller =
                new WorkerScreenController(check, fillUps, 1, 4, Clock.systemDefaultZone());
        RFIDScanner scanner = new RFIDScanner(1, 4, check, controller,
                new ByteArrayInputStream(input.getBytes()), sent);
        scanner.setWorkerScreen(result -> {
            message = result.message();
            status = result.status();
        });
        return scanner;
    }

    @Test
    void readsOneCardIdPerLine() throws IOException {
        RFIDScanner scanner = scanner("\r\n" + CARD_ID + "\r\n");

        assertEquals(CARD_ID, scanner.readCardID());
        assertNull(scanner.readCardID());
    }

    @Test
    void allowedCardGetsGreen() {
        scanner("").handleCard(CARD_ID);

        assertEquals("G", sent.toString());
    }

    @Test
    void usedCardGetsRed() {
        lastFillUp = new FillUp(CARD_ID, 1, 4, LocalDateTime.now(), 15_000, 20);

        scanner("").handleCard(CARD_ID);

        assertEquals("R", sent.toString());
        assertTrue(message.contains("Already used"));
    }

    @Test
    void unknownCardGetsRed() {
        scanner("").handleCard("FFFFFFFF");

        assertEquals("R", sent.toString());
        assertEquals(RFIDScanner.Status.UNKNOWN, status);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void emptyCardIdIsAnError(String id) {
        RFIDScanner scanner = scanner("");

        assertThrows(IllegalArgumentException.class, () -> scanner.handleCard(id));
    }

    @Test
    void suggestsTheMaximumAmount() {
        assertEquals(FillUp.MAX_IQD, scanner("").suggestAmount());
    }
}
