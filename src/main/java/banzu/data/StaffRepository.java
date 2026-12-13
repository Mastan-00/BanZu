package banzu.data;

import banzu.model.Staff;
import java.util.List;
import java.util.Optional;

/**
 * Where staff accounts come from and get saved.
 *
 * <p>It's only an interface, like CardRepository. In the app SqliteStaffRepository
 * uses the real staff table, and in the tests a fake keeps staff in a map.</p>
 */
public interface StaffRepository {

    /**
     * Looks up one staff member by their ID.
     *
     * @param staffId the ID typed in at login
     * @return the staff member, or empty if no one has that ID
     */
    Optional<Staff> findById(int staffId);

    /**
     * Gets everyone, removed people included, so the admin screen can list them.
     *
     * @return all staff, lowest ID first
     */
    List<Staff> findAll();

    /**
     * Saves a new staff member. They start out active.
     *
     * @param name their full name
     * @param role "WORKER", "SUPERVISOR" or "ADMIN"
     * @param pinHash the hashed PIN, or null for a worker
     * @return the ID the database gave them
     */
    int add(String name, String role, String pinHash);

    /**
     * Swaps someone's PIN hash for a new one (US12).
     *
     * @param staffId who to change
     * @param pinHash the new "salt:hash" text
     */
    void updatePinHash(int staffId, String pinHash);

    /**
     * Turns someone's account on or off. We never delete the row, so their old fill-ups stay (US12).
     *
     * @param staffId who to change
     * @param active false to remove them
     */
    void setActive(int staffId, boolean active);
}
