package banzu.model;

/**
 * Anyone who uses BanZu: a station worker, a supervisor or an admin.
 * Each object matches one row in the staff table.
 */
public abstract class Staff {

    private final int staffId;
    private final String name;
    private final String pinHash;   // null for station workers, since they don't have a PIN
    private final boolean active;

    /**
     * Sets up a staff member from one row of the staff table.
     *
     * @param staffId their ID
     * @param name their full name
     * @param pinHash their PIN hash, or null if they don't use a PIN
     * @param active false if an admin has removed this person
     */
    protected Staff(int staffId, String name, String pinHash, boolean active) {
        this.staffId = staffId;
        this.name = name;
        this.pinHash = pinHash;
        this.active = active;
    }

    /**
     * Returns this person's ID.
     *
     * @return the ID they type at login, which is also saved on every fill-up
     */
    public int getStaffId() {
        return staffId;
    }

    /**
     * Returns this person's name.
     *
     * @return their full name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the saved PIN hash. This is never the actual PIN.
     *
     * @return the "salt:hash" text, or null for station workers
     */
    public String getPinHash() {
        return pinHash;
    }

    /**
     * Checks whether this person is still allowed to use BanZu.
     *
     * @return false once an admin has removed them
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Checks a typed PIN. Anyone without a PIN always fails, so a worker can never get through a PIN check.
     *
     * @param pin the PIN that was typed
     * @return true only if this person uses a PIN and it's the right one
     */
    public boolean checkPin(String pin) {
        return needsPin() && PinHasher.matches(pin, pinHash);
    }

    /**
     * Returns the role, written the same way as in the staff table.
     *
     * @return "WORKER", "SUPERVISOR" or "ADMIN"
     */
    public abstract String getRole();

    /**
     * Says whether this person needs a PIN to log in.
     *
     * @return true for supervisors and admins, false for station workers
     */
    public abstract boolean needsPin();
}
