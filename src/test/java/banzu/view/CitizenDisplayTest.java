package banzu.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import banzu.controller.RFIDScanner.ScanResult;
import banzu.controller.RFIDScanner.Status;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the messages selected for each scan result status in CitizenDisplay.
 */

class CitizenDisplayTest {
    
    @ParameterizedTest
    @MethodSource("messages")
    void returnsMessageForEachStatus(Status status, String resultMessage, String expected) {
        assertEquals(expected, CitizenDisplay.messageFor(new ScanResult(status, resultMessage)));
    }

    private static Stream<Arguments> messages() {
        return Stream.of(
                Arguments.of(Status.ALLOWED, "Allowed\nNext allowed date: today", "Allowed today"),
                Arguments.of(Status.INACTIVE, "Inactive card!", "Card refused"),
                Arguments.of(Status.UNKNOWN, "Unknown card", "Card refused"),
                Arguments.of(Status.ALREADY_USED, "Already used\nNext allowed date: 2026-12-20", "Already used\nNext allowed date: 2026-12-20"));
    }

}
