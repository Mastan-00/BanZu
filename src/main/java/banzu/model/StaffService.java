package banzu.model;

import banzu.data.StaffRepository;

/**
 * Takes care of logging in and out. Workers only need their ID, while
 * supervisors and admins also need their PIN (US11, US8).
 *
 * <p>It keeps track of who is logged in, so each fill-up can be saved with
 * that worker's ID and nothing can be scanned while no one is logged in.</p>
 */
public class StaffService {

    /** Same message for an unknown ID, a removed person or a wrong PIN, so a guesser can't tell which. */
    public static final String ACCESS_DENIED = "Access denied";

    private final StaffRepository staffRepository;
    private Staff loggedIn;     // null when no one is logged in

    /**
     * Creates the service.
     *
     * @param staffRepository where staff are loaded from: the database in the app, a fake in tests
     */
    public StaffService(StaffRepository staffRepository) {
        this.staffRepository = staffRepository;
    }

    /**
     * Logs someone in. Workers don't need a PIN, but supervisors and admins have to give the right one.
     *
     * @param staffId the ID typed in the login window
     * @param pin the PIN typed in the login window (not used for workers)
     * @return the person who is now logged in
     * @throws IllegalArgumentException "Access denied" if the ID is unknown, the person
     *         was removed, or the PIN is wrong (US11 AC2, TC6)
     */
    public Staff login(int staffId, String pin) {
        Staff staff = staffRepository.findById(staffId)
                .filter(Staff::isActive)
                .orElseThrow(() -> new IllegalArgumentException(ACCESS_DENIED));
        if (staff.needsPin() && !staff.checkPin(pin)) {
            throw new IllegalArgumentException(ACCESS_DENIED);
        }
        loggedIn = staff;
        return staff;
    }

    /** Logs the current person out. Nothing can be scanned until someone logs in again (US11 AC3). */
    public void logout() {
        loggedIn = null;
    }

    /**
     * Checks whether anyone is logged in right now.
     *
     * @return true from a successful login until logout
     */
    public boolean isLoggedIn() {
        return loggedIn != null;
    }

    /**
     * Returns who is logged in, so their ID can go on every fill-up (US11 AC1).
     *
     * @return the logged-in person
     * @throws IllegalStateException if no one is logged in, so the app has to ask for an ID first
     */
    public Staff getLoggedIn() {
        if (!isLoggedIn()) {
            throw new IllegalStateException("Please log in first");
        }
        return loggedIn;
    }
}
