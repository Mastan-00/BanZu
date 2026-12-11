package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests every transition in Table P4.1 (FuelCard states and stimuli). */
class FuelCardTest {

    private static final int CARD_ID = 1001;
    private static final String REASON = "Ambulance driver, emergency";

    private FuelCard cardIn(CardState state) {
        return new FuelCard(CARD_ID, state);
    }

    // ----- Initial state -----

    @Test
    void newCardStartsAvailable() {
        FuelCard card = new FuelCard(CARD_ID);
        assertEquals(CardState.AVAILABLE, card.getState());
        assertTrue(card.canFillUp());
    }

    // ----- Row: Available -----

    @Test
    void availableToUsedThisWeekWhenFillUpSaved() {
        FuelCard card = cardIn(CardState.AVAILABLE);
        card.fillUpSaved();
        assertEquals(CardState.USED_THIS_WEEK, card.getState());
        assertFalse(card.canFillUp());
    }

    @Test
    void availableToDeactivated() {
        FuelCard card = cardIn(CardState.AVAILABLE);
        card.deactivate();
        assertEquals(CardState.DEACTIVATED, card.getState());
    }

    // ----- Row: UsedThisWeek -----

    @Test
    void usedThisWeekToOverriddenWithReason() {
        FuelCard card = cardIn(CardState.USED_THIS_WEEK);
        card.overrideApproved(REASON);
        assertEquals(CardState.OVERRIDDEN, card.getState());
    }

    @Test
    void overrideWithEmptyReasonIsRefused() {
        FuelCard card = cardIn(CardState.USED_THIS_WEEK);
        assertThrows(IllegalArgumentException.class, () -> card.overrideApproved("  "));
        assertEquals(CardState.USED_THIS_WEEK, card.getState());
    }

    @Test
    void usedThisWeekToAvailableWhenWeekStarts() {
        FuelCard card = cardIn(CardState.USED_THIS_WEEK);
        card.weekStarts();
        assertEquals(CardState.AVAILABLE, card.getState());
    }

    @Test
    void usedThisWeekToDeactivated() {
        FuelCard card = cardIn(CardState.USED_THIS_WEEK);
        card.deactivate();
        assertEquals(CardState.DEACTIVATED, card.getState());
    }

    @Test
    void secondFillUpInSameWeekIsRefused() {
        FuelCard card = cardIn(CardState.USED_THIS_WEEK);
        assertThrows(IllegalStateException.class, card::fillUpSaved);
    }

    // ----- Row: Overridden -----

    @Test
    void overriddenToAvailableWhenWeekStarts() {
        FuelCard card = cardIn(CardState.OVERRIDDEN);
        card.weekStarts();
        assertEquals(CardState.AVAILABLE, card.getState());
    }

    @Test
    void overriddenToDeactivated() {
        FuelCard card = cardIn(CardState.OVERRIDDEN);
        card.deactivate();
        assertEquals(CardState.DEACTIVATED, card.getState());
    }

    // ----- Row: Deactivated -----

    @Test
    void deactivatedToFlaggedWhenTapped() {
        FuelCard card = cardIn(CardState.DEACTIVATED);
        card.flag();
        assertEquals(CardState.FLAGGED, card.getState());
    }

    @Test
    void deactivatedToAvailableWhenReactivated() {
        FuelCard card = cardIn(CardState.DEACTIVATED);
        card.reactivate();
        assertEquals(CardState.AVAILABLE, card.getState());
        assertTrue(card.isActive());
    }

    @Test
    void deactivatedToCancelled() {
        FuelCard card = cardIn(CardState.DEACTIVATED);
        card.cancel();
        assertEquals(CardState.CANCELLED, card.getState());
    }

    @Test
    void deactivatedCardCannotFillUp() {
        FuelCard card = cardIn(CardState.DEACTIVATED);
        assertFalse(card.canFillUp());
        assertThrows(IllegalStateException.class, card::fillUpSaved);
    }

    // ----- Row: Flagged -----

    @Test
    void flaggedToDeactivatedWhenReviewed() {
        FuelCard card = cardIn(CardState.FLAGGED);
        card.flagReviewed();
        assertEquals(CardState.DEACTIVATED, card.getState());
    }

    // ----- Final state and other invalid events -----

    @Test
    void cancelledCardAcceptsNoEvents() {
        FuelCard card = cardIn(CardState.CANCELLED);
        assertThrows(IllegalStateException.class, card::reactivate);
        assertThrows(IllegalStateException.class, card::deactivate);
        assertThrows(IllegalStateException.class, card::fillUpSaved);
    }

    @Test
    void weekStartsDoesNotChangeOtherStates() {
        FuelCard card = cardIn(CardState.DEACTIVATED);
        card.weekStarts();
        assertEquals(CardState.DEACTIVATED, card.getState());
    }

    @Test
    void cannotCancelAnActiveCard() {
        FuelCard card = cardIn(CardState.AVAILABLE);
        assertThrows(IllegalStateException.class, card::cancel);
    }
}
