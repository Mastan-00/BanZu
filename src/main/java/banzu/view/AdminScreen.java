package banzu.view;

import banzu.controller.AdminScreenController;
import banzu.controller.AdminScreenController.Outcome;
import banzu.controller.AdminScreenController.StaffRow;
import banzu.data.DatabaseException;
import banzu.model.StaffService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.util.OptionalInt;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 * The admin's staff screen (S4.4, US8, US12): a table of everyone, and a form to add a
 * worker or supervisor, reset a PIN or remove someone. It only draws the window.
 * AdminScreenController does the checking and StaffService does the saving.
 */
public class AdminScreen extends JFrame {

    private static final int WINDOW_WIDTH = 640;
    private static final int WINDOW_HEIGHT = 500;
    private static final int GAP = 12;
    private static final int NAME_COLUMNS = 14;
    private static final int PIN_COLUMNS = 5;
    private static final int ICON_SIZE = 16;
    private static final int ID_COLUMN = 0;
    private static final int NAME_COLUMN = 1;
    private static final String MSG_LOAD_FAILED = "Could not load the staff list. Try again.";
    private static final String MSG_PICK_SOMEONE = "Pick someone in the table first.";

    private final transient AdminScreenController controller;
    private final DefaultTableModel staffTable = new DefaultTableModel(
            new Object[] {"ID", "Name", "Role", "Status"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false; // staff are changed with the buttons, not by typing in the table
        }
    };
    private final JTable table = new JTable(staffTable);
    private final JTextField nameField = new JTextField(NAME_COLUMNS);
    private final JComboBox<String> roleBox =
            new JComboBox<>(StaffService.ROLES_ADMIN_CAN_ADD.toArray(new String[0]));
    private final JPasswordField pinField = new JPasswordField(PIN_COLUMNS);
    private final JLabel messageLabel = new JLabel(" ");

    /**
     * Builds the window and loads the staff table.
     *
     * @param controller lists and changes staff
     * @param adminName  shown in the header, so it's clear who is logged in
     */
    public AdminScreen(AdminScreenController controller, String adminName) {
        super("BanZu - Admin");
        this.controller = controller;
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel page = new JPanel(new BorderLayout(0, GAP));
        page.setBorder(new EmptyBorder(GAP, GAP, GAP, GAP));
        page.add(new JScrollPane(table), BorderLayout.CENTER);
        page.add(Theme.card(buildForm()), BorderLayout.SOUTH);
        setContentPane(page);

        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        Theme.addHeader(this, "Staff", adminName);
        Theme.useLogoAsWindowIcon(this);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        refresh();
    }

    /** The form under the table: the boxes, the buttons, and the message line. */
    private JPanel buildForm() {
        JButton add = Theme.primary(new JButton("Add", Theme.icon("user", ICON_SIZE, Color.WHITE)));
        add.addActionListener(e -> addStaff());
        JButton resetPin = new JButton("Reset PIN", Theme.icon("lock", ICON_SIZE, Theme.NAVY));
        resetPin.addActionListener(e -> resetPin());
        JButton remove = new JButton("Remove", Theme.icon("ban", ICON_SIZE, Theme.REFUSED_COLOUR));
        remove.setForeground(Theme.REFUSED_COLOUR);
        remove.addActionListener(e -> removeStaff());

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(row(new JLabel("Name"), nameField, new JLabel("Role"), roleBox, new JLabel("PIN"), pinField));
        form.add(row(Theme.hint("Supervisors need a 4-digit PIN. Workers log in with their ID only.")));
        form.add(row(add, resetPin, remove));
        form.add(row(Theme.hint("Reset PIN and Remove use the person picked in the table.")));
        form.add(row(messageLabel));
        return form;
    }

    /** Reloads the table from the database. */
    private void refresh() {
        staffTable.setRowCount(0);
        try {
            for (StaffRow row : controller.staffRows()) {
                staffTable.addRow(new Object[] {row.staffId(), row.name(), row.role(), row.status()});
            }
        } catch (DatabaseException e) {
            showOutcome(new Outcome(false, MSG_LOAD_FAILED));
        } catch (IllegalStateException e) {
            showOutcome(new Outcome(false, e.getMessage())); // the person logged in isn't an admin
        }
    }

    /** Adds the person in the form. Their new login ID is shown in the message. */
    private void addStaff() {
        Outcome outcome = controller.addStaff(nameField.getText(), (String) roleBox.getSelectedItem(), typedPin());
        afterChange(outcome);
        if (outcome.ok()) {
            nameField.setText("");
        }
    }

    /** Gives the person picked in the table the PIN typed in the PIN box. */
    private void resetPin() {
        OptionalInt row = pickedRow();
        if (row.isEmpty()) {
            showOutcome(new Outcome(false, MSG_PICK_SOMEONE));
            return;
        }
        afterChange(controller.resetPin(idAt(row.getAsInt()), typedPin()));
    }

    /** Removes the person picked in the table, after asking the admin to confirm. */
    private void removeStaff() {
        OptionalInt row = pickedRow();
        if (row.isEmpty()) {
            showOutcome(new Outcome(false, MSG_PICK_SOMEONE));
            return;
        }
        int staffId = idAt(row.getAsInt());
        String name = (String) staffTable.getValueAt(row.getAsInt(), NAME_COLUMN);
        if (confirmRemove(staffId, name)) {
            afterChange(controller.removeStaff(staffId));
        }
    }

    /** Asks first, because a removed person can't log in any more. */
    private boolean confirmRemove(int staffId, String name) {
        int answer = JOptionPane.showConfirmDialog(this,
                "Remove " + name + " (ID " + staffId + ")? They won't be able to log in any more.",
                "Remove staff", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        return answer == JOptionPane.YES_OPTION;
    }

    /** Shows what happened, empties the PIN box, and reloads the table if something changed. */
    private void afterChange(Outcome outcome) {
        showOutcome(outcome);
        pinField.setText(""); // never leave a PIN sitting in the box
        if (outcome.ok()) {
            refresh();
        }
    }

    /** The message line: green when it worked, red when it was refused. */
    private void showOutcome(Outcome outcome) {
        messageLabel.setText(outcome.message());
        messageLabel.setForeground(outcome.ok() ? Theme.OK_COLOUR : Theme.REFUSED_COLOUR);
    }

    /** The table row the admin picked, or empty if nothing is picked. */
    private OptionalInt pickedRow() {
        int viewRow = table.getSelectedRow();
        return viewRow < 0 ? OptionalInt.empty() : OptionalInt.of(table.convertRowIndexToModel(viewRow));
    }

    /** The staff ID in one row of the table. */
    private int idAt(int row) {
        return (Integer) staffTable.getValueAt(row, ID_COLUMN);
    }

    /** What's typed in the PIN box. */
    private String typedPin() {
        return new String(pinField.getPassword());
    }

    /** One left-aligned line of the form. */
    private static JPanel row(JComponent... parts) {
        JPanel line = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent part : parts) {
            line.add(part);
        }
        line.setAlignmentX(LEFT_ALIGNMENT);
        return line;
    }
}
