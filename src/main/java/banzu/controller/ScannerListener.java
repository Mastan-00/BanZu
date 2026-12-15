package banzu.controller;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Keeps reading cards from the Arduino on its own thread, so the
 * worker screen doesn't freeze while it waits for a tap. Each UID is
 * turned into a card ID and passed to the scanner, which checks it and
 * sends G or R back.
 * Other screens, like Block / unblock card, can use it just to get the
 * card ID of each tap.
 */
public class ScannerListener implements AutoCloseable {

    // An RC522 UID is 4, 7 or 10 bytes, so 8 to 20 hex characters.
    private static final Pattern UID = Pattern.compile("[0-9A-Fa-f]{8,20}");

    /** The Arduino sends this line when it saw a card but couldn't read it (US1 criterion 2). */
    public static final String MISREAD = "E";

    private final LineSource lines;
    private final Consumer<String> whereCardsGo;
    private final CardLookup cards;
    private final AutoCloseable port;
    private volatile boolean running;
    private volatile Runnable whenLinkLost = () -> { };
    private volatile Runnable whenMisread = () -> { };
    private Thread thread;

    /**
     * Makes a listener. Nothing is read until start() is called.
     *
     * @param scanner checks each card and lights the LED
     * @param cards   turns chip UIDs into card IDs
     * @param port    the USB port, closed when we stop
     */
    public ScannerListener(RFIDScanner scanner, CardLookup cards, AutoCloseable port) {
        this(scanner::readCardID, scanner::handleCard, cards, port);
    }

    /**
     * Makes a listener that only passes on the card ID of each tap. No G or R is sent,
     * so the LED stays off. Used by supervisor windows that need a card ID.
     *
     * @param input        what the Arduino sends
     * @param cards        turns chip UIDs into card IDs
     * @param port         the USB port, closed when we stop
     * @param whereCardsGo gets the card ID of every tap, on the listener thread
     */
    public ScannerListener(InputStream input, CardLookup cards, AutoCloseable port,
            Consumer<String> whereCardsGo) {
        this(linesFrom(input), whereCardsGo, cards, port);
    }

    private ScannerListener(LineSource lines, Consumer<String> whereCardsGo, CardLookup cards,
            AutoCloseable port) {
        this.lines = lines;
        this.whereCardsGo = Objects.requireNonNull(whereCardsGo, "whereCardsGo");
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

    /**
     * Says what to do when a card was seen but not read, so the citizen can tap again
     * (US1 criterion 2). Nothing is checked or saved for that tap.
     *
     * @param action what to do, e.g. show "tap the card again"
     */
    public void whenMisread(Runnable action) {
        this.whenMisread = Objects.requireNonNull(action, "action");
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
            String uid = lines.next();
            while (running && uid != null) {
                handleLine(uid);
                uid = lines.next();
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
        if (MISREAD.equals(uid)) {
            whenMisread.run();
            return;
        }
        if (!UID.matcher(uid).matches()) {
            return; // noise, e.g. while the Arduino restarts
        }
        try {
            whereCardsGo.accept(cards.toCardID(uid));
        } catch (RuntimeException e) {
            // One bad tap (like a database error) shouldn't stop the scanner.
            System.err.println("Could not check card " + uid + ": " + e.getMessage());
        }
    }

    /** Reads one line at a time and skips blank ones, like RFIDScanner.readCardID(). */
    private static LineSource linesFrom(InputStream input) {
        BufferedReader reader =
                new BufferedReader(new InputStreamReader(input, StandardCharsets.US_ASCII));
        return () -> {
            String line = reader.readLine();
            while (line != null && line.isBlank()) {
                line = reader.readLine();
            }
            return line == null ? null : line.trim();
        };
    }

    /** Where the UID lines come from. Returns null when the Arduino stops sending. */
    @FunctionalInterface
    private interface LineSource {
        String next() throws IOException;
    }
}
