package banzu.view;

import banzu.controller.BlockCardController;
import banzu.controller.BlockCardController.Result;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.function.BiFunction;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/**
 * The window where a supervisor blocks or unblocks a card. They type the card ID
 * and a reason, then press Block or Unblock. BlockCardController does the checking.
 */
public class BlockCardDialog extends JDialog {

    private static final int MARGIN = 16;
    private static final int GAP = 6;
    private static final int FIELD_COLUMNS = 24;
    private static final Color OK_COLOUR = new Color(0, 120, 0);

    private final BlockCardController controller;
    private final JTextField cardField = new JTextField(FIELD_COLUMNS);
    private final JTextField reasonField = new JTextField(FIELD_COLUMNS);
    private final JLabel messageLabel = new JLabel(" ");

    /**
     * Sets up the window. Call setVisible(true) to show it.
     *
     * @param controller checks and saves the block or unblock
     */
    public BlockCardDialog(BlockCardController controller) {
        setTitle("BanZu - Block / unblock card");
        this.controller = controller;
        setContentPane(buildContent());
        pack();
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    private JPanel buildContent() {
        JPanel fields = new JPanel(new GridLayout(0, 1, GAP, GAP));
        fields.add(new JLabel("Card ID"));
        fields.add(cardField);
        fields.add(new JLabel("Reason (required)"));
        fields.add(reasonField);

        JButton blockButton = new JButton("Block");
        blockButton.addActionListener(e -> show(controller::block));
        JButton unblockButton = new JButton("Unblock");
        unblockButton.addActionListener(e -> show(controller::unblock));
        JButton closeButton = new JButton("Close");
        closeButton.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(blockButton);
        buttons.add(unblockButton);
        buttons.add(closeButton);

        JPanel content = new JPanel(new BorderLayout(GAP, GAP));
        content.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        content.add(fields, BorderLayout.NORTH);
        content.add(messageLabel, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        return content;
    }

    /** Runs Block or Unblock, shows the message, and clears the boxes if it worked. */
    private void show(BiFunction<String, String, Result> action) {
        Result result = action.apply(cardField.getText(), reasonField.getText());
        messageLabel.setText(result.message());
        messageLabel.setForeground(result.done() ? OK_COLOUR : Color.RED);
        if (result.done()) {
            cardField.setText("");
            reasonField.setText("");
        }
    }
}
