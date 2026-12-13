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
    private static final int WINDOW_HEIGHT = 240;
    private static final int ROWS = 4;
    private static final int COLUMNS = 2;
    private static final int GAP = 8;
    private static final int MARGIN = 16;

    private final LoginController controller;
    private final Runnable onWorkerLoggedIn;
    private final JComboBox<String> roleBox = new JComboBox<>(LoginController.ROLES);
    private final JTextField idField = new JTextField();
    private final JPasswordField pinField = new JPasswordField();
    private final JLabel messageLabel = new JLabel(" ");

    /**
     * Sets up the login window.
     *
     * @param controller checks what the person typed
     * @param onWorkerLoggedIn runs after a worker logs in; Main uses it to open the scan screen
     */
    public LoginView(LoginController controller, Runnable onWorkerLoggedIn) {
        super("BanZu - Login");
        this.controller = controller;
        this.onWorkerLoggedIn = onWorkerLoggedIn;
        setContentPane(buildForm());
        updatePinBox();
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    /** Clears the old ID and PIN and brings the window back after someone logs out. */
    public void showAgain() {
        idField.setText("");
        pinField.setText("");
        messageLabel.setText("Logged out. Log in to scan again.");
        setVisible(true);
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridLayout(ROWS, COLUMNS, GAP, GAP));
        JButton loginButton = new JButton("Log in");
        loginButton.addActionListener(e -> login());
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
        // so longer messages like "Logged out. Log in to scan again." were cut off.
        JPanel window = new JPanel(new BorderLayout(GAP, GAP));
        window.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        window.add(form, BorderLayout.CENTER);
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
            messageLabel.setText(problem);
        } else if (controller.isWorkerLoggedIn()) {
            setVisible(false);
            onWorkerLoggedIn.run();
        } else {
            messageLabel.setText("Logged in");
        }
    }

    private String selectedRole() {
        return (String) roleBox.getSelectedItem();
    }
}
