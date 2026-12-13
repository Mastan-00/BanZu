package banzu.controller;

import com.fazecast.jSerialComm.SerialPort;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * The USB cable to the Arduino. It opens the port at the same speed as
 * the sketch and hands out the two streams RFIDScanner needs.
 * Close the Arduino Serial Monitor first, or the port is busy.
 */
public class UsbPort implements AutoCloseable {

    /** Must match BAUD in banzu_scanner.ino. */
    static final int BAUD_RATE = 9600;
    private static final int DATA_BITS = 8;
    /** Set with -Dbanzu.port=COM3 if the Arduino isn't found by name. */
    static final String PORT_PROPERTY = "banzu.port";

    private final SerialPort port;

    private UsbPort(SerialPort port) {
        this.port = port;
    }

    /**
     * Finds the Arduino and opens it.
     *
     * @return the open port, or empty if no Arduino is plugged in
     */
    public static Optional<UsbPort> openArduino() {
        return findPort().flatMap(UsbPort::open);
    }

    /**
     * Guesses from the port's name if it is our Arduino. Clone boards
     * show up as CH340, real ones as "Arduino" or usbmodem on a Mac.
     *
     * @param name the port's name, like "USB-SERIAL CH340 (COM3)"
     * @return true if it looks like the Arduino
     */
    static boolean looksLikeArduino(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.contains("arduino") || lower.contains("ch340")
                || lower.contains("usbmodem") || lower.contains("usbserial")
                || lower.contains("usb-serial");
    }

    /** @return what the Arduino sends */
    public InputStream input() {
        return port.getInputStream();
    }

    /** @return what we send to the Arduino */
    public OutputStream output() {
        return port.getOutputStream();
    }

    /** Closes the port so other programs can use it again. */
    @Override
    public void close() {
        port.closePort();
    }

    private static Optional<SerialPort> findPort() {
        String chosen = System.getProperty(PORT_PROPERTY);
        if (chosen != null) {
            return Optional.of(SerialPort.getCommPort(chosen));
        }
        return Arrays.stream(SerialPort.getCommPorts())
                .filter(p -> looksLikeArduino(p.getSystemPortName() + " " + p.getDescriptivePortName()))
                .findFirst();
    }

    private static Optional<UsbPort> open(SerialPort port) {
        port.setComPortParameters(BAUD_RATE, DATA_BITS, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        // Wait as long as it takes for the next tap.
        port.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 0, 0);
        if (!port.openPort()) {
            System.err.println("Could not open " + port.getSystemPortName()
                    + ". Is the Serial Monitor still open?");
            return Optional.empty();
        }
        return Optional.of(new UsbPort(port));
    }
}
