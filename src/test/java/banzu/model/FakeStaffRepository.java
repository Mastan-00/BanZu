package banzu.model;

import banzu.data.StaffRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

/** Keeps staff in a simple map instead of the database, so the staff tests run quickly and on their own. */
public class FakeStaffRepository implements StaffRepository {

    private final TreeMap<Integer, Staff> staffById = new TreeMap<>();

    /**
     * Adds a staff member, just like adding a row to the staff table.
     *
     * @param staff the person to add
     */
    public void add(Staff staff) {
        staffById.put(staff.getStaffId(), staff);
    }

    @Override
    public Optional<Staff> findById(int staffId) {
        return Optional.ofNullable(staffById.get(staffId));
    }

    @Override
    public List<Staff> findAll() {
        return new ArrayList<>(staffById.values());
    }

    @Override
    public int add(String name, String role, String pinHash) {
        int newId = staffById.isEmpty() ? 1 : staffById.lastKey() + 1;   // same as SQLite's next ID
        staffById.put(newId, build(newId, name, role, pinHash, true));
        return newId;
    }

    @Override
    public void updatePinHash(int staffId, String pinHash) {
        Staff old = staffById.get(staffId);
        staffById.put(staffId, build(staffId, old.getName(), old.getRole(), pinHash, old.isActive()));
    }

    @Override
    public void setActive(int staffId, boolean active) {
        Staff old = staffById.get(staffId);
        staffById.put(staffId, build(staffId, old.getName(), old.getRole(), old.getPinHash(), active));
    }

    /** Staff objects can't change, so we make a new one with the new values. */
    private static Staff build(int staffId, String name, String role, String pinHash, boolean active) {
        switch (role) {
            case Supervisor.ROLE:
                return new Supervisor(staffId, name, pinHash, active);
            case Admin.ROLE:
                return new Admin(staffId, name, pinHash, active);
            default:
                return new StationWorker(staffId, name, active);
        }
    }
}
