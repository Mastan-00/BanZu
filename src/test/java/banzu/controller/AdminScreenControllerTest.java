package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import banzu.controller.AdminScreenController.StaffRow;
import banzu.model.Admin;
import banzu.model.FakeStaffRepository;
import banzu.model.PinHasher;
import banzu.model.StaffService;
import banzu.model.StationWorker;
import banzu.model.Supervisor;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Checks the admin screen's logic with a fake staff table, so no window or database is needed. */
class AdminScreenControllerTest {

    private static final int ADMIN_ID = 1;
    private static final int SUPERVISOR_ID = 2;
    private static final int WORKER_ID = 3;
    private static final int REMOVED_WORKER_ID = 4;
    private static final String ADMIN_PIN = "1111";
    private static final String SUPERVISOR_PIN = "2222";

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

    /** Finds one person's row, so tests don't depend on where it sits in the table. */
    private StaffRow rowFor(int staffId) {
        return controller.staffRows().stream()
                .filter(row -> row.staffId() == staffId)
                .findFirst()
                .orElseThrow();
    }
}
