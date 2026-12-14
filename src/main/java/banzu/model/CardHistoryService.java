package banzu.model;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import banzu.data.OverrideRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Searches a card's fill up history for the supervisor screen after entering a login PIN.
 */
public class CardHistoryService {

    private static final String MSG_NO_CARD_ID = "Please enter a card ID.";

    private final CardRepository cards;
    private final FillUpRepository fillUps;
    private final OverrideRepository overrides;

    /**
     * Makes a card history service that can search for a card's previous fill-ups.
     *
     * @param cards where cards are looked up
     * @param fillUps where card fill-ups are loaded from
     * @param overrides where supervisor overrides are looked up
     */
    public CardHistoryService(CardRepository cards, FillUpRepository fillUps, OverrideRepository overrides) {
        this.cards = cards;
        this.fillUps = fillUps;
        this.overrides = overrides;
    }


    /**
     * Searches a known card's fill-ups, newest first.
     *
     * @param cardID the card ID entered or scanned by the supervisor
     * @return empty if the card does not exist, otherwise the card and its fill-ups
     * @throws IllegalArgumentException if the card ID is empty
     */
    public Optional<CardHistoryResult> findHistory(String cardID) {
        if (cardID == null || cardID.isBlank()) {
            throw new IllegalArgumentException(MSG_NO_CARD_ID);
        }

        String formattedCardID = cardID.strip().toUpperCase(Locale.ROOT);
        Optional<FuelCard> card = cards.findById(formattedCardID);
        if (card.isEmpty()) {
            return Optional.empty();
        }

        List<CardHistoryEntry> history = new ArrayList<>();
        for (FillUp fillUp : fillUps.findByCard(formattedCardID)) {
            boolean overridden = overrides.findByFillUp(fillUp.getFillUpId()).isPresent();
            history.add(new CardHistoryEntry(fillUp, overridden));
        }
        return Optional.of(new CardHistoryResult(card.orElseThrow(), history));
    }
}
