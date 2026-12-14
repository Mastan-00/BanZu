package banzu.view;

import banzu.controller.OverrideController;
import banzu.controller.RFIDScanner;
import banzu.controller.RFIDScanner.ScanResult;
import banzu.controller.RFIDScanner.Status;
import banzu.model.Unit;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.util.function.Consumer;

/** The station worker's main screen. It only talks to RFIDScanner. */
public class WorkerScreen extends JFrame {

    private static final int WINDOW_WIDTH = 640;
    private static final int WINDOW_HEIGHT = 360;
    private static final int FIELD_COLUMNS = 10;
    private static final int MESSAGE_FONT_SIZE = 26;
    private static final Color OK_COLOUR = new Color(0, 130, 0);
    private static final Color REFUSED_COLOUR = new Color(190, 0, 0);

    /** Shown when no scanner is plugged in, or it was unplugged (US1 criterion 3). */
    public static final String MSG_NO_SCANNER =
            "Scanner not connected.\nType the card ID and press Check card.";

    private final Consumer<ScanResult> resultObserver;
    private final transient RFIDScanner scanner;
    private transient OverrideController override;
    private final JLabel messageLabel = new JLabel("", JLabel.CENTER);
    private final JTextField amountField = new JTextField(FIELD_COLUMNS);
    private final JButton confirmButton = new JButton("Confirm");
    private final JTextField cardField = new JTextField(FIELD_COLUMNS);
    private final JButton overrideButton = new JButton("Supervisor override");

    /**
     * Builds the window and asks the scanner to send it every result.
     *
     * @param scanner checks cards and saves fill-ups
     */
    public WorkerScreen(RFIDScanner scanner) {
        this(scanner, result -> { });
    }

    /**
     * Builds the window and asks the scanner to send it every result while also notifying the observer.
     *
     * @param scanner checks cards and saves fill-ups
     * @param resultObserver called when a card is scanned
     */
    public WorkerScreen(RFIDScanner scanner, Consumer<ScanResult> resultObserver) {
        super("BanZu - Worker screen");
        this.scanner = scanner;
        this.resultObserver = resultObserver;
        scanner.setWorkerScreen(result -> SwingUtilities.invokeLater(() -> showResult(result)));
        messageLabel.setFont(messageLabel.getFont().deriveFont(Font.BOLD, MESSAGE_FONT_SIZE));
        add(buildCardRow(), BorderLayout.NORTH);
        add(messageLabel, BorderLayout.CENTER);
        add(buildBottom(), BorderLayout.SOUTH);
        reset();
        print("Waiting for a card...");
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    /**
     * Connects the "Supervisor override" button.
     *
     * @param override checks the supervisor and saves the override
     */
    public void setOverride(OverrideController override) {
        this.override = override;
    }

    /**
     * Saves what the worker typed.
     *
     * @param amount the money typed, in IQD (only IQD for now)
     * @return the money saved, in IQD
     */
    public double enterAmount(double amount) {
        int iqd = Unit.IQD.toIqd(amount);
        LocalDate next = save(iqd, Unit.IQD.toLitres(amount));
        reset(); // the card ID stays in the box so the worker can see who was saved
        messageLabel.setForeground(OK_COLOUR);
        print("Saved for " + scanner.currentCardID() + "\nNext allowed date: " + next);
        return iqd;
    }

    /**
     * Shows a message in the big label. New lines are kept.
     *
     * @param msg the text to show
     */
    public void print(String msg) {
        messageLabel.setText("<html><center>" + msg.replace("\n", "<br>") + "</center></html>");
    }

    /** An approved card is saved with its override, any other card the normal way. */
    private LocalDate save(int iqd, double litres) {
        if (override != null && override.isApprovedFor(scanner.currentCardID())) {
            override.save(iqd, litres);
            return scanner.nextAllowedDate();
        }
        return scanner.enterAmount(iqd, litres);
    }

    private void openOverrideDialog() {
        if (override == null) {
            return; // nothing to open if setOverride() was never called
        }
        String cardId = scanner.currentCardID();
        new OverrideDialog(this, override, cardId).setVisible(true); // waits until closed
        // Another card may have been tapped while the dialog was open.
        if (override.isApprovedFor(scanner.currentCardID())) {
            setFormEnabled(true);
            overrideButton.setVisible(false);
            amountField.setText(String.valueOf((int) scanner.suggestAmount()));
            messageLabel.setForeground(OK_COLOUR);
            print("Override approved for " + cardId + "\nEnter the amount.");
        }
    }

    private void showResult(ScanResult result) {
        reset();
        if (override != null) {
            override.cancel(); // a new card check drops the old approval
        }
        boolean allowed = result.status() == Status.ALLOWED;
        messageLabel.setForeground(allowed ? OK_COLOUR : REFUSED_COLOUR);
        print(result.message());
        cardField.setText(scanner.currentCardID()); // also shows tapped cards
        cardField.selectAll(); // typing a new ID replaces the old one
        setFormEnabled(allowed);
        if (allowed) {
            amountField.setText(String.valueOf((int) scanner.suggestAmount()));
        }
        overrideButton.setVisible(result.status() == Status.ALREADY_USED);
        resultObserver.accept(result);
    }

    private void confirm() {
        if (!cardField.getText().trim().equalsIgnoreCase(scanner.currentCardID())) {
            showError("Card ID changed. Click Check card again.");
            return;
        }
        try {
            enterAmount(Double.parseDouble(amountField.getText().trim()));
        } catch (NumberFormatException e) {
            showError("Please type a number.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            showError(e.getMessage()); // over the limit: nothing was saved
        }
    }

    private void checkTypedCard() {
        String cardID = cardField.getText();
        if (cardID.isBlank()) {
            showError("Please type a card ID.");
            return;
        }
        scanner.handleCard(cardID);
    }

    /**
     * Tells the worker the scanner is missing, so they type card IDs instead.
     * Safe to call from any thread: the scanner's thread calls it when the cable comes out.
     */
    public void showScannerMissing() {
        SwingUtilities.invokeLater(() -> showError(MSG_NO_SCANNER));
    }

    private void showError(String msg) {
        messageLabel.setForeground(REFUSED_COLOUR);
        print(msg);
    }

    private void reset() {
        amountField.setText("");
        setFormEnabled(false);
        overrideButton.setVisible(false);
    }

    private void setFormEnabled(boolean enabled) {
        amountField.setEnabled(enabled);
        confirmButton.setEnabled(enabled);
    }

    private JPanel buildCardRow() {
        JButton checkButton = new JButton("Check card");
        checkButton.addActionListener(e -> checkTypedCard());
        cardField.addActionListener(e -> checkTypedCard()); // Enter key
        JPanel row = new JPanel(new FlowLayout());
        row.add(new JLabel("Card ID (if scanner is unplugged):"));
        row.add(cardField);
        row.add(checkButton);
        return row;
    }

    private JPanel buildBottom() {
        confirmButton.addActionListener(e -> confirm());
        overrideButton.addActionListener(e -> openOverrideDialog());
        JPanel form = new JPanel(new FlowLayout());
        form.add(new JLabel("Amount:"));
        form.add(amountField);
        form.add(new JLabel("IQD"));
        form.add(confirmButton);
        JPanel override = new JPanel(new FlowLayout());
        override.add(overrideButton);
        JPanel bottom = new JPanel(new GridLayout(2, 1));
        bottom.add(form);
        bottom.add(override);
        return bottom;
    }
}
