package banzu.model;

/**
 * The states a BanZu fuel card can be in.
 * Matches the state machine diagram (Figure P4.3) and Table P4.1.
 */
public enum CardState {

    /** Active and not used this week, so a fill-up is allowed. */
    AVAILABLE,

    /** Active, and its one fill-up for this week has been saved. */
    USED_THIS_WEEK,

    /** Active, and a supervisor approved a second fill-up this week. */
    OVERRIDDEN,

    /** Blocked: every fill-up is refused. */
    DEACTIVATED,

    /** Someone tried to use a deactivated card; waiting for a supervisor to review it. */
    FLAGGED,

    /** The card was cancelled for good (the final state in the diagram). */
    CANCELLED;

    /**
     * Tells whether this state is inside the "Active" superstate.
     *
     * @return true for AVAILABLE, USED_THIS_WEEK and OVERRIDDEN
     */
    public boolean isActive() {
        return this == AVAILABLE || this == USED_THIS_WEEK || this == OVERRIDDEN;
    }
}
