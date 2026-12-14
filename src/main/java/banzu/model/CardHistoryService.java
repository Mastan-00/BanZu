package banzu.model;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import java.util.List;
import java.util.Optional;

/**
 * Searches a card's fill up history for the supervisor screen after entering a login PIN.
 */
public class CardHistoryService {

    private static final String MSG_NO_CARD_ID = "Please enter a card ID.";

    private final CardRepository cards;
    private final FillUpRepository fillUps;

    /**
     * Makes a card history service that can search for a card's previous fill-ups.
     *
     * @param cards where cards are looked up
     * @param fillUps where card fill-ups are loaded from
     */
    public CardHistoryService(CardRepository cards, FillUpRepository fillUps) {
        this.cards = cards;
        this.fillUps = fillUps;
    }


    /**
     * Searches a known card's fill-ups, newest first.
     *
     * @param cardID the card ID entered or scanned by the supervisor
     * @return empty if the card does not exist, otherwise a list of fill-ups
     * @throws IllegalArgumentException if the card ID is empty
     */
    public Optional<List<FillUp>> findHistory(String cardID) {
        if (cardID == null || cardID.isBlank()) {
            throw new IllegalArgumentException(MSG_NO_CARD_ID);
        }

        String formattedCardID = cardID.strip().toUpperCase();
        if (cards.findById(formattedCardID).isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(List.copyOf(fillUps.findByCard(formattedCardID)));
    }
}
