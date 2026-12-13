package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import banzu.data.FlagRepository;
import banzu.model.CardState;
import banzu.model.FillUp;
import banzu.model.Flag;
import banzu.model.FuelCard;
import banzu.model.WeeklyCheckService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Checks what the worker screen shows after a tap (US2, US6, US10) and saving the amount (US3). */
class WorkerScreenControllerTest {

    private static final ZoneId BAGHDAD = ZoneId.of("Asia/Baghdad");
    private static final String CARD_ID = "C0000001";
    private static final String UNKNOWN_ID = "X9999999";
    private static final int STATION_ID = 2;
    private static final int WORKER_ID = 5;

    // December 2026: the 16th is a Wednesday, the 21st is the next Monday.
    private static final LocalDate WEDNESDAY = LocalDate.of(2026, 12, 16);
    private static final LocalDate MONDAY_BEFORE = LocalDate.of(2026, 12, 14);

    private final FakeCards cards = new FakeCards();
    private final FakeFillUps fillUps = new FakeFillUps();
    private final FakeFlags flags = new FakeFlags();
    private WorkerScreenController controller;

    // ----- Fake repositories: stand-ins for Diya's database -----

    private static class FakeCards implements CardRepository {
        private final Map<String, FuelCard> byId = new HashMap<>();

        @Override
        public Optional<FuelCard> findById(String cardID) {
            return Optional.ofNullable(byId.get(cardID));
        }

        @Override
        public void updateState(FuelCard card) {
            // Same rule as Diya's card table: weekly states are never stored.
            if (card.getState() == CardState.USED_THIS_WEEK || card.getState() == CardState.OVERRIDDEN) {
                throw new IllegalStateException("The card table refuses " + card.getState());
            }
            byId.put(card.getCardID(), card);
        }
    }

    private static class FakeFillUps implements FillUpRepository {
        private final List<FillUp> saved = new ArrayList<>();

        @Override
        public int save(FillUp fillUp) {
            saved.add(fillUp);
            return saved.size();
        }

        @Override
        public Optional<FillUp> findLastForCard(String cardID) {
            return saved.stream().filter(f -> f.getCardID().equals(cardID)).reduce((a, b) -> b);
        }
        
        @Override
        public List<FillUp> findByCard(String cardID) {
            return List.of(); // not needed in these tests
        }
    }

    private static class FakeFlags implements FlagRepository {
        private final List<Flag> saved = new ArrayList<>();

        @Override
        public void save(Flag flag) {
            saved.add(flag);
        }
    }

    // ----- Helpers -----

    /** Makes the controller as if today is the given day at 10:00. */
    private void startOn(LocalDate day) {
        Clock clock = Clock.fixed(day.atTime(10, 0).atZone(BAGHDAD).toInstant(), BAGHDAD);
        WeeklyCheckService weeklyCheck = new WeeklyCheckService(cards, fillUps, flags, clock);
        controller = new WorkerScreenController(weeklyCheck, fillUps, STATION_ID, WORKER_ID, clock);
    }

    private void addCard(CardState state) {
        cards.byId.put(CARD_ID, new FuelCard(CARD_ID, state));
    }

    // ----- Tests -----

    @Test
    void freshCardCanFillUp() {
        addCard(CardState.AVAILABLE);
        startOn(WEDNESDAY);

        String message = controller.cardTapped(CARD_ID);

        assertEquals(String.format(WorkerScreenController.MSG_OK, CARD_ID), message);
        assertTrue(controller.isWaitingForAmount());
    }

    @Test
    void cardUsedThisWeekIsRefusedWithNextMonday() {
        addCard(CardState.AVAILABLE); // the table stays AVAILABLE, the fill-up is what counts
        fillUps.save(new FillUp(CARD_ID, 3, WORKER_ID, MONDAY_BEFORE.atTime(9, 0), 20_000, 25.0));
        startOn(WEDNESDAY);

        String message = controller.cardTapped(CARD_ID);

        assertEquals("Refused: card C0000001 was already used on 2026-12-14 at station 3. "
                + "Come back on 2026-12-21.", message);
        assertFalse(controller.isWaitingForAmount());
    }

