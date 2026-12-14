package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.DatabaseException;
import banzu.model.FillUp;
import banzu.model.OverrideService;
import banzu.model.SupervisorOverride;
import java.time.Clock;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks the dialog's logic. OverrideService has its own tests, so we fake it here. */
class OverrideControllerTest {

    private static final String CARD = "C0000003";

    private FillUp saved; // what the fake service was asked to save

    /** Approves only PIN 4821. */
    private final OverrideService fakeService = new OverrideService(null, null, null) {
        @Override
        public SupervisorOverride approve(String cardID, int supervisorId, String pin, String reason) {
            if (!"4821".equals(pin)) {
                throw new IllegalArgumentException("Access denied");
            }
            return new SupervisorOverride(cardID, supervisorId, reason, LocalDateTime.now());
        }

        @Override
        public FillUp saveFillUp(FillUp fillUp, SupervisorOverride override) {
            saved = fillUp;
            return fillUp;
        }
    };

    private final OverrideController controller =
            new OverrideController(fakeService, 1, 4, Clock.systemDefaultZone());

    @Test
    void rightPinApprovesThatCardOnly() {
        assertEquals("", controller.approve(CARD, " 2 ", "4821", "Ambulance"));
        assertTrue(controller.isApprovedFor(CARD));
        assertFalse(controller.isApprovedFor("C0000001"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "abc", "2.5"})
    void idThatIsNotANumberIsRefused(String typedId) {
        assertEquals("The supervisor ID must be a number",
                controller.approve(CARD, typedId, "4821", "Ambulance"));
        assertFalse(controller.isApprovedFor(CARD));
    }

    @Test
    void wrongPinShowsAccessDeniedAndDropsOldApproval() {
        controller.approve(CARD, "2", "4821", "Ambulance");
        assertEquals("Access denied", controller.approve(CARD, "2", "0000", "Ambulance"));
        assertFalse(controller.isApprovedFor(CARD));
    }

    @Test
    void brokenDatabaseShowsAMessage() {
        OverrideService broken = new OverrideService(null, null, null) {
            @Override
            public SupervisorOverride approve(String cardID, int supervisorId, String pin, String reason) {
                throw new DatabaseException("Could not load staff", null);
            }
        };
        OverrideController offline = new OverrideController(broken, 1, 4, Clock.systemDefaultZone());
        assertEquals("Can't reach the database. Please tell an admin.",
                offline.approve(CARD, "2", "4821", "Ambulance"));
        assertFalse(offline.isApprovedFor(CARD));
    }

    @Test
    void savingWithoutApprovalThrows() {
        assertThrows(IllegalStateException.class, () -> controller.save(30_000, 40));
    }

    @Test
    void oneApprovalGivesOneFillUp() {
        controller.approve(CARD, "2", "4821", "Ambulance");
        controller.save(30_000, 40);
        assertEquals(CARD, saved.getCardID());
        assertThrows(IllegalStateException.class, () -> controller.save(30_000, 40));
    }

    @Test
    void cancelForgetsTheApproval() {
        controller.approve(CARD, "2", "4821", "Ambulance");
        controller.cancel();
        assertFalse(controller.isApprovedFor(CARD));
    }
}
