package banzu.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.FillUpRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Checks the 30,000 IQD and 40 litre limits, and that save() only stores good fill-ups. */
class FillUpTest {

    private static final String CARD_ID = "C0000001";
    private static final int STATION_ID = 1;
    private static final int WORKER_ID = 3;
    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 12, 14, 9, 30);
    private static final int GOOD_IQD = 20_000;
    private static final double GOOD_LITRES = 26.5;
    private static final int NEW_ID = 7;

    /** Stand-in for Diya's database. It just remembers what it was given. */
    private static class FakeFillUpRepository implements FillUpRepository {
        private final List<FillUp> saved = new ArrayList<>();

        @Override
        public int save(FillUp fillUp) {
            saved.add(fillUp);
            return NEW_ID;
        }

        @Override
        public Optional<FillUp> findLastForCard(String cardID) {
            return Optional.empty(); // not needed in these tests
        }
        
        @Override
        public List<FillUp> findByCard(String cardID) {
            return List.of(); // not needed in these tests
        }

    }

    // Shortcut: a normal fill-up with the amount and litres we want to test.
    private FillUp fillUp(int amountIqd, double litres) {
        return new FillUp(CARD_ID, STATION_ID, WORKER_ID, WHEN, amountIqd, litres);
    }

    // ----- The limits (boundary values) -----

    @ParameterizedTest(name = "{0} IQD allowed? {1}")
    @CsvSource({
        "29999, true",
        "30000, true",   // exactly the limit is still fine
        "30001, false",  // one dinar over
        "0,     false",
        "-500,  false"
    })
    void amountLimit(int amountIqd, boolean allowed) {
        FillUp fillUp = fillUp(amountIqd, GOOD_LITRES);
        assertEquals(allowed, passes(fillUp));
    }

    @ParameterizedTest(name = "{0} L allowed? {1}")
    @CsvSource({
        "39.9,  true",
        "40,    true",   // exactly the limit is still fine
        "40.01, false",
        "41,    false",
        "0,     false"
    })
    void litresLimit(double litres, boolean allowed) {
        FillUp fillUp = fillUp(GOOD_IQD, litres);
        assertEquals(allowed, passes(fillUp));
    }

    // Small helper so the limit tests read as true/false.
    private boolean passes(FillUp fillUp) {
        try {
            fillUp.validate();
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ----- Missing details -----

    @Test
    void blankCardIdIsRefused() {
        FillUp fillUp = new FillUp("  ", STATION_ID, WORKER_ID, WHEN, GOOD_IQD, GOOD_LITRES);
        assertThrows(IllegalArgumentException.class, fillUp::validate);
    }

    @Test
    void missingDateIsRefused() {
        FillUp fillUp = new FillUp(CARD_ID, STATION_ID, WORKER_ID, null, GOOD_IQD, GOOD_LITRES);
        assertThrows(IllegalArgumentException.class, fillUp::validate);
    }

    // Diya's review: a station or worker ID of 0 means it was never set (NFR5).
    @ParameterizedTest(name = "station {0}, worker {1} is refused")
    @CsvSource({
        "0,  3",
        "-1, 3",
        "1,  0",
        "1, -1"
    })
    void missingStationOrWorkerIsRefused(int stationId, int workerId) {
        FillUp fillUp = new FillUp(CARD_ID, stationId, workerId, WHEN, GOOD_IQD, GOOD_LITRES);
        assertThrows(IllegalArgumentException.class, fillUp::validate);
    }

    // ----- Saving -----

    @Test
    void goodFillUpIsSavedAndGetsAnId() {
        FakeFillUpRepository repository = new FakeFillUpRepository();
        FillUp fillUp = fillUp(GOOD_IQD, GOOD_LITRES);

        fillUp.save(repository);

        assertEquals(1, repository.saved.size());
        assertSame(fillUp, repository.saved.get(0));
        assertEquals(NEW_ID, fillUp.getFillUpId());
        assertTrue(fillUp.isSaved());
    }

    @Test
    void overLimitFillUpIsNeverSaved() {
        FakeFillUpRepository repository = new FakeFillUpRepository();
        FillUp fillUp = fillUp(FillUp.MAX_IQD + 1, GOOD_LITRES);

        // The error must stop it before it reaches the database.
        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> fillUp.save(repository));

        assertTrue(error.getMessage().contains("30000"));
        assertTrue(repository.saved.isEmpty());
        assertFalse(fillUp.isSaved());
    }

    @Test
    void savingTwiceIsRefused() {
        FakeFillUpRepository repository = new FakeFillUpRepository();
        FillUp fillUp = fillUp(GOOD_IQD, GOOD_LITRES);
        fillUp.save(repository);

        // A second save would count the same fuel twice in the reports.
        assertThrows(IllegalStateException.class, () -> fillUp.save(repository));
        assertEquals(1, repository.saved.size());
    }

    @Test
    void loadedFillUpKeepsAllItsDetails() {
        FillUp fillUp = new FillUp(NEW_ID, CARD_ID, STATION_ID, WORKER_ID, WHEN, GOOD_IQD, GOOD_LITRES);

        assertDoesNotThrow(fillUp::validate);
        assertEquals(NEW_ID, fillUp.getFillUpId());
        assertEquals(CARD_ID, fillUp.getCardID());
        assertEquals(STATION_ID, fillUp.getStationId());
        assertEquals(WORKER_ID, fillUp.getWorkerId());
        assertEquals(WHEN, fillUp.getDateTime());
        assertEquals(GOOD_IQD, fillUp.getAmountIqd());
        assertEquals(GOOD_LITRES, fillUp.getLitres());
    }
}
