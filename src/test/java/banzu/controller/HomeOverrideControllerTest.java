package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.DatabaseException;
import banzu.model.FillUp;
import banzu.model.OverrideService;
import banzu.model.SupervisorOverride;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks the Override button on the supervisor home. OverrideService is faked, like in OverrideControllerTest. */
class HomeOverrideControllerTest {

    private static final String CARD = "C0000003";
    private static final int SUPERVISOR_ID = 2;
    private static final String PIN = "2222";

    private FillUp saved;          // what the fake service was asked to save
    private boolean databaseDown;  // makes the fake service fail like a broken database

    /** Approves only PIN 2222. */
    private final OverrideService fakeService = new OverrideService(null, null, null) {
        @Override
        public SupervisorOverride approve(String cardID, int supervisorId, String pin, String reason) {
            if (!PIN.equals(pin)) {
                throw new IllegalArgumentException("Access denied");
            }
            return new SupervisorOverride(cardID, supervisorId, reason, LocalDateTime.now());
        }

        @Override
        public FillUp saveFillUp(FillUp fillUp, SupervisorOverride override) {
            if (databaseDown) {
                throw new DatabaseException("down", null);
            }
            fillUp.validate();
            saved = fillUp;
            return fillUp;
        }
    };

    // The supervisor is the one at the pump, so their ID goes in as the worker.
    private final OverrideController override =
            new OverrideController(fakeService, 1, SUPERVISOR_ID, Clock.systemDefaultZone());
    private final HomeOverrideController controller = new HomeOverrideController(override);

    private void approveCard() {
        override.approve(CARD, String.valueOf(SUPERVISOR_ID), PIN, "Ambulance driver");
    }

    @Test
    void typedCardIdIsTrimmedAndUpperCased() {
        assertEquals(Optional.of(CARD), controller.cardIdFrom("  c0000003 "));
    }

    // A tapped card goes through the same tidy-up as a typed one.
    @ParameterizedTest(name = "chip {0} -> {1}")
    @CsvSource({
        "AA969032, C0000010",   // white demo card
        "6570d33e, C0000060",   // blue tag, lower case from the Arduino
        "DEADBEEF, DEADBEEF",   // unknown chip keeps its UID
    })
    void tappedCardGivesItsCardId(String chipUid, String cardId) {
        String tapped = new DemoCardList().toCardID(chipUid);

        assertEquals(Optional.of(cardId), controller.cardIdFrom(tapped));
    }

    // Guideline test, empty input: pressing Cancel or OK on an empty box asks for nothing more.
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void emptyCardIdGivesNothing(String typed) {
        assertEquals(Optional.empty(), controller.cardIdFrom(typed));
    }

    @Test
    void approvedCardIsSavedWithTheSupervisorAsWorker() {
        approveCard();
        assertTrue(controller.isApproved(CARD));
        assertEquals(Optional.empty(), controller.saveAmount(CARD, " 15000 "));
        assertEquals(CARD, saved.getCardID());
        assertEquals(15_000, saved.getAmountIqd());
        assertEquals(SUPERVISOR_ID, saved.getWorkerId());
        assertFalse(controller.isApproved(CARD)); // one approval, one fill-up
    }

    @Test
    void amountWithoutApprovalIsRefused() {
        assertEquals(Optional.of(HomeOverrideController.MSG_NOT_APPROVED), controller.saveAmount(CARD, "15000"));
        assertNull(saved);
    }

    // Guideline test, bad input: none of these are numbers, so nothing is saved.
    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "15,000"})
    void amountThatIsNotANumberIsRefused(String typed) {
        approveCard();
        assertEquals(Optional.of(HomeOverrideController.MSG_NOT_A_NUMBER), controller.saveAmount(CARD, typed));
        assertNull(saved);
        assertTrue(controller.isApproved(CARD)); // they can fix the number and try again
    }

    @Test
    void nullAmountIsRefused() {
        approveCard();
        assertEquals(Optional.of(HomeOverrideController.MSG_NOT_A_NUMBER), controller.saveAmount(CARD, null));
    }

    // Guideline test, boundary: 30,000 IQD is the most a fill-up can be, even with an override.
    @ParameterizedTest
    @ValueSource(strings = {"30001", "50000"})
    void amountOverTheLimitIsRefused(String typed) {
        approveCard();
        Optional<String> problem = controller.saveAmount(CARD, typed);
        assertTrue(problem.isPresent());
        assertNull(saved);
    }

    @Test
    void brokenDatabaseShowsAFriendlyMessage() {
        databaseDown = true;
        approveCard();
        assertEquals(Optional.of(HomeOverrideController.MSG_NO_DATABASE), controller.saveAmount(CARD, "15000"));
    }

    @Test
    void cancelDropsTheApproval() {
        approveCard();
        controller.cancel();
        assertFalse(controller.isApproved(CARD));
    }

    // Main must always pass the override controller in. Better to fail here than on the first click.
    @Test
    void missingOverrideControllerIsRefused() {
        assertThrows(NullPointerException.class, () -> new HomeOverrideController(null));
    }
}
