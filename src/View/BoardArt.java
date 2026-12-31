package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.TexturePaint;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import Model.Board;
import Model.Player;
import Model.PlayerColor;
import Model.Position;
import Model.QuestionLevel;
import Model.QuestionSquare;
import Model.Square;
import Model.SquareKind;

/**
 * The printed board without the pawns: the zebra frame, the castles with the names of the players, the
 * home and all the squares with their signs (FR-12). It also knows the place of every square.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class BoardArt {

    /** The part of the board that is the frame, on each side. */
    private static final double FRAME = .026;
    /** The place of the shadow around the board. */
    private static final int SHADOW = 64;
    /** The white circle inside a castle, in squares. */
    static final double YARD = 2.12;

    private final Board board;
    private final Map<PlayerColor, String> names = new EnumMap<PlayerColor, String>(PlayerColor.class);
    /** The whole board with its frame. */
    final double x;
    final double y;
    final double size;
    /** The side of one square. */
    final double cell;
    private final double frame;
    private final double left;
    private final double top;

    BoardArt(Board board, List<Player> players, double x, double y, double size) {
        this.board = board;
        for (Player p : players) {
            names.put(p.getColor(), p.getName());
        }
        this.x = x;
        this.y = y;
        this.size = size;
        frame = size * FRAME;
        cell = (size - 2 * frame) / board.getSize();
        left = x + frame;
        top = y + frame;
    }

    // ------------------------------------------------------------------ places

    Rectangle2D.Double square(Position p) {
        return new Rectangle2D.Double(left + p.getCol() * cell, top + p.getRow() * cell, cell, cell);
    }

    /** @return the square at a point of the screen, also when there is no square of the game there */
    Position positionAt(Point2D p) {
        return new Position((int) Math.floor((p.getY() - top) / cell), (int) Math.floor((p.getX() - left) / cell));
    }

    /** @return the middle of the white circle of a castle */
    Point2D.Double yard(PlayerColor color) {
        Position o = board.getBaseOrigin(color);
        return new Point2D.Double(left + (o.getCol() + Board.BASE_SIZE / 2.0) * cell, top + (o.getRow() + Board.BASE_SIZE / 2.0) * cell);
    }

    /** @return the middle of one of the four places in a castle */
    Point2D.Double slot(PlayerColor color, int slot) {
        Position o = board.getBaseOrigin(color);
        return new Point2D.Double(left + (o.getCol() + slot % 2 * 2 + 2) * cell, top + (o.getRow() + slot / 2 * 2 + 2) * cell);
    }

    /** @return the middle of the home, where the four triangles meet */
    Point2D.Double home() {
        double at = board.getDifficulty().getOuterRings() + 7.5;
        return new Point2D.Double(left + at * cell, top + at * cell);
    }

    // ------------------------------------------------------------------ painting

    private boolean plays(PlayerColor color) {
        return names.containsKey(color);
    }

    /** A colour that nobody plays is printed pale. */
    private Color colour(PlayerColor color) {
        Color c = GameArt.of(color);
        return plays(color) ? c : UiTheme.mix(UiTheme.mix(c, new Color(0x9A9080), .55), GameArt.PAPER, .50);
    }

    private Color signOn(PlayerColor color) {
        return plays(color) ? GameArt.textOn(color) : GameArt.IVORY;
    }

    /** The shadow of the board on the table, and its thick lower edge. */
    static void paintShadow(Graphics2D g, double x, double y, double size) {
        double round = size * .024;
        // painted in a quarter of the size, because it is soft, and it is a part of a very large picture
        int small = (int) Math.ceil((size + 2 * SHADOW) / 4);
        BufferedImage soft = new BufferedImage(small, small, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D s = GameArt.smooth(soft.getGraphics());
        s.scale(.25, .25);
        for (int i = 44; i > 0; i--) {
            s.setColor(new Color(0, 0, 0, i > 28 ? 1 : i > 12 ? 3 : 5));
            s.fill(GameArt.box(SHADOW - i + 10, SHADOW - i + 14, size + 2 * i, size + 2 * i, round + 2 * i));
        }
        s.dispose();
        AffineTransform at = AffineTransform.getTranslateInstance(x - SHADOW, y - SHADOW);
        at.scale(4, 4);
        g.drawImage(soft, at, null);
        for (int i = 7; i > 0; i--) {
            g.setColor(i > 5 ? new Color(0x4A3A24) : new Color(0x8C7348));
            g.fill(GameArt.box(x + i * .35, y + i, size, size, round));
        }
    }

    void paint(Graphics2D g) {
        int n = board.getSize();
        double round = size * .024;
        Shape slab = GameArt.box(x, y, size, size, round);
        g.setColor(GameArt.IVORY);
        g.fill(slab);
        GameArt.zebra(g, slab, x, y, size, size, frame * .95, -32, 77L, GameArt.INK);
        double line = frame * .28;
        Rectangle2D inner = new Rectangle2D.Double(left - line, top - line, n * cell + 2 * line, n * cell + 2 * line);
        g.setColor(GameArt.PAPER);
        g.fill(inner);
        g.setColor(GameArt.INK);
        g.setStroke(new BasicStroke((float) Math.max(1.2, frame * .09)));
        g.draw(inner);
        g.setColor(GameArt.GAP);
        g.fill(new Rectangle2D.Double(left, top, n * cell, n * cell));
        for (PlayerColor c : PlayerColor.values()) {
            paintCastle(g, c);
        }
        paintHome(g);
        for (Square s : board.getSquares()) {
            if (s.getKind() != SquareKind.FINISH) {
                paintSquare(g, s);
            }
        }
        g.setPaint(new RadialGradientPaint(new Point2D.Double(left, top), (float) (size * 1.35), new float[] {0, .55f, 1},
                new Color[] {new Color(255, 250, 235, 34), new Color(255, 255, 255, 0), new Color(20, 10, 0, 46)}));
        g.fill(slab);
        g.setPaint(new TexturePaint(paper(), new Rectangle(0, 0, 128, 128)));
        g.fill(slab);
    }

    /** The small points of thick paper. */
    private static BufferedImage paper() {
        Random random = new Random(4);
        BufferedImage grain = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 256 * 256; i++) {
            int d = random.nextInt(100);
            grain.setRGB(i % 256, i / 256, d < 50 ? d / 6 << 24 : (d - 50) / 6 << 24 | 0xFFFFFF);
        }
        return grain;
    }

    private void paintCastle(Graphics2D g, PlayerColor color) {
        Position o = board.getBaseOrigin(color);
        double side = Board.BASE_SIZE * cell;
        double cx = left + o.getCol() * cell;
        double cy = top + o.getRow() * cell;
        boolean plays = plays(color);
        boolean low = o.getRow() > board.getSize() / 2;
        Color fill = colour(color);
        double gap = cell * .06;
        Shape block = GameArt.box(cx + gap, cy + gap, side - 2 * gap, side - 2 * gap, cell * .22);
        g.setColor(fill);
        g.fill(block);
        GameArt.zebra(g, block, cx, cy, side, side, cell * .92, new double[] {-28, 24, -20, 32}[color.ordinal()],
                40 + color.ordinal(), GameArt.alpha(GameArt.INK, plays ? 30 : 12));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx + side * .25, cy + side * .15), (float) (side * 1.1),
                new float[] {0, 1}, new Color[] {new Color(255, 255, 255, 34), new Color(0, 0, 0, 30)}));
        g.fill(block);
        g.setColor(GameArt.alpha(GameArt.IVORY, plays ? 215 : 150));
        g.setStroke(new BasicStroke((float) Math.max(1, cell * .028)));
        g.draw(GameArt.box(cx + cell * .17, cy + cell * .17, side - cell * .34, side - cell * .34, cell * .14));

        Point2D.Double mid = yard(color);
        double r = YARD * cell;
        for (int n = 6; n > 0; n--) {
            g.setColor(new Color(0, 0, 0, 9));
            g.fill(GameArt.circle(mid.x + cell * .02 * n, mid.y + cell * .025 * n, r + cell * .015 * n));
        }
        g.setColor(GameArt.PAPER);
        g.fill(GameArt.circle(mid.x, mid.y, r));
        g.setColor(GameArt.alpha(GameArt.INK, plays ? 200 : 70));
        g.setStroke(new BasicStroke((float) (cell * .035)));
        g.draw(GameArt.circle(mid.x, mid.y, r));
        g.setColor(GameArt.alpha(GameArt.INK, plays ? 130 : 45));
        g.setStroke(new BasicStroke((float) (cell * .02)));
        g.draw(GameArt.circle(mid.x, mid.y, r - cell * .12));
        for (int i = 0; i < 4; i++) {
            paintSlot(g, slot(color, i), fill, plays);
        }
        if (plays) {
            String name = names.get(color);
            double around = (low ? 2.70 : 2.32) * cell;
            double letters = cell * .50;
            letters *= Math.min(1, 4.3 * cell / GameArt.line(name, GameArt.TITLE, letters).getAdvance());
            g.setColor(GameArt.textOn(color));
            g.fill(bend(GameArt.line(name, GameArt.TITLE, letters), mid.x, mid.y, around, low));
        }
    }

    /** One of the four round places of a castle, a little lower than the paper around it. */
    private void paintSlot(Graphics2D g, Point2D.Double at, Color fill, boolean plays) {
        double r = cell * .56;
        Shape hole = GameArt.circle(at.x, at.y, r);
        g.setColor(UiTheme.mix(fill, GameArt.PAPER, plays ? .30 : .22));
        g.fill(hole);
        Shape clip = g.getClip();
        g.clip(hole);
        g.setColor(GameArt.alpha(GameArt.INK, 15));
        for (int i = 5; i > 0; i--) {
            g.setStroke(new BasicStroke((float) (cell * .05 * i)));
            g.draw(GameArt.circle(at.x + cell * .03, at.y + cell * .04, r + cell * .03));
        }
        g.setClip(clip);
        g.setColor(UiTheme.mix(fill, GameArt.INK, .78));
        g.setStroke(new BasicStroke((float) (cell * .03)));
        g.draw(hole);
    }

    private void paintHome(Graphics2D g) {
        Point2D.Double mid = home();
        double r = 1.45 * cell;
        PlayerColor[] colors = {PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.RED};
        double[][] corners = {{-r, -r, -r, r}, {-r, -r, r, -r}, {r, -r, r, r}, {-r, r, r, r}};
        for (int i = 0; i < 4; i++) {
            Path2D.Double t = new Path2D.Double();
            t.moveTo(mid.x + corners[i][0], mid.y + corners[i][1]);
            t.lineTo(mid.x + corners[i][2], mid.y + corners[i][3]);
            t.lineTo(mid.x, mid.y);
            t.closePath();
            g.setColor(colour(colors[i]));
            g.fill(t);
            GameArt.zebra(g, t, mid.x - r, mid.y - r, 2 * r, 2 * r, cell * .5, i % 2 == 0 ? 90 : 0, 60 + i,
                    GameArt.alpha(GameArt.INK, 34));
            g.setColor(GameArt.IVORY);
            g.setStroke(new BasicStroke((float) (cell * .05)));
            g.draw(t);
        }
    }

    private void paintSquare(Graphics2D g, Square s) {
        Rectangle2D.Double r = square(s.getPosition());
        double cx = r.getCenterX();
        double cy = r.getCenterY();
        switch (s.getKind()) {
            case START:
                paintTile(g, r, colour(s.getOwner()));
                paintHash(g, cx, cy, signOn(s.getOwner()));
                break;
            case HOME_PATH:
                paintTile(g, r, colour(s.getOwner()));
                break;
            case SAFE:
                paintTile(g, r, GameArt.TILE);
                paintStar(g, cx, cy + cell * .02, cell * .33);
                break;
            case ARROW:
                paintTile(g, r, GameArt.TILE);
                paintArrow(g, s, cx, cy);
                break;
            case QUESTION:
                paintQuestion(g, ((QuestionSquare) s).getLevel(), r);
                break;
            case SURPRISE:
                paintTile(g, r, GameArt.NIGHT);
                GameArt.zebra(g, GameArt.box(r.x + cell * .05, r.y + cell * .05, cell * .9, cell * .9, cell * .1), r.x, r.y,
                        cell, cell, cell * .26, -30, 5L, new Color(255, 255, 255, 40));
                paintSign(g, "!", cx, cy, cell * .56, new Color(0xF0BE5A));
                break;
            default:
                paintTile(g, r, GameArt.TILE);
        }
    }

    /** One square: its colour, a dark line on two sides and a light one on the others, as if it is pressed in. */
    private void paintTile(Graphics2D g, Rectangle2D.Double r, Color fill) {
        double in = Math.max(.7, cell * .028);
        double round = cell * .13;
        double w = cell - 2 * in;
        RoundRectangle2D tile = GameArt.box(r.x + in, r.y + in, w, w, round);
        g.setPaint(new GradientPaint((float) r.x, (float) r.y, UiTheme.mix(fill, Color.BLACK, .965),
                (float) (r.x + cell * .5), (float) (r.y + cell), fill));
        g.fill(tile);
        Shape clip = g.getClip();
        g.clip(tile);
        g.setStroke(new BasicStroke((float) (cell * .05)));
        g.setColor(GameArt.alpha(GameArt.INK, 46));
        g.draw(GameArt.box(r.x + in - cell * .012, r.y + in - cell * .012, w + cell * .08, w + cell * .08, round));
        g.setColor(new Color(255, 255, 255, 90));
        g.draw(GameArt.box(r.x + in - cell * .08, r.y + in - cell * .08, w + cell * .092, w + cell * .092, round));
        g.setClip(clip);
    }

    /** A star with a light and a dark half on every ray. */
    private static void paintStar(Graphics2D g, double x, double y, double r) {
        g.setStroke(new BasicStroke(.35f));
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            double b = a + Math.PI / 5;
            double ra = i % 2 == 0 ? r : r * .42;
            double rb = i % 2 == 0 ? r * .42 : r;
            Path2D.Double half = new Path2D.Double();
            half.moveTo(x, y);
            half.lineTo(x + ra * Math.cos(a), y + ra * Math.sin(a));
            half.lineTo(x + rb * Math.cos(b), y + rb * Math.sin(b));
            half.closePath();
            g.setColor(i % 2 == 0 ? new Color(0xA9741F) : GameArt.GOLD);
            g.fill(half);
            g.draw(half);
        }
    }

    /** The arrow looks to the next square on the path of its owner, and has a dark edge. */
    private void paintArrow(Graphics2D g, Square s, double x, double y) {
        List<Square> path = board.getPath(s.getOwner());
        Position to = path.get(Math.min(path.indexOf(s) + 1, path.size() - 1)).getPosition();
        double turn = Math.atan2(Integer.signum(to.getRow() - s.getPosition().getRow()),
                Integer.signum(to.getCol() - s.getPosition().getCol()));
        Color fill = colour(s.getOwner());
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            paintArrow(g, x + cell * .028 * Math.cos(a), y + cell * .028 * Math.sin(a), turn,
                    UiTheme.mix(fill, GameArt.INK, plays(s.getOwner()) ? .38 : .75));
        }
        paintArrow(g, x, y, turn, fill);
    }

    private void paintArrow(Graphics2D g, double x, double y, double turn, Color color) {
        AffineTransform old = g.getTransform();
        g.translate(x, y);
        g.rotate(turn);
        g.scale(cell, cell);
        g.setColor(color);
        g.setStroke(new BasicStroke(.075f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.draw(new Line2D.Double(-.30, 0, .14, 0));
        g.fill(shape(.36, 0, .06, -.19, .12, 0, .06, .19));
        for (double at : new double[] {-.33, -.23}) {
            for (int side : new int[] {-1, 1}) {
                g.fill(shape(at + .06, 0, at - .06, side * .14, at + .01, side * .14, at + .13, 0));
            }
        }
        g.setTransform(old);
    }

    private static Shape shape(double... points) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            p.lineTo(points[i], points[i + 1]);
        }
        p.closePath();
        return p;
    }

    private void paintHash(Graphics2D g, double x, double y, Color color) {
        AffineTransform old = g.getTransform();
        g.translate(x, y);
        g.scale(cell, cell);
        g.shear(-.16, 0);
        g.setColor(color);
        g.setStroke(new BasicStroke(.095f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        for (double at : new double[] {-.115, .115}) {
            g.draw(new Line2D.Double(at, -.29, at, .29));
            g.draw(new Line2D.Double(-.28, at, .28, at));
        }
        g.setTransform(old);
    }

    /** The colour is the level of the question: green, yellow and red. */
    private void paintQuestion(Graphics2D g, QuestionLevel level, Rectangle2D.Double r) {
        Color c = GameArt.of(level == QuestionLevel.EASY ? PlayerColor.GREEN
                : level == QuestionLevel.MEDIUM ? PlayerColor.YELLOW : PlayerColor.RED);
        paintTile(g, r, UiTheme.mix(c, GameArt.TILE, .30));
        paintSign(g, "?", r.getCenterX(), r.getCenterY(), cell * .60,
                UiTheme.mix(c, GameArt.INK, level == QuestionLevel.MEDIUM ? .46 : .70));
    }

    /** One letter, with its real middle on (x, y). */
    private static void paintSign(Graphics2D g, String sign, double x, double y, double height, Color color) {
        Shape s = new TextLayout(sign, GameArt.TITLE.deriveFont(100f), GameArt.context()).getOutline(null);
        Rectangle2D r = s.getBounds2D();
        AffineTransform t = AffineTransform.getTranslateInstance(x, y);
        t.scale(height / r.getHeight(), height / r.getHeight());
        t.translate(-r.getCenterX(), -r.getCenterY());
        g.setColor(color);
        g.fill(t.createTransformedShape(s));
    }

    /** @return the line of text bent around a circle, over it or under it; it is always read from the left side up */
    private static Shape bend(TextLayout text, double x, double y, double radius, boolean under) {
        Shape flat = text.getOutline(null);
        double mid = flat.getBounds2D().getCenterX();
        Path2D.Double out = new Path2D.Double();
        double[] v = new double[6];
        for (PathIterator i = flat.getPathIterator(null); !i.isDone(); i.next()) {
            int kind = i.currentSegment(v);
            int points = kind == PathIterator.SEG_CLOSE ? 0 : kind == PathIterator.SEG_CUBICTO ? 3
                    : kind == PathIterator.SEG_QUADTO ? 2 : 1;
            for (int k = 0; k < points; k++) {
                double angle = (v[2 * k] - mid) / radius;
                double r = under ? radius + v[2 * k + 1] : radius - v[2 * k + 1];
                v[2 * k] = x + r * Math.sin(angle);
                v[2 * k + 1] = under ? y + r * Math.cos(angle) : y - r * Math.cos(angle);
            }
            switch (kind) {
                case PathIterator.SEG_MOVETO: out.moveTo(v[0], v[1]); break;
                case PathIterator.SEG_LINETO: out.lineTo(v[0], v[1]); break;
                case PathIterator.SEG_QUADTO: out.quadTo(v[0], v[1], v[2], v[3]); break;
                case PathIterator.SEG_CUBICTO: out.curveTo(v[0], v[1], v[2], v[3], v[4], v[5]); break;
                default: out.closePath();
            }
        }
        return out;
    }
}
