package banzu.controller;

/**
 * Turns the UID printed on the chip into our card ID (like C0000001).
 * Kept as its own small piece so we can swap the demo list for a
 * database lookup once the real cards are set up.
 */
public interface CardLookup {

    /**
     * Finds the card ID for a chip.
     *
     * @param chipUid the UID the Arduino sent, like AA969032
     * @return the card ID, or the UID itself if we don't know the chip
     */
    String toCardID(String chipUid);
}
