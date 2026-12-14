package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Checks every arrow in our card state machine (Table P4.1) works, and wrong moves are blocked. */
class FuelCardTest {

    private static final String CARD_ID = "C0000001";
    private static final String REASON = "Ambulance driver, emergency";

    // Shortcut: gives us a card that's already in the state we want to test.
    private FuelCard cardIn(CardState state) {
        return new FuelCard(CARD_ID, state);
    }

    // ----- A new card -----

    @Test
    void newCardStartsAvailable() {
        FuelCard card = new FuelCard(CARD_ID);
        assertEquals(CardState.AVAILABLE, card.getState());
        assertTrue(card.canFillUp());
    }

    // ----- From AVAILABLE -----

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

    // ----- From USED_THIS_WEEK -----

    @Test
    void usedThisWeekToOverriddenWithReason() {
        FuelCard card = cardIn(CardState.USED_THIS_WEEK);
        card.overrideApproved(REASON);
        assertEquals(CardState.OVERRIDDEN, card.getState());
    }

    @Test
    void overrideWithEmptyReasonIsRefused() {
        FuelCard card = cardIn(CardState.USED_THIS_WEEK);
        // A blank reason must be refused, and the card must stay the same.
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
        // The once-a-week rule: a second fill-up must fail.
        assertThrows(IllegalStateException.class, card::fillUpSaved);
    }

    // ----- From OVERRIDDEN -----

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

    // ----- From DEACTIVATED -----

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

    // ----- From FLAGGED -----

    @Test
    void flaggedToDeactivatedWhenReviewed() {
        FuelCard card = cardIn(CardState.FLAGGED);
        card.flagReviewed();
        assertEquals(CardState.DEACTIVATED, card.getState());
    }

    // ----- Things that should NOT work -----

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

    // The error names the method that was called, so "cancel", like flag and reactivate do.
    @Test
    void cancelErrorNamesTheMethod() {
        FuelCard card = cardIn(CardState.AVAILABLE);
        IllegalStateException error = assertThrows(IllegalStateException.class, card::cancel);
        assertEquals("Card C0000001: cancel is not allowed when the card is AVAILABLE.", error.getMessage());
    }
}
