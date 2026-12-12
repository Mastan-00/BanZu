package banzu.model;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import banzu.data.FlagRepository;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;

/**
 * The once-a-week rule. When a card is tapped, this decides if it can
 * get fuel, and when it can come back if not.
 *
 * <p>It never runs SQL itself. It asks the repositories, so the rule
 * stays in one place and can be tested with fake repositories.</p>
 */
public class WeeklyCheckService {

    /** Our fuel week runs Monday to Sunday. */
    public static final DayOfWeek WEEK_STARTS_ON = DayOfWeek.MONDAY;

    static final String REASON_UNKNOWN = "Unknown card";
    static final String REASON_BLOCKED = "Card is not active";

    private final CardRepository cards;
    private final FillUpRepository fillUps;
    private final FlagRepository flags;
    private final Clock clock; // tests pass a fixed clock so "today" is whatever day we want

    /**
     * Makes the service for the real app, using the computer's clock.
     *
     * @param cards   where cards are loaded from
     * @param fillUps where fill-ups are loaded from
     * @param flags   where refused taps are saved
     */
    public WeeklyCheckService(CardRepository cards, FillUpRepository fillUps, FlagRepository flags) {
        this(cards, fillUps, flags, Clock.systemDefaultZone());
    }

    /**
     * Same as above, but with a clock we choose. Only tests need this.
     *
     * @param cards   where cards are loaded from
     * @param fillUps where fill-ups are loaded from
     * @param flags   where refused taps are saved
     * @param clock   what "now" is
     */
    public WeeklyCheckService(CardRepository cards, FillUpRepository fillUps,
                              FlagRepository flags, Clock clock) {
        this.cards = cards;
        this.fillUps = fillUps;
        this.flags = flags;
        this.clock = clock;
    }

    /**
     * Is this a real card that's allowed to be used at all?
     *
     * @param cardID the ID read from the chip
     * @return false if the card is unknown, blocked, flagged or cancelled
     */
    public boolean isActive(String cardID) {
        return cards.findById(cardID)
                .map(FuelCard::isActive)
                .orElse(false);
    }

    /**
     * Is there a card with this ID at all? Lets the screen tell an
     * unknown card apart from a blocked one.
     *
     * @param cardID the ID read from the chip
     * @return true if the card is in our records
     */
    public boolean isKnown(String cardID) {
        return cards.findById(cardID).isPresent();
    }

    /**
     * Has the card NOT been used yet this week?
     * Call isActive first. This only looks at the dates.
     *
     * @param cardID the ID read from the chip
     * @return true if the card can fill up now
     */
    public boolean check(String cardID) {
        return lastFillUp(cardID)
                .map(last -> last.getDateTime().toLocalDate().isBefore(startOfThisWeek()))
                .orElse(true); // never used before, so it's fine
    }

    /**
     * The day the citizen can come back (US6).
     *
     * @param cardID the ID read from the chip
     * @return today if the card can fill up now, otherwise next Monday
     */
    public LocalDate nextAllowedDate(String cardID) {
        if (check(cardID)) {
            return today();
        }
        return today().with(TemporalAdjusters.next(WEEK_STARTS_ON));
    }

    /**
     * The card's latest fill-up, so the worker screen can show
     * "already used on ... at station ..." (US2).
     *
     * @param cardID the ID read from the chip
     * @return the latest fill-up, or empty if it was never used
     */
    public Optional<FillUp> lastFillUp(String cardID) {
        return fillUps.findLastForCard(cardID);
    }

    /**
     * Records a refused tap so a supervisor sees it in the daily summary (US10).
     * A blocked card also moves to FLAGGED, like in our state machine.
     *
     * @param cardID    the ID that was tapped
     * @param stationId the station where it happened
     * @param workerId  the worker on shift
     */
    public void flag(String cardID, int stationId, int workerId) {
        Optional<FuelCard> card = cards.findById(cardID); // load once, use it for both checks
        if (card.map(FuelCard::isActive).orElse(false)) {
            // Only refused cards get flagged. A good card here is a bug in the caller.
            throw new IllegalStateException("Card " + cardID + " is active, so it can't be flagged.");
        }
        String reason = card.isPresent() ? REASON_BLOCKED : REASON_UNKNOWN;
        card.ifPresent(this::markFlagged);
        flags.save(new Flag(cardID, stationId, workerId, LocalDateTime.now(clock), reason));
    }

    /** Moves a blocked card to FLAGGED. Already flagged or cancelled cards stay as they are. */
    private void markFlagged(FuelCard card) {
        if (card.getState() == CardState.DEACTIVATED) {
            card.flag();
            cards.updateState(card);
        }
    }

    /** @return the Monday of the current week (today, if today is Monday) */
    private LocalDate startOfThisWeek() {
        return today().with(TemporalAdjusters.previousOrSame(WEEK_STARTS_ON));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
