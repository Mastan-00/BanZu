package banzu.model;

import java.time.LocalDateTime;

/**
 * A supervisor's OK for a second fill-up in the same week (US4).
 * It's made when the supervisor approves, and saved together with the fill-up.
 * (Not called Override, because that name clashes with Java's @Override.)
 *
 * @param cardID       the card that was already used this week
 * @param supervisorId the supervisor who approved it
 * @param reason       why they allowed it, never blank
 * @param dateTime     when they approved it
 */
public record SupervisorOverride(String cardID, int supervisorId, String reason, LocalDateTime dateTime) {
}
