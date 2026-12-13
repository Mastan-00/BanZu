package banzu.view;

import banzu.controller.RFIDScanner.ScanResult;
import javax.swing.JFrame;
import javax.swing.JLabel;
import java.awt.Font;


//Shows in large text messages corresponding to the result of a card scan, 
//for the citizen to see if they choose to view it.

public class CitizenDisplay extends JFrame {

    private static final int WINDOW_WIDTH = 420;
    private static final int WINDOW_HEIGHT = 240;
    private static final int MESSAGE_FONT_SIZE = 24;

    private final JLabel messageLabel = new JLabel("", JLabel.CENTER);

    public CitizenDisplay(ScanResult result) {
        super("BanZu - Citizen Display");
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new java.awt.BorderLayout());
        add(messageLabel, java.awt.BorderLayout.CENTER);
        messageLabel.setFont(messageLabel.getFont().deriveFont(Font.BOLD, MESSAGE_FONT_SIZE));

    }
    
}
