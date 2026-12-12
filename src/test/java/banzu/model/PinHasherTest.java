package banzu.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests PIN hashing and makes sure a PIN is never stored as plain text (US8 AC3, NFR4). */
class PinHasherTest {

    private static final String PIN = "4821";

    // US8 AC3: the PIN itself should never show up in what we save.
    @Test
    void hashNeverContainsThePlainPin() {
        assertFalse(PinHasher.hash(PIN).contains(PIN));
    }

    @Test
    void rightPinMatchesAndWrongPinDoesNot() {
        String hash = PinHasher.hash(PIN);
        assertTrue(PinHasher.matches(PIN, hash));
        assertFalse(PinHasher.matches("4822", hash));
    }

    // Guideline test, doing it twice: thanks to the salt each hash is different, but both still match.
    @Test
    void samePinHashedTwiceGivesDifferentHashesThatBothWork() {
        String first = PinHasher.hash(PIN);
        String second = PinHasher.hash(PIN);
        assertNotEquals(first, second);
        assertTrue(PinHasher.matches(PIN, first));
        assertTrue(PinHasher.matches(PIN, second));
    }

    // Guideline test, empty input: an empty PIN can't be hashed.
    @ParameterizedTest
    @NullAndEmptySource
    void emptyPinCannotBeHashed(String pin) {
        assertThrows(IllegalArgumentException.class, () -> PinHasher.hash(pin));
    }

    // The sample data uses 'PENDING' until real hashes are added, and that must never let anyone in.
    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "not:base64!", ""})
    void brokenStoredHashNeverMatches(String storedHash) {
        assertFalse(PinHasher.matches(PIN, storedHash));
    }
}
