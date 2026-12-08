package View;

import static Model.ModelTests.check;
import static Model.ModelTests.checkEq;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import Model.BoardBuilder;
import Model.DiceRoll;
import Model.Die;
import Model.Difficulty;
import Model.Game;
import Model.GamePhase;
import Model.ModelTests;
import Model.Move;
import Model.Pawn;
import Model.Player;
import Model.PlayerColor;

/**
 * בדיקות לתנועת הכלי משבצת אחרי משבצת (US-12, FR-28) ב-{@link BoardPanel}, ולתיקון מסך המשחק
 * שבו שורות המצב קפצו בחלון נמוך ({@link GameScreenPanel}).
 * <p>
 * כל בדיקה מסומנת T12.xx כמו ברשומת הבדיקות. האנימציה רצה ב-Swing Timer, ולכן כל פעולה על הלוח
 * נעשית בתהליכון של Swing (EDT), והבדיקה מחכה לסוף המהלך עם CountDownLatch.
 * <p>
 * כשיהיה JUnit בפרויקט: כל {@code check} הופך ל-{@code assertTrue} וכל {@code checkEq} ל-{@code assertEquals}.
 *
 * @author Mohamed Shini (Zebra) – Iteration 3, US-12
 */
public final class PawnAnimationTests {

    private PawnAnimationTests() {
    }

    public static void runAll() {
        ModelTests.run("T12.01 FR-28 no step is longer than 0.3 seconds, for 1 to 100 steps", PawnAnimationTests::neverOverMax);
        ModelTests.run("T12.02 FR-28 a short move uses the normal step of 180 ms", PawnAnimationTests::shortMoveNormalStep);
        ModelTests.run("T12.03 FR-28 a long move (UltraBoost, 30 steps) takes at most 2.4 seconds", PawnAnimationTests::longMoveCapped);
        ModelTests.run("T12.04 FR-28 a very long move keeps each step at least 60 ms", PawnAnimationTests::stepHasFloor);
        ModelTests.run("T12.05 FR-28 zero steps take no time", PawnAnimationTests::zeroSteps);
        ModelTests.run("T12.06 FR-28 the move starts an animation and does not finish at once", PawnAnimationTests::startsAnimation);
        ModelTests.run("T12.07 NFR-06 the model does not change while the pawn moves (view only)", PawnAnimationTests::modelUntouched);
        ModelTests.run("T12.08 FR-28 the move ends after all its steps, square by square", PawnAnimationTests::endsAfterAllSteps);
        ModelTests.run("T12.09 FR-28 clicks on pawns are ignored while a pawn moves", PawnAnimationTests::clicksIgnored);
        ModelTests.run("T12.10 a new game during the animation cancels it, and the move is not made", PawnAnimationTests::newGameCancels);
        ModelTests.run("T12.11 every frame paints, and the moving pawn cannot be clicked", PawnAnimationTests::framesPaint);
        ModelTests.run("T12.12 a move with no squares to pass runs at once, with no animation", PawnAnimationTests::noStepsRunsAtOnce);
        ModelTests.run("T12.13 in a low window the status rows stay in place when dice appear", PawnAnimationTests::rowsStayWhenDiceAppear);
        ModelTests.run("T12.14 in a lower window only the action log gets shorter", PawnAnimationTests::onlyLogShrinks);
    }

    // ------------------------------------------------------------------ עזר

    /** קובייה עם תוצאות קבועות מראש. */
    private static final class ScriptedDie implements Die {
        private final int[] values;
        private int i;

        ScriptedDie(int... values) {
            this.values = values;
        }

        @Override
        public int roll() {
            return values[i++ % values.length];
        }
    }

