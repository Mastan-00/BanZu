package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.controller.AdminScreenController.Outcome;
import banzu.controller.AdminScreenController.StaffRow;
import banzu.data.DatabaseException;
import banzu.model.Admin;
import banzu.model.FakeStaffRepository;
import banzu.model.PinHasher;
import banzu.model.StaffService;
import banzu.model.StationWorker;
import banzu.model.Supervisor;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks the admin screen's logic with a fake staff table, so no window or database is needed. */
class AdminScreenControllerTest {

    private static final int ADMIN_ID = 1;
    private static final int SUPERVISOR_ID = 2;
    private static final int WORKER_ID = 3;
    private static final int REMOVED_WORKER_ID = 4;
    private static final int STAFF_AT_START = 4;
    private static final String ADMIN_PIN = "1111";
    private static final String SUPERVISOR_PIN = "2222";
    private static final String NEW_PIN = "4321";
    private static final int UNKNOWN_ID = 99;

    private FakeStaffRepository repository;
    private StaffService staff;
    private AdminScreenController controller;

    @BeforeEach
    void setUp() {
        repository = new FakeStaffRepository();
        repository.add(new Admin(ADMIN_ID, "Test Admin", PinHasher.hash(ADMIN_PIN), true));
        repository.add(new Supervisor(SUPERVISOR_ID, "Test Supervisor", PinHasher.hash(SUPERVISOR_PIN), true));
        repository.add(new StationWorker(WORKER_ID, "Test Worker", true));
        repository.add(new StationWorker(REMOVED_WORKER_ID, "Removed Worker", false));
        staff = new StaffService(repository);
        staff.login(ADMIN_ID, ADMIN_PIN);
        controller = new AdminScreenController(staff);
    }

    // ----- The staff table -----

    @Test
    void tableListsEveryoneLowestIdFirst() {
        List<Integer> ids = controller.staffRows().stream().map(StaffRow::staffId).toList();
        assertEquals(List.of(ADMIN_ID, SUPERVISOR_ID, WORKER_ID, REMOVED_WORKER_ID), ids);
    }

    @Test
    void rowShowsNameRoleAndStatus() {
        StaffRow expected = new StaffRow(SUPERVISOR_ID, "Test Supervisor", Supervisor.ROLE,
                AdminScreenController.STATUS_ACTIVE);
        assertEquals(expected, rowFor(SUPERVISOR_ID));
    }

    // Removed people stay in the table, so the admin can still see who worked here.
    @Test
    void removedStaffStayInTheTableMarkedRemoved() {
        assertEquals(AdminScreenController.STATUS_REMOVED, rowFor(REMOVED_WORKER_ID).status());
    }

    // Guideline test, access: only an admin may see the staff table.
    @Test
    void onlyAnAdminCanSeeTheTable() {
        staff.logout();
        staff.login(SUPERVISOR_ID, SUPERVISOR_PIN);
        assertThrows(IllegalStateException.class, controller::staffRows);
    }

    // ----- Adding staff (US8 AC1) -----

    // A new supervisor can log in at once, and their PIN is only stored as a hash (US8 AC3).
    @Test
    void addedSupervisorCanLogInStraightAway() {
        Outcome outcome = controller.addStaff("New Supervisor", Supervisor.ROLE, NEW_PIN);

        int newId = newestId();
        assertTrue(outcome.ok());
        assertTrue(outcome.message().contains("ID " + newId));
        assertNotEquals(NEW_PIN, repository.findById(newId).orElseThrow().getPinHash());
        staff.logout();
        assertEquals(newId, staff.login(newId, NEW_PIN).getStaffId());
    }

    // Workers have no PIN, so whatever is in the PIN box is ignored.
    @Test
    void addedWorkerLogsInWithoutAPin() {
        assertTrue(controller.addStaff("New Worker", StationWorker.ROLE, NEW_PIN).ok());

        int newId = newestId();
        assertNull(repository.findById(newId).orElseThrow().getPinHash());
        staff.logout();
        assertEquals(newId, staff.login(newId, null).getStaffId());
    }

    // Guideline test, bad input: each one is refused with StaffService's reason, and nobody is added.
    @ParameterizedTest(name = "name \"{0}\", role {1}, PIN \"{2}\"")
    @CsvSource({
        "'',   SUPERVISOR, 1234, Please enter a name",
        "Sara, ADMIN,      1234, Role must be WORKER or SUPERVISOR",
        "Sara, SUPERVISOR, 123,  PIN must be exactly 4 digits",
        "Sara, SUPERVISOR, abcd, PIN must be exactly 4 digits"
    })
    void badInputIsRefusedAndNobodyIsAdded(String name, String role, String pin, String reason) {
        assertEquals(new Outcome(false, reason), controller.addStaff(name, role, pin));
        assertEquals(STAFF_AT_START, controller.staffRows().size());
    }

