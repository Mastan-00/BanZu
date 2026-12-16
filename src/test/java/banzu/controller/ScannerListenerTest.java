package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.data.CardRepository;
import banzu.data.FillUpRepository;
import banzu.model.CardState;
import banzu.model.FillUp;
import banzu.model.FuelCard;
import banzu.model.WeeklyCheckService;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks the USB link with fake streams, so no Arduino is needed (S3.5). */
class ScannerListenerTest {

    private static final long WAIT_MS = 2000;

    private final ByteArrayOutputStream sent = new ByteArrayOutputStream();
    private final List<RFIDScanner.Status> results = new ArrayList<>();
    private boolean portClosed;

    /** A scanner with one good card (C0000010) and one blocked card (C0000011, blocked in this fake only). */
    private RFIDScanner scanner(InputStream fromArduino) {
        Map<String, CardState> known = Map.of(
                "C0000010", CardState.AVAILABLE, "C0000011", CardState.DEACTIVATED);
        CardRepository cards = new CardRepository() {
            @Override
            public Optional<FuelCard> findById(String id) {
                return Optional.ofNullable(known.get(id)).map(state -> new FuelCard(id, state));
            }

            @Override
            public void updateState(FuelCard card) {
                // nothing to save in this test
            }
        };
        FillUpRepository fillUps = new FillUpRepository() {
            @Override
            public int save(FillUp fillUp) {
                return 1;
            }

            @Override
            public Optional<FillUp> findLastForCard(String id) {
                return Optional.empty();
            }
        };
        WeeklyCheckService check = new WeeklyCheckService(cards, fillUps, flag -> { });
        WorkerScreenController controller =
                new WorkerScreenController(check, fillUps, 1, 4, Clock.systemDefaultZone());
        RFIDScanner scanner = new RFIDScanner(1, 4, check, controller, fromArduino, sent);
        scanner.setWorkerScreen(result -> results.add(result.status()));
        return scanner;
    }

    private ScannerListener listener(String lines) {
        InputStream input = new ByteArrayInputStream(lines.getBytes(StandardCharsets.US_ASCII));
        return new ScannerListener(scanner(input), new DemoCardList(), () -> portClosed = true);
    }

    @Test
    void sendsGreenForAGoodCardAndRedForABlockedOne() {
        listener(DemoCardList.WHITE_CARD + "\r\n" + DemoCardList.BLUE_TAG + "\r\n").listen();

        assertEquals("GR", sent.toString());
        assertEquals(List.of(RFIDScanner.Status.ALLOWED, RFIDScanner.Status.INACTIVE), results);
    }

    @ParameterizedTest
    @CsvSource({
        "AA969032, G",   // white card -> C0000010, allowed
        "aa969032, G",   // lower case still works
        "6570D33E, R",   // blue tag -> C0000011, deactivated
        "DEADBEEF, R",   // chip we don't know
    })
    void answersEachChip(String uid, String light) {
        listener(uid + "\r\n").listen();

        assertEquals(light, sent.toString());
    }

    @Test
    void ignoresNoiseFromTheArduino() {
        listener("\r\nhello\r\n12\r\n" + DemoCardList.WHITE_CARD + "\r\n").listen();

        assertEquals("G", sent.toString());
        assertEquals(1, results.size());
    }

    @Test
    void keepsListeningAfterABadCard() {
        CardLookup broken = uid -> {
            throw new IllegalStateException("database is down");
        };
        InputStream input = new ByteArrayInputStream("AA969032\r\nAA969032\r\n".getBytes());
        ScannerListener listener = new ScannerListener(scanner(input), broken, () -> { });

        listener.listen();

        assertFalse(listener.isRunning());
        assertEquals("", sent.toString());
    }

