package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Checks how we spot the Arduino's port and map its chips. */
class UsbPortTest {

    @ParameterizedTest
    @CsvSource({
        "'USB-SERIAL CH340 (COM3)', true",   // our clone Uno on Windows
        "'Arduino Uno (COM4)', true",
        "'cu.usbmodem14101', true",           // real Uno on a Mac
        "'cu.usbserial-1420', true",          // clone Uno on a Mac
        "'Bluetooth-Incoming-Port', false",
        "'Communications Port (COM1)', false",
    })
    void spotsTheArduinoByName(String name, boolean expected) {
        assertEquals(expected, UsbPort.looksLikeArduino(name));
    }

    @ParameterizedTest
    @CsvSource({
        "AA969032, C0000010",
        "' 6570d33e ', C0000060",
        "DEADBEEF, DEADBEEF",                 // unknown chip keeps its UID
    })
    void mapsDemoChipsToCardIds(String uid, String cardID) {
        assertEquals(cardID, new DemoCardList().toCardID(uid));
    }

    @Test
    void usesTheSketchSpeed() {
        assertEquals(9600, UsbPort.BAUD_RATE);
    }
}
