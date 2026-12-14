package banzu.view;

import banzu.controller.OverrideController;
import java.awt.Frame;
import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/** The pop-up where a supervisor types their ID, PIN and a reason (US4). */
public class OverrideDialog extends JDialog {

    private static final int ROWS = 4;
    private static final int COLUMNS = 2;
    private static final int GAP = 8;
    private static final int MARGIN = 16;
    private static final int FIELD_COLUMNS = 16;

    private final transient OverrideController controller;
    private final String cardId;
    private final JTextField idField = new JTextField(FIELD_COLUMNS);
    private final JPasswordField pinField = new JPasswordField(FIELD_COLUMNS);
    private final JTextField reasonField = new JTextField(FIELD_COLUMNS);

    /**
     * Builds the dialog. It blocks the worker screen until it is closed.
     *
     * @param owner      the worker screen
     * @param controller checks what was typed
     * @param cardId     the card that was refused
     */
    public OverrideDialog(Frame owner, OverrideController controller, String cardId) {
        super(owner, "Supervisor override - " + cardId, true);
        this.controller = controller;
        this.cardId = cardId;
        setContentPane(buildForm());
        Theme.addHeader(this, "Supervisor override", "Card " + cardId);
        pack();
        setLocationRelativeTo(owner);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    private JPanel buildForm() {
        JButton approveButton = Theme.primary(new JButton("Approve"));
        approveButton.addActionListener(e -> approve());
        JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(approveButton); // Enter key approves
        idField.putClientProperty("JTextField.leadingIcon", Theme.icon("id", 18, Theme.NAVY));
        pinField.putClientProperty("JTextField.leadingIcon", Theme.icon("lock", 18, Theme.NAVY));
        reasonField.putClientProperty("JTextField.placeholderText", "Why is this OK?");
        JPanel form = new JPanel(new GridLayout(ROWS, COLUMNS, GAP, GAP));
        form.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        form.add(new JLabel("Supervisor ID:"));
        form.add(idField);
        form.add(new JLabel("PIN:"));
        form.add(pinField);
        form.add(new JLabel("Reason:"));
        form.add(reasonField);
        form.add(cancelButton);
        form.add(approveButton);
        return form;
    }

    private void approve() {
        String problem = controller.approve(cardId, idField.getText(),
                new String(pinField.getPassword()), reasonField.getText());
        pinField.setText(""); // never leave a PIN on the screen
        if (problem.isEmpty()) {
            dispose();
        } else {
            JOptionPane.showMessageDialog(this, problem, getTitle(), JOptionPane.WARNING_MESSAGE);
        }
    }
}
