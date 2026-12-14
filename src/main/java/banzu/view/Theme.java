package banzu.view;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.RootPaneContainer;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;

/**
 * One place for how BanZu looks: the FlatLaf look-and-feel, the font, the colours, and a
 * few helpers the screens use (the dark header bar, blue main buttons, white cards).
 *
 * <p>Main calls {@link #apply()} once before any window opens. A new screen can then use
 * {@link #addHeader}, {@link #primary} and {@link #card} to match the others.
 */
public final class Theme {

    /** Dark blue for the header bar at the top of every window. */
    public static final Color NAVY = new Color(0x0B2545);

    /** BanZu blue, used for main buttons and focus rings. */
    public static final Color BRAND = new Color(0x1F6FEB);

    /** Fuel orange, used for the small BanZu name in the header. */
    public static final Color FUEL = new Color(0xF59E0B);

    /** Light grey-blue behind everything, so the white cards stand out. */
    public static final Color BACKGROUND = new Color(0xF3F5F9);

    /** Green for "allowed" and "done" messages. */
    public static final Color OK_COLOUR = new Color(0x1A7F37);

    /** Red for "refused" and error messages. */
    public static final Color REFUSED_COLOUR = new Color(0xCF222E);

    /** Amber for "already used this week", which a supervisor can still override. */
    public static final Color WARNING_COLOUR = new Color(0xBF6A02);

    /** Soft green, for a big "allowed" box. */
    public static final Color OK_SOFT = new Color(0xDAFBE1);

    /** Soft red, for a big "refused" box. */
    public static final Color REFUSED_SOFT = new Color(0xFFEBE9);

    /** Soft amber, for a big "already used" box. */
    public static final Color WARNING_SOFT = new Color(0xFFF4D6);

    /** Soft blue, for a big "waiting" box and selected rows. */
    public static final Color INFO_SOFT = new Color(0xE7F0FF);

    /** Normal text size on every screen. */
    public static final int FONT_SIZE = 14;

    private static final int CORNER = 10;
    private static final int CARD_CORNER = 16;
    private static final int HEADER_HEIGHT = 64;
    private static final int HEADER_PAD = 18;
    private static final Color HEADER_SUBTITLE = new Color(0xA9BCD6);
    private static final Color HINT_COLOUR = new Color(0x57606A);

    private Theme() { }

    /**
     * Turns on the BanZu look. Call it once, before the first window is made.
     *
     * @return true if FlatLaf loaded, false if we fell back to the default Swing look
     */
    public static boolean apply() {
        if (!FlatLightLaf.setup()) {
            // Not fatal, the app still works with the plain Swing look.
            System.err.println("Could not load the FlatLaf look, using the default one.");
            return false;
        }
        UIManager.put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, FONT_SIZE));
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("OptionPane.background", BACKGROUND);
        UIManager.put("Component.accentColor", BRAND);
        UIManager.put("Component.focusColor", BRAND);
        UIManager.put("Button.arc", CORNER);
        UIManager.put("Component.arc", CORNER);
        UIManager.put("TextComponent.arc", CORNER);
        UIManager.put("Button.margin", new Insets(7, 16, 7, 16));
        UIManager.put("TextComponent.margin", new Insets(5, 8, 5, 8));
        UIManager.put("Button.default.background", BRAND);
        UIManager.put("Button.default.foreground", Color.WHITE);
        UIManager.put("Button.default.boldText", true);
        UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
        UIManager.put("TabbedPane.underlineColor", BRAND);
        UIManager.put("Table.rowHeight", 28);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.selectionBackground", INFO_SOFT);
        UIManager.put("Table.selectionForeground", Color.BLACK);
        UIManager.put("TableHeader.background", Color.WHITE);
        UIManager.put("List.selectionBackground", INFO_SOFT);
        UIManager.put("List.selectionForeground", Color.BLACK);
        UIManager.put("ScrollBar.showButtons", false);
        return true;
    }

    /**
     * Puts the dark BanZu bar at the top of a window, above what is already in it.
     * Call it after the window's content is added. The window grows so nothing gets squashed.
     *
     * @param window   a JFrame or JDialog
     * @param title    big white text, e.g. "Supervisor"
     * @param subtitle smaller grey text on the right, or null for none
     * @param <W>      a window with a content pane, like JFrame or JDialog
     */
    public static <W extends Window & RootPaneContainer> void addHeader(W window, String title, String subtitle) {
        Container body = window.getContentPane();
        JPanel page = new JPanel(new BorderLayout());
        page.add(header(title, subtitle), BorderLayout.NORTH);
        page.add(body, BorderLayout.CENTER);
        window.setContentPane(page);
        if (window.getHeight() > 0) {
            window.setSize(window.getWidth(), window.getHeight() + HEADER_HEIGHT);
        }
    }

    /**
     * The dark bar on its own: a small orange "BanZu" with the screen name under it.
     *
     * @param title    big white text
     * @param subtitle smaller grey text on the right, or null for none
     * @return the bar
     */
    public static JPanel header(String title, String subtitle) {
        JLabel brand = new JLabel("BanZu");
        brand.setForeground(FUEL);
        brand.setFont(brand.getFont().deriveFont(Font.BOLD, 12f));
        JLabel name = new JLabel(title);
        name.setForeground(Color.WHITE);
        name.setFont(name.getFont().deriveFont(Font.BOLD, 20f));

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(brand);
        text.add(name);

        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(NAVY);
        bar.setBorder(new EmptyBorder(8, HEADER_PAD, 8, HEADER_PAD));
        bar.setPreferredSize(new Dimension(0, HEADER_HEIGHT));
        bar.add(text, BorderLayout.WEST);
        if (subtitle != null && !subtitle.isBlank()) {
            JLabel sub = new JLabel(subtitle);
            sub.setForeground(HEADER_SUBTITLE);
            bar.add(sub, BorderLayout.EAST);
        }
        return bar;
    }

    /**
     * Makes a button the blue "main action" button of its window.
     *
     * @param button the button
     * @return the same button, so it can be used inline
     */
    public static JButton primary(JButton button) {
        return coloured(button, BRAND);
    }

    /**
     * Fills a button with a colour and white bold text, e.g. amber for Supervisor override.
     *
     * @param button the button
     * @param colour the fill colour
     * @return the same button
     */
    public static JButton coloured(JButton button, Color colour) {
        button.setBackground(colour);
        button.setForeground(Color.WHITE);
        button.setFont(button.getFont().deriveFont(Font.BOLD));
        return button;
    }

    /**
     * A white box with round corners and some padding, to group things on a screen.
     *
     * @param content what goes inside
     * @return the box
     */
    public static JPanel card(JComponent content) {
        JPanel box = new JPanel(new BorderLayout());
        box.putClientProperty(FlatClientProperties.STYLE, "arc: " + CARD_CORNER);
        box.setBackground(Color.WHITE);
        box.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        seeThrough(content);
        box.add(content, BorderLayout.CENTER);
        return box;
    }

    /** Plain panels inside a card let the white show through instead of the grey background. */
    private static void seeThrough(JComponent component) {
        component.setOpaque(false);
        for (java.awt.Component child : component.getComponents()) {
            if (child instanceof JPanel panel) {
                seeThrough(panel);
            }
        }
    }

    /**
     * Grey help text, a bit smaller than normal.
     *
     * @param text the words
     * @return the label
     */
    public static JLabel hint(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(HINT_COLOUR);
        label.setFont(label.getFont().deriveFont(12f));
        return label;
    }
}
