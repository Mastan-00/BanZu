package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests the admin side of StaffService: adding, resetting PINs and removing staff (US8, US12). */
class StaffAdminTest {

    private static final int ADMIN_ID = 1;
    private static final int SUPERVISOR_ID = 2;
    private static final int WORKER_ID = 4;
    private static final String ADMIN_PIN = "1111";
    private static final String SUPERVISOR_PIN = "2222";

    private FakeStaffRepository repository;
    private StaffService service;

    @BeforeEach
    void setUp() {
        repository = new FakeStaffRepository();
        repository.add(new Admin(ADMIN_ID, "Test Admin", PinHasher.hash(ADMIN_PIN), true));
        repository.add(new Supervisor(SUPERVISOR_ID, "Test Supervisor A", PinHasher.hash(SUPERVISOR_PIN), true));
        repository.add(new StationWorker(WORKER_ID, "Test Worker 1", true));
        service = new StaffService(repository);
        service.login(ADMIN_ID, ADMIN_PIN);
    }

    // US8 AC1: a supervisor added with a PIN can log in with that PIN.
    @Test
    void newSupervisorCanLogInWithTheirPin() {
        Staff added = service.addStaff("New Supervisor", Supervisor.ROLE, "4321");
        service.logout();
        assertInstanceOf(Supervisor.class, service.login(added.getStaffId(), "4321"));
    }

    // A new worker gets no PIN and logs in with their ID only.
    @Test
    void newWorkerHasNoPinAndLogsInWithId() {
        Staff added = service.addStaff("New Worker", StationWorker.ROLE, "9999");
        assertNull(added.getPinHash());
        service.logout();
        assertEquals(added.getStaffId(), service.login(added.getStaffId(), null).getStaffId());
    }

    // US8 AC3: the PIN is saved as a hash, never as the PIN itself.
    @Test
    void pinIsSavedHashed() {
        Staff added = service.addStaff("New Supervisor", Supervisor.ROLE, "4321");
        String saved = repository.findById(added.getStaffId()).orElseThrow().getPinHash();
        assertFalse(saved.contains("4321"));
        assertTrue(PinHasher.matches("4321", saved));
    }

    // Bad PINs are refused for new supervisors: missing, empty, too short, too long, letters, spaces.
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"123", "12345", "12a4", " 1234", "abcd"})
    void badPinIsRefused(String badPin) {
        assertThrows(IllegalArgumentException.class,
                () -> service.addStaff("New Supervisor", Supervisor.ROLE, badPin));
        assertEquals(3, repository.findAll().size());   // nothing was saved
    }

    // A blank name or a role an admin can't give is refused.
    @ParameterizedTest
    @CsvSource(value = {"'', WORKER", "'   ', SUPERVISOR", "Someone, ADMIN", "Someone, OWNER", "Someone, NULL"},
            nullValues = "NULL")
    void badNameOrRoleIsRefused(String name, String role) {
        assertThrows(IllegalArgumentException.class, () -> service.addStaff(name, role, "1234"));
    }

    // US12 AC1: after a reset the old PIN is denied and the new one works.
    @Test
    void resetPinStopsOldPinAndNewOneWorks() {
        service.resetPin(SUPERVISOR_ID, "7777");
        service.logout();
        assertThrows(IllegalArgumentException.class, () -> service.login(SUPERVISOR_ID, SUPERVISOR_PIN));
        assertEquals(SUPERVISOR_ID, service.login(SUPERVISOR_ID, "7777").getStaffId());
    }

    @Test
    void workerPinCantBeReset() {
        assertThrows(IllegalArgumentException.class, () -> service.resetPin(WORKER_ID, "1234"));
    }

    // US8 AC2 and US12 AC2: a removed person can't log in straight away, but they're still on the list.
    @ParameterizedTest
    @CsvSource({"4, ", "2, 2222"})
    void removedStaffCantLogIn(int staffId, String pin) {
        service.removeStaff(staffId);
        service.logout();
        assertThrows(IllegalArgumentException.class, () -> service.login(staffId, pin));
        assertFalse(repository.findById(staffId).orElseThrow().isActive());
    }

    @Test
    void listShowsRemovedStaffToo() {
        service.removeStaff(WORKER_ID);
        assertEquals(3, service.listStaff().size());
    }

    @Test
    void adminCantRemoveThemselves() {
        assertThrows(IllegalArgumentException.class, () -> service.removeStaff(ADMIN_ID));
        assertTrue(repository.findById(ADMIN_ID).orElseThrow().isActive());
    }

    @Test
    void unknownIdIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> service.removeStaff(999));
        assertThrows(IllegalArgumentException.class, () -> service.resetPin(999, "1234"));
    }

    // Only an admin can manage staff. A supervisor or worker is stopped before anything changes.
    @ParameterizedTest
    @CsvSource({"2, 2222", "4, "})
    void onlyAdminCanManageStaff(int staffId, String pin) {
        service.logout();
        service.login(staffId, pin);
        assertThrows(IllegalStateException.class, () -> service.addStaff("Someone", StationWorker.ROLE, null));
        assertThrows(IllegalStateException.class, () -> service.removeStaff(WORKER_ID));
        assertThrows(IllegalStateException.class, () -> service.resetPin(SUPERVISOR_ID, "1234"));
        assertThrows(IllegalStateException.class, () -> service.listStaff());
        assertTrue(repository.findById(WORKER_ID).orElseThrow().isActive());
    }

    @Test
    void nobodyLoggedInCantManageStaff() {
        service.logout();
        assertThrows(IllegalStateException.class, () -> service.listStaff());
    }

    // New staff get the next free ID, so two adds never share one.
    @Test
    void eachNewPersonGetsTheirOwnId() {
        Staff first = service.addStaff("Worker A", StationWorker.ROLE, null);
        Staff second = service.addStaff("Worker B", StationWorker.ROLE, null);
        assertNotEquals(first.getStaffId(), second.getStaffId());
    }
}
