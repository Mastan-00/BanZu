package banzu.model;

/** The person in charge of a station. Supervisors log in with a PIN. */
public class Supervisor extends Staff {

    /** How this role is written in the staff table. */
    public static final String ROLE = "SUPERVISOR";

    /**
     * Creates a supervisor.
     *
     * @param staffId the supervisor's ID
     * @param name their full name
     * @param pinHash their PIN hash, made with PinHasher.hash
     * @param active false if an admin has removed them
     */
    public Supervisor(int staffId, String name, String pinHash, boolean active) {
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
