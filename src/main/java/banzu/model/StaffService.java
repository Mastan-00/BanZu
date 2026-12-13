package banzu.model;

import banzu.data.StaffRepository;
import java.util.List;

/**
 * Takes care of logging in and out. Workers only need their ID, while
 * supervisors and admins also need their PIN (US11, US8).
 *
 * <p>It keeps track of who is logged in, so each fill-up can be saved with
 * that worker's ID and nothing can be scanned while no one is logged in.</p>
 *
 * <p>An admin can also add staff, reset a PIN and remove people here (US8, US12).</p>
 */
public class StaffService {

    /** Same message for an unknown ID, a removed person or a wrong PIN, so a guesser can't tell which. */
    public static final String ACCESS_DENIED = "Access denied";

    /** PINs are exactly 4 digits, like a bank card. */
    public static final String PIN_FORMAT = "\\d{4}";

    /** The roles an admin can give a new person. Admins are our team, so they aren't added here. */
    public static final List<String> ROLES_ADMIN_CAN_ADD = List.of(StationWorker.ROLE, Supervisor.ROLE);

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

    /**
     * Lists everyone, removed people too, for the admin screen.
     *
     * @return all staff, lowest ID first
     * @throws IllegalStateException if the person logged in isn't an admin
     */
    public List<Staff> listStaff() {
        requireAdmin();
        return staffRepository.findAll();
    }

    /**
     * Adds a new worker or supervisor (US8 AC1). Supervisors need a 4-digit PIN.
     * Workers don't have one, so whatever is in the PIN box is ignored for them.
     *
     * @param name their full name
     * @param role "WORKER" or "SUPERVISOR"
     * @param pin the supervisor's new PIN, saved only as a hash (US8 AC3)
     * @return the new person, with the ID they will log in with
     * @throws IllegalArgumentException if the name is empty, the role is wrong or the PIN isn't 4 digits
     * @throws IllegalStateException if the person logged in isn't an admin
     */
    public Staff addStaff(String name, String role, String pin) {
        requireAdmin();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Please enter a name");
        }
        if (role == null || !ROLES_ADMIN_CAN_ADD.contains(role)) {
            throw new IllegalArgumentException("Role must be WORKER or SUPERVISOR");
        }
        String pinHash = Supervisor.ROLE.equals(role) ? hashNewPin(pin) : null;
        int newId = staffRepository.add(name.trim(), role, pinHash);
        return findOrFail(newId);
    }

    /**
     * Gives a supervisor or admin a new PIN. The old one stops working straight away (US12 AC1).
     *
     * @param staffId whose PIN to change
     * @param newPin the new 4-digit PIN
     * @throws IllegalArgumentException if the ID is unknown, the person is a worker or the PIN isn't 4 digits
     * @throws IllegalStateException if the person logged in isn't an admin
     */
    public void resetPin(int staffId, String newPin) {
        requireAdmin();
        Staff staff = findOrFail(staffId);
        if (!staff.needsPin()) {
            throw new IllegalArgumentException("Workers don't have a PIN");
        }
        staffRepository.updatePinHash(staffId, hashNewPin(newPin));
    }

    /**
     * Removes someone, so they can't log in any more (US8 AC2, US12 AC2).
     * Their row stays in the table, so their past fill-ups are kept.
     *
     * @param staffId who to remove
     * @throws IllegalArgumentException if the ID is unknown or it's the admin's own account
     * @throws IllegalStateException if the person logged in isn't an admin
     */
    public void removeStaff(int staffId) {
        Staff admin = requireAdmin();
        findOrFail(staffId);
        if (staffId == admin.getStaffId()) {
            // Otherwise an admin could lock themselves out by mistake.
            throw new IllegalArgumentException("You can't remove yourself");
        }
        staffRepository.setActive(staffId, false);
    }

    /** Only admins can manage staff, so stop here for anyone else. */
    private Staff requireAdmin() {
        Staff staff = getLoggedIn();
        if (!(staff instanceof Admin)) {
            throw new IllegalStateException("Only an admin can manage staff");
        }
        return staff;
    }

    /** Loads someone or explains that the ID doesn't exist. */
    private Staff findOrFail(int staffId) {
        return staffRepository.findById(staffId)
                .orElseThrow(() -> new IllegalArgumentException("No staff member with ID " + staffId));
    }

    /** Checks the PIN is 4 digits and hashes it. The plain PIN is never saved. */
    private static String hashNewPin(String pin) {
        if (pin == null || !pin.matches(PIN_FORMAT)) {
            throw new IllegalArgumentException("PIN must be exactly 4 digits");
        }
        return PinHasher.hash(pin);
    }
}
