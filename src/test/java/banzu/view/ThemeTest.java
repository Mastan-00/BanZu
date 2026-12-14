package banzu.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Checks the BanZu theme loads and sets the shared look. */
class ThemeTest {

    @AfterEach
    void putBackDefaultLook() throws UnsupportedLookAndFeelException {
        // Other UI tests expect the normal Swing look.
        UIManager.setLookAndFeel(new javax.swing.plaf.metal.MetalLookAndFeel());
    }

    @Test
    void applyTurnsOnFlatLaf() {
        assertTrue(Theme.apply());
        assertEquals("FlatLaf Light", UIManager.getLookAndFeel().getName());
    }

    @Test
    void applySetsFontSizeAndRoundButtons() {
        Theme.apply();
        assertEquals(Theme.FONT_SIZE, UIManager.getFont("defaultFont").getSize());
        assertEquals(10, UIManager.getInt("Button.arc"));
    }

    @Test
    void okAndRefusedColoursAreDifferent() {
        assertNotEquals(Theme.OK_COLOUR, Theme.REFUSED_COLOUR);
    }
}
