package banzu.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * More checks on Mastan's Unit (the IQD / Litres drop-down on the worker screen):
 * the labels the worker sees, litres with decimals, going there and back,
 * and that 0 or a minus amount can't be saved (US9).
 */
class UnitConversionTest {

    private static final double SAME = 0.000_001; // allowed rounding error for doubles

    @ParameterizedTest(name = "{0} shows as \"{1}\"")
    @CsvSource({"IQD, IQD", "LITRES, Litres"})
    void dropDownShowsAReadableLabel(Unit unit, String label) {
        assertEquals(label, unit.toString());
    }

    @ParameterizedTest(name = "{0} litres cost {1} IQD")
    @CsvSource({"0.1, 75", "12.4, 9300", "30.5, 22875", "40, 30000"})
    void litresWithDecimalsGiveWholeIqd(double litres, int iqd) {
        // 750 IQD per litre, so the price is always a whole number of IQD.
        assertEquals(iqd, Unit.LITRES.toIqd(litres));
    }

    @ParameterizedTest(name = "{0} {1} there and back")
    @CsvSource({"LITRES, 20", "IQD, 15000", "LITRES, 40", "IQD, 30000"})
    void convertingThereAndBackGivesTheSameFuel(Unit unit, double typed) {
        // Typed in one unit, turned into IQD, then back into litres: same fuel as typed straight away.
        double litresDirect = unit.toLitres(typed);
        double litresViaIqd = Unit.IQD.toLitres(unit.toIqd(typed));
        assertEquals(litresDirect, litresViaIqd, SAME);
    }

    @ParameterizedTest(name = "{0} is the same in both units")
    @EnumSource(Unit.class)
    void zeroIsZeroInBothUnits(Unit unit) {
        assertEquals(0, unit.toIqd(0));
        assertEquals(0, unit.toLitres(0), SAME);
    }

    @ParameterizedTest(name = "{1} {0} can't be saved")
    @CsvSource({"IQD, 0", "LITRES, 0", "IQD, -7500", "LITRES, -10"})
    void zeroOrMinusAmountIsRefused(Unit unit, double typed) {
        // Lower boundary of US9: a fill-up must be more than 0, whichever unit was typed.
        FillUp fillUp = new FillUp("C0000001", 1, 4, LocalDateTime.of(2026, 12, 14, 9, 0),
                unit.toIqd(typed), unit.toLitres(typed));
        assertThrows(IllegalArgumentException.class, fillUp::validate);
    }
}