    @Test
    void stopsWhenTheCableIsUnplugged() {
        InputStream unplugged = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("port closed");
            }
        };
        ScannerListener listener = new ScannerListener(scanner(unplugged), new DemoCardList(), () -> { });

        listener.listen();

        assertFalse(listener.isRunning());
    }

    @Test
    void readsOnABackgroundThreadAndStopsOnClose() throws Exception {
        PipedOutputStream arduino = new PipedOutputStream();
        PipedInputStream fromArduino = new PipedInputStream(arduino);
        ScannerListener listener =
                new ScannerListener(scanner(fromArduino), new DemoCardList(), arduino::close);

        listener.start(); // returns straight away, like it must on the Swing thread
        arduino.write("AA969032\r\n".getBytes(StandardCharsets.US_ASCII));
        arduino.flush();
        waitFor(() -> results.size() == 1);
        listener.close();
        waitFor(() -> !listener.isRunning());

        assertEquals("G", sent.toString());
        assertFalse(listener.isRunning());
    }

    @Test
    void cannotStartTwice() throws Exception {
        PipedOutputStream arduino = new PipedOutputStream();
        ScannerListener listener = new ScannerListener(
                scanner(new PipedInputStream(arduino)), new DemoCardList(), arduino::close);
        listener.start();

        assertThrows(IllegalStateException.class, listener::start);
        listener.close();
    }

    @Test
    void closeClosesThePort() throws Exception {
        ScannerListener listener = listener("");

        listener.close();

        assertTrue(portClosed);
    }

    // ----- Scanner unplugged: tell the worker (S3.5, US1 criterion 3) -----

    @ParameterizedTest(name = "the Arduino's last lines: \"{0}\"")
    @ValueSource(strings = {"", "hello\r\n", "AA969032\r\n"})
    void tellsTheScreenWhenTheArduinoStopsSending(String lastLines) {
        // The stream ending is what happens when the USB cable comes out.
        AtomicInteger lost = new AtomicInteger();
        ScannerListener listener = listener(lastLines);
        listener.whenLinkLost(lost::incrementAndGet);

        listener.listen();

        assertEquals(1, lost.get());
    }

    @Test
    void tellsTheScreenWhenTheLinkBreaks() {
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("port closed");
            }
        };
        AtomicInteger lost = new AtomicInteger();
        ScannerListener listener = new ScannerListener(scanner(broken), new DemoCardList(), () -> { });
        listener.whenLinkLost(lost::incrementAndGet);

        listener.listen();

        assertEquals(1, lost.get());
    }

    @Test
    void cardsTappedBeforeTheCableComesOutAreStillChecked() {
        AtomicInteger lost = new AtomicInteger();
        ScannerListener listener = listener(DemoCardList.WHITE_CARD + "\r\n");
        listener.whenLinkLost(lost::incrementAndGet);

        listener.listen();

        assertEquals("G", sent.toString());
        assertEquals(1, lost.get());
    }

    @Test
    void closingOnPurposeIsNotALostLink() throws Exception {
        PipedOutputStream arduino = new PipedOutputStream();
        ScannerListener listener =
                new ScannerListener(scanner(new PipedInputStream(arduino)), new DemoCardList(), arduino::close);
        AtomicInteger lost = new AtomicInteger();
        listener.whenLinkLost(lost::incrementAndGet);
        listener.start();
        arduino.write("AA969032\r\n".getBytes(StandardCharsets.US_ASCII));
        arduino.flush();
        waitFor(() -> results.size() == 1); // the thread is reading now

        listener.close(); // the worker closes the screen
        waitFor(() -> !listener.isRunning());

        assertFalse(listener.isRunning());
        assertEquals(0, lost.get());
    }

    @Test
    void lostLinkActionCannotBeMissing() {
        ScannerListener listener = listener("");

        assertThrows(NullPointerException.class, () -> listener.whenLinkLost(null));
    }

    // ----- Supervisor windows only want the card ID of each tap -----

    private ScannerListener idOnlyListener(String lines, List<String> tapped) {
        InputStream input = new ByteArrayInputStream(lines.getBytes(StandardCharsets.US_ASCII));
        return new ScannerListener(input, new DemoCardList(), () -> portClosed = true, tapped::add);
    }

    @ParameterizedTest(name = "chip {0} -> {1}")
    @CsvSource({
        "AA969032, C0000010",   // white card
        "6570d33e, C0000011",   // blue tag, lower case
        "DEADBEEF, DEADBEEF",   // unknown chip keeps its UID
    })
    void passesOnTheCardIDOfEachTap(String uid, String cardID) {
        List<String> tapped = new ArrayList<>();

        idOnlyListener(uid + "\r\n", tapped).listen();

        assertEquals(List.of(cardID), tapped);
    }

    @Test
    void idOnlyListenerSkipsNoiseAndBlankLines() {
        List<String> tapped = new ArrayList<>();

        idOnlyListener("\r\nhello\r\n\r\nAA969032\r\n", tapped).listen();

        assertEquals(List.of("C0000010"), tapped);
    }

    @Test
    void idOnlyListenerClosesThePort() throws Exception {
        idOnlyListener("", new ArrayList<>()).close();

        assertTrue(portClosed);
    }

    @Test
    void idOnlyListenerNeedsSomewhereToSendCards() {
        InputStream input = InputStream.nullInputStream();

        assertThrows(NullPointerException.class,
                () -> new ScannerListener(input, new DemoCardList(), () -> { }, null));
    }

    @Test
    void idOnlyListenerReadsOnABackgroundThread() throws Exception {
        PipedOutputStream arduino = new PipedOutputStream();
        List<String> tapped = new CopyOnWriteArrayList<>();
        ScannerListener listener = new ScannerListener(
                new PipedInputStream(arduino), new DemoCardList(), arduino::close, tapped::add);

        listener.start();
        arduino.write("6570D33E\r\n".getBytes(StandardCharsets.US_ASCII));
        arduino.flush();
        waitFor(() -> tapped.size() == 1);
        listener.close();
        waitFor(() -> !listener.isRunning());

        assertEquals(List.of("C0000011"), tapped);
        assertFalse(listener.isRunning());
    }

    @Test
    void misreadAsksForAnotherTapAndChecksNothing() {
        AtomicInteger misreads = new AtomicInteger();
        ScannerListener listener = listener("E\n");
        listener.whenMisread(misreads::incrementAndGet);

        listener.listen();

        assertEquals(1, misreads.get());
        assertTrue(results.isEmpty()); // no card was checked
        assertEquals("", sent.toString(StandardCharsets.US_ASCII)); // no G or R
    }

    @ParameterizedTest
    @ValueSource(strings = {"xyz", "A#9?zz", "12", "e"})
    void noiseIsStillSkippedWithoutAskingForATap(String noise) {
        AtomicInteger misreads = new AtomicInteger();
        ScannerListener listener = listener(noise + "\n");
        listener.whenMisread(misreads::incrementAndGet);

        listener.listen();

        assertEquals(0, misreads.get());
        assertTrue(results.isEmpty());
    }

    @Test
    void aMisreadThenAGoodTapStillChecksTheCard() {
        AtomicInteger misreads = new AtomicInteger();
        ScannerListener listener = listener("E\nAA969032\n");
        listener.whenMisread(misreads::incrementAndGet);

        listener.listen();

        assertEquals(1, misreads.get());
        assertEquals(List.of(RFIDScanner.Status.ALLOWED), results);
    }

    @Test
    void misreadActionCannotBeNull() {
        ScannerListener listener = listener("");
        assertThrows(NullPointerException.class, () -> listener.whenMisread(null));
    }

    @Test
    void aTapIsCheckedWithinOneSecond() {
        ScannerListener listener = listener("AA969032\n");

        long start = System.nanoTime();
        listener.listen();
        long tookMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

        assertEquals(List.of(RFIDScanner.Status.ALLOWED), results);
        assertTrue(tookMs < 1000, "took " + tookMs + " ms"); // NFR7: answer within 1 second
    }

    private static void waitFor(BooleanSupplier done) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(WAIT_MS);
        while (!done.getAsBoolean() && System.nanoTime() < end) {
            Thread.sleep(10);
        }
    }
}
