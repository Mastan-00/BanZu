
package banzu.model;

import java.util.List;

/**
 * A fuel card together with its fill-up history.
 *
 * @param card the card, including its current state
 * @param fillUps the card's fill-ups and their override status, newest first
 */
public record CardHistoryResult(FuelCard card, List<CardHistoryEntry> fillUps) {

    public CardHistoryResult {
        fillUps = List.copyOf(fillUps);
    }
}