    @Test
    void unknownCardIsRefusedAndFlagged() {
        startOn(WEDNESDAY);

        String message = controller.cardTapped(UNKNOWN_ID);

        assertEquals(String.format(WorkerScreenController.MSG_BLOCKED, UNKNOWN_ID), message);
        assertEquals(1, flags.saved.size());
        assertEquals(STATION_ID, flags.saved.get(0).stationId());
    }

    @Test
    void blockedCardIsRefusedAndMovesToFlagged() {
        addCard(CardState.DEACTIVATED);
        startOn(WEDNESDAY);

        controller.cardTapped(CARD_ID);

        assertEquals(CardState.FLAGGED, cards.byId.get(CARD_ID).getState());
        assertFalse(controller.isWaitingForAmount());
    }

    @Test
    void enterAmountSavesFillUpAndLeavesCardStateAlone() {
        addCard(CardState.AVAILABLE);
        startOn(WEDNESDAY);
        controller.cardTapped(CARD_ID);

        FillUp saved = controller.enterAmount(25_000, 30.5);

        assertEquals(1, fillUps.saved.size());
        assertEquals(CARD_ID, saved.getCardID());
        assertEquals(WORKER_ID, saved.getWorkerId());
        assertEquals(LocalDateTime.of(2026, 12, 16, 10, 0), saved.getDateTime());
        // The database only stores long-lasting states, so the card stays AVAILABLE (review on #8).
        assertEquals(CardState.AVAILABLE, cards.byId.get(CARD_ID).getState());
        assertFalse(controller.isWaitingForAmount());
    }

    @Test
    void secondTapInSameWeekIsRefusedAfterFillUp() {
        addCard(CardState.AVAILABLE);
        startOn(WEDNESDAY);
        controller.cardTapped(CARD_ID);
        controller.enterAmount(25_000, 30.5);

        String message = controller.cardTapped(CARD_ID);

        assertEquals("Refused: card C0000001 was already used on 2026-12-16 at station 2. "
                + "Come back on 2026-12-21.", message);
        assertFalse(controller.isWaitingForAmount());
    }

    @ParameterizedTest(name = "{0} IQD and {1} L is refused")
    @CsvSource({
        "30001, 20.0",   // just over the money limit
        "20000, 40.5",   // just over the litres limit
        "0,     10.0",   // nothing paid
        "10000, 0.0"     // no fuel
    })
    void amountOutsideLimitsIsRefusedAndNothingSaved(int amountIqd, double litres) {
        addCard(CardState.AVAILABLE);
        startOn(WEDNESDAY);
        controller.cardTapped(CARD_ID);

        assertThrows(IllegalArgumentException.class, () -> controller.enterAmount(amountIqd, litres));
        assertTrue(fillUps.saved.isEmpty());
        assertEquals(CardState.AVAILABLE, cards.byId.get(CARD_ID).getState());
        assertTrue(controller.isWaitingForAmount()); // worker can fix the number and try again
    }

    @ParameterizedTest(name = "{0} IQD and {1} L is allowed")
    @CsvSource({"30000, 40.0", "1, 0.1", "15000, 20.0"})
    void amountsInsideLimitsAreSaved(int amountIqd, double litres) {
        addCard(CardState.AVAILABLE);
        startOn(WEDNESDAY);
        controller.cardTapped(CARD_ID);

        controller.enterAmount(amountIqd, litres);

        assertEquals(1, fillUps.saved.size());
    }

    @Test
    void enterAmountWithoutTapIsRefused() {
        startOn(WEDNESDAY);

        assertThrows(IllegalStateException.class, () -> controller.enterAmount(10_000, 12.0));
        assertTrue(fillUps.saved.isEmpty());
    }

    @Test
    void sameTapCannotBeSavedTwice() {
        addCard(CardState.AVAILABLE);
        startOn(WEDNESDAY);
        controller.cardTapped(CARD_ID);
        controller.enterAmount(10_000, 12.0);

        assertThrows(IllegalStateException.class, () -> controller.enterAmount(10_000, 12.0));
        assertEquals(1, fillUps.saved.size());
    }

    @Test
    void refusedTapClearsTheCardBefore() {
        addCard(CardState.AVAILABLE);
        startOn(WEDNESDAY);
        controller.cardTapped(CARD_ID);

        controller.cardTapped(UNKNOWN_ID);

        assertFalse(controller.isWaitingForAmount());
        assertNull(fillUps.findLastForCard(CARD_ID).orElse(null));
    }
}
