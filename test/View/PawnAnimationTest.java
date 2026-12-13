package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.Path;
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
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import Controller.GameController;
import Controller.MainController;

import Model.AdminAccount;
import Model.BoardBuilder;
import Model.DiceRoll;
import Model.Die;
import Model.Difficulty;
import Model.Game;
import Model.GamePhase;
import Model.GameSetupValidator;
import Model.HistoryRepository;
import Model.Move;
import Model.Pawn;
import Model.Player;
import Model.PlayerColor;
import Model.QuestionRepository;

/**
 * בדיקות יחידה ב-JUnit 5 לתנועת הכלי משבצת אחרי משבצת (US-12, FR-28) ב-{@link BoardPanel}, ולתיקון
 * מסך המשחק שבו שורות המצב קפצו בחלון נמוך ({@link GameScreenPanel}), וליציאה מהמשחק בזמן שכלי זז
 * ({@link MainController}, הערה של נימר על PR #34) – מטלה 6, סעיף 2c: JU-M01 עד JU-M17.
 * <p>
 * המחלקה יושבת ב-{@code test/View} ולא ב-{@code test/Model}, כי היא בודקת מחלקות של המסך ומשתמשת בזמני
 * הצעד של {@link BoardPanel}, שהם package-private.
 * <p>
 * האנימציה רצה ב-Swing Timer, ולכן כל פעולה על הלוח נעשית בתהליכון של Swing (EDT), והבדיקה מחכה לסוף
 * המהלך עם CountDownLatch. כל בדיקה כותבת לדוח של JUnit את הערך שמדדה ({@code actual}), לטבלת התוצאות
 * של המטלה. בדיקה שנתקעת נכשלת אחרי 10 שניות במקום לעצור את הבנייה.
 *
 * @author Mohamed Shini (Zebra) – Iteration 3, US-12
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class PawnAnimationTest {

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

    private static void paint(BoardPanel b) {
        BufferedImage img = new BufferedImage(640, 640, BufferedImage.TYPE_INT_ARGB);
        b.paint(img.createGraphics());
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
            b.dispatchEvent(new MouseEvent(b, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0,
                    (int) r.getCenterX(), (int) r.getCenterY(), 1, false, MouseEvent.BUTTON1));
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

    // ---------------------------------------------------------------- זמן הצעד

    @Test
    @DisplayName("JU-M01 FR-28: no step is longer than 0.3 seconds, for 1 to 100 steps")
    void neverOverMax(TestReporter report) {
        int min = Integer.MAX_VALUE;
        int max = 0;
        for (int steps = 1; steps <= 100; steps++) {
            int ms = BoardPanel.stepMillis(steps);
            assertTrue(ms > 0 && ms <= 300, steps + " steps: " + ms + " ms a step");
            min = Math.min(min, ms);
            max = Math.max(max, ms);
        }
        report.publishEntry("actual", "min " + min + " ms, max " + max + " ms");
    }

    @Test
    @DisplayName("JU-M02 FR-28: a short move uses the normal step of 180 ms")
    void shortMoveNormalStep(TestReporter report) {
        assertEquals(180, BoardPanel.stepMillis(1), "1 step");
        assertEquals(180, BoardPanel.stepMillis(6), "6 steps");
        assertEquals(180, BoardPanel.stepMillis(13), "13 steps");
        report.publishEntry("actual", BoardPanel.stepMillis(1) + " / " + BoardPanel.stepMillis(6) + " / "
                + BoardPanel.stepMillis(13) + " ms");
    }

    @Test
    @DisplayName("JU-M03 FR-28: a long move (UltraBoost, 30 steps) takes at most 2.4 seconds")
    void longMoveCapped(TestReporter report) {
        int steps = 6 * (6 - 1); // UltraBoost: 6 × (6 − 1)
        int total = BoardPanel.stepMillis(steps) * steps;
        assertTrue(total <= BoardPanel.MAX_TOTAL_MILLIS, "30 steps take " + total + " ms");
        assertEquals(80, BoardPanel.stepMillis(steps), "30 steps");
        report.publishEntry("actual", BoardPanel.stepMillis(steps) + " ms a step, " + total + " ms in all");
    }

    @Test
    @DisplayName("JU-M04 FR-28: a very long move keeps each step at least 60 ms")
    void stepHasFloor(TestReporter report) {
        assertEquals(BoardPanel.MIN_STEP_MILLIS, BoardPanel.stepMillis(1000), "1000 steps");
        report.publishEntry("actual", BoardPanel.stepMillis(1000) + " ms");
    }

    @Test
    @DisplayName("JU-M05 FR-28: zero steps take no time")
    void zeroSteps(TestReporter report) {
        assertEquals(0, BoardPanel.stepMillis(0), "0 steps");
        assertEquals(0, BoardPanel.stepMillis(-3), "negative steps");
        report.publishEntry("actual", BoardPanel.stepMillis(0) + " / " + BoardPanel.stepMillis(-3) + " ms");
    }

    // ---------------------------------------------------------------- האנימציה

    @Test
    @DisplayName("JU-M06 FR-28: the move starts an animation and does not finish at once")
    void startsAnimation(TestReporter report) throws Exception {
        Game g = game(Difficulty.EASY, 2, 6);
        g.roll();
        BoardPanel b = board(g);
        AtomicBoolean done = new AtomicBoolean();
        Move m = g.getLegalMoves().get(0);
        onEdt(() -> {
            b.animateMove(m, () -> done.set(true));
            return null;
        });
        assertTrue(b.isAnimating(), "animating right after the click");
        assertFalse(done.get(), "the move did not finish at once");
        report.publishEntry("actual", "animating=" + b.isAnimating() + ", done=" + done.get());
    }

    @Test
    @DisplayName("JU-M07 NFR-06: the model does not change while the pawn moves (view only)")
    void modelUntouched(TestReporter report) throws Exception {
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
        assertTrue(m.getPawn().isInBase(), "the pawn is still in the base in the model, half way");
        assertEquals(GamePhase.MOVE, g.getPhase(), "phase while moving");
        report.publishEntry("actual", "inBase=" + m.getPawn().isInBase() + ", phase=" + g.getPhase());
        assertTrue(end.await(2, TimeUnit.SECONDS), "the move ended");
        assertTrue(m.getPawn().isInBase(), "the board does not make the move itself; the controller does");
    }

    @Test
    @DisplayName("JU-M08 FR-28: the move ends after all its steps, square by square")
    void endsAfterAllSteps(TestReporter report) throws Exception {
        Game g = game(Difficulty.EASY, 2, 6, 4);
        g.roll();
        g.move(g.getLegalMoves().get(0)); // out of the base; 6 gives another roll
        g.roll();                          // 4
        Move m = g.getLegalMoves().get(0);
        assertEquals(4, m.getTo() - m.getFrom(), "steps of the move");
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
        assertTrue(end.await(3, TimeUnit.SECONDS), "the move ended");
        long took = (System.nanoTime() - start) / 1_000_000L;
        assertTrue(took >= 4L * BoardPanel.STEP_MILLIS, "4 steps took " + took + " ms, less than 4 × 180");
        assertFalse(b.isAnimating(), "no animation after the end");
        assertEquals(4, m.getPawn().getPathIndex(), "the pawn is on its target square");
        report.publishEntry("actual", took + " ms, square " + m.getPawn().getPathIndex());
    }

    @Test
    @DisplayName("JU-M09 FR-28: clicks on pawns are ignored while a pawn moves")
    void clicksIgnored(TestReporter report) throws Exception {
        Game g = game(Difficulty.EASY, 2, 6);
        g.roll();
        BoardPanel b = board(g);
        AtomicInteger clicks = new AtomicInteger();
        onEdt(() -> {
            b.setPawnClickListener(p -> clicks.incrementAndGet());
            paint(b);
            return null;
        });
        Pawn other = g.getCurrentPlayer().getPawns().get(1);
        click(b, other);
        assertEquals(1, clicks.get(), "a click reaches the controller when nothing moves");

        Move m = g.legalMoveFor(g.getCurrentPlayer().getPawns().get(0));
        onEdt(() -> {
            b.animateMove(m, () -> { });
            return null;
        });
        click(b, other);
        assertEquals(1, clicks.get(), "the click while moving was ignored");
        report.publishEntry("actual", "clicks=" + clicks.get());
    }

    @Test
    @DisplayName("JU-M10 a new game during the animation cancels it, and the move is not made")
    void newGameCancels(TestReporter report) throws Exception {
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
        assertFalse(b.isAnimating(), "no animation after a new game");
        Thread.sleep(BoardPanel.STEP_MILLIS * 2L);
        assertFalse(done.get(), "the old move was not made");
        report.publishEntry("actual", "animating=" + b.isAnimating() + ", done=" + done.get());
    }

    @Test
    @DisplayName("JU-M11 every frame paints, and the moving pawn cannot be clicked")
    void framesPaint(TestReporter report) throws Exception {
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
            boolean clickable = onEdt(() -> {
                paint(b);
                return b.isAnimating() && pawnBounds(b).containsKey(m.getPawn());
            });
            assertFalse(clickable, "the moving pawn is not in the clickable list");
            frames++;
            Thread.sleep(20);
        }
        assertTrue(frames >= 5, "painted " + frames + " frames");
        report.publishEntry("actual", frames + " frames, the moving pawn was never clickable");
    }

    @Test
    @DisplayName("JU-M12 a move with no squares to pass runs at once, with no animation")
    void noStepsRunsAtOnce(TestReporter report) throws Exception {
        Game g = game(Difficulty.EASY, 2, 6);
        BoardPanel b = board(g);
        Pawn p = g.getCurrentPlayer().getPawns().get(0);
        AtomicBoolean done = new AtomicBoolean();
        onEdt(() -> {
            b.animateMove(new Move(p, 3, 3, false), () -> done.set(true));
            return null;
        });
        assertTrue(done.get(), "done ran at once");
        assertFalse(b.isAnimating(), "no animation");
        report.publishEntry("actual", "done=" + done.get() + ", animating=" + b.isAnimating());
    }

    // ---------------------------------------------------------------- מסך המשחק

    /** הבאג שנמצא בבדיקה: ברמה קשה עם 4 שחקנים, בחלון נמוך, כל השורות מתחת לקוביות קפצו. */
    @Test
    @DisplayName("JU-M13 in a low window the status rows stay in place when dice appear")
    void rowsStayWhenDiceAppear(TestReporter report) throws Exception {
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
        assertEquals(before.size(), after.size(), "number of rows");
        for (int i = 0; i < before.size(); i++) {
            assertEquals(before.get(i), after.get(i), "row " + i + " of the status panel");
        }
        report.publishEntry("actual", "dice row " + before.get(4).height + " -> " + after.get(4).height
                + " px, all " + before.size() + " rows in place");
    }

    @Test
    @DisplayName("JU-M14 in a lower window only the action log gets shorter")
    void onlyLogShrinks(TestReporter report) throws Exception {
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
        String log = "";
        for (int i = 0; i < tall.size(); i++) {
            if (isLog.get(i)) {
                assertTrue(low.get(i).height < tall.get(i).height, "the log is shorter in the low window");
                log = tall.get(i).height + " -> " + low.get(i).height + " px";
            } else {
                assertEquals(tall.get(i).height, low.get(i).height, "height of row " + i);
            }
        }
        report.publishEntry("actual", "log " + log + ", other rows unchanged");
    }

    // ---------------------------------------------------------------- יציאה בזמן שכלי זז

    @TempDir
    Path dir;

    /**
     * התוכנה האמיתית בלי להציג את החלון: {@link MainController} עם משחק קל פעיל של 2 שחקנים. התנועה
     * מתחילה ישר בלוח, כמו אחרי לחיצה על כלי; המודל לא משתנה, כי הבדיקות כאן הן על כפתורי היציאה.
     */
    private final class App {
        MainFrame frame;
        MainController main;

        BoardPanel board() {
            return frame.getGamePanel().getBoardPanel();
        }

        /** @return נספר לאפס כשהכלי נוחת */
        CountDownLatch startMove(int squares) throws Exception {
            CountDownLatch landed = new CountDownLatch(1);
            onEdt(() -> {
                Field f = BoardPanel.class.getDeclaredField("game");
                f.setAccessible(true);
                Pawn p = ((Game) f.get(board())).getCurrentPlayer().getPawns().get(0);
                board().animateMove(new Move(p, 0, squares, false), landed::countDown);
                return null;
            });
            return landed;
        }

        /** עוצר את המשחק ואת השעון שלו, וסוגר את החלון (שלא הוצג). */
        void close() throws Exception {
            onEdt(() -> {
                Field f = MainController.class.getDeclaredField("gameController");
                f.setAccessible(true);
                ((GameController) f.get(main)).stop();
                board().setGame(null);
                frame.dispose();
                return null;
            });
        }
    }

    private App startApp() throws Exception {
        App app = new App();
        onEdt(() -> {
            app.frame = new MainFrame();
            app.main = new MainController(app.frame,
                    new HistoryRepository(dir.resolve(HistoryRepository.DEFAULT_FILE).toFile()),
                    new QuestionRepository(dir.resolve(QuestionRepository.DEFAULT_FILE).toFile()),
                    new AdminAccount(dir.resolve(AdminAccount.DEFAULT_FILE).toFile()));
            app.main.startGame(GameSetupValidator.validate(2, Difficulty.EASY, Arrays.asList("Ann", "Ben"),
                    Arrays.asList(PlayerColor.RED, PlayerColor.BLUE)).getSettings());
            return null;
        });
        assertEquals(MainFrame.GAME, app.frame.getCurrentCard(), "the game screen is shown");
        return app;
    }

    /**
     * מחכה עד waitMillis לחלון שאלה (JDialog) פתוח. אם נפתח, סוגר אותו ב"המשך לשחק", ואף פעם לא ב"סגור",
     * שהיה סוגר את כל התוכנה ואת הבדיקות איתה.
     *
     * @return הכותרת של החלון שנפתח, או null אם לא נפתח חלון
     */
    private static String answerKeepPlaying(long waitMillis) throws Exception {
        long deadline = System.currentTimeMillis() + waitMillis;
        while (true) {
            String title = onEdt(() -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof JDialog && w.isShowing()) {
                        JDialog d = (JDialog) w;
                        AbstractButton keep = findButton(d, "המשך לשחק");
                        if (keep != null) {
                            keep.doClick(0);
                        } else {
                            d.dispose();
                        }
                        return d.getTitle();
                    }
                }
                return null;
            });
            if (title != null || System.currentTimeMillis() >= deadline) {
                return title;
            }
            Thread.sleep(10);
        }
    }

    private static AbstractButton findButton(Container c, String text) {
        for (Component k : c.getComponents()) {
            if (k instanceof AbstractButton && text.equals(((AbstractButton) k).getText())) {
                return (AbstractButton) k;
            }
            if (k instanceof Container) {
                AbstractButton b = findButton((Container) k, text);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }

    @Test
    @DisplayName("JU-M15 FR-28: \"exit to menu\" does nothing while a pawn moves, so no window opens over it")
    void exitIgnoredWhileMoving(TestReporter report) throws Exception {
        App app = startApp();
        try {
            CountDownLatch landed = app.startMove(12); // 12 × 180 ms: still moving during the whole check
            SwingUtilities.invokeLater(app.main::requestLeaveGame);
            String dialog = answerKeepPlaying(300);
            boolean moving = onEdt(() -> app.board().isAnimating());
            assertNull(dialog, "no exit question while the pawn moves");
            assertTrue(moving, "the pawn is still moving");
            assertEquals(MainFrame.GAME, app.frame.getCurrentCard(), "still in the game");
            assertTrue(landed.await(5, TimeUnit.SECONDS), "the pawn landed");
            report.publishEntry("actual", "no window, the pawn kept moving and landed, still in the game");
        } finally {
            app.close();
        }
    }

    @Test
    @DisplayName("JU-M16 FR-28: the window's X does nothing while a pawn moves")
    void closeIgnoredWhileMoving(TestReporter report) throws Exception {
        App app = startApp();
        try {
            CountDownLatch landed = app.startMove(12);
            SwingUtilities.invokeLater(app.main::requestCloseWindow);
            String dialog = answerKeepPlaying(300);
            boolean moving = onEdt(() -> app.board().isAnimating());
            assertNull(dialog, "no close question while the pawn moves");
            assertTrue(moving, "the pawn is still moving");
            assertEquals(MainFrame.GAME, app.frame.getCurrentCard(), "still in the game");
            assertTrue(landed.await(5, TimeUnit.SECONDS), "the pawn landed");
            report.publishEntry("actual", "no window, the pawn kept moving and landed, still in the game");
        } finally {
            app.close();
        }
    }

    @Test
    @DisplayName("JU-M17 FR-02: once the pawn has landed, \"exit to menu\" asks again")
    void exitAsksAfterLanding(TestReporter report) throws Exception {
        App app = startApp();
        try {
            CountDownLatch landed = app.startMove(2);
            assertTrue(landed.await(5, TimeUnit.SECONDS), "the pawn landed");
            SwingUtilities.invokeLater(app.main::requestLeaveGame);
            String dialog = answerKeepPlaying(3000);
            assertEquals("יציאה מהמשחק", dialog, "the exit question opened");
            assertEquals(MainFrame.GAME, app.frame.getCurrentCard(), "\"keep playing\" stays in the game");
            report.publishEntry("actual", "window \"" + dialog + "\" opened; after \"המשך לשחק\" still in the game");
        } finally {
            app.close();
        }
    }
}
