package banzu.model;

import java.time.LocalDateTime;

/**
 * One refused tap: a blocked or unknown card was used at a station.
 * It's a record because it's just data that never changes once it happened.
 *
 * @param cardID    the ID that was tapped (may not exist in our cards)
 * @param stationId the station where it happened
 * @param workerId  the worker on shift
 * @param dateTime  when it happened
 * @param reason    why it was refused, e.g. "Unknown card"
 */
public record Flag(String cardID, int stationId, int workerId,
                   LocalDateTime dateTime, String reason) {
}
