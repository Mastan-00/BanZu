package banzu.model;

import banzu.data.CardBlockRepository;
import banzu.data.CardRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Lets a supervisor block or unblock a card, for example when it's lost or stolen.
 * They always have to give a reason, and the reason is saved with the new state.
 *
 * <p>Flagged and cancelled cards can't be changed here. A flagged card needs its
 * flag reviewed first, and a cancelled card is gone for good.</p>
 */
public class BlockCardService {

    static final String MSG_NO_CARD = "Please type a card ID.";
    static final String MSG_NO_REASON = "Please give a reason.";
    static final String MSG_UNKNOWN = "There's no card with ID %s.";
    static final String MSG_ALREADY_BLOCKED = "Card %s is already blocked.";
    static final String MSG_NOT_BLOCKED = "Card %s isn't blocked.";
    static final String MSG_FLAGGED = "Card %s is flagged. Review the flag first.";
    static final String MSG_CANCELLED = "Card %s is cancelled for good, so it can't be changed.";

    private final CardRepository cards;
    private final CardBlockRepository blocks;
    private final Clock clock; // tests pass a fixed clock

    /**
     * Makes the service for the real app, using the computer's clock.
     *
     * @param cards  where cards are loaded from
     * @param blocks where the new state and the reason are saved
     */
    public BlockCardService(CardRepository cards, CardBlockRepository blocks) {
        this(cards, blocks, Clock.systemDefaultZone());
    }

    /**
     * Same as above, but with a clock we choose. Only tests need this.
     *
     * @param cards  where cards are loaded from
     * @param blocks where the new state and the reason are saved
     * @param clock  what "now" is
     */
    public BlockCardService(CardRepository cards, CardBlockRepository blocks, Clock clock) {
        this.cards = cards;
        this.blocks = blocks;
        this.clock = clock;
    }

    /**
     * Blocks a usable card.
     *
     * @param cardID       the card to block
     * @param supervisorId who is blocking it
     * @param reason       why, can't be empty
     * @return the card, now DEACTIVATED
     * @throws IllegalArgumentException if the ID or reason is empty, or the card doesn't exist
     * @throws IllegalStateException if the card is already blocked, flagged or cancelled
     */
    public FuelCard block(String cardID, int supervisorId, String reason) {
        FuelCard card = load(cardID, reason);
        if (card.getState() == CardState.DEACTIVATED) {
            throw new IllegalStateException(String.format(MSG_ALREADY_BLOCKED, card.getCardID()));
        }
        card.deactivate();
        save(card, supervisorId, CardBlock.Action.BLOCK, reason);
        return card;
    }

    /**
     * Unblocks a blocked card. It goes back to AVAILABLE.
     *
     * @param cardID       the card to unblock
     * @param supervisorId who is unblocking it
     * @param reason       why, can't be empty
     * @return the card, now AVAILABLE
     * @throws IllegalArgumentException if the ID or reason is empty, or the card doesn't exist
     * @throws IllegalStateException if the card isn't blocked, or is flagged or cancelled
     */
    public FuelCard unblock(String cardID, int supervisorId, String reason) {
        FuelCard card = load(cardID, reason);
        if (card.isActive()) {
            throw new IllegalStateException(String.format(MSG_NOT_BLOCKED, card.getCardID()));
        }
        card.reactivate();
        save(card, supervisorId, CardBlock.Action.UNBLOCK, reason);
        return card;
    }

    /** Checks the inputs, loads the card, and stops flagged or cancelled cards. */
    private FuelCard load(String cardID, String reason) {
        if (cardID == null || cardID.isBlank()) {
            throw new IllegalArgumentException(MSG_NO_CARD);
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(MSG_NO_REASON);
        }
        // IDs are stored in capitals, so "c0000001" still finds the card.
        String id = cardID.strip().toUpperCase(Locale.ROOT);
        FuelCard card = cards.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(String.format(MSG_UNKNOWN, id)));
        if (card.getState() == CardState.FLAGGED) {
            throw new IllegalStateException(String.format(MSG_FLAGGED, id));
        }
        if (card.getState() == CardState.CANCELLED) {
            throw new IllegalStateException(String.format(MSG_CANCELLED, id));
        }
        return card;
    }

    private void save(FuelCard card, int supervisorId, CardBlock.Action action, String reason) {
        blocks.save(card, new CardBlock(card.getCardID(), supervisorId, action,
                reason.strip(), LocalDateTime.now(clock)));
    }
}