    private static Game game(Difficulty d, int players, int... rolls) {
        PlayerColor[] colors = {PlayerColor.RED, PlayerColor.BLUE, PlayerColor.GREEN, PlayerColor.YELLOW};
        List<Player> list = new ArrayList<Player>();
        for (int i = 0; i < players; i++) {
            list.add(new Player("P" + (i + 1), colors[i], i));
        }
        return new Game(BoardBuilder.build(d, new Random(7)), list, new ScriptedDie(rolls), System::currentTimeMillis);
    }

    /** מריץ קוד בתהליכון של Swing ומחזיר את התוצאה. */
    private static <T> T onEdt(Callable<T> body) throws Exception {
        AtomicReference<T> result = new AtomicReference<T>();
        AtomicReference<Exception> error = new AtomicReference<Exception>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(body.call());
            } catch (Exception e) {
                error.set(e);
            }
        });
        if (error.get() != null) {
            throw error.get();
        }
        return result.get();
    }

    private static BoardPanel board(Game g) throws Exception {
        return onEdt(() -> {
            BoardPanel b = new BoardPanel();
            b.setSize(640, 640);
            b.setGame(g);
            return b;
        });
    }

    private static void paint(BoardPanel b) throws Exception {
        onEdt(() -> {
            BufferedImage img = new BufferedImage(640, 640, BufferedImage.TYPE_INT_ARGB);
            b.paint(img.createGraphics());
            return null;
        });
    }

    @SuppressWarnings("unchecked")
    private static Map<Pawn, Rectangle> pawnBounds(BoardPanel b) throws Exception {
        Field f = BoardPanel.class.getDeclaredField("pawnBounds");
        f.setAccessible(true);
        return (Map<Pawn, Rectangle>) f.get(b);
    }

    /** לחיצת עכבר על מרכז הכלי, כמו שחקן. */
    private static void click(BoardPanel b, Pawn p) throws Exception {
        onEdt(() -> {
            Rectangle r = pawnBounds(b).get(p);
            int x = (int) r.getCenterX();
            int y = (int) r.getCenterY();
            b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, x, y, 1, false,
                    MouseEvent.BUTTON1));
            return null;
        });
    }

    /**
     * מסדר מחדש את כל הרכיבים בגודל החדש, כמו שחלון עושה. קודם מבטלים את הגדלים השמורים
     * (BoxLayout שומר אותם), כדי שהסידור ישתמש בגודל של התוכן החדש, כמו בחלון אמיתי.
     */
    private static void layoutTree(Component c) {
        invalidateTree(c);
        doLayoutTree(c);
    }

    private static void invalidateTree(Component c) {
        c.invalidate();
        if (c instanceof Container) {
            for (Component k : ((Container) c).getComponents()) {
                invalidateTree(k);
            }
        }
    }

    private static void doLayoutTree(Component c) {
        if (c instanceof Container) {
            ((Container) c).doLayout();
            for (Component k : ((Container) c).getComponents()) {
                doLayoutTree(k);
            }
        }
    }

    private static Container side(GameScreenPanel screen) {
        return (Container) screen.getComponent(1);
    }

    // ---------------------------------------------------------------- בדיקות

    private static void neverOverMax() {
        for (int steps = 1; steps <= 100; steps++) {
            int ms = BoardPanel.stepMillis(steps);
            check(ms > 0 && ms <= 300, steps + " steps: " + ms + " ms a step");
        }
    }

    private static void shortMoveNormalStep() {
        checkEq(180, BoardPanel.stepMillis(1), "1 step");
        checkEq(180, BoardPanel.stepMillis(6), "6 steps");
        checkEq(180, BoardPanel.stepMillis(13), "13 steps");
    }

    private static void longMoveCapped() {
        int steps = 6 * (6 - 1); // UltraBoost: 6 × (6 − 1)
        int total = BoardPanel.stepMillis(steps) * steps;
        check(total <= BoardPanel.MAX_TOTAL_MILLIS, "30 steps take " + total + " ms");
        checkEq(80, BoardPanel.stepMillis(steps), "30 steps");
    }

    private static void stepHasFloor() {
        checkEq(BoardPanel.MIN_STEP_MILLIS, BoardPanel.stepMillis(1000), "1000 steps");
    }

    private static void zeroSteps() {
        checkEq(0, BoardPanel.stepMillis(0), "0 steps");
        checkEq(0, BoardPanel.stepMillis(-3), "negative steps");
    }

    private static void startsAnimation() throws Exception {
        Game g = game(Difficulty.EASY, 2, 6);
        g.roll();
        BoardPanel b = board(g);
        AtomicBoolean done = new AtomicBoolean();
        Move m = g.getLegalMoves().get(0);
        onEdt(() -> {
            b.animateMove(m, () -> done.set(true));
            return null;
        });
        check(b.isAnimating(), "animating right after the click");
        check(!done.get(), "the move did not finish at once");
    }

    private static void modelUntouched() throws Exception {
        Game g = game(Difficulty.EASY, 2, 6);
        g.roll();
        BoardPanel b = board(g);
        Move m = g.getLegalMoves().get(0);
        CountDownLatch end = new CountDownLatch(1);
        onEdt(() -> {
            b.animateMove(m, end::countDown);
            return null;
        });
        Thread.sleep(BoardPanel.STEP_MILLIS / 2);
        check(m.getPawn().isInBase(), "the pawn is still in the base in the model, half way");
        checkEq(GamePhase.MOVE, g.getPhase(), "phase while moving");
        check(end.await(2, TimeUnit.SECONDS), "the move ended");
        check(m.getPawn().isInBase(), "the board does not make the move itself; the controller does");
    }

    private static void endsAfterAllSteps() throws Exception {
        Game g = game(Difficulty.EASY, 2, 6, 4);
        g.roll();
        g.move(g.getLegalMoves().get(0)); // out of the base; 6 gives another roll
        g.roll();                          // 4
        Move m = g.getLegalMoves().get(0);
        checkEq(4, m.getTo() - m.getFrom(), "steps of the move");
        BoardPanel b = board(g);
        CountDownLatch end = new CountDownLatch(1);
        long start = System.nanoTime();
        onEdt(() -> {
            b.animateMove(m, () -> {
                g.move(m);
                end.countDown();
            });
            return null;
        });
        check(end.await(3, TimeUnit.SECONDS), "the move ended");
        long took = (System.nanoTime() - start) / 1_000_000L;
        check(took >= 4L * BoardPanel.STEP_MILLIS, "4 steps took " + took + " ms, less than 4 × 180");
        check(!b.isAnimating(), "no animation after the end");
        checkEq(4, m.getPawn().getPathIndex(), "the pawn is on its target square");
    }

    private static void clicksIgnored() throws Exception {
        Game g = game(Difficulty.EASY, 2, 6);
        g.roll();
        BoardPanel b = board(g);
        AtomicInteger clicks = new AtomicInteger();
        onEdt(() -> {
            b.setPawnClickListener(p -> clicks.incrementAndGet());
            return null;
        });
        paint(b);
        Pawn other = g.getCurrentPlayer().getPawns().get(1);
        click(b, other);
        checkEq(1, clicks.get(), "a click reaches the controller when nothing moves");

        Move m = g.legalMoveFor(g.getCurrentPlayer().getPawns().get(0));
        onEdt(() -> {
            b.animateMove(m, () -> { });
            return null;
        });
        click(b, other);
        checkEq(1, clicks.get(), "the click while moving was ignored");
    }

    private static void newGameCancels() throws Exception {
        Game g = game(Difficulty.EASY, 2, 6);
        g.roll();
        BoardPanel b = board(g);
        AtomicBoolean done = new AtomicBoolean();
        Move m = g.getLegalMoves().get(0);
        onEdt(() -> {
            b.animateMove(m, () -> done.set(true));
            b.setGame(game(Difficulty.EASY, 2, 6));
            return null;
        });
        check(!b.isAnimating(), "no animation after a new game");
        Thread.sleep(BoardPanel.STEP_MILLIS * 2L);
        check(!done.get(), "the old move was not made");
    }

    private static void framesPaint() throws Exception {
        Game g = game(Difficulty.EASY, 2, 6, 5);
        g.roll();
        g.move(g.getLegalMoves().get(0));
        g.roll();
        Move m = g.getLegalMoves().get(0);
        BoardPanel b = board(g);
        CountDownLatch end = new CountDownLatch(1);
        onEdt(() -> {
            b.animateMove(m, end::countDown);
            return null;
        });
        int frames = 0;
        while (end.getCount() > 0) {
            paint(b);
            if (b.isAnimating()) {
                check(!pawnBounds(b).containsKey(m.getPawn()), "the moving pawn is not in the clickable list");
            }
            frames++;
            Thread.sleep(20);
        }
        check(frames >= 5, "painted " + frames + " frames");
    }

    private static void noStepsRunsAtOnce() throws Exception {
        Game g = game(Difficulty.EASY, 2, 6);
        BoardPanel b = board(g);
        Pawn p = g.getCurrentPlayer().getPawns().get(0);
        AtomicBoolean done = new AtomicBoolean();
        onEdt(() -> {
            b.animateMove(new Move(p, 3, 3, false), () -> done.set(true));
            return null;
        });
        check(done.get(), "done ran at once");
        check(!b.isAnimating(), "no animation");
    }

    /** הבאג שנמצא בבדיקה: ברמה קשה עם 4 שחקנים, בחלון נמוך, כל השורות מתחת לקוביות קפצו. */
    private static void rowsStayWhenDiceAppear() throws Exception {
        Game g = game(Difficulty.HARD, 4, 6);
        List<Rectangle> before = new ArrayList<Rectangle>();
        List<Rectangle> after = new ArrayList<Rectangle>();
        onEdt(() -> {
            GameScreenPanel screen = new GameScreenPanel();
            screen.showGame(g);
            screen.setSize(876, 560); // החלון הכי קטן (900 × 640) בלי המסגרת
            layoutTree(screen);
            for (Component c : side(screen).getComponents()) {
                before.add(c.getBounds());
            }
            screen.showRoll(DiceRoll.withMultiplier(5, 4), "UltraBoost");
            screen.setHint("P1: בחרו כלי מסומן (15 צעדים)");
            screen.updatePlayers(g);
            layoutTree(screen);
            for (Component c : side(screen).getComponents()) {
                after.add(c.getBounds());
            }
            return null;
        });
        checkEq(before.size(), after.size(), "number of rows");
        for (int i = 0; i < before.size(); i++) {
            checkEq(before.get(i), after.get(i), "row " + i + " of the status panel");
        }
    }

    private static void onlyLogShrinks() throws Exception {
        Game g = game(Difficulty.HARD, 4, 6);
        List<Rectangle> tall = new ArrayList<Rectangle>();
        List<Rectangle> low = new ArrayList<Rectangle>();
        List<Boolean> isLog = new ArrayList<Boolean>();
        onEdt(() -> {
            GameScreenPanel screen = new GameScreenPanel();
            screen.showGame(g);
            screen.showRoll(DiceRoll.withMultiplier(5, 4), "UltraBoost");
            for (int h : Arrays.asList(800, 560)) {
                screen.setSize(1256, h);
                layoutTree(screen);
                for (Component c : side(screen).getComponents()) {
                    (h == 800 ? tall : low).add(c.getBounds());
                    if (h == 800) {
                        isLog.add(c instanceof JScrollPane);
                    }
                }
            }
            return null;
        });
        for (int i = 0; i < tall.size(); i++) {
            if (isLog.get(i)) {
                check(low.get(i).height < tall.get(i).height, "the log is shorter in the low window");
            } else {
                checkEq(tall.get(i).height, low.get(i).height, "height of row " + i);
            }
        }
    }
}
