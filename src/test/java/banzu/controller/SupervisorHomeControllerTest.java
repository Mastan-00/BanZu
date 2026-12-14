package banzu.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import banzu.controller.SupervisorHomeController.Choice;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Checks what each button on the supervisor home screen does. */
class SupervisorHomeControllerTest {

    private SupervisorHomeController controller;
    private List<Choice> opened;

    @BeforeEach
    void setUp() {
        controller = new SupervisorHomeController();
        opened = new ArrayList<>();
    }

    // Before a screen is plugged in, its button only shows a "not ready" message.
    @ParameterizedTest
    @EnumSource(Choice.class)
    void buttonWithNoScreenSaysNotReady(Choice choice) {
        assertFalse(controller.isReady(choice));
        assertEquals(Optional.of(choice.getLabel() + SupervisorHomeController.NOT_READY),
                controller.press(choice));
    }

    // Once a screen is plugged in, pressing the button opens it and shows no message.
    @ParameterizedTest
    @EnumSource(Choice.class)
    void pluggedInButtonOpensItsScreen(Choice choice) {
        controller.plugIn(choice, () -> opened.add(choice));
        assertTrue(controller.isReady(choice));
        assertEquals(Optional.empty(), controller.press(choice));
        assertEquals(List.of(choice), opened);
    }

    // Plugging in one screen doesn't make the other buttons open it.
    @Test
    void eachButtonOpensOnlyItsOwnScreen() {
        controller.plugIn(Choice.OVERRIDE, () -> opened.add(Choice.OVERRIDE));
        controller.press(Choice.REPORTS);
        controller.press(Choice.CARD_HISTORY);
        assertTrue(opened.isEmpty());
    }

    // A missing screen is a coding mistake, so it fails straight away.
    @Test
    void nullScreenIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> controller.plugIn(Choice.REPORTS, null));
    }

    // The buttons show up in this order on the screen.
    @Test
    void buttonsAreInTheRightOrder() {
        assertEquals(List.of("Override", "Block / unblock card", "Card history", "Reports",
                "Review flagged cards"),
                List.of(Choice.values()).stream().map(Choice::getLabel).toList());
    }
}
