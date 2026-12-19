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
 * A screen with one wide card in the middle of the dark background, for screens that show a table.
 * It is the card of the home screen made wide: the same colours, the same logo on its upper edge
 * (a click makes it jump) and the same two lines about the team at the bottom. The screen puts its
 * own parts into {@link #content}.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3
 */
class WideCardPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    /** The card is not wider than this, so a table stays easy to read on a very wide screen. */
    private static final int MAX_WIDTH = 1240;
    /** Dark space on each side of the card, at least. */
    private static final int SIDE = 36;
    /** In a window lower than this the logo is left out, so the table keeps its height. */
    private static final int LOGO_FROM = 720;

    /** What is in the card. A screen adds its title, its table and its buttons here. */
    protected final JPanel content = new JPanel(new BorderLayout(0, 14));

    private final transient MenuCard.Logo pawn = new MenuCard.Logo(this);
    private final JPanel holder;
    private int logo;
    private transient BufferedImage cache;
    private transient String cacheKey;

    WideCardPanel() {
        super(new BorderLayout());
        setBackground(UiTheme.INK);
        content.setOpaque(false);

        // the card takes the height of the screen, between the logo and the two lines about the team
        holder = new JPanel(null) {
            private static final long serialVersionUID = 1L;

            @Override
            public void doLayout() {
                logo = WideCardPanel.this.getHeight() >= LOGO_FROM
                        ? MenuCard.logo(MenuCard.room(WideCardPanel.this.getHeight())) : 0;
                int above = logo / 2 + 14;
                int inside = logo > 0 ? logo / 2 + 14 : 26;
                int width = Math.max(200, Math.min(MAX_WIDTH, getWidth() - 2 * (MenuCard.PAD + SIDE)));
                content.setBounds((getWidth() - width) / 2, above + inside, width,
                        Math.max(100, getHeight() - above - inside - 30 - 6));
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

    /**
     * The title of a screen: the text, and under it the line of the four player colours, as wide
     * as the text. Both start on the side where the Hebrew text starts.
     */
    protected static JComponent title(String text) {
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
        label.setAlignmentX(Component.RIGHT_ALIGNMENT);
        stripe.setAlignmentX(Component.RIGHT_ALIGNMENT);
        block.add(label);
        block.add(Box.createVerticalStrut(8));
        block.add(stripe);
        return block;
    }

    /** The body of the card, in the coordinates of this screen. */
    private Rectangle2D.Double body() {
        Rectangle r = content.getBounds();
        int top = logo / 2 + 14;
        return new Rectangle2D.Double(holder.getX() + r.x - MenuCard.PAD, holder.getY() + top,
                r.width + 2.0 * MenuCard.PAD, holder.getHeight() - top - 6);
    }

    private boolean onLogo(int x, int y) {
        Rectangle2D.Double body = body();
        return MenuCard.Logo.on(x, y, body.x + body.width / 2, body.y, logo);
    }

    /**
     * The dark background and the body of the card are kept as an image, which is drawn again only
     * when the size of the window changes. The logo is drawn on top of it.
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
