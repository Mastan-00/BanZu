package banzu.view;

import banzu.controller.HomeOverrideController;
import banzu.controller.OverrideController;
import java.awt.Frame;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.JOptionPane;

/**
 * What happens when a supervisor presses Override on their home screen.
 * Three small steps: tap the card (or type its ID), approve it in Mastan's OverrideDialog,
 * then type the amount. HomeOverrideController does the checking.
 */
public class HomeOverride {

    private static final String TITLE = "Supervisor override";

    private final Frame owner;
    private final HomeOverrideController controller;
    private final OverrideController override;
    private final Function<Consumer<String>, Optional<? extends AutoCloseable>> openScanner;

    /**
     * Sets up the steps. Nothing shows until start() is called.
     *
     * @param owner      the supervisor home window, so the pop-ups sit on top of it
     * @param controller checks the card ID and the amount
     * @param override    the same controller Mastan's dialog uses
     * @param openScanner opens the scanner and sends each tap's card ID to the given place,
     *                    or gives back empty if there is no scanner
     */
    public HomeOverride(Frame owner, HomeOverrideController controller, OverrideController override,
            Function<Consumer<String>, Optional<? extends AutoCloseable>> openScanner) {
        this.owner = owner;
        this.controller = controller;
        this.override = override;
        this.openScanner = openScanner;
    }

    /** Runs the three steps. Cancel at any step stops without saving anything. */
    public void start() {
        Optional<String> cardId = controller.cardIdFrom(askForCard().orElse(null));
        if (cardId.isEmpty()) {
            return; // cancelled or left empty
        }
        new OverrideDialog(owner, override, cardId.get()).setVisible(true); // waits until closed
        if (controller.isApproved(cardId.get())) {
            askForAmount(cardId.get());
        }
    }

    /** Asks for the card. The scanner is only held while the pop-up is open. */
    private Optional<String> askForCard() {
        CardIdPrompt prompt = new CardIdPrompt(owner, TITLE);
        Optional<? extends AutoCloseable> scanner = openScanner.apply(prompt::cardTapped);
        if (scanner.isEmpty()) {
            prompt.showScannerMissing();
        }
        try {
            return prompt.ask();
        } finally {
            scanner.ifPresent(HomeOverride::close);
        }
    }

    private static void close(AutoCloseable scanner) {
        try {
            scanner.close();
        } catch (Exception e) {
            System.err.println("Could not close the scanner port: " + e.getMessage());
        }
    }

    /** Keeps asking until the amount saves or the supervisor presses Cancel. */
    private void askForAmount(String cardId) {
        String typed = JOptionPane.showInputDialog(owner,
                "Override approved for " + cardId + ".\nAmount (IQD):", TITLE, JOptionPane.QUESTION_MESSAGE);
        if (typed == null) {
            controller.cancel(); // gave up, so the approval shouldn't hang around
            return;
        }
        Optional<String> problem = controller.saveAmount(cardId, typed);
        if (problem.isPresent()) {
            JOptionPane.showMessageDialog(owner, problem.get(), TITLE, JOptionPane.WARNING_MESSAGE);
            askForAmount(cardId);
            return;
        }
        JOptionPane.showMessageDialog(owner, "Saved the override fill-up for " + cardId + ".",
                TITLE, JOptionPane.INFORMATION_MESSAGE);
    }
}
