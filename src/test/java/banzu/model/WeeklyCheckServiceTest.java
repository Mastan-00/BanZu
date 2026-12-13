package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import banzu.data.FlagRepository;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks the once-a-week rule (US2), the next allowed date (US6) and refusing bad cards (US10). */
class WeeklyCheckServiceTest {

    private static final ZoneId BAGHDAD = ZoneId.of("Asia/Baghdad");
    private static final String CARD_ID = "C0000001";
    private static final String UNKNOWN_ID = "X9999999";
    private static final int STATION_ID = 2;
    private static final int WORKER_ID = 5;

    // December 2026: the 14th is a Monday, the 20th is the Sunday after it.
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);
    private static final LocalDate WEDNESDAY = LocalDate.of(2026, 12, 16);
    private static final LocalDate NEXT_MONDAY = LocalDate.of(2026, 12, 21);

    private final FakeCards cards = new FakeCards();
    private final FakeFillUps fillUps = new FakeFillUps();
    private final FakeFlags flags = new FakeFlags();

    // ----- Fake repositories: stand-ins for Diya's database -----

    private static class FakeCards implements CardRepository {
        private final Map<String, FuelCard> byId = new HashMap<>();
        private int updates = 0;

        @Override
        public Optional<FuelCard> findById(String cardID) {
            return Optional.ofNullable(byId.get(cardID));
        }

        @Override
        public void updateState(FuelCard card) {
            updates++;
        }
    }

    private static class FakeFillUps implements FillUpRepository {
        private FillUp last; // we only ever need the latest one here

        @Override
        public int save(FillUp fillUp) {
            last = fillUp;
            return 1;
        }

        @Override
        public Optional<FillUp> findLastForCard(String cardID) {
            return Optional.ofNullable(last);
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

    // ----- Shortcuts -----

    /** The service, with "now" set to 10:00 on the given day. */
    private WeeklyCheckService serviceOn(LocalDate today) {
        Clock clock = Clock.fixed(today.atTime(10, 0).atZone(BAGHDAD).toInstant(), BAGHDAD);
        return new WeeklyCheckService(cards, fillUps, flags, clock);
    }

    private void addCard(CardState state) {
        cards.byId.put(CARD_ID, new FuelCard(CARD_ID, state));
    }

    private void lastFilledUpAt(LocalDateTime when) {
        fillUps.last = new FillUp(CARD_ID, STATION_ID, WORKER_ID, when, 20_000, 26.5);
    }

    // ----- isActive (US10) -----

    @ParameterizedTest(name = "{0} is active")
    @EnumSource(value = CardState.class, names = {"AVAILABLE", "USED_THIS_WEEK", "OVERRIDDEN"})
    void usableCardsAreActive(CardState state) {
        addCard(state);
        assertTrue(serviceOn(MONDAY).isActive(CARD_ID));
    }

    @ParameterizedTest(name = "{0} is refused")
    @EnumSource(value = CardState.class, names = {"DEACTIVATED", "FLAGGED", "CANCELLED"})
    void blockedCardsAreNotActive(CardState state) {
        addCard(state);
        assertFalse(serviceOn(MONDAY).isActive(CARD_ID));
    }

    @Test
    void unknownCardIsNotActive() {
        assertFalse(serviceOn(MONDAY).isActive(UNKNOWN_ID));
    }

    // ----- check (US2) -----

    @Test
    void neverUsedCardIsAllowed() {
        addCard(CardState.AVAILABLE);
        assertTrue(serviceOn(WEDNESDAY).check(CARD_ID));
    }

    // Used on Monday morning, then tapped again on every day of the same week.
    @ParameterizedTest(name = "used Monday, tapped on Dec {0}: refused")
    @ValueSource(ints = {14, 15, 16, 17, 18, 19, 20})
    void usedThisWeekIsRefusedEveryDayUntilSunday(int dayOfMonth) {
        lastFilledUpAt(MONDAY.atTime(8, 0));
        assertFalse(serviceOn(LocalDate.of(2026, 12, dayOfMonth)).check(CARD_ID));
    }

    @ParameterizedTest(name = "last fill-up {0}, today {1}: allowed? {2}")
    @CsvSource({
        "2026-12-13T23:59, 2026-12-14, true",   // Sunday night, then Monday: new week (TC4)
        "2026-12-14T00:00, 2026-12-14, false",  // first minute of Monday already counts
        "2026-12-20T23:59, 2026-12-20, false",  // Sunday, same Sunday
        "2026-12-07T12:00, 2026-12-16, true"    // last week
    })
    void weekStartsOnMonday(LocalDateTime lastFillUp, LocalDate today, boolean allowed) {
        lastFilledUpAt(lastFillUp);
        assertEquals(allowed, serviceOn(today).check(CARD_ID));
    }

    @Test
    void lastFillUpIsGivenToTheScreen() {
        lastFilledUpAt(MONDAY.atTime(8, 0));
        FillUp last = serviceOn(WEDNESDAY).lastFillUp(CARD_ID).orElseThrow();
        assertEquals(STATION_ID, last.getStationId());
        assertEquals(MONDAY.atTime(8, 0), last.getDateTime());
    }

    // ----- nextAllowedDate (US6) -----

    @Test
    void usedCardCanComeBackNextMonday() {
        lastFilledUpAt(MONDAY.atTime(8, 0));
        assertEquals(NEXT_MONDAY, serviceOn(WEDNESDAY).nextAllowedDate(CARD_ID));
    }

    @Test
    void usedOnMondayStillWaitsAWholeWeek() {
        lastFilledUpAt(MONDAY.atTime(8, 0));
        assertEquals(NEXT_MONDAY, serviceOn(MONDAY).nextAllowedDate(CARD_ID));
    }

    @Test
    void unusedCardCanFillUpToday() {
        assertEquals(WEDNESDAY, serviceOn(WEDNESDAY).nextAllowedDate(CARD_ID));
    }

    // ----- flag (US10) -----

    @Test
    void unknownCardIsFlagged() {
        serviceOn(MONDAY).flag(UNKNOWN_ID, STATION_ID, WORKER_ID);

        assertEquals(1, flags.saved.size());
        Flag flag = flags.saved.get(0);
        assertEquals(UNKNOWN_ID, flag.cardID());
        assertEquals(WeeklyCheckService.REASON_UNKNOWN, flag.reason());
        assertEquals(STATION_ID, flag.stationId());
    }

    @Test
    void deactivatedCardIsFlaggedAndMovesToFlagged() {
        addCard(CardState.DEACTIVATED);

        serviceOn(MONDAY).flag(CARD_ID, STATION_ID, WORKER_ID);

        assertEquals(CardState.FLAGGED, cards.byId.get(CARD_ID).getState());
        assertEquals(1, cards.updates);
        assertEquals(WeeklyCheckService.REASON_BLOCKED, flags.saved.get(0).reason());
    }

    @Test
    void alreadyFlaggedCardIsLoggedAgainButStaysFlagged() {
        addCard(CardState.FLAGGED);

        serviceOn(MONDAY).flag(CARD_ID, STATION_ID, WORKER_ID);

        assertEquals(CardState.FLAGGED, cards.byId.get(CARD_ID).getState());
        assertEquals(0, cards.updates);
        assertEquals(1, flags.saved.size());
    }

    @Test
    void activeCardCannotBeFlagged() {
        addCard(CardState.AVAILABLE);
        WeeklyCheckService service = serviceOn(MONDAY);

        assertThrows(IllegalStateException.class, () -> service.flag(CARD_ID, STATION_ID, WORKER_ID));
        assertTrue(flags.saved.isEmpty());
    }
}
