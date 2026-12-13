package banzu.controller;

import java.util.Locale;
import java.util.Map;

/**
 * The chips we have for the demo and the sample cards they stand for.
 * An unknown chip keeps its UID, so the scanner shows "Unknown card".
 */
public class DemoCardList implements CardLookup {

    /** White card that came with the reader: an AVAILABLE card. */
    static final String WHITE_CARD = "AA969032";
    /** Blue key tag: a DEACTIVATED card. */
    static final String BLUE_TAG = "6570D33E";

    private static final Map<String, String> CARDS = Map.of(
            WHITE_CARD, "C0000010",
            BLUE_TAG, "C0000060");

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
