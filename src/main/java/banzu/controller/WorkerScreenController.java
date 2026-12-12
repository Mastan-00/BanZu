package banzu.controller;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import banzu.model.FillUp;
import banzu.model.FuelCard;
import banzu.model.WeeklyCheckService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * The brain behind the worker screen. The screen only shows things
 * and passes on what the worker typed. Everything else happens here,
 * so we can test it without opening a window.
 */
public class WorkerScreenController {

    static final String MSG_OK = "OK: card %s can fill up. Enter the amount.";
    static final String MSG_BLOCKED = "Refused: card %s is blocked or unknown.";
    static final String MSG_USED = "Refused: card %s was already used on %s at station %d. Come back on %s.";

    private final WeeklyCheckService weeklyCheck;
    private final CardRepository cards;
    private final FillUpRepository fillUps;
    private final int stationId;
    private final int workerId;
    private final Clock clock; // tests pass a fixed clock

    private String currentCardID; // the card waiting for an amount, null if none

    /**
     * Makes the controller for one worker at one station.
     *
     * @param weeklyCheck the once-a-week rule
     * @param cards       where cards are loaded and saved
     * @param fillUps     where fill-ups are saved
     * @param stationId   the station this screen is at
     * @param workerId    the worker on shift
     * @param clock       what "now" is (the real clock in the app)
     */
    public WorkerScreenController(WeeklyCheckService weeklyCheck, CardRepository cards,
                                  FillUpRepository fillUps, int stationId, int workerId, Clock clock) {
        this.weeklyCheck = weeklyCheck;
        this.cards = cards;
        this.fillUps = fillUps;
        this.stationId = stationId;
        this.workerId = workerId;
        this.clock = clock;
    }

    /**
     * Called when a card is tapped (Mastan's RFIDScanner gives us the ID).
     * Decides if the card can fill up and returns the line to show the worker.
     *
     * @param cardID the ID read from the chip
     * @return the message for the worker screen
     */
    public String cardTapped(String cardID) {
        currentCardID = null; // a new tap always replaces the old one
        if (!weeklyCheck.isActive(cardID)) {
            weeklyCheck.flag(cardID, stationId, workerId); // supervisor sees it later (US10)
            return String.format(MSG_BLOCKED, cardID);
        }
        if (!weeklyCheck.check(cardID)) {
            return usedMessage(cardID);
        }
        currentCardID = cardID;
        return String.format(MSG_OK, cardID);
    }

    /**
     * The worker typed the amount and pressed Save.
     * Saves the fill-up and marks the card as used for this week.
     *
     * @param amountIqd how much the citizen paid, in IQD
     * @param litres    how much fuel they got
     * @return the saved fill-up
     */
    public FillUp enterAmount(int amountIqd, double litres) {
        if (currentCardID == null) {
            throw new IllegalStateException("Tap a card that is allowed to fill up first.");
        }
        FillUp fillUp = new FillUp(currentCardID, stationId, workerId,
                LocalDateTime.now(clock), amountIqd, litres);
        fillUp.save(fillUps); // throws if over 30,000 IQD or 40 L, then nothing is saved
        markCardUsed(currentCardID);
        currentCardID = null; // one fill-up per tap
        return fillUp;
    }

    /** @return true if a card was tapped and is waiting for an amount */
    public boolean isWaitingForAmount() {
        return currentCardID != null;
    }

    /** Builds "already used on ... at station ..., come back on ..." (US2 and US6). */
    private String usedMessage(String cardID) {
        Optional<FillUp> last = weeklyCheck.lastFillUp(cardID);
        String when = last.map(f -> f.getDateTime().toLocalDate().toString()).orElse("?");
        int where = last.map(FillUp::getStationId).orElse(0);
        return String.format(MSG_USED, cardID, when, where, weeklyCheck.nextAllowedDate(cardID));
    }

    /** Moves the card to USED_THIS_WEEK, if it was AVAILABLE. */
    private void markCardUsed(String cardID) {
        cards.findById(cardID).filter(FuelCard::canFillUp).ifPresent(card -> {
            card.fillUpSaved();
            cards.updateState(card);
        });
    }
}
