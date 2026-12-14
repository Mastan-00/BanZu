package banzu.controller;

import java.io.IOException;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Keeps reading cards from the Arduino on its own thread, so the
 * worker screen doesn't freeze while it waits for a tap. Each UID is
 * turned into a card ID and passed to the scanner, which checks it and
 * sends G or R back.
 */
public class ScannerListener implements AutoCloseable {

    // An RC522 UID is 4, 7 or 10 bytes, so 8 to 20 hex characters.
    private static final Pattern UID = Pattern.compile("[0-9A-Fa-f]{8,20}");

    private final RFIDScanner scanner;
    private final CardLookup cards;
    private final AutoCloseable port;
    private volatile boolean running;
    private volatile Runnable whenLinkLost = () -> { };
    private Thread thread;

    /**
     * Makes a listener. Nothing is read until start() is called.
     *
     * @param scanner checks each card and lights the LED
     * @param cards   turns chip UIDs into card IDs
     * @param port    the USB port, closed when we stop
     */
    public ScannerListener(RFIDScanner scanner, CardLookup cards, AutoCloseable port) {
        this.scanner = scanner;
        this.cards = cards;
        this.port = port;
    }

    /**
     * Says what to do when the Arduino stops sending: unplugged, or the link broke.
     * Not called when we stop on purpose with close(). Main uses it to show
     * "Scanner not connected" on the worker screen (US1 criterion 3).
     *
     * @param action what to do, e.g. tell the worker to type card IDs
     */
    public void whenLinkLost(Runnable action) {
        this.whenLinkLost = Objects.requireNonNull(action, "action");
    }

    /** Starts listening on a background thread. */
    public synchronized void start() {
        if (running) {
            throw new IllegalStateException("The listener is already running.");
        }
        running = true;
        thread = new Thread(this::listen, "banzu-scanner");
        thread.setDaemon(true); // doesn't keep the app open on exit
        thread.start();
    }

    /**
     * Reads cards until the Arduino is unplugged or close() is called.
     * If it was unplugged, the whenLinkLost action runs.
     * start() runs this on its own thread. Tests call it directly.
     */
    public void listen() {
        running = true;
        try {
            String uid = scanner.readCardID();
            while (running && uid != null) {
                handleLine(uid);
                uid = scanner.readCardID();
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("Scanner link lost: " + e.getMessage());
            }
        } finally {
            // Still meant to be running, so the Arduino went away (not close()).
            boolean lost = running;
            running = false;
            if (lost) {
                whenLinkLost.run();
            }
        }
    }

    /** @return true while cards are being read */
    public boolean isRunning() {
        return running;
    }

    /**
     * Stops listening and closes the port.
     *
     * @throws Exception if the port can't be closed
     */
    @Override
    public void close() throws Exception {
        running = false;
        port.close(); // this also wakes up the waiting read
    }

    private void handleLine(String uid) {
        if (!UID.matcher(uid).matches()) {
            return; // noise, e.g. while the Arduino restarts
        }
        try {
            scanner.handleCard(cards.toCardID(uid));
        } catch (RuntimeException e) {
            // One bad tap (like a database error) shouldn't stop the scanner.
            System.err.println("Could not check card " + uid + ": " + e.getMessage());
        }
    }
}
