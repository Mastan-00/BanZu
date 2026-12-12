package banzu.data;

import banzu.model.Staff;
import java.util.Optional;

/**
 * Where staff accounts come from.
 *
 * <p>It's only an interface, like CardRepository. In the app SqliteStaffRepository
 * reads the real staff table, and in the tests a fake keeps staff in a map.</p>
 */
public interface StaffRepository {

    /**
     * Looks up one staff member by their ID.
     *
     * @param staffId the ID typed in at login
     * @return the staff member, or empty if no one has that ID
     */
    Optional<Staff> findById(int staffId);
}
