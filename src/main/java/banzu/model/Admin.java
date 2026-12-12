package banzu.model;

/** Someone on our team who looks after staff accounts. Admins log in with a PIN. */
public class Admin extends Staff {

    /** How this role is written in the staff table. */
    public static final String ROLE = "ADMIN";

    /**
     * Creates an admin.
     *
     * @param staffId the admin's ID
     * @param name their full name
     * @param pinHash their PIN hash, made with PinHasher.hash
     * @param active false if they have been removed
     */
    public Admin(int staffId, String name, String pinHash, boolean active) {
        super(staffId, name, pinHash, active);
    }

    /** {@inheritDoc} */
    @Override
    public String getRole() {
        return ROLE;
    }

    /** {@inheritDoc} */
    @Override
    public boolean needsPin() {
        return true;
    }
}
