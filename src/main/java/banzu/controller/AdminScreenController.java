package banzu.controller;

import banzu.data.DatabaseException;
import banzu.model.Staff;
import banzu.model.StaffService;
import java.util.List;
import java.util.Locale;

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

    /** Shown after adding someone: their name and the ID they log in with. */
    public static final String MSG_ADDED = "Added %s. They log in with ID %d.";

    /** Shown when the database can't be reached, instead of its technical message. */
    public static final String MSG_NO_DATABASE = "Can't reach the database. Nothing was changed.";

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
     * What happened after a button press, so the screen knows what to show.
     *
     * @param ok      true if the change was saved
     * @param message the line to show the admin
     */
    public record Outcome(boolean ok, String message) {

        /** A change that was saved. */
        static Outcome success(String message) {
            return new Outcome(true, message);
        }

        /** A change that was refused, with the reason. */
        static Outcome refused(String message) {
            return new Outcome(false, message);
        }
    }

    /**
     * Everyone for the table, removed people too, lowest ID first.
     *
     * @return one row per staff member
     * @throws IllegalStateException if the person logged in isn't an admin
     * @throws DatabaseException if the staff can't be loaded
     */
    public List<StaffRow> staffRows() {
        return staff.listStaff().stream()
                .map(AdminScreenController::toRow)
                .toList();
    }

    /**
     * Adds a worker or supervisor (US8 AC1). They can log in straight away.
     * The database gives out the IDs, so two people can never get the same one.
     *
     * @param name their full name
     * @param role WORKER or SUPERVISOR, from the role box
     * @param pin  a 4-digit PIN for a supervisor; ignored for a worker
     * @return success with the new login ID, or refused with the reason
     */
    public Outcome addStaff(String name, String role, String pin) {
        try {
            Staff added = staff.addStaff(name, role, pin);
            return Outcome.success(String.format(Locale.ROOT, MSG_ADDED, added.getName(), added.getStaffId()));
        } catch (IllegalArgumentException | IllegalStateException refused) {
            return Outcome.refused(refused.getMessage()); // e.g. no name or a 3-digit PIN
        } catch (DatabaseException broken) {
            return Outcome.refused(MSG_NO_DATABASE);
        }
    }

    /** Turns a staff member into a table row, with a word instead of true/false for the status. */
    private static StaffRow toRow(Staff person) {
        String status = person.isActive() ? STATUS_ACTIVE : STATUS_REMOVED;
        return new StaffRow(person.getStaffId(), person.getName(), person.getRole(), status);
    }
}
