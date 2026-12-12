package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.StaffRepository;
import banzu.model.PinHasher;
import banzu.model.Staff;
import banzu.model.StaffService;
import banzu.model.StationWorker;
import banzu.model.Supervisor;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks what the login window shows after someone presses Log in (US11). */
class LoginControllerTest {

    private static final String SUPERVISOR_PIN = "2222";

    private LoginController controller;

    @BeforeEach
    void setUp() {
        Map<Integer, Staff> staff = Map.of(
                2, new Supervisor(2, "Test Supervisor A", PinHasher.hash(SUPERVISOR_PIN), true),
                4, new StationWorker(4, "Test Worker 1", true),
                8, new StationWorker(8, "Test Worker 5", false));
        // StaffRepository only has one method, so a lambda works fine instead of the database.
        StaffRepository fakeRepository = id -> Optional.ofNullable(staff.get(id));
        controller = new LoginController(new StaffService(fakeRepository));
    }

    // US11 AC1: a valid worker ID logs in with no message, and the scan screen gets that ID.
    @Test
    void goodWorkerIdLogsIn() {
        assertEquals("", controller.login("WORKER", "4", ""));
        assertTrue(controller.isWorkerLoggedIn());
        assertEquals(4, controller.getStaffId());
    }

    // US11 AC2: an empty, non-number, unknown or removed ID shows a message and the scan screen stays closed.
    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "999", "8"})
    void badWorkerIdShowsMessage(String typedId) {
        assertNotEquals("", controller.login("WORKER", typedId, ""));
        assertFalse(controller.isWorkerLoggedIn());
    }

    // The PIN box should only be on for roles that use a PIN.
    @ParameterizedTest
    @CsvSource({"WORKER, false", "SUPERVISOR, true", "ADMIN, true"})
    void pinBoxOnlyForSupervisorsAndAdmins(String role, boolean needsPin) {
        assertEquals(needsPin, controller.needsPin(role));
    }

    // US11 AC3: once logged out, the scan screen can't get a worker ID anymore.
    @Test
    void logoutBlocksScanning() {
        controller.login("WORKER", "4", "");
        controller.logout();
        assertFalse(controller.isWorkerLoggedIn());
        assertThrows(IllegalStateException.class, () -> controller.getStaffId());
    }

    // A supervisor can log in with their PIN, but that shouldn't open the worker's scan screen.
    @Test
    void supervisorLogsInButScanScreenStaysShut() {
        assertEquals("", controller.login("SUPERVISOR", "2", SUPERVISOR_PIN));
        assertFalse(controller.isWorkerLoggedIn());
    }

    // Picking a role that doesn't match the staff table is denied, and nobody stays logged in.
    // Rows: a worker's ID with Supervisor picked, a supervisor's ID with Admin picked,
    // and a supervisor's ID with Worker picked.
    @ParameterizedTest
    @CsvSource({"SUPERVISOR, 4, 2222", "ADMIN, 2, 2222", "WORKER, 2, ''"})
    void wrongRoleIsDenied(String role, String typedId, String pin) {
        assertEquals(StaffService.ACCESS_DENIED, controller.login(role, typedId, pin));
        assertFalse(controller.isWorkerLoggedIn());
        assertThrows(IllegalStateException.class, () -> controller.getStaffId());
    }
}
