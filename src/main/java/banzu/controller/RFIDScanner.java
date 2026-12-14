package banzu.controller;

import banzu.model.FillUp;
import banzu.model.WeeklyCheckService;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Talks to the Arduino. It reads the tapped card's ID, asks if the card
 * can fill up, tells the worker screen and lights the green or red LED.
 */
public class RFIDScanner {

    static final char GREEN = 'G';
    static final char RED = 'R';

    /** The four things that can happen when a card is tapped. */
    public enum Status { ALLOWED, ALREADY_USED, INACTIVE, UNKNOWN }

    /**
     * What the screen needs to show after a tap.
     *
     * @param status  which of the four results it is
     * @param message the text for the worker
     */
    public record ScanResult(Status status, String message) { }

    private final int stationId;
    private final int workerId;
    private String currentCardID;
    private final WeeklyCheckService checkService;
    private final WorkerScreenController controller; // flags and saves
    private Consumer<ScanResult> workerScreen = result -> { };
    private final BufferedReader fromArduino;
    private final OutputStream toArduino;

    /**
     * Makes the scanner for one worker at one station. The streams come
     * from the USB port, so tests can pass in fake ones.
     *
     * @param stationId    the station the scanner is at
     * @param workerId     the worker on shift
     * @param checkService the once-a-week rule
     * @param controller   flags refused cards and saves fill-ups
     * @param input        what the Arduino sends
     * @param output       what we send to the Arduino
     */
    public RFIDScanner(int stationId, int workerId, WeeklyCheckService checkService,
            WorkerScreenController controller, InputStream input, OutputStream output) {
        this.stationId = stationId;
        this.workerId = workerId;
        this.checkService = checkService;
        this.controller = controller;
        this.fromArduino =
                new BufferedReader(new InputStreamReader(input, StandardCharsets.US_ASCII));
        this.toArduino = output;
    }

    /**
     * Sets the screen that shows each result.
     *
     * @param screen gets the result of every tap
     */
    public void setWorkerScreen(Consumer<ScanResult> screen) {
        this.workerScreen = screen;
    }

    /**
     * Waits for the next line from the Arduino. Empty lines are skipped.
     *
     * @return the chip UID, or null if the connection has ended
     * @throws IOException if the USB link fails
     */
    public String readCardID() throws IOException {
        String line = fromArduino.readLine();
        while (line != null && line.isBlank()) {
            line = fromArduino.readLine();
        }
        return line == null ? null : line.trim();
    }

    /**
     * Checks a tapped or typed card, shows the result and lights the LED.
     * Taps come from the listener thread and typed IDs from the screen,
     * so only one runs at a time.
     *
     * @param cardID the ID from the chip or the manual box
     */
    public synchronized void handleCard(String cardID) {
        if (cardID == null || cardID.isBlank()) {
            throw new IllegalArgumentException("Card ID is empty.");
        }
        currentCardID = cardID.trim().toUpperCase(Locale.ROOT);
        controller.cardTapped(currentCardID); // flags refused cards, remembers allowed ones
        ScanResult result = resultFor(currentCardID);
        workerScreen.accept(result);
        light(result.status() == Status.ALLOWED ? GREEN : RED);
    }

    /** @return the ID of the last card checked, or null before the first one */
    public String currentCardID() {
        return currentCardID;
    }

    /**
     * Saves the fill-up for the card that was just allowed.
     *
     * @param amountIqd the money paid
     * @param litres    the fuel given
     * @return the next day this card can come back
     */
    public synchronized LocalDate enterAmount(int amountIqd, double litres) {
        controller.enterAmount(amountIqd, litres);
        return checkService.nextAllowedDate(currentCardID);
    }

    /** @return the next day the current card can come back */
    public LocalDate nextAllowedDate() {
        return checkService.nextAllowedDate(currentCardID);
    }

    private ScanResult resultFor(String cardID) {
        if (!checkService.isKnown(cardID)) {
            return new ScanResult(Status.UNKNOWN, "Unknown card");
        }
        if (!checkService.isActive(cardID)) {
            return new ScanResult(Status.INACTIVE, "Inactive card!");
        }
        LocalDate next = checkService.nextAllowedDate(cardID);
        if (!checkService.check(cardID)) {
            return new ScanResult(Status.ALREADY_USED, usedMessage(cardID, next));
        }
        return new ScanResult(Status.ALLOWED, "Allowed\nNext allowed date: today");
    }

    private String usedMessage(String cardID, LocalDate next) {
        Optional<FillUp> last = checkService.lastFillUp(cardID);
        String lastUse = last.map(fillUp -> "Last use: " + fillUp.getDateTime().toLocalDate()
                + " at station " + fillUp.getStationId()).orElse("");
        return "Already used\n" + lastUse + "\nNext allowed date: " + next;
    }

    /**
     * The amount to pre-fill for the worker: the most allowed.
     *
     * @return the limit in IQD
     */
    public double suggestAmount() {
        return FillUp.MAX_IQD;
    }

    private void light(char colour) {
        try {
            toArduino.write(colour);
            toArduino.flush();
        } catch (IOException e) {
            // Scanner unplugged: the screen still works, there is just no light (US1).
        }
    }
}
