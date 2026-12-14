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

    private static final int WINDOW_WIDTH = 520;
    private static final int WINDOW_HEIGHT = 420;
    private static final int MESSAGE_FONT_SIZE = 30;
    private static final int ICON_SIZE = 110;
    private static final int MARGIN = 16;

    static String messageFor(ScanResult result) {
        return switch (result.status()) {
            case ALLOWED -> "Allowed today";
            case INACTIVE, UNKNOWN -> "Card refused";
            case ALREADY_USED -> result.message();
        };
    }

    private final JLabel messageLabel = new JLabel("", JLabel.CENTER);
    private final JLabel iconLabel = new JLabel("", JLabel.CENTER);
    private final JPanel page = new JPanel(new BorderLayout());


    /**
     * Builds the window to display to the citizen
     */
    public CitizenDisplay() {

        super("BanZu - Citizen Display");
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        messageLabel.setFont(messageLabel.getFont().deriveFont(Font.BOLD, MESSAGE_FONT_SIZE));
        messageLabel.setForeground(Color.WHITE);
        // The whole window changes colour, so the citizen can tell the result from a distance.
        JPanel middle = new JPanel(new BorderLayout(0, MARGIN));
        middle.setOpaque(false);
        middle.setBorder(new EmptyBorder(0, 0, MARGIN * 2, 0));
        middle.add(iconLabel, BorderLayout.CENTER);
        middle.add(messageLabel, BorderLayout.SOUTH);
        JLabel footer = new JLabel("BanZu  ·  Digital fuel card", Theme.logo(20), JLabel.CENTER);
        footer.setForeground(new Color(255, 255, 255, 200));
        footer.setIconTextGap(8);
        page.setBorder(new EmptyBorder(MARGIN * 2, MARGIN, MARGIN, MARGIN));
        page.add(middle, BorderLayout.CENTER);
        page.add(footer, BorderLayout.SOUTH);
        setContentPane(page);
        Theme.useLogoAsWindowIcon(this);
        show("Please tap your card", Theme.Tone.WAITING);

    }

    /**
     * Displays the message for a card scan.
     *
     * @param result the scan result to display
     */

    public void print(ScanResult result) {
        String msg = messageFor(result);
        switch (result.status()) {
            case ALLOWED -> show(msg, Theme.Tone.OK);
            case INACTIVE, UNKNOWN -> show(msg, Theme.Tone.REFUSED);
            case ALREADY_USED -> show(msg, Theme.Tone.WARNING);
        }
    }

    /** Fills the window with the tone's colour and shows its icon and the message in white. */
    private void show(String msg, Theme.Tone tone) {
        page.setBackground(tone.strong());
        iconLabel.setIcon(Theme.icon(tone.iconName(), ICON_SIZE, Color.WHITE));
        messageLabel.setText("<html><center>" + msg.replace("\n", "<br>") + "</center></html>");
        page.repaint();
    }
}
