package banzu.model;

/**
 * Every state a fuel card can be in.
 * Same states as our state machine diagram (Figure P4.3).
 */
public enum CardState {

    /** Card works and hasn't been used this week yet. */
    AVAILABLE,

    /** Card already had its one fill-up this week. */
    USED_THIS_WEEK,

    /** A supervisor allowed an extra fill-up this week. */
    OVERRIDDEN,

    /** Card is blocked. No fill-ups at all. */
    DEACTIVATED,

    /** Someone tried to use a blocked card. A supervisor needs to check it. */
    FLAGGED,

    /** Card is gone for good. Nothing can happen to it anymore. */
    CANCELLED;

    /**
     * Is the card still usable? (the "Active" box in the diagram)
     *
     * @return true for AVAILABLE, USED_THIS_WEEK and OVERRIDDEN
     */
    public boolean isActive() {
        return this == AVAILABLE || this == USED_THIS_WEEK || this == OVERRIDDEN;
    }
}
