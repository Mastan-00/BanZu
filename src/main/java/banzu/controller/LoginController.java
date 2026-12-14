package banzu.controller;

import banzu.data.DatabaseException;
import banzu.model.Admin;
import banzu.model.Staff;
import banzu.model.StaffService;
import banzu.model.StationWorker;
import banzu.model.Supervisor;

/**
 * The logic behind the login window. It lives here instead of in LoginView so we
 * can test it without opening a window, the same way WorkerScreenController works.
 * It passes what was typed to StaffService and returns the message to show.
 */
public class LoginController {

    /** The roles offered in the login window, in the order they appear. */
    public static final String[] ROLES = {StationWorker.ROLE, Supervisor.ROLE, Admin.ROLE};

    private final StaffService staffService;

    /**
     * Creates the controller.
     *
     * @param staffService does the actual ID and PIN checks
     */
    public LoginController(StaffService staffService) {
        this.staffService = staffService;
    }

    /**
     * Lets the window know if the chosen role needs a PIN, so it can switch the PIN box on or off.
     *
     * @param role one of ROLES
     * @return false for station workers, true for supervisors and admins
     */
    public boolean needsPin(String role) {
        return !StationWorker.ROLE.equals(role);
    }

    /**
     * Tries to log in with what was typed when Log in is pressed.
     *
     * @param role the role picked in the window
     * @param typedId the text in the ID box
     * @param pin the text in the PIN box
     * @return an empty string if it worked, otherwise the message to show the person.
     *         Picking a role that isn't the person's real role also gives "Access denied".
     */
    public String login(String role, String typedId, String pin) {
        if (typedId == null || typedId.isBlank()) {
            return "Please enter your ID";
        }
        try {
            int staffId = Integer.parseInt(typedId.trim());
            Staff staff = staffService.login(staffId, needsPin(role) ? pin : null);
            if (!staff.getRole().equals(role)) {
                // The role box has to match the staff table, otherwise anyone could pick any role.
                staffService.logout();
                return StaffService.ACCESS_DENIED;
            }
            return "";
        } catch (NumberFormatException notANumber) {
            return "The ID must be a number";
        } catch (IllegalArgumentException denied) {
            return denied.getMessage();
        } catch (DatabaseException broken) {
            // Show it in the window, otherwise pressing Log in just looks like it did nothing.
            return "Can't reach the database. Please tell an admin.";
        }
    }

    /**
     * Checks whether a station worker is logged in. Only then should the scan screen open.
     *
     * @return true only when the logged-in person is a station worker
     */
    public boolean isWorkerLoggedIn() {
        return staffService.isLoggedIn() && staffService.getLoggedIn() instanceof StationWorker;
    }

    /**
     * Works out which screen to open for whoever just logged in.
     *
     * @return the worker scan screen, the supervisor home, the admin screen, or NONE if nobody is logged in
     */
    public HomeScreen screenToOpen() {
        if (!staffService.isLoggedIn()) {
            return HomeScreen.NONE;
        }
        return switch (staffService.getLoggedIn().getRole()) {
            case StationWorker.ROLE -> HomeScreen.WORKER_SCREEN;
            case Supervisor.ROLE -> HomeScreen.SUPERVISOR_HOME;
            case Admin.ROLE -> HomeScreen.ADMIN_SCREEN;
            default -> HomeScreen.NONE;
        };
    }

    /**
     * Gives the logged-in person's ID, which WorkerScreenController and RFIDScanner need for each fill-up.
     *
     * @return the staff ID
     * @throws IllegalStateException if nobody is logged in
     */
    public int getStaffId() {
        return staffService.getLoggedIn().getStaffId();
    }

    /**
     * Gives the logged-in person's name, so the home screen can show who is logged in.
     *
     * @return the staff name
     * @throws IllegalStateException if nobody is logged in
     */
    public String getStaffName() {
        return staffService.getLoggedIn().getName();
    }

    /** Logs the current person out. The next person has to log in before anything can be scanned (US11 AC3). */
    public void logout() {
        staffService.logout();
    }
}
