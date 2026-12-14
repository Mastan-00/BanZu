package banzu.view;

import banzu.controller.ReviewFlaggedController;
import banzu.data.DatabaseException;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;

/**
 * Lists the flagged cards so a supervisor can check them one by one.
 * It only draws the window. ReviewFlaggedController does the real work.
 */
public class ReviewFlaggedScreen extends JFrame {

    private static final int WINDOW_WIDTH = 340;
    private static final int WINDOW_HEIGHT = 320;
    private static final int MARGIN = 12;

    private final ReviewFlaggedController controller;
    private final DefaultListModel<String> flagged = new DefaultListModel<>();
    private final JList<String> list = new JList<>(flagged);
    private final JLabel message = new JLabel(" ");

    /**
     * Sets up the window and loads the flagged cards.
     *
     * @param controller loads the list and marks cards as reviewed
     */
    public ReviewFlaggedScreen(ReviewFlaggedController controller) {
        super("BanZu - Flagged cards");
        this.controller = controller;
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JButton reviewed = Theme.primary(new JButton("Reviewed"));
        reviewed.addActionListener(e -> markReviewed());
        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(reviewed);
        buttons.add(close);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(message, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.SOUTH);

        JPanel panel = new JPanel(new BorderLayout(0, MARGIN));
        panel.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        panel.add(new JLabel("Blocked cards someone tried to use:"), BorderLayout.NORTH);
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);
        setContentPane(panel);

        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        Theme.addHeader(this, "Flagged cards", null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        refresh();
    }

    /** Reloads the list from the database. */
    private void refresh() {
        flagged.clear();
        try {
            controller.flaggedCards().forEach(flagged::addElement);
            if (flagged.isEmpty()) {
                message.setText("No flagged cards right now.");
            }
        } catch (DatabaseException e) {
            message.setText("Could not load the cards. Try again.");
        }
    }

    /** Marks the picked card as reviewed, then shows the new list. */
    private void markReviewed() {
        String cardID = list.getSelectedValue();
        try {
            controller.markReviewed(cardID);
            refresh();
            if (!flagged.isEmpty()) {
                message.setText(cardID + " reviewed. It's blocked again.");
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            message.setText(e.getMessage());
            refresh();
        } catch (DatabaseException e) {
            message.setText("Could not save. Try again.");
        }
    }
}
