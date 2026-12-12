package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests logging in and out (US11, TC6), using the same staff as the sample data. */
class StaffServiceTest {

    private static final String ADMIN_PIN = "1111";
    private static final String SUPERVISOR_PIN = "2222";

    private StaffService service;

    @BeforeEach
    void setUp() {
        FakeStaffRepository staff = new FakeStaffRepository();
        staff.add(new Admin(1, "Test Admin", PinHasher.hash(ADMIN_PIN), true));
        staff.add(new Supervisor(2, "Test Supervisor A", PinHasher.hash(SUPERVISOR_PIN), true));
        staff.add(new Supervisor(3, "Test Supervisor B", PinHasher.hash(SUPERVISOR_PIN), false));
        staff.add(new StationWorker(4, "Test Worker 1", true));
        staff.add(new StationWorker(8, "Test Worker 5", false));
        service = new StaffService(staff);
    }

    // US11 AC1: a valid worker ID logs in without a PIN, and that ID is ready for each fill-up.
    @Test
    void workerLogsInWithIdOnly() {
        service.login(4, null);
        assertTrue(service.isLoggedIn());
        assertEquals(4, service.getLoggedIn().getStaffId());
    }

    // US11 AC2: an unknown ID (999) and a removed worker (8) are both turned away.
    @ParameterizedTest
    @ValueSource(ints = {999, 8})
    void unknownOrRemovedWorkerIsDenied(int staffId) {
        assertThrows(IllegalArgumentException.class, () -> service.login(staffId, null));
        assertFalse(service.isLoggedIn());
    }

    // US11 AC3: after logout no one is logged in, so the app needs an ID before the next scan.
    @Test
    void afterLogoutNobodyIsLoggedIn() {
        service.login(4, null);
        service.logout();
        assertFalse(service.isLoggedIn());
        assertThrows(IllegalStateException.class, () -> service.getLoggedIn());
    }

    @Test
    void supervisorLogsInWithRightPin() {
        assertInstanceOf(Supervisor.class, service.login(2, SUPERVISOR_PIN));
    }

    @Test
    void adminLogsInWithRightPin() {
        assertInstanceOf(Admin.class, service.login(1, ADMIN_PIN));
    }

    // TC6: wrong PINs are refused, including near misses, too short, too long, letters, empty and missing.
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"2223", "0000", "222", "22222", "abcd"})
    void wrongPinIsDenied(String wrongPin) {
        assertThrows(IllegalArgumentException.class, () -> service.login(2, wrongPin));
        assertFalse(service.isLoggedIn());
    }

    // A removed supervisor can't get in, even with the right PIN.
    @Test
    void removedSupervisorIsDenied() {
        assertThrows(IllegalArgumentException.class, () -> service.login(3, SUPERVISOR_PIN));
    }

    // Guideline test, doing it twice: logging in again after logging out works just like the first time.
    @Test
    void loginTwiceWithLogoutBetweenWorks() {
        service.login(4, null);
        service.logout();
        service.login(4, null);
        assertEquals(4, service.getLoggedIn().getStaffId());
    }
}
