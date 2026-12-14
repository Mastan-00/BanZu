package banzu.controller;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * The logic behind the supervisor's home screen. Each button opens another screen.
 * Those screens are built by other people, so Main plugs each one in when it's ready.
 * Until then pressing the button just shows a "not ready yet" message.
 */
public class SupervisorHomeController {

    /** Shown when a button's screen hasn't been plugged in yet. */
    public static final String NOT_READY = " isn't ready yet. It's still being built.";

    /** The buttons on the supervisor home screen, in the order they appear. */
    public enum Choice {
        /** Let a citizen fill up again this week (US4, Mastan's OverrideDialog). */
        OVERRIDE("Override"),
        /** Block a lost or stolen card, or unblock it again. A reason is always needed. */
        BLOCK_CARD("Block / unblock card"),
        /** Look up a card's past fill-ups (S4.2). */
        CARD_HISTORY("Card history"),
        /** Daily and monthly reports (S4.3). */
        REPORTS("Reports"),
        /** Check blocked cards someone tried to use, and set them back to blocked. */
        REVIEW_FLAGGED("Review flagged cards");

        private final String label;

        Choice(String label) {
            this.label = label;
        }

        /**
         * Gives the text for the button.
         *
         * @return the button label
         */
        public String getLabel() {
            return label;
        }
    }

    private final Map<Choice, Runnable> screens = new EnumMap<>(Choice.class);

    /**
     * Hooks up the screen a button should open. Call it again to swap in a newer screen.
     *
     * @param choice the button
     * @param openScreen opens the screen when the button is pressed
     */
    public void plugIn(Choice choice, Runnable openScreen) {
        if (openScreen == null) {
            throw new IllegalArgumentException("openScreen can't be null");
        }
        screens.put(choice, openScreen);
    }

    /**
     * Checks if a button has a screen behind it yet.
     *
     * @param choice the button
     * @return true if a screen was plugged in for it
     */
    public boolean isReady(Choice choice) {
        return screens.containsKey(choice);
    }

    /**
     * Runs when a button is pressed. Opens its screen if there is one.
     *
     * @param choice the button that was pressed
     * @return empty if the screen opened, otherwise the message to show
     */
    public Optional<String> press(Choice choice) {
        Runnable openScreen = screens.get(choice);
        if (openScreen == null) {
            return Optional.of(choice.getLabel() + NOT_READY);
        }
        openScreen.run();
        return Optional.empty();
    }
}
