package banzu.view;

import banzu.controller.SupervisorHomeController;
import banzu.controller.SupervisorHomeController.Choice;
import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.SwingConstants;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * The supervisor's home screen, opened after a supervisor logs in.
 * It only draws the buttons. SupervisorHomeController decides what each one opens.
 */
public class SupervisorHomeScreen extends JFrame {

    private static final int WINDOW_WIDTH = 360;
    private static final int ROW_HEIGHT = 45;
    private static final int GAP = 10;
    private static final int MARGIN = 16;

    private final SupervisorHomeController controller;

    /**
     * Sets up the window with one button per choice and a Log out button.
     *
     * @param controller decides what each button opens
     * @param supervisorName shown at the top so the supervisor knows who is logged in
     */
    public SupervisorHomeScreen(SupervisorHomeController controller, String supervisorName) {
        super("BanZu - Supervisor");
        this.controller = controller;
        setContentPane(buildButtons(supervisorName));
        // Name row + one per button + Log out, so the window grows when a button is added.
        setSize(WINDOW_WIDTH, (Choice.values().length + 2) * ROW_HEIGHT);
        Theme.addHeader(this, "Supervisor", supervisorName);
        setLocationRelativeTo(null);
        // Closing this window logs the supervisor out (Main listens for it).
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    private JPanel buildButtons(String supervisorName) {
        Choice[] choices = Choice.values();
        // One row for the name, one per choice, one for Log out.
        JPanel panel = new JPanel(new GridLayout(choices.length + 2, 1, GAP, GAP));
        panel.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        panel.add(Theme.hint("Logged in as " + supervisorName + ". What do you want to do?"));
        for (Choice choice : choices) {
            JButton button = new JButton(choice.getLabel());
            button.setHorizontalAlignment(SwingConstants.LEFT);
            button.addActionListener(e -> open(choice));
            panel.add(button);
        }
        JButton logoutButton = new JButton("Log out");
        logoutButton.setForeground(Theme.REFUSED_COLOUR);
        logoutButton.addActionListener(e -> dispose());
        panel.add(logoutButton);
        return panel;
    }

    /** Opens the chosen screen, or tells the supervisor it isn't ready yet. */
    private void open(Choice choice) {
        controller.press(choice).ifPresent(message ->
                JOptionPane.showMessageDialog(this, message, choice.getLabel(),
                        JOptionPane.INFORMATION_MESSAGE));
    }
}
