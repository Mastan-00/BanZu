package banzu.view;

import banzu.controller.OverrideController;
import banzu.controller.RFIDScanner;
import banzu.controller.RFIDScanner.ScanResult;
import banzu.controller.RFIDScanner.Status;
import banzu.model.Unit;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import com.formdev.flatlaf.FlatClientProperties;
import java.util.function.Consumer;

/** The station worker's main screen. It only talks to RFIDScanner. */
public class WorkerScreen extends JFrame {

    private static final int WINDOW_WIDTH = 940;
    private static final int WINDOW_HEIGHT = 580;
    private static final int GAP = 16;
    private static final int SIDE_WIDTH = 320;
    private static final int STATUS_ICON_SIZE = 84;
    private static final int[] QUICK_AMOUNTS = {10_000, 20_000, 30_000};
    private static final int FIELD_COLUMNS = 10;
    private static final int MESSAGE_FONT_SIZE = 26;

    /** Shown when no scanner is plugged in, or it was unplugged (US1 criterion 3). */
    public static final String MSG_NO_SCANNER =
            "Scanner not connected.\nType the card ID and press Check card.";

    /** Shown when the scanner saw a card but couldn't read it (US1 criterion 2). */
    public static final String MSG_TAP_AGAIN = "Card not read.\nPlease tap the card again.";

    private final Consumer<ScanResult> resultObserver;
    private final transient RFIDScanner scanner;
    private transient OverrideController override;
    private final JLabel messageLabel = new JLabel("", JLabel.CENTER);
    private final JPanel messageBox = new JPanel(new GridBagLayout());
    private final JLabel statusIcon = new JLabel();
    private final JLabel scannerPill = new JLabel();
    private final List<JButton> quickButtons = new ArrayList<>();
    private final JTextField amountField = new JTextField(FIELD_COLUMNS);
    private final JButton confirmButton = Theme.primary(new JButton("Confirm"));
    private final JTextField cardField = new JTextField(FIELD_COLUMNS);
    private final JButton overrideButton =
            Theme.coloured(new JButton("Supervisor override"), Theme.WARNING_COLOUR);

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
        // The result sits in a big coloured box: green allowed, amber used, red refused.
        messageBox.putClientProperty(FlatClientProperties.STYLE, "arc: 20");
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.insets = new Insets(0, 0, GAP, 0);
        messageBox.add(statusIcon, c);
        c.insets = new Insets(0, GAP, 0, GAP);
        messageBox.add(messageLabel, c);

        JPanel side = buildSidePanel();
        side.setPreferredSize(new Dimension(SIDE_WIDTH, 0));
        JPanel body = new JPanel(new BorderLayout(GAP, GAP));
        body.setBorder(new EmptyBorder(GAP, GAP, GAP, GAP));
        body.add(messageBox, BorderLayout.CENTER);
        body.add(side, BorderLayout.EAST);

        JPanel header = Theme.header("Worker screen", null);
        scannerPill.putClientProperty(FlatClientProperties.STYLE, "arc: 999");
        scannerPill.setOpaque(true);
        scannerPill.setBorder(new EmptyBorder(5, 10, 5, 12));
        showScannerState(true);
        JPanel pillHolder = new JPanel(new GridBagLayout()); // keeps the pill its own height
        pillHolder.setOpaque(false);
        pillHolder.add(scannerPill);
        header.add(pillHolder, BorderLayout.EAST);

