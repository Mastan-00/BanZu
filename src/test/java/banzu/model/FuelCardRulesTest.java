package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * More checks on Aran's FuelCard: the moves FuelCardTest doesn't try.
 * Every state is tried for the override (US4) and the Monday reset (US2),
 * plus a missing reason, a missing state and the error message.
 */
class FuelCardRulesTest {

    private static final String CARD_ID = "C0000001";
    private static final String REASON = "Ambulance driver, emergency";

    private FuelCard cardIn(CardState state) {
        return new FuelCard(CARD_ID, state);
    }

    // US4: only a card that was already used this week can be overridden.
    // A second override in the same week (OVERRIDDEN) must be refused too.
    @ParameterizedTest(name = "override on a {0} card is refused")
    @EnumSource(value = CardState.class, names = "USED_THIS_WEEK", mode = EnumSource.Mode.EXCLUDE)
    void overrideOnlyWorksOnAUsedCard(CardState state) {
        FuelCard card = cardIn(state);

        assertThrows(IllegalStateException.class, () -> card.overrideApproved(REASON));
        assertEquals(state, card.getState()); // a refused move must not change the card
    }

    // FuelCardTest tries "  ". A null or empty reason must be refused the same way.
    @ParameterizedTest(name = "reason \"{0}\" is refused")
    @NullAndEmptySource
    @ValueSource(strings = {"\t", "\n"})
    void overrideWithoutAReasonIsRefused(String reason) {
        FuelCard card = cardIn(CardState.USED_THIS_WEEK);

        assertThrows(IllegalArgumentException.class, () -> card.overrideApproved(reason));
        assertEquals(CardState.USED_THIS_WEEK, card.getState());
    }

    // US2: the Monday reset only frees used cards. Blocked ones must stay blocked.
    @ParameterizedTest(name = "{0} after Monday: {1}")
    @CsvSource({
        "AVAILABLE,      AVAILABLE",
        "USED_THIS_WEEK, AVAILABLE",
        "OVERRIDDEN,     AVAILABLE",
        "DEACTIVATED,    DEACTIVATED",
        "FLAGGED,        FLAGGED",
        "CANCELLED,      CANCELLED"
    })
    void mondayResetOnlyFreesUsedCards(CardState before, CardState after) {
        FuelCard card = cardIn(before);

        card.weekStarts();

        assertEquals(after, card.getState());
    }

    // Only AVAILABLE can fill up, but the first three states still count as active.
    @ParameterizedTest(name = "{0}: active {1}, can fill up {2}")
    @CsvSource({
        "AVAILABLE,      true,  true",
        "USED_THIS_WEEK, true,  false",
        "OVERRIDDEN,     true,  false",
        "DEACTIVATED,    false, false",
        "FLAGGED,        false, false",
        "CANCELLED,      false, false"
    })
    void activeAndCanFillUpMatchTheState(CardState state, boolean active, boolean canFillUp) {
        FuelCard card = cardIn(state);

        assertEquals(active, card.isActive());
        assertEquals(canFillUp, card.canFillUp());
    }

    @Test
    void cardWithoutAStateIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new FuelCard(CARD_ID, null));
    }

    // A card that is already flagged can't be flagged again; WeeklyCheckService relies on this.
    @Test
    void flaggedCardCannotBeFlaggedAgain() {
        FuelCard card = cardIn(CardState.FLAGGED);

        IllegalStateException error = assertThrows(IllegalStateException.class, card::flag);

        assertEquals("Card C0000001: flag is not allowed when the card is FLAGGED.", error.getMessage());
    }
}
