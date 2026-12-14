package banzu.controller;

import banzu.model.Staff;
import banzu.model.StaffService;
import java.util.List;

/**
 * The logic behind the admin screen (S4.4, US8, US12). The admin sees every staff
 * member in a table and can add people, reset a PIN or remove someone.
 *
 * <p>StaffService does the real work and checks that an admin is logged in. This class
 * turns its results into table rows and messages, so the screen stays simple.</p>
 */
public class AdminScreenController {

    /** Status shown for someone who can log in. */
    public static final String STATUS_ACTIVE = "Active";

    /** Status shown for someone who was removed. Their row stays, so their fill-ups are kept. */
    public static final String STATUS_REMOVED = "Removed";

    private final StaffService staff;

    /**
     * Makes the controller.
     *
     * @param staff lists, adds and changes staff, and knows who is logged in
     */
    public AdminScreenController(StaffService staff) {
        this.staff = staff;
    }

    /**
     * One line of the staff table.
     *
     * @param staffId the ID they log in with
     * @param name    their full name
     * @param role    WORKER, SUPERVISOR or ADMIN
     * @param status  Active or Removed
     */
    public record StaffRow(int staffId, String name, String role, String status) {
    }

    /**
     * Everyone for the table, removed people too, lowest ID first.
     *
     * @return one row per staff member
     * @throws IllegalStateException if the person logged in isn't an admin
     * @throws banzu.data.DatabaseException if the staff can't be loaded
     */
    public List<StaffRow> staffRows() {
        return staff.listStaff().stream()
                .map(AdminScreenController::toRow)
                .toList();
    }

    /** Turns a staff member into a table row, with a word instead of true/false for the status. */
    private static StaffRow toRow(Staff person) {
        String status = person.isActive() ? STATUS_ACTIVE : STATUS_REMOVED;
        return new StaffRow(person.getStaffId(), person.getName(), person.getRole(), status);
    }
}
