package banzu.model;

import banzu.data.StaffRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Keeps staff in a simple map instead of the database, so the login tests run quickly and on their own. */
class FakeStaffRepository implements StaffRepository {

    private final Map<Integer, Staff> staffById = new HashMap<>();

    /** Adds a staff member, just like adding a row to the staff table. */
    void add(Staff staff) {
        staffById.put(staff.getStaffId(), staff);
    }

    @Override
    public Optional<Staff> findById(int staffId) {
        return Optional.ofNullable(staffById.get(staffId));
    }
}
