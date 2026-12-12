package banzu.model;

/**
 * One citizen's fuel card.
 *
 * <p>The card keeps track of its own state. Each public method is one
 * arrow from our state machine diagram (Figure P4.3). If you call a method
 * that isn't allowed right now, it throws an error instead of quietly
 * doing the wrong thing.</p>
 */
public class FuelCard {

    private final String cardID; // text, not a number: RFID chip IDs have letters and leading zeros
    private CardState state;    // changes as things happen to the card

    /**
     * Makes a brand new card. New cards always start as AVAILABLE.
     *
     * @param cardID the card's ID from the RFID chip, e.g. "C0000001"
     */
    public FuelCard(String cardID) {
        this(cardID, CardState.AVAILABLE);
    }

    /**
     * Makes a card that already exists, with the state we saved in the
     * database. CardRepository uses this when it loads a card.
     *
     * @param cardID the card's ID from the RFID chip, e.g. "C0000001"
     * @param state  the state we read from the database
     */
    public FuelCard(String cardID, CardState state) {
        // A card without a state makes no sense, so stop it right here.
        if (state == null) {
            throw new IllegalArgumentException("A card must have a state.");
        }
        this.cardID = cardID;
        this.state = state;
    }

    /** @return the card's ID, e.g. "C0000001" */
    public String getCardID() {
        return cardID;
    }

    /** @return the card's current state */
    public CardState getState() {
        return state;
    }

    /**
     * Is the card still usable (not blocked or cancelled)?
     *
     * @return true if AVAILABLE, USED_THIS_WEEK or OVERRIDDEN
     */
    public boolean isActive() {
        return state.isActive();
    }

    /**
     * Can this card get a normal fill-up right now?
     *
     * @return true only if the card is AVAILABLE
     */
    public boolean canFillUp() {
        return state == CardState.AVAILABLE;
    }

    /** Call after a fill-up is saved. The card is now used for this week. */
    public void fillUpSaved() {
        requireState("fillUpSaved", CardState.AVAILABLE);
        state = CardState.USED_THIS_WEEK;
    }

    /**
     * A supervisor allowed a second fill-up this week.
     * The PIN is checked before this (in OverrideService), so here we
     * only need the reason.
     *
     * @param reason why the supervisor allowed it, can't be empty
     */
    public void overrideApproved(String reason) {
        requireState("overrideApproved", CardState.USED_THIS_WEEK);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("An override needs a reason.");
        }
        state = CardState.OVERRIDDEN;
    }

    /**
     * Runs every Monday. Used cards become AVAILABLE again.
     * Blocked, flagged or cancelled cards stay as they are.
     */
    public void weekStarts() {
        if (state == CardState.USED_THIS_WEEK || state == CardState.OVERRIDDEN) {
            state = CardState.AVAILABLE;
        }
        // Any other state: do nothing, a new week doesn't affect it.
    }

    /** Blocks the card. Only works if the card is currently usable. */
    public void deactivate() {
        if (!state.isActive()) {
            throw invalidEvent("deactivate");
        }
        state = CardState.DEACTIVATED;
    }

    /** Unblocks a blocked card. It starts fresh as AVAILABLE. */
    public void reactivate() {
        requireState("reactivate", CardState.DEACTIVATED);
        state = CardState.AVAILABLE;
    }

    /** Someone tapped a blocked card, so we flag it for a supervisor. */
    public void flag() {
        requireState("flag", CardState.DEACTIVATED);
        state = CardState.FLAGGED;
    }

    /** A supervisor checked the flag. The card goes back to just blocked. */
    public void flagReviewed() {
        requireState("flagReviewed", CardState.FLAGGED);
        state = CardState.DEACTIVATED;
    }

    /** Cancels a blocked card for good. There's no way back from this. */
    public void cancel() {
        requireState("cardCancelled", CardState.DEACTIVATED);
        state = CardState.CANCELLED;
    }

    /**
     * Throws an error if the card isn't in the state we need.
     *
     * @param event    name of the action, shown in the error
     * @param expected the state the card has to be in
     */
    private void requireState(String event, CardState expected) {
        if (state != expected) {
            throw invalidEvent(event);
        }
    }

    /**
     * Makes the error for an action that isn't allowed right now.
     *
     * @param event name of the action
     * @return an error like "Card C0000001: flag is not allowed when the card is AVAILABLE."
     */
    private IllegalStateException invalidEvent(String event) {
        return new IllegalStateException(
                "Card " + cardID + ": " + event + " is not allowed when the card is " + state + ".");
    }
}
