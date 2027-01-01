package View;

import static Model.Texts.t;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextLayout;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.ToolTipManager;

import Model.Game;
import Model.GamePhase;
import Model.Move;
import Model.Pawn;
import Model.Player;
import Model.PlayerColor;
import Model.QuestionLevel;
import Model.QuestionSquare;
import Model.Square;
import Model.Texts;

/**
 * מצייר את הלוח של הרמה ({@link BoardArt}) ועליו את הכלים (FR-12), ומסמן אילו כלים יכולים לזוז (FR-23):
 * טבעת זהב סביב הכלי, וקפיצה קטנה כל שנייה וחצי.
 * <p>
 * "המדריך" של העכבר לקוח מ-{@code Gameplay.MouseOverAndClickListener} בפרויקט Ludo-Griniaris-Game
 * (MIT): כשהעכבר עומד על כלי שיכול לזוז, משבצת היעד מקבלת מסגרת. במקור כל תא היה
 * JButton שהחזיק את הכלים; כאן הלוח מצויר בפאנל אחד מתוך המודל, והלחיצה רק מדווחת ל-Controller.
 * <p>
 * FR-28 (US-12): {@link #animateMove} מראה את הכלי זז משבצת אחרי משבצת לפני שהמהלך מבוצע במודל.
 * זה ציור בלבד: חוקי התנועה נשארים ב-{@link Game}, והלוח לא משנה את המשחק.
 */
public class BoardPanel extends JPanel {

    /** מקבל את הלחיצות על כלים. מיושם ב-Controller. */
    public interface PawnClickListener {
        void pawnClicked(Pawn pawn);
    }

    private Game game;
    /** The player of this computer in a game over Wi-Fi, or null when everybody plays on this computer. */
    private Player onlyPlayer;
    private PawnClickListener listener;
    private Pawn hovered;
    private final Map<Pawn, Rectangle> pawnBounds = new LinkedHashMap<Pawn, Rectangle>();
    private final GameArt.Print print = new GameArt.Print();
    private BoardArt art;
    private Game artOf;
    /** השחקן שהתור שלו מוצג; בזמן שהקובייה מתגלגלת המודל כבר יכול להיות אצל השחקן הבא. */
    private PlayerColor turn;
    /** true בזמן שהקובייה מתגלגלת: עוד לא מסמנים כלים ולא מקבלים לחיצות. */
    private boolean held;
    private boolean moving;
    private boolean rough;
    private long choiceSince;

    /** הסבר קצר ליד כלי שאי אפשר להזיז. */
    private String note;
    private Pawn noteFor;
    private final Timer noteTimer = new Timer(NOTE_MILLIS, e -> showNote(null, null));

    private static final int NOTE_MILLIS = 2600;
    private static final double HOP_EVERY = 1.5;
    private static final double HOP_SECONDS = .42;
    /** גובה הקפיצה של כלי, בחלקי משבצת: כשהוא מחכה לבחירה, וכשהוא זז. */
    private static final double HOP = .42;
    private static final double STEP_HOP = .34;
    /** התמונה של כלי: כמה משבצות היא מכסה, ואיפה בתוכה אמצע הבסיס שלו. */
    private static final double PICTURE = .76 / 1.49 * 3.4;
    private static final double FOOT_X = .5 - .18 / 3.4;
    private static final double FOOT_Y = .5 + .36 * Math.cos(Math.toRadians(50)) / 3.4;

    /** FR-28: הכי הרבה זמן לצעד אחד. */
    static final int MAX_STEP_MILLIS = 300;
    /** זמן הצעד הרגיל, מתחת ל-0.3 שניות. */
    static final int STEP_MILLIS = 180;
    /** מהלך ארוך (למשל UltraBoost) מתקצר כדי שלא יימשך יותר מזה. */
    static final int MAX_TOTAL_MILLIS = 2400;
    /** הצעד הכי קצר, כדי שעדיין רואים כל משבצת. */
    static final int MIN_STEP_MILLIS = 60;
    private static final int FRAME_MILLIS = 15;

