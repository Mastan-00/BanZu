package banzu.view;

import banzu.controller.WorkerScreenController;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/**
 * The screen the station worker looks at. It shows if the tapped card
 * can fill up, and lets the worker type the amount and litres.
 * All the real work is done by WorkerScreenController.
 */
public class WorkerScreen extends JFrame {

    private static final int WINDOW_WIDTH = 520;
    private static final int WINDOW_HEIGHT = 220;
    private static final int FIELD_COLUMNS = 10;
    private static final int FORM_ROWS = 3;
    private static final int FORM_COLUMNS = 2;
    private static final Color OK_COLOUR = new Color(0, 130, 0);
    private static final Color REFUSED_COLOUR = new Color(190, 0, 0);

    private final WorkerScreenController controller;
    private final JLabel resultLabel = new JLabel("Waiting for a card...", JLabel.CENTER);
    private final JTextField amountField = new JTextField(FIELD_COLUMNS);
    private final JTextField litresField = new JTextField(FIELD_COLUMNS);
    private final JButton saveButton = new JButton("Save");

    /**
     * Builds the window.
     *
     * @param controller does the checks and saving
     */
    public WorkerScreen(WorkerScreenController controller) {
        super("BanZu - Worker screen");
        this.controller = controller;
        add(resultLabel, BorderLayout.NORTH);
        add(buildForm(), BorderLayout.CENTER);
        saveButton.addActionListener(e -> enterAmount());
        setAmountFormEnabled(false);
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    /**
     * Shows the result of a card tap. Zahraa's scanner code calls this.
     *
     * @param cardID the ID read from the chip
     */
    public void showCard(String cardID) {
        String message = controller.cardTapped(cardID);
        boolean ok = controller.isWaitingForAmount();
        showMessage(message, ok);
        setAmountFormEnabled(ok);
    }

    /** Reads what the worker typed and saves the fill-up. Runs when Save is pressed. */
    public void enterAmount() {
        try {
            int amount = Integer.parseInt(amountField.getText().trim());
            double litres = Double.parseDouble(litresField.getText().trim());
            controller.enterAmount(amount, litres);
            showMessage("Saved. Waiting for the next card...", true);
            clearForm();
        } catch (NumberFormatException e) {
            showMessage("Please type numbers only.", false);
        } catch (IllegalArgumentException | IllegalStateException e) {
            showMessage(e.getMessage(), false); // e.g. "Amount must be between 1 and 30000 IQD"
        }
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridLayout(FORM_ROWS, FORM_COLUMNS));
        form.add(new JLabel("Amount (IQD):"));
        form.add(amountField);
        form.add(new JLabel("Litres:"));
        form.add(litresField);
        form.add(new JLabel());
        form.add(saveButton);
        return form;
    }

    private void showMessage(String message, boolean ok) {
        resultLabel.setText(message);
        resultLabel.setForeground(ok ? OK_COLOUR : REFUSED_COLOUR);
    }

    private void clearForm() {
        amountField.setText("");
        litresField.setText("");
        setAmountFormEnabled(false);
    }

    private void setAmountFormEnabled(boolean enabled) {
        amountField.setEnabled(enabled);
        litresField.setEnabled(enabled);
        saveButton.setEnabled(enabled);
    }
}
