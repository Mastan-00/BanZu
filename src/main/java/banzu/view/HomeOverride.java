package banzu.view;

import banzu.controller.HomeOverrideController;
import banzu.controller.OverrideController;
import java.awt.Frame;
import java.util.Optional;
import javax.swing.JOptionPane;

/**
 * What happens when a supervisor presses Override on their home screen.
 * Three small steps: type the card ID, approve it in Mastan's OverrideDialog,
 * then type the amount. HomeOverrideController does the checking.
 */
public class HomeOverride {

    private static final String TITLE = "Supervisor override";

    private final Frame owner;
    private final HomeOverrideController controller;
    private final OverrideController override;

    /**
     * Sets up the steps. Nothing shows until start() is called.
     *
     * @param owner      the supervisor home window, so the pop-ups sit on top of it
     * @param controller checks the card ID and the amount
     * @param override   the same controller Mastan's dialog uses
     */
    public HomeOverride(Frame owner, HomeOverrideController controller, OverrideController override) {
        this.owner = owner;
        this.controller = controller;
        this.override = override;
    }

    /** Runs the three steps. Cancel at any step stops without saving anything. */
    public void start() {
        Optional<String> cardId = controller.cardIdFrom(
                JOptionPane.showInputDialog(owner, "Card ID:", TITLE, JOptionPane.QUESTION_MESSAGE));
        if (cardId.isEmpty()) {
            return; // cancelled or left empty
        }
        new OverrideDialog(owner, override, cardId.get()).setVisible(true); // waits until closed
        if (controller.isApproved(cardId.get())) {
            askForAmount(cardId.get());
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
