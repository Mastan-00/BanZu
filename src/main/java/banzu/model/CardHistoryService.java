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

    public CardHistoryService(CardRepository cards, FillUpRepository fillUps) {
        this.cards = cards;
        this.fillUps = fillUps;
    }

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
