package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.CardBlockRepository;
import banzu.data.CardRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks blocking and unblocking cards, using fake repositories instead of the database. */
class BlockCardServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Baghdad");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 9, 30);
    private static final int SUPERVISOR = 2;

    private final Map<String, FuelCard> cards = new HashMap<>();
    private final List<CardBlock> saved = new ArrayList<>();
    private BlockCardService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new BlockCardService(new FakeCards(), new FakeBlocks(), clock);
    }

    private void addCard(String cardID, CardState state) {
        cards.put(cardID, new FuelCard(cardID, state));
    }

    // Any usable card can be blocked, and the reason is saved with it.
    @ParameterizedTest
    @EnumSource(value = CardState.class, names = {"AVAILABLE", "USED_THIS_WEEK", "OVERRIDDEN"})
    void usableCardGetsBlocked(CardState state) {
        addCard("C0000001", state);

        FuelCard card = service.block("C0000001", SUPERVISOR, "Lost card");

        assertEquals(CardState.DEACTIVATED, card.getState());
        assertEquals(List.of(new CardBlock("C0000001", SUPERVISOR, CardBlock.Action.BLOCK, "Lost card", NOW)),
                saved);
    }

    @Test
    void blockedCardGetsUnblocked() {
        addCard("C0000020", CardState.DEACTIVATED);

        FuelCard card = service.unblock("C0000020", SUPERVISOR, "Card found");

        assertEquals(CardState.AVAILABLE, card.getState());
        assertEquals(CardBlock.Action.UNBLOCK, saved.get(0).action());
    }

    // Small typing slips (spaces, lower case) still find the card. The reason is trimmed too.
    @Test
    void cardIdAndReasonAreTidiedUp() {
        addCard("C0000001", CardState.AVAILABLE);

        service.block("  c0000001 ", SUPERVISOR, "  Stolen  ");

        assertEquals("C0000001", saved.get(0).cardID());
        assertEquals("Stolen", saved.get(0).reason());
    }

    // Aran's rule: no reason, no change.
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void reasonIsRequired(String reason) {
        addCard("C0000001", CardState.AVAILABLE);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.block("C0000001", SUPERVISOR, reason));

        assertEquals(BlockCardService.MSG_NO_REASON, error.getMessage());
        assertEquals(CardState.AVAILABLE, cards.get("C0000001").getState());
        assertTrue(saved.isEmpty());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void cardIdIsRequired(String cardID) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.unblock(cardID, SUPERVISOR, "Card found"));
        assertEquals(BlockCardService.MSG_NO_CARD, error.getMessage());
    }

    @Test
    void unknownCardIsRefused() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.block("C9999999", SUPERVISOR, "Lost card"));
        assertEquals("There's no card with ID C9999999.", error.getMessage());
    }

    // Each wrong state gets its own clear message, and nothing is saved.
    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource(delimiter = '|', value = {
        "block   | DEACTIVATED    | Card C0000001 is already blocked.",
        "block   | FLAGGED        | Card C0000001 is flagged. Review the flag first.",
        "block   | CANCELLED      | Card C0000001 is cancelled for good, so it can't be changed.",
        "unblock | AVAILABLE      | Card C0000001 isn't blocked.",
        "unblock | USED_THIS_WEEK | Card C0000001 isn't blocked.",
        "unblock | FLAGGED        | Card C0000001 is flagged. Review the flag first.",
        "unblock | CANCELLED      | Card C0000001 is cancelled for good, so it can't be changed."
    })
    void wrongStateIsRefused(String action, CardState state, String message) {
        addCard("C0000001", state);

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> {
            if (action.equals("block")) {
                service.block("C0000001", SUPERVISOR, "Some reason");
            } else {
                service.unblock("C0000001", SUPERVISOR, "Some reason");
            }
        });

        assertEquals(message, error.getMessage());
        assertEquals(state, cards.get("C0000001").getState());
        assertTrue(saved.isEmpty());
    }

    private class FakeCards implements CardRepository {
        @Override
        public Optional<FuelCard> findById(String cardID) {
            FuelCard card = cards.get(cardID);
            // Hand out a copy, like the real database would.
            return Optional.ofNullable(card).map(c -> new FuelCard(c.getCardID(), c.getState()));
        }

        @Override
        public void updateState(FuelCard card) {
            throw new AssertionError("Blocks must be saved through CardBlockRepository, with their reason.");
        }
    }

    private class FakeBlocks implements CardBlockRepository {
        @Override
        public void save(FuelCard card, CardBlock block) {
            cards.put(card.getCardID(), card);
            saved.add(block);
        }

        @Override
        public List<CardBlock> findByCard(String cardID) {
            return saved.stream().filter(b -> b.cardID().equals(cardID)).toList();
        }
    }
}
