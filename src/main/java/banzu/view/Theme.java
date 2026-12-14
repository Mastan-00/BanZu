package banzu.view;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import com.formdev.flatlaf.extras.FlatSVGUtils;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Cursor;
import java.awt.Insets;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.RootPaneContainer;
import javax.swing.SwingConstants;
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
    private static final int HEADER_HEIGHT = 68;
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
        // On Windows FlatLaf draws the title bar itself, so make it the same navy as our header.
        UIManager.put("TitlePane.background", NAVY);
        UIManager.put("TitlePane.inactiveBackground", NAVY);
        UIManager.put("TitlePane.foreground", Color.WHITE);
        UIManager.put("TitlePane.inactiveForeground", HEADER_SUBTITLE);
        UIManager.put("TitlePane.embeddedForeground", Color.WHITE);
        UIManager.put("TitlePane.buttonHoverBackground", new Color(0x1C3A63));
        UIManager.put("TitlePane.closeHoverBackground", REFUSED_COLOUR);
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
        useLogoAsWindowIcon(window);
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

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(new JLabel(logo(40)));
        left.add(Box.createHorizontalStrut(12));
        left.add(text);

        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(NAVY);
        bar.setBorder(new EmptyBorder(8, HEADER_PAD, 8, HEADER_PAD));
        bar.setPreferredSize(new Dimension(0, HEADER_HEIGHT));
        bar.add(left, BorderLayout.WEST);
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

    /** The four looks a result can have: waiting, allowed, already used, refused. */
    public enum Tone {
        /** Nothing scanned yet. */
        WAITING("nfc", NAVY, INFO_SOFT),
        /** Card allowed or fill-up saved. */
        OK("circle-check", OK_COLOUR, OK_SOFT),
        /** Already used this week, a supervisor can still override. */
        WARNING("clock-pause", WARNING_COLOUR, WARNING_SOFT),
        /** Card refused or something went wrong. */
        REFUSED("circle-x", REFUSED_COLOUR, REFUSED_SOFT);

        private final String iconName;
        private final Color strong;
        private final Color soft;

        Tone(String iconName, Color strong, Color soft) {
            this.iconName = iconName;
            this.strong = strong;
            this.soft = soft;
        }

        /** @return the icon file name, without .svg */
        public String iconName() {
            return iconName;
        }

        /** @return the strong colour, for text and icons */
        public Color strong() {
            return strong;
        }

        /** @return the soft colour, for the box behind */
        public Color soft() {
            return soft;
        }
    }

    /**
     * One of the icons in src/main/resources/banzu/icons, in one colour.
     * The icons are from Tabler Icons (MIT licence).
     *
     * @param name   file name without .svg, e.g. "user"
     * @param size   width and height in pixels
     * @param colour the colour to draw it in
     * @return the icon
     */
    public static Icon icon(String name, int size, Color colour) {
        FlatSVGIcon icon = new FlatSVGIcon("banzu/icons/" + name + ".svg", size, size);
        icon.setColorFilter(new FlatSVGIcon.ColorFilter(c -> colour));
        return icon;
    }

    /**
     * The BanZu logo: a white fuel pump on an orange rounded square.
     *
     * @param size width and height in pixels
     * @return the logo
     */
    public static Icon logo(int size) {
        return new FlatSVGIcon("banzu/icons/logo.svg", size, size);
    }

    /**
     * Shows the BanZu logo in the task bar and title bar instead of the Java cup.
     *
     * @param window any window
     */
    public static void useLogoAsWindowIcon(Window window) {
        window.setIconImages(FlatSVGUtils.createWindowIconImages("/banzu/icons/logo.svg"));
    }

    /**
     * A big button that looks like a card: coloured icon, a title and one line under it.
     * Used for the supervisor's dashboard.
     *
     * @param iconName    icon file name
     * @param colour      icon colour
     * @param title       bold text
     * @param description grey text under it
     * @return the button
     */
    public static JButton tile(String iconName, Color colour, String title, String description) {
        JButton tile = new JButton();
        tile.setLayout(new BorderLayout(14, 0));
        tile.putClientProperty(FlatClientProperties.STYLE,
                "arc: 16; background: #FFFFFF; borderColor: #E1E6EE; hoverBackground: #F5F8FF;"
                        + " pressedBackground: #E7F0FF; focusedBorderColor: #1F6FEB; margin: 14,16,14,16");
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        tile.getAccessibleContext().setAccessibleName(title);

        JLabel badge = new IconBadge(icon(iconName, 22, colour), soften(colour));
        JLabel name = new JLabel(title);
        name.setFont(name.getFont().deriveFont(Font.BOLD, 15f));
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(name);
        text.add(Box.createVerticalStrut(2));
        text.add(hint(description));
        // Text sits on the left, centred top to bottom.
        JPanel middle = new JPanel(new java.awt.GridBagLayout());
        middle.setOpaque(false);
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.weightx = 1;
        middle.add(text, c);

        tile.add(badge, BorderLayout.WEST);
        tile.add(middle, BorderLayout.CENTER);
        tile.add(new JLabel(icon("arrow-right", 18, HINT_COLOUR)), BorderLayout.EAST);
        return tile;
    }

    /**
     * A round badge with someone's first letter, like the avatar in most apps.
     *
     * @param name the person's name
     * @param size diameter in pixels
     * @return the badge
     */
    public static JLabel avatar(String name, int size) {
        String letter = name == null || name.isBlank() ? "?" : name.strip().substring(0, 1).toUpperCase();
        JLabel avatar = new JLabel(letter, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(BRAND);
                g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setForeground(Color.WHITE);
        avatar.setFont(avatar.getFont().deriveFont(Font.BOLD, size / 2.4f));
        Dimension d = new Dimension(size, size);
        avatar.setPreferredSize(d);
        avatar.setMinimumSize(d);
        avatar.setMaximumSize(d);
        return avatar;
    }

    /** A very light version of a colour, for the circle behind an icon. */
    private static Color soften(Color c) {
        final double keep = 0.14;
        return new Color(
                (int) (255 - (255 - c.getRed()) * keep),
                (int) (255 - (255 - c.getGreen()) * keep),
                (int) (255 - (255 - c.getBlue()) * keep));
    }

    /** An icon sitting on a soft coloured circle. */
    private static final class IconBadge extends JLabel {
        private static final int SIZE = 44;
        private final Color circle;

        IconBadge(Icon icon, Color circle) {
            super(icon, SwingConstants.CENTER);
            this.circle = circle;
            Dimension d = new Dimension(SIZE, SIZE);
            setPreferredSize(d);
            setMinimumSize(d);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(circle);
            int y = (getHeight() - SIZE) / 2;
            g2.fillRoundRect(0, y, SIZE, SIZE, 14, 14);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