    @Test
    void databaseErrorShowsAFriendlyMessage() {
        FakeStaffRepository broken = new FakeStaffRepository() {
            @Override
            public int add(String name, String role, String pinHash) {
                throw new DatabaseException("disk full", null);
            }
        };
        broken.add(new Admin(ADMIN_ID, "Test Admin", PinHasher.hash(ADMIN_PIN), true));
        StaffService service = new StaffService(broken);
        service.login(ADMIN_ID, ADMIN_PIN);

        Outcome outcome = new AdminScreenController(service).addStaff("New Worker", StationWorker.ROLE, null);

        assertEquals(new Outcome(false, AdminScreenController.MSG_NO_DATABASE), outcome);
    }

    // ----- Resetting a PIN (US12 AC1) -----

    // After a reset the old PIN is refused and the new one works.
    @Test
    void resetPinMakesTheOldOneStopWorking() {
        assertTrue(controller.resetPin(SUPERVISOR_ID, NEW_PIN).ok());

        staff.logout();
        assertThrows(IllegalArgumentException.class, () -> staff.login(SUPERVISOR_ID, SUPERVISOR_PIN));
        assertEquals(SUPERVISOR_ID, staff.login(SUPERVISOR_ID, NEW_PIN).getStaffId());
    }

    // Guideline test, bad input: a PIN that isn't 4 digits is refused, and the old one still works.
    @ParameterizedTest(name = "new PIN \"{0}\"")
    @ValueSource(strings = {"12", "12345", "abcd"})
    void badNewPinIsRefusedAndTheOldOneStays(String newPin) {
        assertEquals(new Outcome(false, "PIN must be exactly 4 digits"), controller.resetPin(SUPERVISOR_ID, newPin));

        staff.logout();
        assertEquals(SUPERVISOR_ID, staff.login(SUPERVISOR_ID, SUPERVISOR_PIN).getStaffId());
    }

    @Test
    void workersCantGetAPin() {
        assertEquals(new Outcome(false, "Workers don't have a PIN"), controller.resetPin(WORKER_ID, NEW_PIN));
    }

    @Test
    void unknownIdIsRefused() {
        assertEquals(new Outcome(false, "No staff member with ID " + UNKNOWN_ID),
                controller.resetPin(UNKNOWN_ID, NEW_PIN));
    }

    // ----- Removing staff (US8 AC2, US12 AC2) -----

    // A removed worker can't log in, but their row stays so their fill-ups keep a name.
    @Test
    void removedPersonCantLogInButStaysInTheTable() {
        assertTrue(controller.removeStaff(WORKER_ID).ok());

        assertEquals(AdminScreenController.STATUS_REMOVED, rowFor(WORKER_ID).status());
        assertEquals(STAFF_AT_START, controller.staffRows().size());
        staff.logout();
        assertThrows(IllegalArgumentException.class, () -> staff.login(WORKER_ID, null));
    }

    // Otherwise an admin could lock themselves out by mistake.
    @Test
    void adminCantRemoveThemselves() {
        assertEquals(new Outcome(false, "You can't remove yourself"), controller.removeStaff(ADMIN_ID));
        assertEquals(AdminScreenController.STATUS_ACTIVE, rowFor(ADMIN_ID).status());
    }

    // Guideline test, access: a supervisor who somehow reaches the screen still can't change staff.
    @Test
    void onlyAnAdminCanRemoveStaff() {
        staff.logout();
        staff.login(SUPERVISOR_ID, SUPERVISOR_PIN);

        assertEquals(new Outcome(false, "Only an admin can manage staff"), controller.removeStaff(WORKER_ID));
    }

    /** Finds one person's row, so tests don't depend on where it sits in the table. */
    private StaffRow rowFor(int staffId) {
        return controller.staffRows().stream()
                .filter(row -> row.staffId() == staffId)
                .findFirst()
                .orElseThrow();
    }

    /** The ID of the person added last. IDs only go up, so it's the biggest one. */
    private int newestId() {
        return controller.staffRows().stream().mapToInt(StaffRow::staffId).max().orElseThrow();
    }
}
