package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import Controller.MainController;
import Model.AdminAccount;
import Model.Board;
import Model.BoardBuilder;
import Model.DiceRoll;
import Model.Difficulty;
import Model.Game;
import Model.GamePhase;
import Model.GameSetupValidator;
import Model.HistoryRepository;
import Model.Pawn;
import Model.Player;
import Model.PlayerColor;
import Model.QuestionRepository;
import Model.Square;
import Model.SquareKind;

/**
 * JUnit 5 tests of the game screen (Exercise 7): JU-W56 to JU-W64. No window is shown; where the
 * animations or the keyboard matter, the screen only says that it is showing.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
@Timeout(value = 20, unit = TimeUnit.SECONDS)
class GameScreenTest {

    private static final int[][] SIZES = {{876, 560}, {900, 612}, {1366, 700}, {1440, 900}, {1920, 1080}, {900, 1300}};

    @TempDir
    Path dir;
    private boolean animate;

    @BeforeEach
    void remember() {
        animate = SurpriseDialog.animate;
    }

    @AfterEach
    void putBack() {
        SurpriseDialog.animate = animate;
    }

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

    private static Game game(Difficulty d, int... rolls) {
        int[] i = {0};
        return new Game(BoardBuilder.build(d, new Random(7)), Arrays.asList(new Player("נור", PlayerColor.GREEN, 0),
                new Player("נור 2", PlayerColor.RED, 1)), () -> rolls[i[0]++ % rolls.length], System::currentTimeMillis);
    }

    private static void paint(Component c) {
        Graphics2D g = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_ARGB).createGraphics();
        c.paint(g);
        g.dispose();
    }

    private static <T> T part(GameScreenPanel screen, Class<T> type, int which) {
        List<T> found = new ArrayList<T>();
        for (Component c : screen.getComponents()) {
            if (type.isInstance(c)) {
                found.add(type.cast(c));
            }
        }
        return found.get(which);
    }

    private static Controller.GameController controllerOf(MainController main) throws Exception {
        java.lang.reflect.Field f = MainController.class.getDeclaredField("gameController");
        f.setAccessible(true);
        return (Controller.GameController) f.get(main);
    }

    /** A screen that says that it is showing, so the dice really roll. */
    private static GameScreenPanel showing(Game game) {
        GameScreenPanel screen = new GameScreenPanel() {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isShowing() {
                return true;
            }
        };
        screen.setSize(1366, 700);
        screen.doLayout();
        screen.showGame(game);
        return screen;
    }

    @Test
    @DisplayName("JU-W56 NFR-17: in every window size the board is in the middle, and all the parts are seen whole")
    void everythingFits() throws Exception {
        onEdt(() -> {
            GameScreenPanel screen = new GameScreenPanel();
            screen.showGame(game(Difficulty.HARD, 6));
            for (int[] size : SIZES) {
                screen.setSize(size[0], size[1]);
                screen.doLayout();
                paint(screen);
                String where = size[0] + "x" + size[1];
                Rectangle board = screen.getBoardPanel().getBounds();
                assertTrue(Math.abs(board.getCenterX() - size[0] / 2.0) <= 1, "the board is in the middle, " + where);
                List<Rectangle> parts = new ArrayList<Rectangle>();
                for (Component c : screen.getComponents()) {
                    Rectangle r = c.getBounds();
                    if (c instanceof Plaque) {
                        r.grow(-Plaque.AROUND, -Plaque.AROUND); // only its shadow is there
                    } else if (c instanceof DiceTray || c instanceof ClockFace) {
                        int around = c instanceof DiceTray ? (int) (r.width * (1 - 1 / (1 + 2 * DiceTray.AROUND)) / 2)
                                : (int) (r.width * (1 - 1 / DiceTray.PICTURE) / 2);
                        r.grow(-around - 1, -around - 1);
                    }
                    String what = c.getClass().getSimpleName() + " " + r + " in " + where;
                    assertTrue(r.width > 25 && r.height > 25, what);
                    assertTrue(new Rectangle(0, 0, size[0], size[1]).contains(r), what);
                    for (Rectangle other : parts) {
                        assertFalse(other.intersects(r), what + " is over " + other);
                    }
                    parts.add(r);
                }
            }
            return null;
        });
    }

    @Test
    @DisplayName("JU-W57: names get a tag only where a player is meant, and the longest name wins")
    void names() {
        List<Player> players = Arrays.asList(new Player("נור", PlayerColor.GREEN, 0), new Player("נור 2", PlayerColor.RED, 1),
                new Player("6", PlayerColor.BLUE, 2), new Player("כלי", PlayerColor.YELLOW, 3));
        assertEquals("נור", MovesPanel.nameAt("נור הטיל 6", 0, players).getName());
        assertEquals("נור 2", MovesPanel.nameAt("נור 2 הטיל 6", 0, players).getName());
        assertNull(MovesPanel.nameAt("נור הטיל 6", 9, players), "the 6 of the die is not the player 6");
        assertNull(MovesPanel.nameAt("נורית הטילה", 0, players), "a part of a word is not a name");
        assertEquals("נור", MovesPanel.nameAt("6 אכל כלי של נור, והוא חזר לטירה.", 13, players).getName());
        assertNull(MovesPanel.nameAt("6 אכל כלי של נור, והוא חזר לטירה.", 6, players), "the word כלי inside a line");
        assertEquals("נור 2", MovesPanel.nameAt("יצא 6: נור 2 מטיל שוב.", 7, players).getName());
        assertNull(MovesPanel.nameAt("יצא 6: נור 2 מטיל שוב.", 4, players));
    }

    @Test
    @DisplayName("JU-W58 FR-15: every throw of a die ends with its result on the upper side")
    void upperSide() {
        // the direction of every side on the die itself: x, y, z
        double[][] sides = {{0, 0, 1}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, 0, -1}};
        for (int value = 1; value <= 6; value++) {
            for (double turned : new double[] {-.4, 0, .4}) {
                double[] m = DieArt.resting(value, turned);
                double up = m[6] * sides[value - 1][0] + m[7] * sides[value - 1][1] + m[8] * sides[value - 1][2];
                assertEquals(1, up, 1e-9, "value " + value);
            }
        }
        // the end of a throw is the same picture as a die that lies still
        for (int value = 1; value <= 6; value++) {
            BufferedImage[] images = new BufferedImage[2];
            for (int i = 0; i < 2; i++) {
                images[i] = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = images[i].createGraphics();
                DieArt.Throw thrown = new DieArt.Throw(value, 40 + 30 * value, new Random(value));
                thrown.paint(g, 100, 100, 40, DieArt.Style.STEPS, i == 0 ? 1 : 5);
                g.dispose();
            }
            assertEquals(images[0].getRGB(100, 80), images[1].getRGB(100, 80));
            assertTrue(images[0].getRGB(100, 90) >>> 24 == 255, "the die is there");
        }
    }

    @Test
    @DisplayName("JU-W59 NFR-03: while the dice roll, the screen keeps the result, the next turn and the marks for later")
    void waitsForTheDice() throws Exception {
        SurpriseDialog.animate = true;
        Game game = game(Difficulty.EASY, 3);
        GameScreenPanel screen = onEdt(() -> showing(game));
        long start = System.nanoTime();
        onEdt(() -> {
            screen.setRollEnabled(true);
            game.roll(); // 3 with all the pawns in the castle: the turn passes at once
            screen.showRoll(DiceRoll.stepOnly(3));
            screen.appendLog("נור הטיל 3 ואין מהלך חוקי – התור עובר.");
            screen.showTurn(game.getCurrentPlayer());
            screen.setRollEnabled(true);
            assertEquals(0, part(screen, MovesPanel.class, 0).getEvents().size(), "no result before the die lands");
            assertEquals("נור", part(screen, Plaque.class, 0).getWord());
            assertFalse(screen.getRollButton().isEnabled(), "no second roll in the middle of a roll");
            return null;
        });
        long saw = 0;
        long landed = 0;
        while (!onEdt(() -> screen.getRollButton().isEnabled())) {
            boolean result = onEdt(() -> part(screen, MovesPanel.class, 0).getEvents().size() == 1);
            boolean old = onEdt(() -> part(screen, Plaque.class, 0).getWord().equals("נור"));
            saw += result && old ? 1 : 0;
            landed = landed == 0 && result ? (System.nanoTime() - start) / 1_000_000 : landed;
            Thread.sleep(20);
        }
        long took = (System.nanoTime() - start) / 1_000_000;
        assertTrue(landed < 1000, "NFR-03: the result is shown in a second, and it took " + landed + " ms");
        assertTrue(saw > 5, "the result is seen for a moment before the turn changes");
        assertEquals("נור 2", onEdt(() -> part(screen, Plaque.class, 0).getWord()));
        assertEquals(PlayerColor.RED, onEdt(() -> part(screen, DiceTray.class, 0).getPlayer()));
        assertTrue(took >= DiceTray.ROLL_MILLIS && took < 3000, took + " ms");
    }

    @Test
    @DisplayName("JU-W60: with the animations off, everything is shown at once; a new game forgets the old roll")
    void noAnimations() throws Exception {
        onEdt(() -> {
            SurpriseDialog.animate = false;
            GameScreenPanel screen = showing(game(Difficulty.HARD, 3));
            screen.showRoll(DiceRoll.withMultiplier(3, 4));
            screen.appendLog("נור הטיל 9");
            assertEquals(Arrays.asList("נור הטיל 9"), part(screen, MovesPanel.class, 0).getEvents());
            SurpriseDialog.animate = true;
            screen.showRoll(DiceRoll.withMultiplier(3, 4));
            screen.appendLog("old");
            screen.showGame(game(Difficulty.EASY, 6));
            screen.appendLog("new");
            assertEquals(Arrays.asList("new"), part(screen, MovesPanel.class, 0).getEvents());
            assertFalse(part(screen, DiceTray.class, 0).isRolling());
            return null;
        });
    }

    @Test
    @DisplayName("JU-W64: while the dice are off, Java has no other button to give the keyboard to, so Space never opens the exit")
    void keyboardStaysOnTheDice() throws Exception {
        onEdt(() -> {
            SurpriseDialog.animate = false;
            MainFrame frame = new MainFrame() {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isVisible() {
                    return isDisplayable();
                }

                @Override
                public boolean isShowing() {
                    return isDisplayable();
                }
            };
            frame.addNotify(); // the window is made but not shown, and Java looks for the next button as in a real one
            GameScreenPanel screen = frame.getGamePanel();
            screen.showGame(game(Difficulty.HARD, 3));
            frame.showCard(MainFrame.GAME);
            JButton dice = screen.getRollButton();
            screen.setRollEnabled(true);
            assertSame(dice, frame.getFocusTraversalPolicy().getComponentAfter(frame, dice), "only the dice take the keyboard");
            screen.setRollEnabled(false);
            assertNull(frame.getFocusTraversalPolicy().getComponentAfter(frame, dice), "in the middle of a roll");
            frame.dispose();
            return null;
        });
    }

    @Test
    @DisplayName("JU-W61 FR-14: in a real game the roll and its move are one event, and the newest event is first")
    void rollAndMove() throws Exception {
        MainFrame[] frame = new MainFrame[1];
        MainController main = onEdt(() -> {
            frame[0] = new MainFrame();
            MainController m = new MainController(frame[0],
                    new HistoryRepository(dir.resolve(HistoryRepository.DEFAULT_FILE).toFile()),
                    new QuestionRepository(dir.resolve(QuestionRepository.DEFAULT_FILE).toFile()),
                    new AdminAccount(dir.resolve(AdminAccount.DEFAULT_FILE).toFile()));
            java.lang.reflect.Method bind = Controller.GameController.class.getDeclaredMethod("bind");
            bind.setAccessible(true); // the buttons are connected when the window opens, and here it does not
            bind.invoke(controllerOf(m));
            m.startGame(GameSetupValidator.validate(2, Difficulty.EASY, Arrays.asList("Ann", "Ben"),
                    Arrays.asList(PlayerColor.RED, PlayerColor.BLUE)).getSettings());
            return m;
        });
        assertNotNull(main);
        GameScreenPanel screen = frame[0].getGamePanel();
        BoardPanel board = screen.getBoardPanel();
        List<String> events = part(screen, MovesPanel.class, 0).getEvents();
        // a pawn that is still in the castle is pressed after every roll, so only a 6 moves it
        for (int i = 0; i < 400 && !events.get(0).startsWith("יצא 6: "); i++) {
            onEdt(() -> {
                board.setSize(640, 640);
                screen.getRollButton().doClick(0);
                paint(board);
                for (PlayerColor c : new PlayerColor[] {PlayerColor.RED, PlayerColor.BLUE}) {
                    java.awt.Point p = board.baseSlotCenter(c, 0);
                    board.dispatchEvent(new MouseEvent(board, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK,
                            p.x, p.y, 1, false, MouseEvent.BUTTON1));
                }
                return null;
            });
            while (onEdt(board::isAnimating)) {
                Thread.sleep(10);
            }
        }
        String who = events.get(0).contains("Ann") ? "Ann" : "Ben";
        assertEquals("יצא 6: " + who + " מטיל שוב.", events.get(0));
        assertEquals(who + " הטיל 6 והוציא כלי מהטירה.", events.get(1));
        assertEquals("המשחק התחיל ברמה קל. יוצאים מהטירה ב-6.", events.get(events.size() - 1));
        onEdt(() -> {
            controllerOf(main).stop();
            frame[0].dispose();
            return null;
        });
    }

    @Test
    @DisplayName("JU-W62: the mouse over every special square explains it, and over a regular square there is nothing")
    void explanations() throws Exception {
        onEdt(() -> {
            Board model = BoardBuilder.build(Difficulty.HARD, new Random(7));
            BoardPanel board = new BoardPanel();
            board.setSize(900, 900);
            board.setGame(new Game(model, Arrays.asList(new Player("A", PlayerColor.RED, 0), new Player("B", PlayerColor.BLUE, 1)),
                    () -> 6, System::currentTimeMillis));
            BoardArt art = new BoardArt(model, new ArrayList<Player>(), 0, 0, 900);
            Set<SquareKind> seen = EnumSet.noneOf(SquareKind.class);
            for (Square s : model.getSquares()) {
                Rectangle2D r = art.square(s.getPosition());
                String text = board.getToolTipText(new MouseEvent(board, MouseEvent.MOUSE_MOVED, 0, 0, (int) r.getCenterX(),
                        (int) r.getCenterY(), 0, false));
                boolean plain = s.getKind() == SquareKind.REGULAR || s.getKind() == SquareKind.FINISH;
                assertEquals(plain, text == null, s.getKind() + " " + s.getPosition());
                seen.add(s.getKind());
            }
            assertEquals(EnumSet.allOf(SquareKind.class), seen);
            return null;
        });
    }

    @Test
    @DisplayName("JU-W63 FR-23: before the die lands no pawn can be pressed; after it a pawn that cannot move gets an explanation")
    void heldAndExplained() throws Exception {
        onEdt(() -> {
            Game game = game(Difficulty.EASY, 6);
            BoardPanel board = new BoardPanel();
            List<Pawn> pressed = new ArrayList<Pawn>();
            board.setSize(640, 640);
            board.setGame(game);
            board.setPawnClickListener(pressed::add);
            game.roll();
            assertEquals(GamePhase.MOVE, game.getPhase());
            Pawn pawn = game.getCurrentPlayer().getPawns().get(0);
            for (boolean held : new boolean[] {true, false}) {
                board.setHeld(held);
                paint(board);
                java.awt.Point p = board.baseSlotCenter(pawn.getColor(), 0);
                board.dispatchEvent(new MouseEvent(board, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, p.x, p.y, 1,
                        false, MouseEvent.BUTTON1));
                assertEquals(held ? 0 : 1, pressed.size());
            }
            board.showNote(pawn, "יוצאים מהטירה רק ב-6");
            paint(board);
            assertEquals("יוצאים מהטירה רק ב-6", board.getNote());
            board.animateMove(game.legalMoveFor(pawn), () -> { });
            assertNull(board.getNote(), "the explanation goes away when a pawn moves");
            board.setGame(null);
            return null;
        });
    }
}
