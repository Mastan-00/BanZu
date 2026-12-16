package banzu.controller;

import java.util.Locale;
import java.util.Map;

/**
 * The chips we have for the demo and the sample cards they stand for.
 * All 24 chips (23 cards and the blue tag) stand for AVAILABLE sample cards
 * that have no fill-up this week. An unknown chip keeps its UID, so the
 * scanner shows "Unknown card".
 */
public class DemoCardList implements CardLookup {

    /** White card that came with the reader. */
    static final String WHITE_CARD = "AA969032";
    /** Blue key tag. */
    static final String BLUE_TAG = "6570D33E";

    // Card IDs skip C0000001-8 (they have fill-ups in the sample data) and every 20th card (blocked).
    static final Map<String, String> CARDS = Map.ofEntries(
            Map.entry(WHITE_CARD, "C0000010"),
            Map.entry("B30943FB", "C0000009"),
            Map.entry(BLUE_TAG, "C0000011"),
            Map.entry("90787C5C", "C0000012"),
            Map.entry("E1ADBA6D", "C0000013"),
            Map.entry("E172D96D", "C0000014"),
            Map.entry("F126946D", "C0000015"),
            Map.entry("F182886D", "C0000016"),
            Map.entry("F16B3E6D", "C0000017"),
            Map.entry("F12DE76D", "C0000018"),
            Map.entry("F1BC866D", "C0000019"),
            Map.entry("F1DA3D6D", "C0000021"),
            Map.entry("E1DD556D", "C0000022"),
            Map.entry("E15E6B6D", "C0000023"),
            Map.entry("F12AF56D", "C0000024"),
            Map.entry("E19A066D", "C0000025"),
            Map.entry("F15A656D", "C0000026"),
            Map.entry("F1266F6D", "C0000027"),
            Map.entry("E1CF1D6D", "C0000028"),
            Map.entry("E1C7CC6D", "C0000029"),
            Map.entry("E1967E6D", "C0000030"),
            Map.entry("E1E6876D", "C0000031"),
            Map.entry("E1BC626D", "C0000032"),
            Map.entry("F170086D", "C0000033"));

    /**
     * Looks the chip up in the demo list.
     *
     * @param chipUid the UID the Arduino sent
     * @return the card ID, or the UID if the chip isn't in the list
     */
    @Override
    public String toCardID(String chipUid) {
        String uid = chipUid.trim().toUpperCase(Locale.ROOT);
        return CARDS.getOrDefault(uid, uid);
    }
}
