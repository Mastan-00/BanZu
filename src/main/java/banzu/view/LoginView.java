package banzu.view;

import banzu.controller.LoginController;
import com.formdev.flatlaf.FlatClientProperties;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/**
 * The login window, the first thing staff see when BanZu opens.
 * Brand panel on the left, the form on the right.
 * It only draws the boxes and buttons. LoginController decides whether a login is OK.
 */
public class LoginView extends JFrame {

    private static final int WINDOW_WIDTH = 780;
    private static final int WINDOW_HEIGHT = 480;
    private static final int GAP = 8;
    private static final int FORM_WIDTH = 300;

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
        JPanel window = new JPanel(new GridLayout(1, 2));
        window.add(new BrandPanel());
        window.add(buildForm());
        setContentPane(window);
        updatePinBox();
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setResizable(false);
        Theme.useLogoAsWindowIcon(this);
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
        JButton loginButton = Theme.primary(new JButton("Log in"));
        loginButton.setIcon(Theme.icon("login", 18, Color.WHITE));
        loginButton.setHorizontalTextPosition(SwingConstants.LEFT);
        loginButton.addActionListener(e -> login());
        getRootPane().setDefaultButton(loginButton); // Enter key logs in
        roleBox.addActionListener(e -> updatePinBox());
        roleBox.setRenderer(new RoleRenderer());
        idField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Your staff ID");
        idField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                Theme.icon("id", 18, Theme.NAVY));
        pinField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "4-digit PIN");
        pinField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                Theme.icon("lock", 18, Theme.NAVY));
        pinField.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true");

        JLabel title = new JLabel("Welcome back");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        title.setForeground(Theme.NAVY);

        // One column: title, hint, then label + box pairs, then the button and the message.
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 2, 0);
        form.add(title, c);
        c.insets = new Insets(0, 0, 18, 0);
        form.add(Theme.hint("Log in to start your shift."), c);
        addField(form, c, "Role", roleBox);
        addField(form, c, "Staff ID", idField);
        addField(form, c, "PIN (supervisors and admins)", pinField);
        c.insets = new Insets(10, 0, GAP, 0);
        c.ipady = 8;
        form.add(loginButton, c);
        c.ipady = 0;
        c.insets = new Insets(0, 0, 0, 0);
        form.add(messageLabel, c);
        form.setPreferredSize(new java.awt.Dimension(FORM_WIDTH, form.getPreferredSize().height));

        JPanel right = new JPanel(new GridBagLayout());
        right.setBackground(Color.WHITE);
        form.setOpaque(false);
        right.add(form);
        return right;
    }

    private static void addField(JPanel form, GridBagConstraints c, String label, Component box) {
        JLabel name = new JLabel(label);
        name.setFont(name.getFont().deriveFont(Font.BOLD, 12f));
        c.insets = new Insets(0, 0, 4, 0);
        form.add(name, c);
        c.insets = new Insets(0, 0, 12, 0);
        form.add(box, c);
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

    /** Shows "WORKER" as "Worker" with a small icon, but keeps the real value underneath. */
    private static final class RoleRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            String role = String.valueOf(value);
            setText(role.isEmpty() ? role : role.charAt(0) + role.substring(1).toLowerCase());
            setIcon(Theme.icon("WORKER".equals(role) ? "user" : "user-shield", 16, Theme.NAVY));
            setIconTextGap(8);
            return this;
        }
    }

    /** The navy half with the logo, name and a short line about the app. */
    private static final class BrandPanel extends JPanel {
        BrandPanel() {
            super(new GridBagLayout());
            setBorder(BorderFactory.createEmptyBorder(32, 40, 32, 40));
            JLabel logo = new JLabel(Theme.logo(72));
            JLabel name = new JLabel("BanZu");
            name.setFont(name.getFont().deriveFont(Font.BOLD, 40f));
            name.setForeground(Color.WHITE);
            JLabel line = new JLabel("<html>Digital fuel cards for the Kurdistan Region.<br>"
                    + "One fill-up per card, every week.</html>");
            line.setForeground(new Color(0xC9D6EA));
            line.setFont(line.getFont().deriveFont(15f));
            JLabel foot = new JLabel("Tap. Check. Fill up.");
            foot.setForeground(Theme.FUEL);
            foot.setFont(foot.getFont().deriveFont(Font.BOLD, 13f));

            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.anchor = GridBagConstraints.WEST;
            c.insets = new Insets(0, 0, 18, 0);
            add(logo, c);
            c.insets = new Insets(0, 0, 8, 0);
            add(name, c);
            c.insets = new Insets(0, 0, 24, 0);
            add(line, c);
            add(foot, c);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setPaint(new GradientPaint(0, 0, new Color(0x123A6B), 0, getHeight(), Theme.NAVY));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
        }
    }
}
