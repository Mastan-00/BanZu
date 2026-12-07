package banzu.view;

import javax.swing.JFrame;
import javax.swing.JLabel;

/** Login screen (placeholder, to be built out). */
public class LoginView extends JFrame {

    private static final int WINDOW_WIDTH = 400;
    private static final int WINDOW_HEIGHT = 300;

    /** Creates the login window. */
    public LoginView() {
        super("Login");
        add(new JLabel("Login screen", JLabel.CENTER));
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }
}
