package banzu.data;

import banzu.model.FuelCard;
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
}
