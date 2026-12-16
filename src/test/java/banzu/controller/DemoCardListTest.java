package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DemoCardListTest {

    @Test
    void hasAllTwentyFourChips() {
        assertEquals(24, DemoCardList.CARDS.size());
    }

    @Test
    void everyChipHasItsOwnCard() {
        assertEquals(24, new HashSet<>(DemoCardList.CARDS.values()).size());
    }

    // Cards 1-8 have fill-ups in the sample data and every 20th card is blocked,
    // so a demo chip must stand for none of those.
    @Test
    void everyChipStandsForAnAvailableUnusedSampleCard() {
        for (Map.Entry<String, String> chip : DemoCardList.CARDS.entrySet()) {
            int number = Integer.parseInt(chip.getValue().substring(1));
            assertTrue(number >= 9 && number <= 100 && number % 20 != 0,
                    chip.getKey() + " stands for " + chip.getValue());
        }
    }

    @Test
    void chipUidsAreEightCapitalHexCharacters() {
        for (String uid : DemoCardList.CARDS.keySet()) {
            assertTrue(uid.matches("[0-9A-F]{8}"), uid);
        }
    }
}
