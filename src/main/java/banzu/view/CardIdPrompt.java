package banzu.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.Optional;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * A small pop-up that asks for a card ID. The supervisor can tap the card on the
 * scanner or type the ID and press OK. A tap fills the box and closes the pop-up
 * straight away, so there is nothing else to click.
 */
public class CardIdPrompt extends JDialog {

    static final String MSG_NO_SCANNER = "Scanner not connected. Type the card ID instead.";

    private static final int MARGIN = 16;
    private static final int GAP = 6;
    private static final int FIELD_COLUMNS = 20;

    private final JTextField cardField = new JTextField(FIELD_COLUMNS);
    private final JLabel messageLabel = new JLabel(" ");
    private String answer; // null means Cancel

    /**
     * Sets up the pop-up. Call ask() to show it.
     *
     * @param owner the window it sits on top of
     * @param title the window title
     */
    public CardIdPrompt(Window owner, String title) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        setContentPane(buildContent());
        pack();
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    /**
     * Shows the pop-up and waits until it is closed.
     *
     * @return what was tapped or typed, or empty if Cancel was pressed
     */
    public Optional<String> ask() {
        setVisible(true); // blocks here because the pop-up is modal
        return Optional.ofNullable(answer);
    }

    /**
     * Puts a tapped card's ID in the box and closes the pop-up. The scanner calls this
     * from its own thread, so the work is passed to the Swing thread.
     *
     * @param cardID the card ID from the scanner
     */
    public void cardTapped(String cardID) {
        SwingUtilities.invokeLater(() -> {
            cardField.setText(cardID);
            finish(cardID);
        });
    }

    /** Tells the supervisor there is no scanner, so they type the card ID. */
    public void showScannerMissing() {
        messageLabel.setText(MSG_NO_SCANNER);
        messageLabel.setForeground(Color.RED);
    }

    private JPanel buildContent() {
        JPanel fields = new JPanel(new GridLayout(0, 1, GAP, GAP));
        fields.add(new JLabel("Card ID (tap the card or type it)"));
        fields.add(cardField);
        cardField.addActionListener(e -> finish(cardField.getText())); // Enter key

        JButton okButton = new JButton("OK");
        okButton.addActionListener(e -> finish(cardField.getText()));
        JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(okButton);
        buttons.add(cancelButton);

        JPanel content = new JPanel(new BorderLayout(GAP, GAP));
        content.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        content.add(fields, BorderLayout.NORTH);
        content.add(messageLabel, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        return content;
    }

    private void finish(String typed) {
        answer = typed;
        dispose();
    }
}
