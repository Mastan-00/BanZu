package banzu.model;

/**
 * A citizen's fuel card and its life cycle.
 *
 * <p>Each public method is one event from the state machine diagram
 * (Figure P4.3). An event that has no transition from the current state
 * throws {@link IllegalStateException}, so a wrong action can never be
 * saved by mistake (for example, a fill-up on a deactivated card).</p>
 */
public class FuelCard {

    private final int cardID;
    private CardState state;

    /**
     * Creates a newly issued card. This is the "cardIssued" arrow from the
     * initial black dot, so every new card starts as AVAILABLE.
     *
     * @param cardID the number stored on the RFID card
     */
    public FuelCard(int cardID) {
        this(cardID, CardState.AVAILABLE);
    }

    /**
     * Rebuilds a card that already exists, using the state saved in the
     * database. Used by CardRepository when it loads a card.
     *
     * @param cardID the number stored on the RFID card
     * @param state  the state read from the database
     */
    public FuelCard(int cardID, CardState state) {
        if (state == null) {
            throw new IllegalArgumentException("A card must have a state.");
        }
        this.cardID = cardID;
        this.state = state;
    }

    /** @return the card number */
    public int getCardID() {
        return cardID;
    }

    /** @return the current state */
    public CardState getState() {
        return state;
    }

    /**
     * Tells whether the card is inside the Active superstate.
     *
     * @return true if the card is AVAILABLE, USED_THIS_WEEK or OVERRIDDEN
     */
    public boolean isActive() {
        return state.isActive();
    }

    /**
     * Tells whether a normal fill-up is allowed right now.
     *
     * @return true only when the card is AVAILABLE
     */
    public boolean canFillUp() {
        return state == CardState.AVAILABLE;
    }

    /** Event fillUpSaved: AVAILABLE to USED_THIS_WEEK. */
    public void fillUpSaved() {
        requireState("fillUpSaved", CardState.AVAILABLE);
        state = CardState.USED_THIS_WEEK;
    }

    /**
     * Event overrideApproved: USED_THIS_WEEK to OVERRIDDEN.
     * The supervisor's PIN has already been checked by OverrideService
     * before this is called; the card only needs a reason.
     *
     * @param reason why the supervisor allowed a second fill-up
     */
    public void overrideApproved(String reason) {
        requireState("overrideApproved", CardState.USED_THIS_WEEK);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("An override needs a reason.");
        }
        state = CardState.OVERRIDDEN;
    }

    /**
     * Event weekStarts [Monday]: USED_THIS_WEEK or OVERRIDDEN go back to
     * AVAILABLE. Any other state is not affected by a new week, so nothing
     * happens (in UML an event with no transition is simply ignored).
     */
    public void weekStarts() {
        if (state == CardState.USED_THIS_WEEK || state == CardState.OVERRIDDEN) {
            state = CardState.AVAILABLE;
        }
    }

    /** Event deactivate(): from any state inside Active to DEACTIVATED. */
    public void deactivate() {
        if (!state.isActive()) {
            throw invalidEvent("deactivate");
        }
        state = CardState.DEACTIVATED;
    }

    /** Event reactivate(): DEACTIVATED back to AVAILABLE. */
    public void reactivate() {
        requireState("reactivate", CardState.DEACTIVATED);
        state = CardState.AVAILABLE;
    }

    /** Event flag: someone tapped a DEACTIVATED card, so it becomes FLAGGED. */
    public void flag() {
        requireState("flag", CardState.DEACTIVATED);
        state = CardState.FLAGGED;
    }

    /** Event flagReviewed: a supervisor checked the flag, FLAGGED back to DEACTIVATED. */
    public void flagReviewed() {
        requireState("flagReviewed", CardState.FLAGGED);
        state = CardState.DEACTIVATED;
    }

    /** Event cardCancelled: DEACTIVATED to the final state CANCELLED. */
    public void cancel() {
        requireState("cardCancelled", CardState.DEACTIVATED);
        state = CardState.CANCELLED;
    }

    /**
     * Stops an event that is not allowed from the current state.
     *
     * @param event    the event name, used in the error message
     * @param expected the only state the event is allowed from
     */
    private void requireState(String event, CardState expected) {
        if (state != expected) {
            throw invalidEvent(event);
        }
    }

    /**
     * Builds the error used when an event is not allowed.
     *
     * @param event the event name
     * @return an exception whose message names the card, the event and the current state
     */
    private IllegalStateException invalidEvent(String event) {
        return new IllegalStateException(
                "Card " + cardID + ": " + event + " is not allowed when the card is " + state + ".");
    }
}
