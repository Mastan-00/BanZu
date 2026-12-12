package banzu.model;

/** A worker at the pump. They start a shift with just their worker ID, no PIN needed (US11). */
public class StationWorker extends Staff {

    /** How this role is written in the staff table. */
    public static final String ROLE = "WORKER";

    /**
     * Creates a station worker.
     *
     * @param staffId the worker's ID
     * @param name their full name
     * @param active false if an admin has removed them
     */
    public StationWorker(int staffId, String name, boolean active) {
        super(staffId, name, null, active);
    }

    /** {@inheritDoc} */
    @Override
    public String getRole() {
        return ROLE;
    }

    /** {@inheritDoc} */
    @Override
    public boolean needsPin() {
        return false;
    }
}
