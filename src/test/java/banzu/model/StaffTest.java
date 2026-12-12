package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Tests the Staff classes from Figure P4.4: each kind of staff has its own role and PIN rule. */
class StaffTest {

    private static final String PIN = "4821";
    private static final String HASH = PinHasher.hash(PIN);

    static Stream<Arguments> everyRole() {
        return Stream.of(
                Arguments.of(new StationWorker(4, "Test Worker 1", true), "WORKER", false),
                Arguments.of(new Supervisor(2, "Test Supervisor A", HASH, true), "SUPERVISOR", true),
                Arguments.of(new Admin(1, "Test Admin", HASH, true), "ADMIN", true));
    }

    // One row per role: the name matches the staff table, and workers are the only ones without a PIN.
    @ParameterizedTest
    @MethodSource("everyRole")
    void eachRoleHasItsNameAndPinRule(Staff staff, String role, boolean needsPin) {
        assertEquals(role, staff.getRole());
        assertEquals(needsPin, staff.needsPin());
    }

    @Test
    void workerFailsEveryPinCheck() {
        assertFalse(new StationWorker(4, "Test Worker 1", true).checkPin(PIN));
    }
}
