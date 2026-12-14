package banzu.view;

import banzu.controller.SupervisorHomeController;
import banzu.controller.SupervisorHomeController.Choice;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

/**
 * The supervisor's home screen, opened after a supervisor logs in. It looks like a small
 * dashboard: a navy side bar with who is logged in, and one tile per thing they can do.
 * It only draws the window. SupervisorHomeController decides what each tile opens.
 */
public class SupervisorHomeScreen extends JFrame {

    private static final int WINDOW_WIDTH = 900;
    private static final int WINDOW_HEIGHT = 560;
    private static final int SIDEBAR_WIDTH = 230;
    private static final int GAP = 14;
    private static final int MARGIN = 28;
    private static final int NOON = 12;
    private static final int EVENING = 17;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy");

    private final SupervisorHomeController controller;

    /**
     * Sets up the window with one tile per choice and a Log out button.
     *
     * @param controller decides what each tile opens
     * @param supervisorName shown in the side bar so the supervisor knows who is logged in
     */
    public SupervisorHomeScreen(SupervisorHomeController controller, String supervisorName) {
        super("BanZu - Supervisor");
        this.controller = controller;
        JPanel window = new JPanel(new BorderLayout());
        window.add(buildSidebar(supervisorName), BorderLayout.WEST);
        window.add(buildTiles(supervisorName), BorderLayout.CENTER);
        setContentPane(window);
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        Theme.useLogoAsWindowIcon(this);
        setLocationRelativeTo(null);
        // Closing this window logs the supervisor out (Main listens for it).
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    private JPanel buildSidebar(String supervisorName) {
        JLabel brand = new JLabel("BanZu", Theme.logo(34), SwingConstants.LEFT);
        brand.setIconTextGap(10);
        brand.setForeground(Color.WHITE);
        brand.setFont(brand.getFont().deriveFont(Font.BOLD, 20f));

        JLabel name = new JLabel(supervisorName);
        name.setForeground(Color.WHITE);
        name.setFont(name.getFont().deriveFont(Font.BOLD, 15f));
        JLabel role = new JLabel("Supervisor");
        role.setForeground(new Color(0xA9BCD6));
        JPanel who = new JPanel();
        who.setOpaque(false);
        who.setLayout(new BoxLayout(who, BoxLayout.Y_AXIS));
        who.add(name);
        who.add(role);
        JPanel person = new JPanel(new BorderLayout(10, 0));
        person.setOpaque(false);
        person.add(Theme.avatar(supervisorName, 40), BorderLayout.WEST);
        person.add(who, BorderLayout.CENTER);
        person.setMaximumSize(new Dimension(SIDEBAR_WIDTH, 48));
        person.setAlignmentX(LEFT_ALIGNMENT);

        JButton logoutButton = new JButton("Log out", Theme.icon("logout", 18, Color.WHITE));
        logoutButton.putClientProperty("FlatLaf.style",
                "background: #1C3A63; foreground: #FFFFFF; borderWidth: 0; hoverBackground: #CF222E;"
                        + " focusWidth: 0; margin: 8,12,8,12");
        logoutButton.setHorizontalAlignment(SwingConstants.LEFT);
        logoutButton.setMaximumSize(new Dimension(SIDEBAR_WIDTH, 40));
        logoutButton.setAlignmentX(LEFT_ALIGNMENT);
        logoutButton.addActionListener(e -> dispose());

        JPanel bar = new JPanel();
        bar.setLayout(new BoxLayout(bar, BoxLayout.Y_AXIS));
        bar.setBackground(Theme.NAVY);
        bar.setBorder(new EmptyBorder(24, 20, 20, 20));
        bar.setPreferredSize(new Dimension(SIDEBAR_WIDTH, 0));
        bar.add(leftAligned(brand));
        bar.add(Box.createVerticalStrut(36));
        bar.add(person);
        bar.add(Box.createVerticalGlue());
        bar.add(logoutButton);
        return bar;
    }

    private JPanel buildTiles(String supervisorName) {
        JLabel hello = new JLabel(greeting() + ", " + supervisorName);
        hello.setFont(hello.getFont().deriveFont(Font.BOLD, 24f));
        hello.setForeground(Theme.NAVY);
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(hello);
        top.add(Box.createVerticalStrut(4));
        top.add(Theme.hint(LocalDate.now().format(DATE) + "  ·  What do you want to do?"));

        Choice[] choices = Choice.values();
        int rows = (choices.length + 1) / 2;
        JPanel grid = new JPanel(new GridLayout(rows, 2, GAP, GAP));
        grid.setOpaque(false);
        for (Choice choice : choices) {
            JButton tile = Theme.tile(iconFor(choice), colourFor(choice), choice.getLabel(),
                    controller.isReady(choice) ? descriptionFor(choice) : "Coming soon");
            tile.addActionListener(e -> open(choice));
            grid.add(tile);
        }
        // Keep the tiles their own height instead of stretching to fill the window.
        JPanel gridHolder = new JPanel(new BorderLayout());
        gridHolder.setOpaque(false);
        gridHolder.add(grid, BorderLayout.NORTH);

        JPanel main = new JPanel(new BorderLayout(0, 24));
        main.setBorder(new EmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        main.add(top, BorderLayout.NORTH);
        main.add(gridHolder, BorderLayout.CENTER);
        return main;
    }

    /** BoxLayout centres things unless they sit in a panel pinned to the left. */
    private static JPanel leftAligned(JLabel label) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(label, BorderLayout.WEST);
        p.setMaximumSize(new Dimension(SIDEBAR_WIDTH, label.getPreferredSize().height));
        p.setAlignmentX(LEFT_ALIGNMENT);
        return p;
    }

    private static String greeting() {
        int hour = LocalTime.now().getHour();
        if (hour < NOON) {
            return "Good morning";
        }
        return hour < EVENING ? "Good afternoon" : "Good evening";
    }

    // The defaults below mean a new Choice still gets a tile, just with a plain icon.

    private static String iconFor(Choice choice) {
        return switch (choice) {
            case OVERRIDE -> "shield-check";
            case BLOCK_CARD -> "ban";
            case CARD_HISTORY -> "history";
            case REPORTS -> "chart-bar";
            case REVIEW_FLAGGED -> "flag";
            default -> "settings";
        };
    }

    private static Color colourFor(Choice choice) {
        return switch (choice) {
            case OVERRIDE -> Theme.WARNING_COLOUR;
            case BLOCK_CARD -> Theme.REFUSED_COLOUR;
            case REPORTS -> Theme.OK_COLOUR;
            case REVIEW_FLAGGED -> new Color(0x8250DF);
            default -> Theme.BRAND;
        };
    }

    private static String descriptionFor(Choice choice) {
        return switch (choice) {
            case OVERRIDE -> "Allow an extra fill-up this week";
            case BLOCK_CARD -> "Stop or restart a fuel card";
            case CARD_HISTORY -> "See every fill-up on a card";
            case REPORTS -> "Daily and monthly totals";
            case REVIEW_FLAGGED -> "Blocked cards that were used";
            default -> "";
        };
    }

    /** Opens the chosen screen, or tells the supervisor it isn't ready yet. */
    private void open(Choice choice) {
        controller.press(choice).ifPresent(message ->
                JOptionPane.showMessageDialog(this, message, choice.getLabel(),
                        JOptionPane.INFORMATION_MESSAGE));
    }
}
