package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import Controller.GameController;
import Controller.MainController;
import Model.AdminAccount;
import Model.BoardBuilder;
import Model.ComputerPlayer;
import Model.DefaultQuestions;
import Model.DiceSet;
import Model.Difficulty;
import Model.Game;
import Model.GameListener;
import Model.GamePhase;
import Model.GameRecord;
import Model.GameSetupValidator;
import Model.HistoryRepository;
import Model.Pawn;
import Model.Player;
import Model.PlayerColor;
import Model.QuestionDeck;
import Model.QuestionRepository;
import Model.RollResult;
import Model.SurpriseDeck;
import Model.SurpriseEvent;

/**
 * JUnit 5 tests of the game against the computer, the screens and the controllers (Exercise 7, bonus):
 * JU-M28 to JU-M34, and JU-M38 to JU-M40 with two and three computers. The real program
 * runs, but its main window is not shown.
 *
 * @author Mohamed Shini (Zebra) – Exercise 7
 */
@Timeout(value = 40, unit = TimeUnit.SECONDS)
class ComputerGameTest {

    @TempDir
    Path dir;
    private MainFrame frame;
    private MainController main;
    private GameController controller;
    private HistoryRepository history;

    // ------------------------------------------------------------------ help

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

    private static Object field(Object of, String name) throws Exception {
        Field f = of.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(of);
    }

    private static void setField(Object of, String name, Object value) throws Exception {
        Field f = of.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(of, value);
    }

