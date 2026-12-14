package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.CardRepository;
import banzu.model.CardState;
import banzu.model.FuelCard;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks the "Review flagged cards" logic without any window or database. */
class ReviewFlaggedControllerTest {

    /** Keeps cards in a map instead of the database, and remembers what got saved. */
    private static class FakeCards implements CardRepository {
        private final Map<String, CardState> states = new TreeMap<>();
        private final List<String> saved = new ArrayList<>();

        void add(String cardID, CardState state) {
            states.put(cardID, state);
        }

        @Override
        public Optional<FuelCard> findById(String cardID) {
            return Optional.ofNullable(states.get(cardID)).map(state -> new FuelCard(cardID, state));
        }

        @Override
        public void updateState(FuelCard card) {
            states.put(card.getCardID(), card.getState());
            saved.add(card.getCardID());
        }

        @Override
        public List<FuelCard> findByState(CardState state) {
            return states.entrySet().stream()
                    .filter(entry -> entry.getValue() == state)
                    .map(entry -> new FuelCard(entry.getKey(), state))
                    .toList();
        }
    }

    private FakeCards cards;
    private ReviewFlaggedController controller;

    @BeforeEach
    void setUp() {
        cards = new FakeCards();
        cards.add("C0000001", CardState.AVAILABLE);
        cards.add("C0000020", CardState.FLAGGED);
        cards.add("C0000035", CardState.FLAGGED);
        cards.add("C0000060", CardState.DEACTIVATED);
        controller = new ReviewFlaggedController(cards);
    }

    @Test
    void listShowsOnlyFlaggedCards() {
        assertEquals(List.of("C0000020", "C0000035"), controller.flaggedCards());
    }

    // After review the card is blocked again, saved, and gone from the list.
    @Test
    void reviewedCardGoesBackToDeactivated() {
        controller.markReviewed("C0000020");

        assertEquals(CardState.DEACTIVATED, cards.findById("C0000020").orElseThrow().getState());
        assertEquals(List.of("C0000020"), cards.saved);
        assertEquals(List.of("C0000035"), controller.flaggedCards());
    }

    // Only a flagged card can be reviewed. Anything else is refused and nothing is saved.
    @ParameterizedTest
    @EnumSource(value = CardState.class, names = "FLAGGED", mode = EnumSource.Mode.EXCLUDE)
    void cardThatIsNotFlaggedIsRefused(CardState state) {
        cards.add("C0000050", state);

        assertThrows(IllegalStateException.class, () -> controller.markReviewed("C0000050"));
        assertEquals(state, cards.findById("C0000050").orElseThrow().getState());
        assertTrue(cards.saved.isEmpty());
    }

    // Reviewing twice (e.g. two supervisors at once) fails the second time.
    @Test
    void sameCardCantBeReviewedTwice() {
        controller.markReviewed("C0000020");
        assertThrows(IllegalStateException.class, () -> controller.markReviewed("C0000020"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void noCardPickedIsRefused(String cardID) {
        assertThrows(IllegalArgumentException.class, () -> controller.markReviewed(cardID));
    }

    @Test
    void unknownCardIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> controller.markReviewed("X9999999"));
        assertTrue(cards.saved.isEmpty());
    }

    @Test
    void noFlaggedCardsGivesEmptyList() {
        controller.markReviewed("C0000020");
        controller.markReviewed("C0000035");
        assertTrue(controller.flaggedCards().isEmpty());
    }
}
