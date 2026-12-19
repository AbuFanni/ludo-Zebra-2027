package View;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * A screen with one wide card in the middle of the dark background. It is the card of the home
 * screen made wide: the same colours, the same logo on its upper edge (a click makes it jump) and
 * the same two lines about the team at the bottom. The screen puts its own parts into
 * {@link #content}.
 * <p>
 * There are two kinds. A card with a table takes the height of the screen. A card with a form is as
 * high as the form, and stands where the form with all its rows would be in the middle of the
 * screen, so its upper part does not move when rows are shown or hidden.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3
 */
class WideCardPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    /** A card with a table is not wider than this, so the table stays easy to read on a very wide screen. */
    private static final int MAX_WIDTH = 1240;
    /** Dark space on each side of the card, at least. */
    private static final int SIDE = 36;
    /** In a window lower than this the logo of a card with a table is left out, so the table keeps its height. */
    private static final int LOGO_FROM = 720;
    /** Space between a form and the lower edge of its card. */
    private static final int BELOW = 26;

    /** What is in the card. A screen adds its title, its table or form, and its buttons here. */
    protected final JPanel content = new JPanel(new BorderLayout(0, 14));

    /** 0 for a card with a table; otherwise the width of the form in the card. */
    private final int formWidth;
    private final transient MenuCard.Logo pawn = new MenuCard.Logo(this);
    private final JPanel holder;
    private int logo;
    /** The body of the card inside the holder: where it starts and how high it is. */
    private int bodyTop;
    private int bodyHeight;
    private transient BufferedImage cache;
    private transient String cacheKey;

    /** A card with a table. */
    WideCardPanel() {
        this(0);
    }

    /**
     * @param formWidth the width of the form in the card; 0 for a card with a table, which is as
     *                  wide and as high as the screen lets it
     */
    WideCardPanel(int formWidth) {
        super(new BorderLayout());
        this.formWidth = formWidth;
        setBackground(UiTheme.INK);
        content.setOpaque(false);

        holder = new JPanel(null) {
            private static final long serialVersionUID = 1L;

            @Override
            public void doLayout() {
                if (WideCardPanel.this.formWidth > 0) {
                    placeForm(getWidth(), getHeight());
                } else {
                    placeTable(getWidth(), getHeight());
                }
            }
        };
        holder.setOpaque(false);
        holder.add(content);
        add(holder, BorderLayout.CENTER);
        add(MenuCard.credits(), BorderLayout.SOUTH);

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (onLogo(e.getX(), e.getY())) {
                    pawn.jump();
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(Cursor.getPredefinedCursor(
                        onLogo(e.getX(), e.getY()) ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** The card takes the height of the screen, between the logo and the two lines about the team. */
    private void placeTable(int w, int h) {
        logo = getHeight() >= LOGO_FROM ? MenuCard.logo(MenuCard.room(getHeight())) : 0;
        int above = logo / 2 + 14;
        int inside = logo > 0 ? logo / 2 + 14 : 26;
        int width = Math.max(200, Math.min(MAX_WIDTH, w - 2 * (MenuCard.PAD + SIDE)));
        bodyTop = above;
        bodyHeight = h - above - 6;
        content.setBounds((w - width) / 2, above + inside, width, Math.max(100, h - above - inside - 30 - 6));
    }

    /** The card is as high as the form of now, at the place of the form with all its rows. */
    private void placeForm(int w, int h) {
        fit(h);
        int now = content.getPreferredSize().height;
        int full = now + hiddenHeight();
        logo = MenuCard.logo(MenuCard.room(getHeight()));
        if (logo + 28 + full + BELOW + 6 > h) {
            // too low for the logo above the form with all its rows
            logo = 0;
        }
        int above = logo / 2 + 14;
        int inside = logo > 0 ? logo / 2 + 14 : 22;
        int top = Math.max(0, (h - (above + inside + full + BELOW)) / 2);
        bodyTop = top + above;
        bodyHeight = inside + now + BELOW;
        content.setBounds((w - formWidth) / 2, bodyTop + inside, formWidth, now);
    }

    /**
     * Called before a form is put in its place, with the height that the screen has for the card.
     * A screen sets the sizes of its form here: smaller in a low window.
     */
    protected void fit(int height) {
        // a screen with fixed sizes has nothing to fit
    }

    /** @return the height that the rows of the form which are hidden now would add to it */
    protected int hiddenHeight() {
        return 0;
    }

    /**
     * The title of a screen: the text, and under it the line of the four player colours, as wide
     * as the text.
     *
     * @param middle true for a title in the middle of the card (a form); false for a title on the
     *               side where the Hebrew text starts (above a table)
     */
    protected static JComponent title(String text, boolean middle) {
        JLabel label = UiTheme.label(text, UiTheme.TITLE, UiTheme.INK);
        JComponent stripe = new JComponent() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                boolean ltr = getComponentOrientation().isLeftToRight();
                double line = Math.min(getWidth(), label.getPreferredSize().width);
                ZebraArt.paintColourLine(g2, ltr ? 0 : getWidth() - line, 0, line, getHeight(), ltr);
                g2.dispose();
            }
        };
        Dimension size = new Dimension(label.getPreferredSize().width, 6);
        stripe.setPreferredSize(size);
        stripe.setMinimumSize(size);
        stripe.setMaximumSize(size);
        JPanel block = new JPanel();
        block.setOpaque(false);
        block.setLayout(new BoxLayout(block, BoxLayout.Y_AXIS));
        float side = middle ? Component.CENTER_ALIGNMENT : Component.RIGHT_ALIGNMENT;
        label.setAlignmentX(side);
        stripe.setAlignmentX(side);
        block.add(label);
        block.add(Box.createVerticalStrut(8));
        block.add(stripe);
        return block;
    }

    /** The body of the card, in the coordinates of this screen. */
    private Rectangle2D.Double body() {
        Rectangle r = content.getBounds();
        return new Rectangle2D.Double(holder.getX() + r.x - MenuCard.PAD, holder.getY() + bodyTop,
                r.width + 2.0 * MenuCard.PAD, bodyHeight);
    }

    private boolean onLogo(int x, int y) {
        Rectangle2D.Double body = body();
        return MenuCard.Logo.on(x, y, body.x + body.width / 2, body.y, logo);
    }

    /**
     * The dark background and the body of the card are kept as an image, which is drawn again only
     * when the size of the window or of the card changes. The logo is drawn on top of it.
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        Rectangle2D.Double body = body();
        // the image has the pixels of the screen itself, so it stays sharp on a dense display
        double scale = Math.max(1, ((Graphics2D) g).getTransform().getScaleX());
        int pw = (int) Math.ceil(w * scale);
        int ph = (int) Math.ceil(h * scale);
        String key = pw + "x" + ph + ":" + body + ":" + logo;
        if (cache == null || !key.equals(cacheKey)) {
            BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = img.createGraphics();
            ZebraArt.smooth(g2);
            g2.scale(scale, scale);
            ZebraArt.paintDarkSide(g2, w, h);
            MenuCard.paintBody(g2, body, logo);
            g2.dispose();
            cache = img;
            cacheKey = key;
        }
        g.drawImage(cache, 0, 0, w, h, null);
        if (logo > 0) {
            pawn.paint((Graphics2D) g, body.x + body.width / 2, body.y, logo);
        }
    }
}
