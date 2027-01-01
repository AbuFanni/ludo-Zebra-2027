package View;

import static Model.Texts.t;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.font.GraphicAttribute;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

import Model.Player;
import Model.PlayerColor;
import Model.Texts;

/**
 * The last events of the game, the newest first (FR-14). The names of the players are on small tags in
 * their colours. The panel is as high as its lines, up to the place it has; the mouse wheel shows the
 * older events.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class MovesPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    /** Stands in a line for a tag. */
    private static final char TAG = '\uFFFC';
    /** The direction marks around numbers that are read from left to right. */
    private static final char LEFT_TO_RIGHT = '\u202A';
    private static final char END = '\u202C';
    /** What can be before a name: "של נור", or "יצא 6: נור". At the start of a line there is always a name too. */
    private static final String[] BEFORE_NAME = {"של ", ": ", "of ", "للاعب "};

    private final List<String> events = new ArrayList<String>();
    private transient List<Player> players = new ArrayList<Player>();
    private double size = 15;
    /** How many of the newest events are above the first line that is shown. */
    private int first;
    private boolean more;

    MovesPanel() {
        setOpaque(false);
        getAccessibleContext().setAccessibleName(t("מהלכים אחרונים"));
        addMouseWheelListener(e -> scroll(e.getWheelRotation()));
    }

    /** @return the text as one piece that is read from left to right, also inside a Hebrew line */
    static String leftToRight(String text) {
        return LEFT_TO_RIGHT + text.replace(' ', '\u00A0') + END;
    }

    void start(List<Player> players) {
        this.players = players;
        events.clear();
        first = 0;
        repaint();
    }

    void add(String event) {
        events.add(0, event);
        changed();
    }

    /** Another text for the newest event. */
    void replaceNewest(String event) {
        if (!events.isEmpty()) {
            events.remove(0);
        }
        add(event);
    }

    private void changed() {
        first = 0;
        getAccessibleContext().setAccessibleDescription(events.get(0));
        repaint();
    }

    /** @return all the events of the game, the newest first */
    List<String> getEvents() {
        return events;
    }

    void setTextSize(double size) {
        this.size = size;
    }

    private void scroll(int by) {
        if (by < 0 || more) {
            first = Math.max(0, Math.min(events.size() - 1, first + Integer.signum(by)));
            repaint();
        }
    }

    // ------------------------------------------------------------------ the names

    /** @return the player whose name starts at this place of the line, or null */
    static Player nameAt(String line, int at, List<Player> players) {
        boolean place = at == 0;
        for (String before : BEFORE_NAME) {
            place |= line.startsWith(before, at - before.length()) && at >= before.length();
        }
        Player found = null;
        for (Player p : players) {
            int end = at + p.getName().length();
            if (place && line.startsWith(p.getName(), at)
                    && (end == line.length() || !Character.isLetterOrDigit(line.charAt(end)))
                    && (found == null || found.getName().length() < p.getName().length())) {
                found = p; // the longest name: "נור" and "נור 2" can both play
            }
        }
        return found;
    }

    /** A name on a small plate in the colour of the player, as one letter of the line. */
    private static final class Tag extends GraphicAttribute {
        private final TextLayout name;
        private final PlayerColor color;
        private final float size;

        Tag(Player player, double size) {
            super(ROMAN_BASELINE);
            this.name = GameArt.line(player.getName(), GameArt.BOLD, size);
            this.color = player.getColor();
            this.size = (float) size;
        }

        @Override
        public float getAscent() {
            return size;
        }

        @Override
        public float getDescent() {
            return size * .32f;
        }

        @Override
        public float getAdvance() {
            return name.getAdvance() + size * .84f;
        }

        @Override
        public void draw(Graphics2D g, float x, float y) {
            Color text = g.getColor();
            Shape plate = GameArt.box(x, y - size * 1.02, getAdvance(), size * 1.36, size * .42);
            g.setColor(GameArt.of(color));
            g.fill(plate);
            g.setColor(GameArt.textOn(color));
            name.draw(g, x + size * .42f, y);
            g.setColor(text);
        }
    }

    // ------------------------------------------------------------------ painting

    /** @return the lines of one event */
    private List<TextLayout> lines(String event, float width) {
        StringBuilder text = new StringBuilder();
        List<Integer> at = new ArrayList<Integer>();
        List<Player> tags = new ArrayList<Player>();
        for (int i = 0; i < event.length();) {
            Player p = nameAt(event, i, players);
            if (p == null) {
                text.append(event.charAt(i++));
            } else {
                at.add(text.length());
                tags.add(p);
                text.append(TAG);
                i += p.getName().length();
            }
        }
        AttributedString s = GameArt.written(text.toString(), GameArt.TEXT.deriveFont((float) size));
        for (int i = 0; i < at.size(); i++) {
            s.addAttribute(TextAttribute.CHAR_REPLACEMENT, new Tag(tags.get(i), size), at.get(i), at.get(i) + 1);
        }
        LineBreakMeasurer m = new LineBreakMeasurer(s.getIterator(), GameArt.context());
        List<TextLayout> out = new ArrayList<TextLayout>();
        while (m.getPosition() < text.length()) {
            out.add(m.nextLayout(width));
        }
        return out;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = GameArt.smooth(g0);
        double w = getWidth();
        double side = size * .85;
        double line = size * 1.62;
        double gap = size * .22;
        double head = size * 2.75;
        double foot = size * .55;
        List<List<TextLayout>> shown = new ArrayList<List<TextLayout>>();
        double h = head + foot;
        for (int i = first; i < events.size(); i++) {
            List<TextLayout> lines = lines(events.get(i), (float) (w - 2 * side));
            double high = lines.size() * line + gap;
            if (h + high > getHeight()) {
                break;
            }
            h += high;
            shown.add(lines);
        }
        more = first + shown.size() < events.size();
        g.setColor(new Color(8, 7, 6, 150));
        g.fill(GameArt.box(0, 0, w, h, 10));
        g.setColor(GameArt.alpha(GameArt.BRASS, 150));
        g.setStroke(new BasicStroke(1.1f));
        g.draw(GameArt.box(4, 4, w - 8, h - 8, 6));
        GameArt.centered(g, t("מהלכים אחרונים"), GameArt.TITLE, size * 1.08, GameArt.GOLD, w / 2, size * 1.85, w - 2 * side);
        double y = head;
        for (int i = 0; i < shown.size(); i++) {
            g.setColor(GameArt.alpha(GameArt.IVORY, 38));
            g.fill(new Rectangle2D.Double(side, y, w - 2 * side, .8));
            y += gap / 2;
            g.setColor(GameArt.alpha(GameArt.IVORY, first + i == 0 ? 255 : 175));
            for (TextLayout t : shown.get(i)) {
                t.draw(g, (float) (Texts.isRightToLeft() ? w - side - t.getAdvance() : side), (float) (y + line * .5 + size * .36));
                y += line;
            }
            y += gap / 2;
        }
        if (first > 0 || more) {
            double all = h - head - foot;
            double bar = Math.max(size, all * shown.size() / events.size());
            g.setColor(GameArt.alpha(GameArt.BRASS, 170));
            g.fill(GameArt.box(Texts.isRightToLeft() ? 8 : w - 11, head + (all - bar) * first / Math.max(1, events.size() - shown.size()), 3, bar, 3));
        }
        g.dispose();
    }
}
