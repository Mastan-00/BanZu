package banzu.view;

import banzu.controller.RFIDScanner.ScanResult;
import javax.swing.JFrame;
import javax.swing.JLabel;
import java.awt.Font;
import java.awt.Color;


/**
 * A small display to show card scan results to the citizen.
 */

public class CitizenDisplay extends JFrame {

    private static final int WINDOW_WIDTH = 420;
    private static final int WINDOW_HEIGHT = 240;
    private static final int MESSAGE_FONT_SIZE = 24;
    private static final Color OK_COLOUR = new Color(0, 130, 0);
    private static final Color REFUSED_COLOUR = new Color(190, 0, 0);

    private static String messageFor(ScanResult result) {
        return switch (result.status()) {
            case ALLOWED -> "Allowed today";
            case INACTIVE, UNKNOWN -> "Card refused";
            case ALREADY_USED -> result.message();
        };
    }

    private final JLabel messageLabel = new JLabel("", JLabel.CENTER);


    /**
     * Builds the window to display to the citizen
     */
    public CitizenDisplay() {

        super("BanZu - Citizen Display");
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new java.awt.BorderLayout());
        add(messageLabel, java.awt.BorderLayout.CENTER);
        messageLabel.setFont(messageLabel.getFont().deriveFont(Font.BOLD, MESSAGE_FONT_SIZE));

    }

    /**
     * Displays the message for a card scan.
     * 
     * @param result the scan result to display
     */

    public void print(ScanResult result) {
        switch (result.status()) {
            case ALLOWED -> messageLabel.setForeground(OK_COLOUR);
            case INACTIVE, UNKNOWN -> messageLabel.setForeground(REFUSED_COLOUR);
            case ALREADY_USED -> messageLabel.setForeground(Color.BLACK);
        }

        String msg = messageFor(result);
        messageLabel.setText("<html><center>" + msg.replace("\n", "<br>") + "</center></html>");
    }


    
}