    private static void call(Object of, String name, Class<?>[] types, Object... values) throws Exception {
        Method m = of.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            m.invoke(of, values);
        } catch (InvocationTargetException e) {
            throw new AssertionError(e.getCause());
        }
    }

    @BeforeEach
    void open() throws Exception {
        onEdt(() -> {
            frame = new MainFrame();
            history = new HistoryRepository(dir.resolve(HistoryRepository.DEFAULT_FILE).toFile());
            QuestionRepository questions = new QuestionRepository(dir.resolve(QuestionRepository.DEFAULT_FILE).toFile());
            questions.createIfMissing(DefaultQuestions.all());
            main = new MainController(frame, history, questions,
                    new AdminAccount(dir.resolve(AdminAccount.DEFAULT_FILE).toFile()));
            controller = (GameController) field(main, "gameController");
            frame.getGamePanel().getBoardPanel().setFastPawns(true);
            call(controller, "bind", new Class<?>[0]);
            call(field(main, "setupController"), "bind", new Class<?>[0]);
            call(controller, "setInstantComputer", new Class<?>[]{boolean.class}, true);
            return null;
        });
    }

    @AfterEach
    void close() throws Exception {
        onEdt(() -> {
            controller.stop();
            frame.getGamePanel().getBoardPanel().setGame(null);
            frame.dispose();
            return null;
        });
    }

    private Game game() throws Exception {
        return (Game) field(controller, "game");
    }

    /** Puts a game of our own in the running program, so its dice and pieces are known. */
    private void use(Game g, Difficulty level) throws Exception {
        controller.stop();
        setField(controller, "game", g);
        setField(controller, "computer", new ComputerPlayer(level, new Random(3)));
        g.addListener(controller);
        frame.getGamePanel().showGame(g);
        frame.showCard(MainFrame.GAME);
    }

    private static List<Player> players(boolean firstIsComputer) {
        return Arrays.asList(new Player("Dana", PlayerColor.RED, 0, firstIsComputer),
                new Player(ComputerPlayer.NAME, PlayerColor.BLUE, 1, true));
    }

    private void wake() throws Exception {
        onEdt(() -> {
            call(controller, "wakeComputer", new Class<?>[0]);
            return null;
        });
    }

    private static void put(Pawn p, int at) throws Exception {
        Method m = Pawn.class.getDeclaredMethod("setPathIndex", int.class);
        m.setAccessible(true);
        m.invoke(p, at);
    }

    /** Waits until the condition is true, for up to 15 seconds. */
    private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
        long end = System.currentTimeMillis() + 15000;
        while (!onEdt(condition)) {
            assertTrue(System.currentTimeMillis() < end, "waited for: " + what);
            Thread.sleep(5);
        }
    }

    private static void layOut(Container c) {
        c.doLayout();
        for (Component k : c.getComponents()) {
            if (k instanceof Container) {
                layOut((Container) k);
            }
        }
    }

    private static AbstractButton button(Container c, String text) {
        for (Component k : c.getComponents()) {
            if (k instanceof AbstractButton && text.equals(((AbstractButton) k).getText())) {
                return (AbstractButton) k;
            }
            AbstractButton b = k instanceof Container ? button((Container) k, text) : null;
            if (b != null) {
                return b;
            }
        }
        return null;
    }

    private static JDialog openWindow() {
        for (Window w : Window.getWindows()) {
            if (w instanceof JDialog && w.isShowing()) {
                return (JDialog) w;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private JTextField nameField(int i) throws Exception {
        return ((List<JTextField>) field(frame.getSetupPanel(), "nameFields")).get(i);
    }

    // ------------------------------------------------------------------ the setup page

    @Test
    @DisplayName("JU-M28 setup: against the computer the second name is locked, and a typed name comes back after it")
    void setupPage() throws Exception {
        onEdt(() -> {
            GameSetupPanel setup = frame.getSetupPanel();
            setup.reset();
            JComboBox<?> count = (JComboBox<?>) field(setup, "playerCountBox");
            nameField(1).setText("Ben");
            button(setup, "נגד המחשב").doClick(0);
            assertTrue(setup.isAgainstComputer());
            assertEquals(2, setup.getPlayerCount());
            assertEquals(ComputerPlayer.NAME, nameField(1).getText());
            assertFalse(nameField(1).isEnabled());
            count.setSelectedItem(3);
            assertFalse(setup.isAgainstComputer());
            assertEquals("Ben", nameField(1).getText());
            assertTrue(nameField(1).isEnabled());
            button(setup, "נגד המחשב").doClick(0);
            setup.reset();
            assertFalse(setup.isAgainstComputer());
            assertEquals("", nameField(1).getText());
            assertTrue(nameField(1).isEnabled());
            return null;
        });
    }

    @Test
    @DisplayName("JU-M29 setup: the start button starts a game against the computer on each of the three levels")
    void startsOnEveryLevel() throws Exception {
        for (Difficulty d : Difficulty.values()) {
            onEdt(() -> {
                GameSetupPanel setup = frame.getSetupPanel();
                main.showSetup();
                button(setup, "נגד המחשב").doClick(0);
                nameField(0).setText("Dana");
                ((AbstractButton) ((java.util.Map<?, ?>) field(setup, "difficultyButtons")).get(d)).doClick(0);
                setup.getStartButton().doClick(0);
                assertEquals(MainFrame.GAME, frame.getCurrentCard());
                assertEquals(d, game().getBoard().getDifficulty());
                assertFalse(game().getPlayers().get(0).isComputer());
                assertTrue(game().getPlayers().get(1).isComputer());
                assertTrue(frame.getGamePanel().getRollButton().isEnabled(), "the player starts");
                return null;
            });
        }
    }

    @Test
    @DisplayName("JU-M34 setup: with the new choice every field still has its full size, in a low window and a high one")
    void setupFits() throws Exception {
        onEdt(() -> {
            for (int[] size : new int[][]{{900, 640}, {1280, 760}, {1920, 1080}}) {
                GameSetupPanel setup = new GameSetupPanel();
                setup.setSize(size[0], size[1]);
                for (int i = 0; i < 3; i++) { // the sizes of the form follow the height of the page
                    layOut(setup);
                }
                String where = size[0] + "x" + size[1];
                List<?> sliders = (List<?>) field(setup, "colorSliders");
                for (Object part : new Object[]{sliders.get(0), sliders.get(1), field(setup, "levels"),
                        field(setup, "countRow")}) { // the row has all six choices
                    Component c = (Component) part;
                    String actual = where + ": " + c.getClass().getSimpleName() + " " + c.getSize();
                    assertTrue(c.getWidth() >= c.getPreferredSize().width, actual);
                    assertTrue(c.getHeight() >= c.getPreferredSize().height, actual);
                }
            }
            return null;
        });
    }

    // ------------------------------------------------------------------ the turns

    @Test
    @DisplayName("JU-M30 in the turn of the computer the dice are locked, it plays alone, and the turn comes back")
    void turns() throws Exception {
        List<String> rolls = new ArrayList<String>();
        onEdt(() -> {
            // no 6, so nobody leaves the castle: the turns just change
            use(new Game(BoardBuilder.build(Difficulty.EASY, new Random(7)), players(false), () -> 3, () -> 0L),
                    Difficulty.EASY);
            game().addListener(new GameListener() {
                @Override
                public void onRolled(RollResult r) {
                    rolls.add(r.getPlayer().getName());
                }
            });
            frame.getGamePanel().getRollButton().setEnabled(true);
            frame.getGamePanel().getRollButton().doClick(0);
            assertTrue(game().getCurrentPlayer().isComputer());
            assertFalse(frame.getGamePanel().getRollButton().isEnabled(), "locked");
            call(controller, "onRoll", new Class<?>[0]); // also when the click comes in another way
            assertEquals(1, rolls.size(), "the player cannot roll for the computer");
            return null;
        });
        waitFor("the turn of the player", () -> !game().getCurrentPlayer().isComputer());
        assertEquals(Arrays.asList("Dana", ComputerPlayer.NAME), rolls);
        assertTrue(onEdt(() -> frame.getGamePanel().getRollButton().isEnabled()), "open again");
        Thread.sleep(150);
        assertEquals(2, rolls.size(), "the computer never rolls for the player");
    }

    @Test
    @DisplayName("JU-M31 the computer waits while the exit window is open, and goes on after \"keep playing\"")
    void waitsForWindow() throws Exception {
        onEdt(() -> {
            use(new Game(BoardBuilder.build(Difficulty.EASY, new Random(7)), players(false), () -> 3, () -> 0L),
                    Difficulty.EASY);
            game().roll();
            // before the timer of the computer can act; the window itself keeps the events running
            SwingUtilities.invokeLater(main::requestLeaveGame);
            ((javax.swing.Timer) field(controller, "computerTimer")).stop();
            return null;
        });
        waitFor("the exit window", () -> openWindow() != null);
        wake();
        Thread.sleep(400);
        assertTrue(onEdt(() -> game().getCurrentPlayer().isComputer()), "it did not play behind the window");
        onEdt(() -> {
            button(openWindow(), "המשך לשחק").doClick(0);
            return null;
        });
        waitFor("the turn of the player", () -> !game().getCurrentPlayer().isComputer());
    }

    @Test
    @DisplayName("JU-M32 FR-39, FR-44: a question and every surprise of the computer are done without a window")
    void noWindowsForComputer() throws Exception {
        for (SurpriseEvent event : SurpriseEvent.values()) {
            Game g = onEdt(() -> {
                Random random = new Random(11);
                Game made = new Game(BoardBuilder.build(Difficulty.HARD, random), players(true), () -> 2, () -> 0L,
                        new QuestionDeck(DefaultQuestions.all(), random), new SurpriseDeck(() -> event, () -> 2));
                int index = 0;
                for (int i = 3; i < 150 && index == 0; i++) {
                    boolean here = made.getBoard().getPath(PlayerColor.RED).get(i) instanceof Model.SurpriseSquare;
                    index = here ? i : 0;
                }
                put(made.getPlayers().get(0).getPawns().get(0), index - 2);
                put(made.getPlayers().get(1).getPawns().get(0), 5);
                use(made, Difficulty.HARD);
                return made;
            });
            boolean[] resolved = {false};
            g.addListener(new GameListener() {
                @Override
                public void onSurpriseResolved(Model.SurpriseResult r) {
                    resolved[0] = r.getEvent() == event;
                }
            });
            wake();
            waitFor(event + " is done", () -> resolved[0]);
            assertNull(onEdt(ComputerGameTest::openWindow), event + ": no window");
            onEdt(() -> {
                controller.stop();
                return null;
            });
        }
        boolean[] answered = {false};
        onEdt(() -> {
            Random random = new Random(11);
            Game made = new Game(BoardBuilder.build(Difficulty.HARD, random), players(true), () -> 2, () -> 0L,
                    new QuestionDeck(DefaultQuestions.all(), random), null);
            List<Model.Square> path = made.getBoard().getPath(PlayerColor.RED);
            int index = 2;
            while (!(path.get(index) instanceof Model.QuestionSquare)) {
                index++;
            }
            put(made.getPlayers().get(0).getPawns().get(0), index - 2);
            made.addListener(new GameListener() {
                @Override
                public void onAnswered(Model.AnswerResult r) {
                    answered[0] = true;
                }
            });
            use(made, Difficulty.HARD);
            return null;
        });
        wake();
        waitFor("the answer", () -> answered[0]);
        assertNull(onEdt(ComputerGameTest::openWindow), "question: no window");
    }

    @Test
    @DisplayName("JU-M33 on every level the end of a game against the computer shows the winners and is saved")
    void playsToTheEnd(TestReporter report) throws Exception {
        int number = 0;
        for (Difficulty d : Difficulty.values()) {
            Game g = onEdt(() -> {
                Random random = new Random(21);
                Game made = new Game(BoardBuilder.build(d, random), players(true), DiceSet.forLevel(d, random),
                        System::currentTimeMillis, new QuestionDeck(DefaultQuestions.all(), random),
                        new SurpriseDeck(random));
                int finish = made.getBoard().getFinishIndex();
                for (Player p : made.getPlayers()) { // near the end, so the test is short
                    for (Pawn pawn : p.getPawns()) {
                        put(pawn, pawn.getNumber() == 0 ? finish - 12 : finish);
                    }
                }
                use(made, d);
                return made;
            });
            wake();
            waitFor("the end of the game, " + d, () -> MainFrame.GAME_OVER.equals(frame.getCurrentCard()));
            assertEquals(GamePhase.OVER, g.getPhase());
            GameRecord saved = history.load().getRecords().get(number);
            assertEquals(d.getCsvName(), saved.getDifficulty());
            assertEquals(g.getRanking().get(0).getName(), saved.getPlace(1));
            assertTrue(saved.getPlaces().contains(ComputerPlayer.NAME));
            number++;
        }
        report.publishEntry("actual", number + " games ended and were saved");
    }

    // ------------------------------------------------------------------ two and three computers

    @Test
    @DisplayName("JU-M38 setup: with 2 and 3 computers their names are locked, and every typed name comes back")
    void setupSeveral() throws Exception {
        onEdt(() -> {
            GameSetupPanel setup = frame.getSetupPanel();
            setup.reset();
            JComboBox<?> count = (JComboBox<?>) field(setup, "playerCountBox");
            count.setSelectedItem(4);
            String[] typed = {"Dana", "Ben", "Gil", "Noa"};
            for (int i = 0; i < 4; i++) {
                nameField(i).setText(typed[i]);
            }
            // up, down, and up again: the names of the computers are never kept as typed names
            String[] choices = {"נגד המחשב", "נגד 3 מחשבים", "נגד 2 מחשבים", "נגד המחשב", "נגד 3 מחשבים"};
            int[] computers = {1, 3, 2, 1, 3};
            for (int c = 0; c < choices.length; c++) {
                button(setup, choices[c]).doClick(0);
                assertEquals(computers[c], setup.getComputerCount());
                assertEquals(1 + computers[c], setup.getPlayerCount());
                List<String> names = ComputerPlayer.names(computers[c]);
                for (int i = 0; i < 4; i++) {
                    boolean computer = i >= 1 && i <= computers[c];
                    assertEquals(computer ? names.get(i - 1) : typed[i], nameField(i).getText(), choices[c]);
                    assertEquals(!computer, nameField(i).isEnabled(), choices[c]);
                    assertEquals(i <= computers[c], nameField(i).getParent().isVisible(), choices[c]);
                }
            }
            count.setSelectedItem(4);
            assertEquals(Arrays.asList(typed), setup.getNames());
            assertFalse(setup.isAgainstComputer());
            return null;
        });
    }

    @Test
    @DisplayName("JU-M39 on every level, with 2 and 3 computers: they all play in turn, and the turn comes back")
    void severalPlayInTurn() throws Exception {
        for (Difficulty d : Difficulty.values()) {
            for (int n = 2; n <= 3; n++) {
                final int computers = n;
                List<Integer> rolls = new ArrayList<Integer>();
                onEdt(() -> {
                    GameSetupPanel setup = frame.getSetupPanel();
                    main.showSetup();
                    button(setup, "נגד " + computers + " מחשבים").doClick(0);
                    nameField(0).setText("Dana");
                    ((AbstractButton) ((java.util.Map<?, ?>) field(setup, "difficultyButtons")).get(d)).doClick(0);
                    setup.getStartButton().doClick(0);
                    assertEquals(MainFrame.GAME, frame.getCurrentCard());
                    assertEquals(d, game().getBoard().getDifficulty());
                    List<Player> players = game().getPlayers();
                    assertEquals(1 + computers, players.size());
                    assertFalse(players.get(0).isComputer());
                    // the same players on dice without a 6, so nobody leaves the castle
                    use(new Game(game().getBoard(), players, () -> 3, () -> 0L), d);
                    game().addListener(new GameListener() {
                        @Override
                        public void onRolled(RollResult r) {
                            rolls.add(r.getPlayer().getTurnOrder());
                        }
                    });
                    frame.getGamePanel().getRollButton().setEnabled(true);
                    frame.getGamePanel().getRollButton().doClick(0);
                    assertFalse(frame.getGamePanel().getRollButton().isEnabled(), "locked");
                    return null;
                });
                waitFor("the turn of the player", () -> !game().getCurrentPlayer().isComputer());
                assertEquals(Arrays.asList(0, 1, 2, 3).subList(0, 1 + n), onEdt(() -> new ArrayList<Integer>(rolls)));
                assertTrue(onEdt(() -> frame.getGamePanel().getRollButton().isEnabled()), "open again");
            }
        }
    }

    @Test
    @DisplayName("JU-M40 when the player is home first, 2 and 3 computers finish the game alone and it is saved")
    void severalFinishAlone() throws Exception {
        int number = 0;
        for (Difficulty d : Difficulty.values()) {
            for (int n = 2; n <= 3; n++) {
                final int computers = n;
                Game g = onEdt(() -> {
                    Random random = new Random(21);
                    List<Player> players = new ArrayList<Player>();
                    players.add(new Player("Dana", PlayerColor.values()[0], 0));
                    for (String name : ComputerPlayer.names(computers)) {
                        int i = players.size();
                        players.add(new Player(name, PlayerColor.values()[i], i, true));
                    }
                    int[] rolls = {0};
                    Game made = new Game(BoardBuilder.build(d, random), players,
                            () -> rolls[0]++ == 0 ? 1 : 1 + random.nextInt(6), System::currentTimeMillis,
                            new QuestionDeck(DefaultQuestions.all(), random), new SurpriseDeck(random));
                    int finish = made.getBoard().getFinishIndex();
                    for (Player p : players) {
                        for (Pawn pawn : p.getPawns()) {
                            int left = p.isComputer() ? 3 : 1; // near the end, so the test is short
                            put(pawn, pawn.getNumber() == 0 ? finish - left : finish);
                        }
                    }
                    use(made, d);
                    made.roll();
                    made.move(made.getLegalMoves().get(0));
                    assertEquals(1, players.get(0).getPlace());
                    return made;
                });
                waitFor("the end of the game, " + d, () -> MainFrame.GAME_OVER.equals(frame.getCurrentCard()));
                assertEquals(GamePhase.OVER, g.getPhase());
                GameRecord saved = history.load().getRecords().get(number);
                assertEquals("Dana", saved.getPlace(1));
                assertTrue(saved.getPlaces().containsAll(ComputerPlayer.names(n)));
                number++;
            }
        }
    }
}
