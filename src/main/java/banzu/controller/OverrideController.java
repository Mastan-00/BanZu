package banzu.controller;

import banzu.data.DatabaseException;
import banzu.model.FillUp;
import banzu.model.OverrideService;
import banzu.model.SupervisorOverride;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * The logic behind the override dialog. It is kept out of the window so we can test it.
 * It remembers an approved override until the worker saves the amount.
 */
public class OverrideController {

    private static final String MSG_BAD_ID = "The supervisor ID must be a number";
    private static final String MSG_NO_DATABASE = "Can't reach the database. Please tell an admin.";

    private final OverrideService service;
    private final int stationId;
    private final int workerId;
    private final Clock clock;

    private SupervisorOverride approved; // null when nothing is waiting to be saved

    /**
     * Makes the controller for one worker at one station.
     *
     * @param service   checks the supervisor and saves the override
     * @param stationId the station this screen is at
     * @param workerId  the worker on shift
     * @param clock     what "now" is
     */
    public OverrideController(OverrideService service, int stationId, int workerId, Clock clock) {
        this.service = service;
        this.stationId = stationId;
        this.workerId = workerId;
        this.clock = clock;
    }

    /**
     * Checks what was typed in the dialog. Nothing is saved yet.
     *
     * @param cardId  the refused card
     * @param typedId the text in the supervisor ID box
     * @param pin     the text in the PIN box
     * @param reason  the text in the reason box
     * @return an empty string if approved, otherwise the message to show
     */
    public String approve(String cardId, String typedId, String pin, String reason) {
        approved = null; // a failed try must not leave an older approval behind
        try {
            int supervisorId = Integer.parseInt(typedId.trim());
            approved = service.approve(cardId, supervisorId, pin, reason);
            return "";
        } catch (NumberFormatException notANumber) {
            return MSG_BAD_ID;
        } catch (IllegalArgumentException | IllegalStateException refused) {
            return refused.getMessage();
        } catch (DatabaseException broken) {
            return MSG_NO_DATABASE;
        }
    }

    /**
     * Says whether this card has an approval waiting for an amount.
     *
     * @param cardId the card on the screen
     * @return true only for the card that was approved
     */
    public boolean isApprovedFor(String cardId) {
        return approved != null && approved.cardID().equals(cardId);
    }

    /**
     * Saves the fill-up together with its override.
     *
     * @param amountIqd money paid, in IQD
     * @param litres    fuel given
     * @throws IllegalStateException    if nothing was approved
     * @throws IllegalArgumentException if the amount is over the limit
     */
    public void save(int amountIqd, double litres) {
        if (approved == null) {
            throw new IllegalStateException("A supervisor has to approve this first");
        }
        FillUp fillUp = new FillUp(approved.cardID(), stationId, workerId,
                LocalDateTime.now(clock), amountIqd, litres);
        service.saveFillUp(fillUp, approved);
        approved = null; // one approval, one fill-up
    }

    /** Forgets the approval, for example when another card is checked. */
    public void cancel() {
        approved = null;
    }
}