    // ---- האנימציה הנוכחית (FR-28); animPawn == null כשאין אנימציה
    private final Timer animTimer = new Timer(FRAME_MILLIS, e -> animationTick());
    private Pawn animPawn;
    private int[] animPath;
    private int animStepMillis;
    private long animStartNanos;
    private Runnable animDone;
    /** כמה צעדים של המהלך הכלי כבר סיים, כדי לדווח פעם אחת על כל משבצת. */
    private int animLanded;
    private IntConsumer stepListener = index -> { };
    private boolean fastPawns;

    public BoardPanel() {
        setOpaque(false);
        setPreferredSize(new Dimension(640, 640));
        noteTimer.setRepeats(false);
        ToolTipManager.sharedInstance().registerComponent(this);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                Pawn p = pawnAt(e.getPoint(), true);
                if (p != hovered) {
                    hovered = p;
                    setCursor(Cursor.getPredefinedCursor(p != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hovered != null) {
                    hovered = null;
                    repaint();
                }
            }

            /** On the press and not on "clicked": Java sends no click when the mouse moves a little before the release. */
            @Override
            public void mousePressed(MouseEvent e) {
                Pawn p = SwingUtilities.isLeftMouseButton(e) ? pawnAt(e.getPoint(), false) : null;
                if (p != null && listener != null) {
                    listener.pawnClicked(p);
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** מחבר את הלוח למשחק שמוצג. */
    public void setGame(Game game) {
        cancelAnimation();
        showNote(null, null);
        this.game = game;
        this.onlyPlayer = null;
        this.hovered = null;
        this.held = false;
        this.turn = game == null ? null : game.getCurrentPlayer().getColor();
        repaint();
    }

    /** @param player who plays on this computer in a game over Wi-Fi: only this player chooses pawns here */
    public void setOnlyPlayer(Player player) {
        this.onlyPlayer = player;
        repaint();
    }

    /** מסמן את הטירה של השחקן שתורו. */
    void setTurn(PlayerColor turn) {
        this.turn = turn;
        repaint();
    }

    /** @param held true כל עוד הקובייה מתגלגלת, כדי שהלוח לא יגלה את התוצאה לפניה */
    void setHeld(boolean held) {
        this.held = held;
        this.hovered = null;
        this.choiceSince = System.nanoTime();
        repaint();
    }

    /** מראה הסבר ליד הכלי לכמה שניות. */
    void showNote(Pawn pawn, String text) {
        noteFor = pawn;
        note = text;
        noteTimer.stop();
        if (pawn != null) {
            noteTimer.start();
        }
        repaint();
    }

    String getNote() {
        return note;
    }

    /** הציור הבא של הקפיצות הקטנות. @param moving false כשהאנימציות כבויות */
    void tick(boolean moving) {
        boolean changed = this.moving != moving;
        this.moving = moving;
        if (changed) {
            repaint();
        } else if (moving && canChoose() && art != null) {
            int up = (int) Math.ceil(art.cell * (HOP + .1));
            for (Map.Entry<Pawn, Rectangle> e : pawnBounds.entrySet()) {
                if (game.legalMoveFor(e.getKey()) != null) {
                    Rectangle r = ring(e.getValue());
                    repaint(r.x - up / 2, r.y - up, r.width + up, r.height + up + up / 2);
                }
            }
        }
    }

    /** @param rough true בזמן שמשנים את גודל החלון: הלוח נמתח, ומצויר מחדש כשהחלון עומד */
    void setRough(boolean rough) {
        this.rough = rough;
    }

    private boolean canChoose() {
        return game != null && game.getPhase() == GamePhase.MOVE && !held && !isAnimating()
                && !game.getPlayerToAct().isComputer() && (onlyPlayer == null || game.getPlayerToAct() == onlyPlayer);
    }

    public void setPawnClickListener(PawnClickListener listener) {
        this.listener = listener;
    }

    /** @param listener מקבל את המקום במסלול של כל משבצת שהכלי הגיע אליה בזמן התנועה (לצלילים) */
    public void setStepListener(IntConsumer listener) {
        this.stepListener = listener;
    }

    /** @param fast true כדי שהכלים יזוזו מהר יותר (מסך ההגדרות); גם אז בתוך הגבולות של FR-28 */
    public void setFastPawns(boolean fast) {
        this.fastPawns = fast;
    }

    public boolean isFastPawns() {
        return fastPawns;
    }

    // ------------------------------------------------------------ אנימציה (FR-28)

    /**
     * מראה את הכלי של המהלך זז משבצת אחרי משבצת במסלול שלו, מ-{@code move.getFrom()} עד
     * {@code move.getTo()}, ואז מריץ את {@code done}. כלי שיוצא מהטירה עושה צעד אחד, מהטירה
     * למשבצת ההתחלה. בזמן האנימציה הלוח לא מקבל לחיצות.
     *
     * @param move המהלך החוקי שיבוצע (המודל עוד לא ביצע אותו)
     * @param done מה לעשות כשהכלי הגיע, בדרך כלל {@code game.move(move)}
     */
    public void animateMove(Move move, Runnable done) {
        cancelAnimation();
        int from = move.getFrom();
        int to = move.getTo();
        if (game == null || to <= from) {
            done.run();
            return;
        }
        int[] path = new int[to - from + 1];
        for (int i = 0; i < path.length; i++) {
            path[i] = from + i;
        }
        animPawn = move.getPawn();
        animPath = path;
        animStepMillis = stepMillis(path.length - 1);
        if (fastPawns) {
            animStepMillis = Math.max(MIN_STEP_MILLIS, animStepMillis * 6 / 10);
        }
        animDone = done;
        animLanded = 0;
        hovered = null;
        showNote(null, null);
        setCursor(Cursor.getDefaultCursor());
        animStartNanos = System.nanoTime();
        animTimer.start();
        repaint();
    }

    /** @return true בזמן שכלי זז על הלוח */
    public boolean isAnimating() {
        return animPawn != null;
    }

    /**
     * זמן צעד אחד: {@link #STEP_MILLIS}, ובמהלך ארוך פחות, כך שכל המהלך לא עובר את
     * {@link #MAX_TOTAL_MILLIS}. אף פעם לא יותר מ-{@link #MAX_STEP_MILLIS} (FR-28).
     */
    static int stepMillis(int steps) {
        if (steps <= 0) {
            return 0;
        }
        int ms = Math.min(STEP_MILLIS, MAX_TOTAL_MILLIS / steps);
        return Math.min(MAX_STEP_MILLIS, Math.max(MIN_STEP_MILLIS, ms));
    }

    private void animationTick() {
        if (animPawn == null) {
            animTimer.stop();
            return;
        }
        int landed = (int) Math.min(animPath.length - 1, elapsedMillis() / animStepMillis);
        while (animLanded < landed) {
            stepListener.accept(animPath[++animLanded]);
        }
        if (landed == animPath.length - 1) {
            Runnable done = animDone;
            cancelAnimation(); // המצב מתנקה לפני המהלך, כך שהציור הבא מראה את הכלי במקום החדש
            done.run();
        }
        repaint();
    }

    /** עוצר את האנימציה בלי להריץ את המשך המהלך (משחק חדש או יציאה לתפריט). */
    private void cancelAnimation() {
        animTimer.stop();
        animPawn = null;
        animPath = null;
        animDone = null;
        choiceSince = System.nanoTime();
    }

    private long elapsedMillis() {
        return (System.nanoTime() - animStartNanos) / 1_000_000L;
    }

    /** @return הכלי בנקודה, של השחקן שצריך לזוז עכשיו, או null */
    private Pawn pawnAt(Point point, boolean movableOnly) {
        if (!canChoose()) {
            return null;
        }
        Player mover = game.getPlayerToAct(); // not always the player of the turn: a surprise can move another's pawn
        Pawn found = null;
        double nearest = Double.MAX_VALUE;
        for (Map.Entry<Pawn, Rectangle> e : pawnBounds.entrySet()) {
            Pawn p = e.getKey();
            Rectangle r = ring(e.getValue());
            double distance = point.distance(r.getCenterX(), r.getCenterY());
            if (p.getOwner() == mover && r.contains(point) && distance < nearest
                    && (!movableOnly || game.legalMoveFor(p) != null)) {
                found = p; // כששני כלים קרובים, זה שהעכבר קרוב יותר למרכז שלו
                nearest = distance;
            }
        }
        return found;
    }

    /** The pawn with the gold ring around it: the place where a press counts. */
    static Rectangle ring(Rectangle pawn) {
        int pad = (int) Math.ceil(pawn.width * .22);
        return new Rectangle(pawn.x - pad, pawn.y - pad, pawn.width + 2 * pad, pawn.height + 2 * pad);
    }

    // ------------------------------------------------------------------ המקום של כל כלי

    /** איפה כלי עומד: אמצע הבסיס שלו, וכמה הוא גדול ביחס לכלי שלבד במשבצת. */
    private static final class Place {
        final double x;
        final double y;
        final double size;

        Place(double x, double y, double size) {
            this.x = x;
            this.y = y;
            this.size = size;
        }
    }

    private BoardArt art() {
        double size = Math.max(60, Math.min(getWidth(), getHeight()));
        if (art == null || artOf != game || art.size != size) {
            art = new BoardArt(game.getBoard(), game.getPlayers(), (getWidth() - size) / 2, (getHeight() - size) / 2, size);
            artOf = game;
        }
        return art;
    }

    /** @return אמצע המקום של כלי בתוך הטירה */
    Point baseSlotCenter(PlayerColor color, int slot) {
        Point2D p = art().slot(color, slot);
        return new Point((int) Math.round(p.getX()), (int) Math.round(p.getY()));
    }

    /** מקום אחד במסלול של הכלי, כשהוא לבד שם. */
    private Place placeOnPath(Pawn pawn, int index) {
        if (index == Pawn.IN_BASE) {
            Point2D p = art.slot(pawn.getColor(), pawn.getNumber());
            return new Place(p.getX(), p.getY() + art.cell * .10, 1.22);
        }
        if (index >= game.getBoard().getFinishIndex()) {
            List<Pawn> home = new ArrayList<Pawn>();
            for (Pawn p : pawn.getOwner().getPawns()) {
                if (p == pawn || game.isFinished(p)) {
                    home.add(p);
                }
            }
            return placeAtHome(pawn.getColor(), home.indexOf(pawn), home.size());
        }
        Rectangle2D r = art.square(game.getBoard().getPath(pawn.getColor()).get(index).getPosition());
        return new Place(r.getCenterX(), r.getCenterY() + art.cell * .18, 1);
    }

    /** הכלים שהגיעו הביתה עומדים בשורה במשולש של הצבע שלהם. */
    private Place placeAtHome(PlayerColor color, int i, int count) {
        double size = count > 2 ? .62 : .80;
        double along = (i - (count - 1) / 2.0) * (count > 2 ? .46 : .66);
        double deep = count > 2 ? 1.08 : 1.02;
        double dx = color == PlayerColor.GREEN ? -deep : color == PlayerColor.BLUE ? deep : along;
        double dy = color == PlayerColor.RED ? deep : color == PlayerColor.YELLOW ? .15 - deep : along;
        Point2D mid = art.home();
        return new Place(mid.getX() + dx * art.cell, mid.getY() + (dy + .12) * art.cell, size);
    }

    /** כמה כלים במשבצת אחת: זה ליד זה, וארבעה ויותר בכמה שורות. */
    private Place placeInCrowd(Square square, int i, int count) {
        Rectangle2D r = art.square(square.getPosition());
        int columns = (int) Math.ceil(Math.sqrt(count));
        int rows = (count + columns - 1) / columns;
        double size = rows == 1 ? .74 : 1.12 / columns;
        double dx = (i % columns - (columns - 1) / 2.0) * .92 / columns;
        double dy = rows == 1 ? .18 : -.48 + .74 * size + i / columns * (.96 - 1.03 * size) / (rows - 1);
        return new Place(r.getCenterX() + dx * art.cell, r.getCenterY() + dy * art.cell, size);
    }

    private Map<Square, List<Pawn>> pawnsBySquare() {
        Map<Square, List<Pawn>> out = new LinkedHashMap<Square, List<Pawn>>();
        for (Player player : game.getPlayers()) {
            for (Pawn pawn : player.getPawns()) {
                if (pawn != animPawn && !pawn.isInBase() && !game.isFinished(pawn)) {
                    out.computeIfAbsent(game.squareOf(pawn), s -> new ArrayList<Pawn>()).add(pawn);
                }
            }
        }
        return out;
    }

    /** @return המקום של כל כלי, חוץ מהכלי שזז עכשיו */
    private Map<Pawn, Place> places(Map<Square, List<Pawn>> bySquare) {
        Map<Pawn, Place> out = new IdentityHashMap<Pawn, Place>();
        for (Player player : game.getPlayers()) {
            for (Pawn pawn : player.getPawns()) {
                if (pawn != animPawn && (pawn.isInBase() || game.isFinished(pawn))) {
                    out.put(pawn, placeOnPath(pawn, pawn.getPathIndex()));
                }
            }
        }
        for (Map.Entry<Square, List<Pawn>> e : bySquare.entrySet()) {
            List<Pawn> list = e.getValue();
            for (int i = 0; i < list.size(); i++) {
                out.put(list.get(i), list.size() == 1 ? placeOnPath(list.get(i), list.get(i).getPathIndex())
                        : placeInCrowd(e.getKey(), i, list.size()));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ ציור

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (game == null) {
            return;
        }
        Graphics2D g = GameArt.smooth(g0);
        BoardArt board = art();
        if (rough && print.isReady()) {
            print.stretch(g, getWidth(), getHeight());
        } else {
            print.draw(g, getWidth(), getHeight(), GameArt.scale(g), game, board::paint);
        }
        if (turn != null) {
            Point2D mid = board.yard(turn);
            GameArt.active(g, GameArt.circle(mid.getX(), mid.getY(), BoardArt.YARD * board.cell), board.cell);
        }
        for (Player p : game.getPlayers()) {
            if (p.getPlace() > 0) {
                paintWinner(g, p);
            }
        }
        Map<Square, List<Pawn>> bySquare = pawnsBySquare();
        for (Map.Entry<Square, List<Pawn>> e : bySquare.entrySet()) {
            if (isBlock(e.getValue())) {
                paintBlock(g, e.getKey(), e.getValue());
            }
        }
        paintHoverTarget(g);
        paintPawns(g, places(bySquare));
        if (isAnimating()) {
            paintAnimatedPawn(g);
        }
        paintNote(g);
        g.dispose();
    }

    /** המקום של שחקן שסיים, בטירה שלו שכבר ריקה. */
    private void paintWinner(Graphics2D g, Player player) {
        Point2D mid = art.yard(player.getColor());
        double c = art.cell;
        g.setColor(GameArt.PAPER);
        g.fill(GameArt.circle(mid.getX(), mid.getY(), c * 1.985));
        GameArt.centered(g, t("מקום"), GameArt.TITLE, c * .72, GameArt.INK, mid.getX(), mid.getY() - c * .55, c * 3);
        GameArt.centered(g, String.valueOf(player.getPlace()), GameArt.TITLE, c * 1.9, GameArt.of(player.getColor()),
                mid.getX(), mid.getY() + c * 1.05, c * 3);
    }

    /** Double Block: משבצת בצבע השחקן עם מסגרת כהה. */
    private void paintBlock(Graphics2D g, Square square, List<Pawn> pawns) {
        Rectangle2D r = art.square(square.getPosition());
        double c = art.cell;
        g.setColor(UiTheme.mix(GameArt.of(blockOwner(pawns).getColor()), GameArt.TILE, .35));
        g.fill(GameArt.box(r.getX() + c * .04, r.getY() + c * .04, c * .92, c * .92, c * .15));
        g.setColor(GameArt.INK);
        g.setStroke(GameArt.pen(c * .08));
        g.draw(GameArt.box(r.getX() + c * .05, r.getY() + c * .05, c * .90, c * .90, c * .15));
    }

    /** מסגרת על משבצת היעד של הכלי שהעכבר עליו. */
    private void paintHoverTarget(Graphics2D g) {
        Move m = isAnimating() ? null : hovered == null || !canChoose() ? null : game.legalMoveFor(hovered);
        Pawn pawn = isAnimating() ? animPawn : hovered;
        int to = isAnimating() ? animPath[animPath.length - 1] : m == null ? Pawn.IN_BASE : m.getTo();
        if (to == Pawn.IN_BASE) {
            return;
        }
        Rectangle2D r = art.square(game.getBoard().getPath(pawn.getColor()).get(to).getPosition());
        double in = art.cell * .05;
        GameArt.active(g, GameArt.box(r.getX() + in, r.getY() + in, r.getWidth() - 2 * in, r.getHeight() - 2 * in, art.cell * .16),
                art.cell);
    }

    private void paintPawns(Graphics2D g, Map<Pawn, Place> places) {
        pawnBounds.clear();
        List<Pawn> movable = new ArrayList<Pawn>();
        if (canChoose()) {
            for (Pawn p : game.getPlayerToAct().getPawns()) {
                if (game.legalMoveFor(p) != null) {
                    movable.add(p);
                }
            }
        }
        List<Pawn> fromBack = new ArrayList<Pawn>(places.keySet());
        fromBack.sort((a, b) -> Double.compare(places.get(a).y, places.get(b).y));
        for (Pawn p : fromBack) {
            Place at = places.get(p);
            double size = art.cell * at.size;
            // כל הכלי, מהראש עד הבסיס
            pawnBounds.put(p, new Rectangle((int) (at.x - size * .38), (int) (at.y - size * .74), (int) (size * .76),
                    (int) (size * 1.03)));
            if (movable.contains(p)) {
                double wide = p == hovered ? 1.14 : 1;
                GameArt.active(g, new Ellipse2D.Double(at.x - size * .46 * wide, at.y - size * .37 * wide,
                        size * .92 * wide, size * .74 * wide), size);
            }
            paintPawn(g, p.getColor(), at, movable.contains(p) ? hop(movable.indexOf(p), movable.size()) : 0);
        }
    }

    /** @return כמה הכלי באוויר עכשיו; הכלים שאפשר להזיז קופצים אחד אחרי השני */
    private double hop(int i, int count) {
        if (!moving) {
            return 0;
        }
        double t = ((System.nanoTime() - choiceSince) / 1e9) % HOP_EVERY - .1 - i * Math.min(.3, .9 / count);
        return t > 0 && t < HOP_SECONDS ? HOP * Math.sin(Math.PI * t / HOP_SECONDS) : 0;
    }

    /** @param up הגובה מעל הלוח, בחלקי משבצת. הצל נשאר על הלוח, מתרחק ומתבהר */
    private void paintPawn(Graphics2D g, PlayerColor color, Place at, double up) {
        double size = art.cell * at.size * PICTURE;
        int pixels = (int) Math.round(size * GameArt.scale(g));
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (1 - up * .8)));
        GameArt.draw(g, GameArt.pawnShadow(pixels), at.x + up * art.cell * .35, at.y + up * art.cell * .25,
                FOOT_X, FOOT_Y, size);
        g.setComposite(AlphaComposite.SrcOver);
        GameArt.draw(g, GameArt.pawn(color, pixels), at.x,
                at.y - up * art.cell, FOOT_X, FOOT_Y, size);
    }

    /** מצייר את הכלי שזז: בין שתי משבצות, עם קפיצה קטנה בכל צעד. */
    private void paintAnimatedPawn(Graphics2D g) {
        int steps = animPath.length - 1;
        long elapsed = Math.min(elapsedMillis(), (long) animStepMillis * steps);
        int k = (int) Math.min(steps - 1, elapsed / animStepMillis);
        double f = Math.min(1.0, (elapsed - (long) k * animStepMillis) / (double) animStepMillis);
        double eased = f * f * (3 - 2 * f);
        Place a = placeOnPath(animPawn, animPath[k]);
        Place b = placeOnPath(animPawn, animPath[k + 1]);
        paintPawn(g, animPawn.getColor(), new Place(a.x + (b.x - a.x) * eased, a.y + (b.y - a.y) * eased,
                a.size + (b.size - a.size) * eased), STEP_HOP * Math.sin(Math.PI * f));
    }

    private void paintNote(Graphics2D g) {
        Rectangle r = noteFor == null ? null : pawnBounds.get(noteFor);
        if (r == null) {
            return;
        }
        double size = Math.max(14, art.cell * .36);
        TextLayout text = GameArt.line(note, GameArt.TEXT, size);
        double w = text.getAdvance() + size * 1.6;
        double h = size * 2.1;
        double x = Math.max(art.x + 4, Math.min(art.x + art.size - w - 4, r.getCenterX() - w / 2));
        double y = r.y - h - size * .5 > art.y ? r.y - h - size * .5 : r.getMaxY() + size * .5;
        g.setColor(GameArt.alpha(GameArt.NIGHT, 240));
        g.fill(GameArt.box(x, y, w, h, 10));
        g.setColor(GameArt.BRASS);
        g.setStroke(new BasicStroke(1.2f));
        g.draw(GameArt.box(x, y, w, h, 10));
        g.setColor(GameArt.IVORY);
        text.draw(g, (float) (x + size * .8), (float) (y + h / 2 + size * .36));
    }

    /** Double Block: לפחות שני כלים של אותו שחקן במשבצת משותפת. */
    private static boolean isBlock(List<Pawn> pawns) {
        Player owner = blockOwner(pawns);
        return owner != null && !owner.isDone();
    }

    private static Player blockOwner(List<Pawn> pawns) {
        Set<Player> seen = new HashSet<Player>();
        for (Pawn p : pawns) {
            if (!seen.add(p.getOwner())) {
                return p.getOwner();
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ הסבר על כל משבצת

    /** @return מה המשבצת שמתחת לעכבר עושה, או null למשבצת רגילה */
    @Override
    public String getToolTipText(MouseEvent e) {
        if (game == null) {
            return null;
        }
        Square s = game.getBoard().getSquare(art().positionAt(e.getPoint()));
        if (s == null) {
            return null;
        }
        switch (s.getKind()) {
            case START:
                return t("משבצת התחלה: לכאן הכלי יוצא מהטירה. אי אפשר לאכול בה כלי");
            case SAFE:
                return t("כוכב: משבצת מוגנת, אי אפשר לאכול בה כלי");
            case ARROW:
                return t("חץ: כלי בצבע הזה ממשיך מכאן למסלול הבא. לשאר הכלים זו משבצת רגילה");
            case HOME_PATH:
                return t("מסלול הבית: רק כלי בצבע הזה נכנס לכאן");
            case QUESTION:
                QuestionLevel level = ((QuestionSquare) s).getLevel();
                String steps = Texts.steps(level.getSteps());
                return t("שאלה {0}: תשובה נכונה מקדמת {1}, ותשובה שגויה מחזירה {2}",
                        level.getHebrewName(), steps, steps);
            case SURPRISE:
                return t("הפתעה: מגרילים אירוע מיוחד. אי אפשר לאכול כאן כלי");
            default:
                return null;
        }
    }
}
