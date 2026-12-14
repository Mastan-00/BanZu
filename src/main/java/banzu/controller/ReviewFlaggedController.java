package banzu.controller;

import banzu.data.CardRepository;
import banzu.model.CardState;
import banzu.model.FuelCard;
import java.util.List;

/**
 * The logic behind the "Review flagged cards" screen.
 *
 * <p>A card gets FLAGGED when someone taps it while it's blocked. A supervisor looks
 * at the list, checks each card, and presses Reviewed. The card then goes back to
 * just blocked (DEACTIVATED), as in our state machine diagram.</p>
 */
public class ReviewFlaggedController {

    private final CardRepository cards;

    /**
     * @param cards where the cards are loaded and saved
     */
    public ReviewFlaggedController(CardRepository cards) {
        this.cards = cards;
    }

    /**
     * Gives the cards that are waiting for a supervisor.
     *
     * @return the IDs of every FLAGGED card, sorted
     */
    public List<String> flaggedCards() {
        return cards.findByState(CardState.FLAGGED).stream()
                .map(FuelCard::getCardID)
                .toList();
    }

    /**
     * Marks a flagged card as checked and saves it back as DEACTIVATED.
     *
     * @param cardID the card the supervisor picked
     * @throws IllegalArgumentException if nothing is picked or the card doesn't exist
     * @throws IllegalStateException if the card isn't FLAGGED (e.g. someone already reviewed it)
     */
    public void markReviewed(String cardID) {
        if (cardID == null || cardID.isBlank()) {
            throw new IllegalArgumentException("Pick a card first.");
        }
        FuelCard card = cards.findById(cardID)
                .orElseThrow(() -> new IllegalArgumentException("Card " + cardID + " doesn't exist."));
        card.flagReviewed(); // throws if the card isn't FLAGGED, so nothing gets saved
        cards.updateState(card);
    }
}