        JPanel page = new JPanel(new BorderLayout());
        page.add(header, BorderLayout.NORTH);
        page.add(body, BorderLayout.CENTER);
        setContentPane(page);
        Theme.useLogoAsWindowIcon(this);
        reset();
        tone(Theme.Tone.WAITING);
        print("Waiting for a card...");
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setLocationRelativeTo(null);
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
        tone(Theme.Tone.OK);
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
            tone(Theme.Tone.OK);
            print("Override approved for " + cardId + "\nEnter the amount.");
        }
    }

    private void showResult(ScanResult result) {
        reset();
        if (override != null) {
            override.cancel(); // a new card check drops the old approval
        }
        boolean allowed = result.status() == Status.ALLOWED;
        if (allowed) {
            tone(Theme.Tone.OK);
        } else if (result.status() == Status.ALREADY_USED) {
            tone(Theme.Tone.WARNING);
        } else {
            tone(Theme.Tone.REFUSED);
        }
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

    /** Asks for another tap after a bad read. Nothing was checked or saved. */
    public void showTapAgain() {
        SwingUtilities.invokeLater(() -> showError(MSG_TAP_AGAIN));
    }

    /**
     * Tells the worker the scanner is missing, so they type card IDs instead.
     * Safe to call from any thread: the scanner's thread calls it when the cable comes out.
     */
    public void showScannerMissing() {
        SwingUtilities.invokeLater(() -> {
            showScannerState(false);
            showError(MSG_NO_SCANNER);
        });
    }

    private void showError(String msg) {
        tone(Theme.Tone.REFUSED);
        print(msg);
    }

    /** Sets the icon, text colour and box colour of the big message in one go. */
    private void tone(Theme.Tone tone) {
        statusIcon.setIcon(Theme.icon(tone.iconName(), STATUS_ICON_SIZE, tone.strong()));
        messageLabel.setForeground(tone.strong());
        messageBox.setBackground(tone.soft());
    }

    /** The small pill in the header: green when the scanner is there, red when it isn't. */
    private void showScannerState(boolean connected) {
        Color colour = connected ? Theme.OK_COLOUR : Theme.REFUSED_COLOUR;
        scannerPill.setText(connected ? "Scanner ready" : "Scanner not connected");
        scannerPill.setIcon(Theme.icon(connected ? "plug-connected" : "plug-connected-x", 16, colour));
        scannerPill.setForeground(colour);
        scannerPill.setBackground(connected ? Theme.OK_SOFT : Theme.REFUSED_SOFT);
    }

    private void reset() {
        amountField.setText("");
        setFormEnabled(false);
        overrideButton.setVisible(false);
    }

    private void setFormEnabled(boolean enabled) {
        amountField.setEnabled(enabled);
        confirmButton.setEnabled(enabled);
        quickButtons.forEach(b -> b.setEnabled(enabled));
    }

    /** The right-hand column: the card box on top, the amount and buttons under it. */
    private JPanel buildSidePanel() {
        JButton checkButton = new JButton("Check card");
        checkButton.addActionListener(e -> checkTypedCard());
        cardField.addActionListener(e -> checkTypedCard()); // Enter key
        cardField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "e.g. C0000010");
        cardField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                Theme.icon("credit-card", 18, Theme.NAVY));
        JPanel cardRow = new JPanel(new BorderLayout(8, 0));
        cardRow.add(cardField, BorderLayout.CENTER);
        cardRow.add(checkButton, BorderLayout.EAST);

        confirmButton.addActionListener(e -> confirm());
        confirmButton.setIcon(Theme.icon("check", 18, Color.WHITE));
        overrideButton.addActionListener(e -> openOverrideDialog());
        overrideButton.setIcon(Theme.icon("shield-check", 18, Color.WHITE));
        amountField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                Theme.icon("cash", 18, Theme.NAVY));
        amountField.putClientProperty(FlatClientProperties.TEXT_FIELD_TRAILING_COMPONENT, Theme.hint("IQD  "));
        amountField.setFont(amountField.getFont().deriveFont(Font.BOLD, 18f));
        JPanel quick = new JPanel(new GridLayout(1, QUICK_AMOUNTS.length, 6, 0));
        for (int amount : QUICK_AMOUNTS) {
            JButton chip = new JButton(String.format("%,d", amount));
            chip.putClientProperty(FlatClientProperties.STYLE, "arc: 999; margin: 4,6,4,6");
            chip.addActionListener(e -> amountField.setText(String.valueOf(amount)));
            quickButtons.add(chip);
            quick.add(chip);
        }

        JPanel cardBox = new JPanel(new GridBagLayout());
        GridBagConstraints c = column();
        cardBox.add(sectionTitle("Card"), c);
        cardBox.add(cardRow, c);
        c.insets = new Insets(6, 0, 0, 0);
        cardBox.add(Theme.hint("Type it only if the scanner is unplugged."), c);

        JPanel fillBox = new JPanel(new GridBagLayout());
        c = column();
        fillBox.add(sectionTitle("Fill-up amount"), c);
        fillBox.add(amountField, c);
        c.insets = new Insets(8, 0, 12, 0);
        fillBox.add(quick, c);
        c.insets = new Insets(0, 0, 8, 0);
        c.ipady = 10;
        fillBox.add(confirmButton, c);
        fillBox.add(overrideButton, c);
        c.weighty = 1; // pushes everything above it to the top of the box
        JPanel filler = new JPanel();
        filler.setOpaque(false);
        fillBox.add(filler, c);

        JPanel side = new JPanel(new BorderLayout(0, GAP));
        side.setOpaque(false);
        side.add(Theme.card(cardBox), BorderLayout.NORTH);
        side.add(Theme.card(fillBox), BorderLayout.CENTER);
        return side;
    }

    /** Settings for a one-column GridBag: full width, a small gap under each row. */
    private static GridBagConstraints column() {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.anchor = GridBagConstraints.NORTH;
        c.insets = new Insets(0, 0, 8, 0);
        return c;
    }

    private static JLabel sectionTitle(String text) {
        JLabel label = new JLabel(text.toUpperCase());
        label.setFont(label.getFont().deriveFont(Font.BOLD, 11f));
        label.setForeground(Theme.NAVY);
        return label;
    }
}
