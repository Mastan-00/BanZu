package banzu.controller;

import banzu.data.DatabaseException;
import banzu.model.BlockCardService;
import banzu.model.FuelCard;
import java.util.function.Supplier;

/**
 * The logic behind the Block / unblock card screen. It turns what the supervisor typed
 * into a call to BlockCardService, and gives back the message the screen should show.
 * No Swing in here, so the tests run on the CI machine too.
 */
public class BlockCardController {

    static final String MSG_BLOCKED = "Card %s is now blocked.";
    static final String MSG_UNBLOCKED = "Card %s is unblocked and can fill up again.";
    static final String MSG_NOT_SAVED = "Could not save to the database. Nothing was changed.";

    /**
     * What happened after a button press.
     *
     * @param done    true if the card was changed
     * @param message what to show the supervisor
     */
    public record Result(boolean done, String message) {
    }

    private final BlockCardService service;
    private final int supervisorId;

    /**
     * Makes the controller for the supervisor who is logged in.
     *
     * @param service      does the real blocking and unblocking
     * @param supervisorId the logged-in supervisor, saved with every change
     */
    public BlockCardController(BlockCardService service, int supervisorId) {
        this.service = service;
        this.supervisorId = supervisorId;
    }

    /**
     * Runs when Block is pressed.
     *
     * @param cardID what was typed in the card ID box
     * @param reason what was typed in the reason box
     * @return whether it worked, and the message to show
     */
    public Result block(String cardID, String reason) {
        return run(() -> service.block(cardID, supervisorId, reason), MSG_BLOCKED);
    }

    /**
     * Runs when Unblock is pressed.
     *
     * @param cardID what was typed in the card ID box
     * @param reason what was typed in the reason box
     * @return whether it worked, and the message to show
     */
    public Result unblock(String cardID, String reason) {
        return run(() -> service.unblock(cardID, supervisorId, reason), MSG_UNBLOCKED);
    }

    /** Runs the action and turns any refusal into a message instead of a crash. */
    private Result run(Supplier<FuelCard> action, String doneMessage) {
        try {
            FuelCard card = action.get();
            return new Result(true, String.format(doneMessage, card.getCardID()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return new Result(false, e.getMessage()); // the service already wrote a clear message
        } catch (DatabaseException e) {
            return new Result(false, MSG_NOT_SAVED);
        }
    }
}
