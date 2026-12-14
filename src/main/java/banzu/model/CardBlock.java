package banzu.model;

import java.time.LocalDateTime;

/**
 * One block or unblock done by a supervisor, with the reason they gave.
 *
 * @param cardID       the card that was blocked or unblocked
 * @param supervisorId who did it
 * @param action       BLOCK or UNBLOCK
 * @param reason       why, never empty
 * @param dateTime     when it happened
 */
public record CardBlock(String cardID, int supervisorId, Action action,
                        String reason, LocalDateTime dateTime) {

    /** What the supervisor did to the card. */
    public enum Action {
        /** The card was blocked (DEACTIVATED). */
        BLOCK,
        /** The card was unblocked (back to AVAILABLE). */
        UNBLOCK
    }
}
