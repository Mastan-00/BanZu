package banzu.data;

import banzu.model.CardBlock;
import banzu.model.FuelCard;
import java.util.List;

/** Where blocks and unblocks get saved, together with the card's new state. */
public interface CardBlockRepository {

    /**
     * Saves the card's new state and the reason in one go, so we never
     * end up with a blocked card and no reason (or the other way round).
     *
     * @param card  the card, already blocked or unblocked
     * @param block who did it, when, and why
     */
    void save(FuelCard card, CardBlock block);

    /**
     * Gets every block and unblock for one card, oldest first.
     *
     * @param cardID the card, e.g. "C0000001"
     * @return the list, empty if the card was never blocked
     */
    List<CardBlock> findByCard(String cardID);
}
