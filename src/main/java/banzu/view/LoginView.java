package banzu.view;

import banzu.controller.LoginController;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/**
 * The login window, the first thing staff see when BanZu opens.
 * It only draws the boxes and buttons. LoginController decides whether a login is OK.
 */
public class LoginView extends JFrame {

    private static final int WINDOW_WIDTH = 420;
    private static final int WINDOW_HEIGHT = 280;
    private static final int ROWS = 4;
    private static final int COLUMNS = 2;
    private static final int GAP = 8;
    private static final int MARGIN = 16;

    private final LoginController controller;
    private final Runnable onLoggedIn;
    private final JComboBox<String> roleBox = new JComboBox<>(LoginController.ROLES);
    private final JTextField idField = new JTextField();
    private final JPasswordField pinField = new JPasswordField();
    private final JLabel messageLabel = new JLabel(" ");

    /**
     * Sets up the login window.
     *
     * @param controller checks what the person typed
     * @param onLoggedIn runs after anyone logs in; Main uses it to open the right screen for their role
     */
    public LoginView(LoginController controller, Runnable onLoggedIn) {
        super("BanZu - Login");
        this.controller = controller;
        this.onLoggedIn = onLoggedIn;
        setContentPane(buildForm());
        updatePinBox();
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        Theme.addHeader(this, "Staff login", "Fuel card system");
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    /** Clears the old ID and PIN and brings the window back after someone logs out. */
    public void showAgain() {
        idField.setText("");
        pinField.setText("");
        messageLabel.setForeground(Theme.OK_COLOUR);
        messageLabel.setText("Logged out.");
        setVisible(true);
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridLayout(ROWS, COLUMNS, GAP, GAP));
        JButton loginButton = Theme.primary(new JButton("Log in"));
        loginButton.addActionListener(e -> login());
        getRootPane().setDefaultButton(loginButton); // Enter key logs in
        roleBox.addActionListener(e -> updatePinBox());
        form.add(new JLabel("Role:"));
        form.add(roleBox);
        form.add(new JLabel("ID:"));
        form.add(idField);
        form.add(new JLabel("PIN:"));
        form.add(pinField);
        form.add(new JLabel());
        form.add(loginButton);
        // The message gets its own line under the form. In the grid it only had half the width,
        // so longer messages like "Can't reach the database. Please tell an admin." were cut off.
        JPanel window = new JPanel(new BorderLayout(GAP, GAP));
        window.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        window.add(Theme.card(form), BorderLayout.CENTER);
        messageLabel.setForeground(Theme.REFUSED_COLOUR);
        window.add(messageLabel, BorderLayout.SOUTH);
        return window;
    }

    /** Workers don't have a PIN, so we only switch the PIN box on for supervisors and admins. */
    private void updatePinBox() {
        pinField.setEnabled(controller.needsPin(selectedRole()));
    }

    /** Runs when Log in is pressed. We always clear the PIN box afterwards so a PIN is never left on the screen. */
    private void login() {
        String problem = controller.login(selectedRole(), idField.getText(),
                new String(pinField.getPassword()));
        pinField.setText("");
        if (!problem.isEmpty()) {
            messageLabel.setForeground(Theme.REFUSED_COLOUR);
            messageLabel.setText(problem);
        } else {
            messageLabel.setText(" ");
            setVisible(false);
            onLoggedIn.run();
        }
    }

    private String selectedRole() {
        return (String) roleBox.getSelectedItem();
    }
}
