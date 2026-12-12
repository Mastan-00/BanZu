package banzu.controller;

import banzu.model.FillUp;
import banzu.model.WeeklyCheckService;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.BiConsumer;

/**
 * Talks to the Arduino. It reads the tapped card's ID, asks if the card
 * can fill up, tells the worker screen and lights the green or red LED.
 */
public class RFIDScanner {

    static final char GREEN = 'G';
    static final char RED = 'R';

    static final String MSG_ALLOWED = "Card %s can fill up.";
    static final String MSG_REFUSED = "Card %s is blocked or unknown.";
    static final String MSG_USED = "Card %s was already used this week. Come back on %s.";

    private final int stationId;
    private final int workerId;
    private String currentCardID;
    private final WeeklyCheckService checkService;
    private final BiConsumer<String, String> workerScreen; // gets the card ID and message
    private final BufferedReader fromArduino;
    private final OutputStream toArduino;

    /**
     * Makes the scanner for one worker at one station. The streams come
     * from the USB port, so tests can pass in fake ones.
     *
     * @param stationId    the station the scanner is at
     * @param workerId     the worker on shift
     * @param checkService the once-a-week rule
     * @param workerScreen shows the result to the worker
     * @param input        what the Arduino sends
     * @param output       what we send to the Arduino
     */
    public RFIDScanner(int stationId, int workerId, WeeklyCheckService checkService,
            BiConsumer<String, String> workerScreen, InputStream input, OutputStream output) {
        this.stationId = stationId;
        this.workerId = workerId;
        this.checkService = checkService;
        this.workerScreen = workerScreen;
        this.fromArduino =
                new BufferedReader(new InputStreamReader(input, StandardCharsets.US_ASCII));
        this.toArduino = output;
    }

    /**
     * Waits for the next card ID from the Arduino.
     *
     * @return the card ID, or null if the connection has ended
     * @throws IOException if the USB link fails
     */
    public String readCardID() throws IOException {
        String line = fromArduino.readLine();
        while (line != null && line.isBlank()) {
            line = fromArduino.readLine(); // skip empty lines
        }
        return line == null ? null : line.trim();
    }

    /**
     * Checks a tapped card, shows the result and lights the LED (US1, US14).
     *
     * @param cardID the ID read from the chip
     */
    public void handleCard(String cardID) {
        if (cardID == null || cardID.isBlank()) {
            throw new IllegalArgumentException("Card ID is empty.");
        }
        currentCardID = cardID;
        if (!checkService.isActive(cardID)) {
            show(String.format(MSG_REFUSED, cardID), RED);
        } else if (!checkService.check(cardID)) {
            show(String.format(MSG_USED, cardID, checkService.nextAllowedDate(cardID)), RED);
        } else {
            show(String.format(MSG_ALLOWED, cardID), GREEN);
        }
    }

    /**
     * The amount to pre-fill for the worker: the most allowed.
     *
     * @return the limit in IQD
     */
    public double suggestAmount() {
        return FillUp.MAX_IQD;
    }

    private void show(String message, char light) {
        workerScreen.accept(currentCardID, message);
        try {
            toArduino.write(light);
            toArduino.flush();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not reach the scanner.", e);
        }
    }
}
