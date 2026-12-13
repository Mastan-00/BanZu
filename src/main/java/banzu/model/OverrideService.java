package banzu.model;

import banzu.data.OverrideRepository;
import banzu.data.StaffRepository;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Lets a supervisor allow a second fill-up in the same week (US4, SD-3).
 *
 * <p>Two steps, like the sequence diagram. First approve() checks the supervisor's
 * PIN and the reason. Then, once the worker types the amount, saveFillUp() saves
 * the fill-up and the override in one transaction. If any check fails, nothing is saved.</p>
 *
 * <p>We never set the card to OVERRIDDEN in the card table. "Overridden" is worked
 * out from the override table, the same way "used this week" comes from fill-ups.</p>
 */
public class OverrideService {

    static final String MSG_NO_REASON = "Please give a reason for the override";
    static final String MSG_NOT_USED = "Card %s can fill up normally, so no override is needed.";
    static final String MSG_BLOCKED = "Card %s is blocked or unknown, so it can't be overridden.";
    static final String MSG_WRONG_CARD = "This override is for card %s, not %s.";

    private final StaffRepository staff;
    private final WeeklyCheckService weeklyCheck;
    private final OverrideRepository overrides;
    private final Clock clock; // tests pass a fixed clock

    /**
     * Makes the service for the real app, using the computer's clock.
     *
     * @param staff       where supervisors are looked up
     * @param weeklyCheck the once-a-week rule, to make sure the card really was refused
     * @param overrides   where fill-ups with an override are saved
     */
    public OverrideService(StaffRepository staff, WeeklyCheckService weeklyCheck,
                           OverrideRepository overrides) {
        this(staff, weeklyCheck, overrides, Clock.systemDefaultZone());
    }

    /**
     * Same as above, but with a clock we choose. Only tests need this.
     *
     * @param staff       where supervisors are looked up
     * @param weeklyCheck the once-a-week rule
     * @param overrides   where fill-ups with an override are saved
     * @param clock       what "now" is
     */
    public OverrideService(StaffRepository staff, WeeklyCheckService weeklyCheck,
                           OverrideRepository overrides, Clock clock) {
        this.staff = staff;
        this.weeklyCheck = weeklyCheck;
        this.overrides = overrides;
        this.clock = clock;
    }

    /**
     * Step 1: the supervisor types their ID, PIN and a reason in the override dialog.
     * Nothing is saved yet. Keep the result and pass it to saveFillUp().
     *
     * @param cardID       the card that was refused as "already used"
     * @param supervisorId the supervisor's staff ID
     * @param pin          the PIN they typed
     * @param reason       why they allow it
     * @return the approved override, not saved yet
     * @throws IllegalArgumentException "Access denied" for a wrong PIN or a non-supervisor,
     *         or a message if the reason is empty
     * @throws IllegalStateException if the card is blocked, unknown, or wasn't used this week
     */
    public SupervisorOverride approve(String cardID, int supervisorId, String pin, String reason) {
        requireUsedThisWeek(cardID);
        requireSupervisor(supervisorId, pin);
        requireReason(reason);
        return new SupervisorOverride(cardID, supervisorId, reason.strip(), LocalDateTime.now(clock));
    }

    /**
     * Step 2: the worker typed the amount. Saves the fill-up and the override together,
     * so a database problem can't leave a second fill-up without its override.
     *
     * @param fillUp   the new fill-up, not saved yet
     * @param override what approve() gave back
     * @return a saved copy of the fill-up, with its new ID
     * @throws IllegalArgumentException if the fill-up breaks the 30,000 IQD / 40 L limits
     * @throws IllegalStateException if the override is for a different card, or the fill-up is already saved
     */
    public FillUp saveFillUp(FillUp fillUp, SupervisorOverride override) {
        if (!override.cardID().equals(fillUp.getCardID())) {
            throw new IllegalStateException(String.format(MSG_WRONG_CARD, override.cardID(), fillUp.getCardID()));
        }
        if (fillUp.isSaved()) {
            throw new IllegalStateException("Fill-up " + fillUp.getFillUpId() + " is already saved.");
        }
        fillUp.validate(); // a bad amount stops here, before anything is saved
        int fillUpId = overrides.saveWithFillUp(fillUp, override);
        return new FillUp(fillUpId, fillUp.getCardID(), fillUp.getStationId(), fillUp.getWorkerId(),
                fillUp.getDateTime(), fillUp.getAmountIqd(), fillUp.getLitres());
    }

    /** An override only makes sense for a good card that was already used this week. */
    private void requireUsedThisWeek(String cardID) {
        if (!weeklyCheck.isActive(cardID)) {
            throw new IllegalStateException(String.format(MSG_BLOCKED, cardID));
        }
        if (weeklyCheck.check(cardID)) {
            throw new IllegalStateException(String.format(MSG_NOT_USED, cardID));
        }
    }

    /**
     * Only an active supervisor with the right PIN gets through. We don't use
     * StaffService.login here, because that would log the worker out.
     * Same "Access denied" for every failure, like the login screen, so nobody can guess which part was wrong.
     */
    private void requireSupervisor(int supervisorId, String pin) {
        boolean allowed = staff.findById(supervisorId)
                .filter(Staff::isActive)
                .filter(person -> person instanceof Supervisor)
                .map(person -> person.checkPin(pin))
                .orElse(false);
        if (!allowed) {
            throw new IllegalArgumentException(StaffService.ACCESS_DENIED);
        }
    }

    /** The reason goes in the daily summary, so it can't be empty or just spaces. */
    private void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(MSG_NO_REASON);
        }
    }
}
