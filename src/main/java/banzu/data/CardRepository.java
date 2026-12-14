package banzu.data;

import banzu.model.CardState;
import banzu.model.FuelCard;
import java.util.List;
import java.util.Optional;

/**
 * Where fuel cards get loaded and saved.
 *
 * <p>Just the "plug", like FillUpRepository. Diya's database class does
 * the real SQL on the card table.</p>
 */
public interface CardRepository {

    /**
     * Loads a card by its ID.
     *
     * @param cardID the ID read from the chip, e.g. "C0000001"
     * @return the card, or empty if no card has this ID (fake or unknown card)
     */
    Optional<FuelCard> findById(String cardID);

    /**
     * Saves the card's new state, e.g. after it gets flagged.
     *
     * @param card the card with its updated state
     */
    void updateState(FuelCard card);

    /**
     * Loads every card that is in one state, e.g. all FLAGGED cards for the supervisor.
     *
     * <p>It has a default so the test fakes don't all need to write it. Only the
     * real database repository has to.</p>
     *
     * @param state the state to look for
     * @return the cards in that state, sorted by ID (empty if there are none)
     */
    default List<FuelCard> findByState(CardState state) {
        throw new UnsupportedOperationException("findByState isn't supported here.");
    }
}
