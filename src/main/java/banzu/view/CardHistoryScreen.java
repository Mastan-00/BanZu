package banzu.view;

import banzu.controller.CardHistoryController;
import banzu.controller.CardHistoryController.Result;
import banzu.controller.CardHistoryController.Row;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 * The supervisor's card history screen (US5): type a card ID, press Search, and see the
 * card's status at the top and all its fill-ups in a table, newest first. Tapping a card
 * on the scanner searches it too.
 * It only draws the window. CardHistoryController does the real work.
 */
public class CardHistoryScreen extends JFrame {

    private static final int WINDOW_WIDTH = 760;
    private static final int WINDOW_HEIGHT = 420;
    private static final int FIELD_COLUMNS = 12;
    private static final int MARGIN = 8;

    private final transient CardHistoryController controller;
    private final JTextField cardField = new JTextField(FIELD_COLUMNS);
    private final JLabel statusLabel = new JLabel(" ");
    private final JLabel messageLabel = new JLabel(" ");
    private final DefaultTableModel table = readOnlyTable(
            "Date", "Time", "Station", "Worker", "Amount (IQD)", "Litres", "Override");

    /**
     * Builds the window. Call setVisible(true) to show it.
     *
     * @param controller searches the card and gives back what to show
     */
    public CardHistoryScreen(CardHistoryController controller) {
        super("BanZu - Card history");
        this.controller = controller;
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD));
        messageLabel.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));

        JPanel top = new JPanel(new BorderLayout());
        top.add(buildSearchRow(), BorderLayout.NORTH);
        top.add(statusLabel, BorderLayout.SOUTH);
        top.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(new JTable(table)), BorderLayout.CENTER);
        add(messageLabel, BorderLayout.SOUTH);
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        Theme.addHeader(this, "Card history", null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    /**
     * Searches a tapped card straight away. The scanner calls this from its own thread,
     * so the work is passed to the Swing thread.
     *
     * @param cardID the card ID from the scanner
     */
    public void cardTapped(String cardID) {
        SwingUtilities.invokeLater(() -> {
            cardField.setText(controller.cardIDFromTap(cardID));
            search();
        });
    }

    /** Tells the supervisor there is no scanner, so they type the card ID. */
    public void showScannerMissing() {
        messageLabel.setForeground(Theme.REFUSED_COLOUR);
        messageLabel.setText(controller.scannerMissingMessage());
    }

    private JPanel buildSearchRow() {
        JButton searchButton = Theme.primary(new JButton("Search"));
        searchButton.addActionListener(e -> search());
        cardField.addActionListener(e -> search()); // Enter key
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row.add(new JLabel("Card ID (tap the card or type it)"));
        row.add(cardField);
        row.add(searchButton);
        return row;
    }

    /** Asks the controller and shows the answer. The old rows are cleared first. */
    private void search() {
        Result result = controller.search(cardField.getText());
        table.setRowCount(0);
        for (Row row : result.rows()) {
            table.addRow(new Object[] {row.date(), row.time(), row.station(), row.worker(),
                row.amountIqd(), row.litres(), row.override()});
        }
        statusLabel.setText(result.status().isEmpty() ? " " : result.status());
        messageLabel.setForeground(result.status().isEmpty() ? Theme.REFUSED_COLOUR : Theme.OK_COLOUR);
        messageLabel.setText(result.message());
    }

    /** A table the supervisor can read but not type into. */
    private static DefaultTableModel readOnlyTable(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }
}
