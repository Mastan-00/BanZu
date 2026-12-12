package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Checks turning IQD into litres and back, and the limits (US9). */
class UnitTest {

    @ParameterizedTest
    @CsvSource({"IQD, 30000, 30000, 40", "LITRES, 40, 30000, 40", "IQD, 750, 750, 1"})
    void convertsBothWays(Unit unit, double typed, int iqd, double litres) {
        assertEquals(iqd, unit.toIqd(typed));
        assertEquals(litres, unit.toLitres(typed), 0.001);
    }

    @ParameterizedTest
    @CsvSource({"IQD, 30001", "LITRES, 40.5"})
    void overTheLimitIsRefused(Unit unit, double typed) {
        FillUp fillUp = new FillUp("C0000001", 1, 4, LocalDateTime.now(),
                unit.toIqd(typed), unit.toLitres(typed));

        assertThrows(IllegalArgumentException.class, fillUp::validate);
    }

    @Test
    void hugeNumberDoesNotWrapAround() {
        assertEquals(Integer.MAX_VALUE, Unit.IQD.toIqd(1e20));
    }
}
