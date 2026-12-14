package banzu.view;

import banzu.controller.RFIDScanner.ScanResult;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Color;


/**
 * A small display to show card scan results to the citizen.
 */

public class CitizenDisplay extends JFrame {

    private static final int WINDOW_WIDTH = 420;
    private static final int WINDOW_HEIGHT = 260;
    private static final int MESSAGE_FONT_SIZE = 28;
    private static final int MARGIN = 16;

    static String messageFor(ScanResult result) {
        return switch (result.status()) {
            case ALLOWED -> "Allowed today";
            case INACTIVE, UNKNOWN -> "Card refused";
            case ALREADY_USED -> result.message();
        };
    }

    private final JLabel messageLabel = new JLabel("", JLabel.CENTER);
    private final JPanel colourBox = new JPanel(new BorderLayout());


    /**
     * Builds the window to display to the citizen
     */
    public CitizenDisplay() {

        super("BanZu - Citizen Display");
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        messageLabel.setFont(messageLabel.getFont().deriveFont(Font.BOLD, MESSAGE_FONT_SIZE));
        // The whole box changes colour, so the citizen can tell the result from a distance.
        colourBox.putClientProperty("FlatLaf.style", "arc: 20");
        colourBox.add(messageLabel, BorderLayout.CENTER);
        JPanel page = new JPanel(new BorderLayout());
        page.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        page.add(colourBox, BorderLayout.CENTER);
        setContentPane(page);
        show("Please tap your card", Theme.INFO_SOFT, Theme.NAVY);
        Theme.addHeader(this, "Welcome", null);

    }

    /**
     * Displays the message for a card scan.
     * 
     * @param result the scan result to display
     */

    public void print(ScanResult result) {
        String msg = messageFor(result);
        switch (result.status()) {
            case ALLOWED -> show(msg, Theme.OK_COLOUR, Color.WHITE);
            case INACTIVE, UNKNOWN -> show(msg, Theme.REFUSED_COLOUR, Color.WHITE);
            case ALREADY_USED -> show(msg, Theme.WARNING_SOFT, Theme.WARNING_COLOUR);
        }
    }

    /** Fills the big box with a colour and puts the message in it. */
    private void show(String msg, Color background, Color text) {
        colourBox.setBackground(background);
        messageLabel.setForeground(text);
        messageLabel.setText("<html><center>" + msg.replace("\n", "<br>") + "</center></html>");
    }


    
}
