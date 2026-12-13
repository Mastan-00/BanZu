package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import banzu.data.FlagRepository;
import banzu.data.OverrideRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks the supervisor override (US4, SD-3): right PIN and a reason, or nothing is saved. */
class OverrideServiceTest {

    private static final ZoneId BAGHDAD = ZoneId.of("Asia/Baghdad");
    // Wednesday 16 Dec 2026, 10:00. The card was used on Monday the 14th, same week.
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 10, 0);
    private static final LocalDateTime MONDAY = LocalDateTime.of(2026, 12, 14, 9, 0);

    private static final String CARD_ID = "C0000003";
    private static final int STATION_ID = 2;
    private static final int WORKER_ID = 4;
    private static final int SUPERVISOR_ID = 2;
    private static final int REMOVED_SUPERVISOR_ID = 3;
    private static final int ADMIN_ID = 1;
    private static final String PIN = "4821";
    private static final String REASON = "Ambulance driver on duty";

    private final Map<String, FuelCard> cards = new HashMap<>();
    private final List<FillUp> fillUps = new ArrayList<>();
    private final Map<Integer, SupervisorOverride> overrides = new HashMap<>();
    private final FakeStaffRepository staff = new FakeStaffRepository();
    private OverrideService service;

    // ----- Fake repositories, so no database is needed -----

    private class FakeCards implements CardRepository {
        @Override
        public Optional<FuelCard> findById(String cardID) {
            return Optional.ofNullable(cards.get(cardID));
        }

        @Override
        public void updateState(FuelCard card) {
            throw new AssertionError("An override must never change the card table.");
        }
    }

    private class FakeFillUps implements FillUpRepository {
        @Override
        public int save(FillUp fillUp) {
            fillUps.add(fillUp);
            return fillUps.size(); // IDs 1, 2, 3...
        }

        @Override
        public Optional<FillUp> findLastForCard(String cardID) {
            return fillUps.stream().filter(f -> f.getCardID().equals(cardID)).reduce((first, second) -> second);
        }
        
        @Override
        public List<FillUp> findByCard(String cardID) {
            return List.of(); // not needed in these tests
        }
    }

    private class FakeOverrides implements OverrideRepository {
        @Override
        public int saveWithFillUp(FillUp fillUp, SupervisorOverride override) {
            fillUps.add(fillUp);
            overrides.put(fillUps.size(), override);
            return fillUps.size(); // IDs 1, 2, 3...
        }

        @Override
        public Optional<SupervisorOverride> findByFillUp(int fillUpId) {
            return Optional.ofNullable(overrides.get(fillUpId));
        }
    }

    private static class NoFlags implements FlagRepository {
        @Override
        public void save(Flag flag) {
            throw new AssertionError("An override never flags a card.");
        }
    }

    @BeforeEach
    void setUp() {
        String hash = PinHasher.hash(PIN);
        staff.add(new Admin(ADMIN_ID, "Test Admin", hash, true));
        staff.add(new Supervisor(SUPERVISOR_ID, "Test Supervisor A", hash, true));
        staff.add(new Supervisor(REMOVED_SUPERVISOR_ID, "Test Supervisor B", hash, false));
        staff.add(new StationWorker(WORKER_ID, "Test Worker 1", true));

        cards.put(CARD_ID, new FuelCard(CARD_ID));
        fillUps.add(new FillUp(1, CARD_ID, STATION_ID, WORKER_ID, MONDAY, 30_000, 40.0)); // used this week

        Clock clock = Clock.fixed(NOW.atZone(BAGHDAD).toInstant(), BAGHDAD);
        WeeklyCheckService weeklyCheck = new WeeklyCheckService(new FakeCards(), new FakeFillUps(), new NoFlags(), clock);
        service = new OverrideService(staff, weeklyCheck, new FakeOverrides(), clock);
    }

    /** A second fill-up for the same card, made now. */
    private FillUp secondFillUp(int amountIqd, double litres) {
        return new FillUp(CARD_ID, STATION_ID, WORKER_ID, NOW, amountIqd, litres);
    }

    // ----- Happy path -----

    @Test
    void rightPinAndReasonSavesFillUpAndOverride() {
        SupervisorOverride approved = service.approve(CARD_ID, SUPERVISOR_ID, PIN, REASON);
        FillUp saved = service.saveFillUp(secondFillUp(7_500, 10.0), approved);

        assertEquals(2, fillUps.size());
        assertEquals(2, saved.getFillUpId());
        SupervisorOverride stored = overrides.get(saved.getFillUpId());
        assertEquals(CARD_ID, stored.cardID());
        assertEquals(SUPERVISOR_ID, stored.supervisorId());
        assertEquals(REASON, stored.reason());
        assertEquals(NOW, stored.dateTime());
    }

    @Test
    void reasonIsSavedWithoutExtraSpaces() {
        SupervisorOverride approved = service.approve(CARD_ID, SUPERVISOR_ID, PIN, "  " + REASON + "  ");
        assertEquals(REASON, approved.reason());
    }

    // ----- Refused: nothing saved -----

    @ParameterizedTest(name = "reason \"{0}\" is refused")
    @NullSource
    @ValueSource(strings = {"", " ", "\t"})
    void blankReasonIsRefused(String reason) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.approve(CARD_ID, SUPERVISOR_ID, PIN, reason));

        assertEquals(OverrideService.MSG_NO_REASON, error.getMessage());
        assertTrue(overrides.isEmpty());
    }

    @Test
    void wrongPinIsAccessDenied() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.approve(CARD_ID, SUPERVISOR_ID, "0000", REASON));

        assertEquals(StaffService.ACCESS_DENIED, error.getMessage()); // TC6
        assertTrue(overrides.isEmpty());
    }

    @ParameterizedTest(name = "staff ID {0} can't override")
    @ValueSource(ints = {WORKER_ID, ADMIN_ID, REMOVED_SUPERVISOR_ID, 99})
    void onlyActiveSupervisorsCanOverride(int staffId) {
        // Worker (no PIN), admin, removed supervisor and an unknown ID all get the same answer.
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.approve(CARD_ID, staffId, PIN, REASON));
        assertEquals(StaffService.ACCESS_DENIED, error.getMessage());
    }

    @Test
    void cardNotUsedThisWeekNeedsNoOverride() {
        cards.put("C0000009", new FuelCard("C0000009"));
        assertThrows(IllegalStateException.class,
                () -> service.approve("C0000009", SUPERVISOR_ID, PIN, REASON));
    }

    @ParameterizedTest(name = "{0} card can't be overridden")
    @EnumSource(value = CardState.class, names = {"DEACTIVATED", "FLAGGED", "CANCELLED"})
    void blockedCardCantBeOverridden(CardState state) {
        cards.put(CARD_ID, new FuelCard(CARD_ID, state));
        assertThrows(IllegalStateException.class,
                () -> service.approve(CARD_ID, SUPERVISOR_ID, PIN, REASON));
    }

    @Test
    void overTheLimitSavesNothingEvenWithOverride() {
        SupervisorOverride approved = service.approve(CARD_ID, SUPERVISOR_ID, PIN, REASON);

        assertThrows(IllegalArgumentException.class, () -> service.saveFillUp(secondFillUp(30_001, 40.0), approved));

        assertEquals(1, fillUps.size()); // only Monday's fill-up
        assertTrue(overrides.isEmpty());
    }

    @Test
    void overrideForAnotherCardIsRefused() {
        SupervisorOverride approved = service.approve(CARD_ID, SUPERVISOR_ID, PIN, REASON);
        FillUp otherCard = new FillUp("C0000004", STATION_ID, WORKER_ID, NOW, 7_500, 10.0);

        assertThrows(IllegalStateException.class, () -> service.saveFillUp(otherCard, approved));
        assertEquals(1, fillUps.size());
    }
}
