package Network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultEditorKit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import Controller.MainController;
import Model.AdminAccount;
import Model.DefaultQuestions;
import Model.Difficulty;
import Model.Game;
import Model.GameListener;
import Model.GamePhase;
import Model.HistoryRepository;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionRepository;
import Model.RollResult;
import View.GameMode;
import View.GameSetupPanel;
import View.MainFrame;
import View.RoomPanel;

/**
 * JUnit 5 tests of opening and joining a room on the New game page (Exercise 7, bonus): JU-R01 to JU-R11, and
 * JU-W88, JU-W92 and JU-W93 with the statistics of the questions and the computer that plays for who left, and
 * JU-W94 to JU-W97 and JU-W101 to JU-W103 with the field of the code, a game that starts before everybody came,
 * the pause, and the form when it comes back.
 * Each program here is the real one, with its screens and controllers, and the connections are real. Only the
 * main windows are not shown, and the rooms are open only to this computer, so the tests need no network.
 *
 * @author Nimer Ziad (Zebra) – Exercise 7
 */
@Timeout(value = 40, unit = TimeUnit.SECONDS)
class RoomPageTest {

    @TempDir
    Path dir;
    private final List<Program> programs = new ArrayList<Program>();

    /** One running copy of the game. */
    private final class Program {
        final MainFrame frame;
        final MainController main;
        final RoomPanel page;
        final Object rooms;
        final Object games;
        final Path questions;

        Program(String folder) throws Exception {
            Path here = Files.createTempDirectory(dir, folder);
            questions = here.resolve(QuestionRepository.DEFAULT_FILE);
            frame = new MainFrame();
            QuestionRepository bank = new QuestionRepository(questions.toFile());
            bank.createIfMissing(DefaultQuestions.all());
            main = new MainController(frame, new HistoryRepository(here.resolve(HistoryRepository.DEFAULT_FILE).toFile()),
                    bank, new AdminAccount(here.resolve(AdminAccount.DEFAULT_FILE).toFile()));
            page = frame.getRoomPanel();
            rooms = field(main, "roomController");
            games = field(main, "gameController");
            call(field(main, "setupController"), "bind");
            call(games, "bind");
            call(rooms, "bind");
            Method room = MainController.class.getDeclaredMethod("showGameMode", GameMode.class);
            room.setAccessible(true);
            frame.getSetupPanel().onRoomChosen(mode -> invoke(room, main, mode));
            openWith((level, players, name, colour, all) -> new Host(InetAddress.getLoopbackAddress(), level, players,
                    name, colour, all, (Room.Listener) rooms));
            programs.add(this);
        }

        void openWith(Opening how) throws Exception {
            Class<?> type = Class.forName("Controller.RoomController$Opener");
            set(rooms, "opener", Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                    (proxy, method, a) -> how.open((Difficulty) a[0], (Integer) a[1], (String) a[2], (PlayerColor) a[3],
                            questionList(a[4]))));
        }

        /** As a player does it: New game, the choice at the top, the fields, and the button. */
        void open(String name, int players) throws Exception {
            choose(GameMode.OPEN_ROOM);
            ((JComboBox<?>) field(page, "countBox")).setSelectedItem(players);
            ((JTextField) field(page, "nameField")).setText(name);
            page.getStartButton().doClick(0);
        }

        void join(String name, String code, PlayerColor colour) throws Exception {
            choose(GameMode.JOIN_ROOM);
            ((JTextField) field(page, "codeField")).setText(code);
            ((JTextField) field(page, "nameField")).setText(name);
            ((JComboBox<?>) field(page, "colorBox")).setSelectedItem(colour);
            page.getStartButton().doClick(0);
        }

        void choose(GameMode mode) {
            main.showSetup();
            button(frame.getSetupPanel(), mode.toString()).doClick(0);
        }

        String text(String label) throws Exception {
            return ((JLabel) field(page, label)).getText();
        }

        boolean isWaiting() {
            return SwingUtilities.isDescendingFrom(page.getLeaveButton(), page);
        }

        Game game() throws Exception {
            return (Game) field(games, "game");
        }
    }

    private interface Opening {
        Host open(Difficulty level, int players, String name, PlayerColor colour, List<Question> all) throws IOException;
    }

    @SuppressWarnings("unchecked")
    private static List<Question> questionList(Object list) {
        return (List<Question>) list;
    }

    // ------------------------------------------------------------ help

    private interface Body {
        void run() throws Exception;
    }

    private interface Condition {
        boolean isTrue() throws Exception;
    }

    private static void swing(Body body) throws Exception {
        Computer.run(() -> {
            try {
                body.run();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static void await(Condition what) throws Exception {
        Computer.await(() -> {
            try {
                return what.isTrue();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static Field find(Object of, String name) throws Exception {
        Field f = of.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Object field(Object of, String name) throws Exception {
        return find(of, name).get(of);
    }

    private static void set(Object of, String name, Object value) throws Exception {
        find(of, name).set(of, value);
    }

    private static void call(Object of, String name) throws Exception {
        Method m = of.getClass().getDeclaredMethod(name);
        m.setAccessible(true);
        m.invoke(of);
    }

    private static void invoke(Method m, Object of, Object value) {
        try {
            m.invoke(of, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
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

    private static List<JDialog> windows() {
        List<JDialog> open = new ArrayList<JDialog>();
        for (Window w : Window.getWindows()) {
            if (w instanceof JDialog && w.isShowing()) {
                open.add((JDialog) w);
            }
        }
        return open;
    }

    private static String message(Container c) {
        for (Component k : c.getComponents()) {
            if (k instanceof JOptionPane) {
                return String.valueOf(((JOptionPane) k).getMessage());
            }
            String s = k instanceof Container ? message((Container) k) : null;
            if (s != null) {
                return s;
            }
        }
        return null;
    }

    /** Waits for the message with this text, and closes it. */
    private static void readMessage(String text) throws Exception {
        await(() -> windows().size() == 1 && message(windows().get(0)) != null);
        swing(() -> {
            assertEquals(text, message(windows().get(0)));
            windows().get(0).dispose();
        });
    }

    /** A host and a guest whose game has just started. */
    private void startGame() throws Exception {
        startGame(2);
    }

    /** A game of two or three that has just started; the first program is the host. */
    private void startGame(int players) throws Exception {
        swing(() -> {
            new Program("host").open("Ben", players);
            new Program("guest").join("Ann", programs.get(0).page.getShownCode(), PlayerColor.BLUE);
            if (players == 3) {
                new Program("second").join("Dana", programs.get(0).page.getShownCode(), PlayerColor.GREEN);
            }
        });
        await(() -> {
            for (Program p : programs) {
                if (p.game() == null) {
                    return false;
                }
            }
            return true;
        });
    }

    @AfterEach
    void close() throws Exception {
        swing(() -> {
            for (JDialog d : windows()) {
                d.dispose();
            }
            for (Program p : programs) {
                p.main.showMenu();
                call(p.games, "stop");
                p.frame.dispose();
            }
        });
    }

    // ------------------------------------------------------------ the tests

    @Test
    @DisplayName("JU-R01 the choice at the top opens the page of a room, and \"on this computer\" comes back to the names")
    void choice() throws Exception {
        swing(() -> {
            Program p = new Program("one");
            p.main.showSetup();
            ((JTextField) ((List<?>) field(p.frame.getSetupPanel(), "nameFields")).get(0)).setText("Dana");
            button(p.frame.getSetupPanel(), "פתיחת חדר").doClick(0);
            assertEquals(MainFrame.ROOM, p.frame.getCurrentCard());
            assertEquals(GameMode.OPEN_ROOM, p.page.getMode());
            button(p.page, "הצטרפות לחדר").doClick(0);
            assertEquals(MainFrame.ROOM, p.frame.getCurrentCard());
            assertEquals(GameMode.JOIN_ROOM, p.page.getMode());
            button(p.page, "במחשב הזה").doClick(0);
            assertEquals(MainFrame.SETUP, p.frame.getCurrentCard());
            assertEquals("Dana", p.frame.getSetupPanel().getNames().get(0), "what was typed is still there");
            button(p.frame.getSetupPanel(), "הצטרפות לחדר").doClick(0);
            assertEquals(GameMode.JOIN_ROOM, p.page.getMode());
        });
    }

    @Test
    @DisplayName("JU-R02 opening a room shows its code, who is here and how many are missing")
    void openRoom() throws Exception {
        swing(() -> {
            Program p = new Program("one");
            p.open("Ben", 3);
            assertTrue(p.isWaiting());
            assertEquals(28, p.page.getShownCode().replace("-", "").length());
            assertEquals(p.page.getShownCode(), p.text("codeFirst") + "-" + p.text("codeSecond"));
            List<?> seats = (List<?>) field(p.page, "seats");
            assertTrue(((JLabel) seats.get(0)).getText().startsWith("Ben"));
            assertTrue(((JLabel) seats.get(2)).isVisible());
            assertFalse(((JLabel) seats.get(3)).isVisible(), "a game of three");
            assertTrue(p.text("status").contains("2"), p.text("status"));
        });
    }

    @Test
    @DisplayName("JU-R03 when the last player joins the game opens on both, and only the player of the turn can roll")
    void joinRoom() throws Exception {
        startGame();
        swing(() -> {
            for (Program p : programs) {
                assertEquals(MainFrame.GAME, p.frame.getCurrentCard());
                assertEquals("Ben", p.game().getPlayers().get(0).getName());
                assertEquals("Ann", p.game().getPlayers().get(1).getName());
                assertEquals(PlayerColor.BLUE, p.game().getPlayers().get(1).getColor());
            }
            assertTrue(programs.get(0).frame.getGamePanel().getRollButton().isEnabled());
            assertFalse(programs.get(1).frame.getGamePanel().getRollButton().isEnabled());
        });
    }

    @Test
    @DisplayName("JU-R04 a wrong name or code is told at its field, before anything is opened or sent")
    void wrongInput() throws Exception {
        swing(() -> {
            Program p = new Program("one");
            p.open("", 2);
            assertFalse(p.isWaiting());
            assertEquals("יש להזין שם", p.text("nameError"));
            p.join("a,b", "1234", PlayerColor.RED);
            assertFalse(p.isWaiting());
            assertEquals("אסור להשתמש בפסיק בשם", p.text("nameError"));
            assertTrue(p.text("codeError").contains("28"), p.text("codeError"));
            ((JTextField) field(p.page, "codeField")).setText("12345");
            assertEquals(" ", p.text("codeError"), "the message goes away when the field is changed");
            assertNull(field(p.rooms, "room"));
        });
    }

    @Test
    @DisplayName("JU-R05 a colour that is taken and a code of another room are refused: the form comes back with the reason")
    void refused() throws Exception {
        swing(() -> {
            new Program("host").open("Ben", 2);
            new Program("guest").join("Ann", programs.get(0).page.getShownCode(), PlayerColor.RED);
        });
        Program guest = programs.get(1);
        await(() -> !guest.isWaiting());
        swing(() -> {
            assertFalse(guest.text("generalError").trim().isEmpty());
            assertEquals("Ann", guest.page.getPlayerName(), "what was typed is still there");
            String code = programs.get(0).page.getShownCode();
            char last = code.charAt(code.length() - 1);
            guest.join("Ann", code.substring(0, code.length() - 1) + (last == '0' ? '1' : '0'), PlayerColor.BLUE);
        });
        await(() -> !guest.isWaiting());
        swing(() -> {
            assertEquals("הקוד לא נכון.", guest.text("generalError"));
            assertTrue(programs.get(0).isWaiting(), "the host still waits");
            guest.join("Ann", programs.get(0).page.getShownCode(), PlayerColor.BLUE);
        });
        await(() -> guest.game() != null);
    }

    @Test
    @DisplayName("JU-R06 without a network, or with a damaged question file, the player is told and stays on the form")
    void cannotOpen() throws Exception {
        swing(() -> {
            Program p = new Program("one");
            p.openWith((level, players, name, colour, all) -> {
                throw new IOException("no network");
            });
            p.open("Ben", 2);
            assertFalse(p.isWaiting());
            assertTrue(p.text("generalError").contains("Wi-Fi"));
            Files.write(p.questions, new byte[]{1, 2, 3});
            ((AbstractButton) ((java.util.Map<?, ?>) field(p.page, "levelButtons")).get(Difficulty.HARD)).doClick(0);
            SwingUtilities.invokeLater(() -> p.page.getStartButton().doClick(0)); // its window waits for the player
        });
        await(() -> windows().size() == 1);
        swing(() -> {
            assertTrue(message(windows().get(0)).contains("קשה"), message(windows().get(0)));
            windows().get(0).dispose();
            assertFalse(programs.get(0).isWaiting());
        });
    }

    @Test
    @DisplayName("JU-R07 leaving while waiting: the host sees that the guest left, and a guest is told that the room was closed")
    void leaveWhileWaiting() throws Exception {
        swing(() -> {
            new Program("host").open("Ben", 3);
            new Program("guest").join("Ann", programs.get(0).page.getShownCode(), PlayerColor.BLUE);
        });
        Program host = programs.get(0);
        Program guest = programs.get(1);
        await(() -> host.text("status").contains("אחד") && guest.text("status").contains("אחד"));
        swing(() -> {
            guest.page.getLeaveButton().doClick(0);
            assertFalse(guest.isWaiting());
        });
        await(() -> host.text("status").contains("2"));
        swing(() -> guest.join("Ann", host.page.getShownCode(), PlayerColor.BLUE));
        await(() -> guest.text("status").contains("אחד"));
        swing(() -> host.main.showMenu()); // the way to the menu also leaves the room
        await(() -> !guest.isWaiting());
        assertEquals("החדר נסגר.", guest.text("generalError"));
        assertEquals(0, windows().size());
    }

    @Test
    @DisplayName("JU-R08 the host leaves a game of three while a question window is open: it closes, and the menu and the reason are shown")
    void leaveDuringQuestion() throws Exception {
        startGame(3);
        Program guest = programs.get(1);
        swing(() -> {
            // the guest stands on a question square
            Game game = guest.game();
            set(game, "questionPawn", game.getPlayers().get(1).getPawns().get(0));
            set(game, "pendingQuestion", DefaultQuestions.all().get(0));
            set(game, "phase", GamePhase.QUESTION);
            Method ask = guest.games.getClass().getDeclaredMethod("askPendingQuestions");
            ask.setAccessible(true);
            SwingUtilities.invokeLater(() -> {
                try {
                    ask.invoke(guest.games);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
        });
        await(() -> windows().size() == 1);
        assertNull(message(windows().get(0)), "the window of the question");
        swing(() -> {
            call(programs.get(2).games, "stop"); // only the guest with the window shows a message here
            call(programs.get(2).games, "leaveRoom");
            programs.get(0).main.showMenu();
        });
        readMessage("Ben יצא מהמשחק או התנתק, ולכן המשחק נגמר.");
        assertEquals(MainFrame.MENU, guest.frame.getCurrentCard());
        assertNull(guest.game());
        await(() -> !(Boolean) field(guest.games, "asking"));
        assertEquals(0, windows().size());
    }

    @Test
    @DisplayName("JU-R09 before leaving: the host of three is told that the game ends for everybody, a guest that the computer plays on")
    void questionBeforeLeaving() throws Exception {
        startGame(3);
        for (int who = 0; who < 2; who++) {
            MainController main = programs.get(who).main;
            String expected = who == 0 ? "ייגמר גם אצל שאר השחקנים" : "המחשב ימשיך לשחק במקומך";
            for (Runnable leave : new Runnable[]{main::requestLeaveGame, main::requestCloseWindow}) {
                SwingUtilities.invokeLater(leave);
                await(() -> windows().size() == 1);
                swing(() -> {
                    assertTrue(message(windows().get(0)).contains(expected), message(windows().get(0)));
                    button(windows().get(0), "המשך לשחק").doClick(0);
                });
                await(() -> windows().isEmpty());
            }
        }
        assertNotNull(programs.get(1).game(), "the game goes on");
    }

    @Test
    @DisplayName("JU-R10 in the smallest window all the parts of the page fit, also with four players on this computer")
    void fits() throws Exception {
        swing(() -> {
            Constructor<RoomPanel> make = RoomPanel.class.getConstructor(GameSetupPanel.class);
            for (int[] size : new int[][]{{884, 601}, {1280, 760}, {1920, 1000}}) {
                GameSetupPanel setup = new GameSetupPanel();
                ((JComboBox<?>) field(setup, "playerCountBox")).setSelectedItem(4);
                inside(setup, setup.getStartButton(), size);
                RoomPanel room = make.newInstance(setup);
                inside(room, room.getStartButton(), size);
                int top = y(room, (JComponent) field(room, "modeRow"));
                assertEquals(y(setup, (JComponent) field(setup, "modeRow")), top, "the choice does not move");
                room.showForm(GameMode.JOIN_ROOM);
                inside(room, room.getStartButton(), size);
                assertEquals(top, y(room, (JComponent) field(room, "modeRow")), "the choice does not move");
                room.showWaiting("1921-6800-1023-5432-1748-2095-1368");
                room.showPlayers(Arrays.asList("Dana"), Arrays.asList(PlayerColor.RED), 4); // three places to choose for
                inside(room, room.getLeaveButton(), size);
                inside(room, room.getStartNowButton(), size);
            }
        });
    }

    @Test
    @DisplayName("JU-W88 over Wi-Fi an answer is counted once in the statistics, on the computer of the host")
    void hostCountsAnswers() throws Exception {
        startGame();
        Program host = programs.get(0);
        Program guest = programs.get(1);
        swing(() -> {
            askQuestion(host, 0); // on both computers the host stands on the same question square
            askQuestion(guest, 0);
            host.game().answer(0);
        });
        await(() -> guest.game().getPhase() != GamePhase.QUESTION); // the answer arrived and was done there too
        swing(() -> {
            assertEquals(1, answersCounted(host), "the host");
            assertEquals(0, answersCounted(guest), "the guest");
        });
    }

    /** On this computer the pawn of the player stands on a question square, and the question waits. */
    private static void askQuestion(Program p, int seat) throws Exception {
        Game game = p.game();
        set(game.getPlayers().get(seat).getPawns().get(0), "pathIndex", 10);
        set(game, "questionPawn", game.getPlayers().get(seat).getPawns().get(0));
        set(game, "pendingQuestion", DefaultQuestions.all().get(0));
        set(game, "phase", GamePhase.QUESTION);
    }

    @Test
    @DisplayName("JU-W92 the computer answers for a player who left, and only the answers of people are counted")
    void answersForWhoLeft() throws Exception {
        startGame();
        Program host = programs.get(0);
        swing(() -> {
            set(host.games, "instantComputer", true);
            askQuestion(host, 1); // the question of the guest, who leaves now
            programs.get(1).main.showMenu();
        });
        await(() -> host.game().getPhase() != GamePhase.QUESTION);
        swing(() -> {
            assertTrue(host.game().getPlayers().get(1).isComputer());
            assertEquals(0, answersCounted(host), "the computer");
            set(host.games, "instantComputer", false);
            askQuestion(host, 0);
            host.game().answer(0);
            assertEquals(1, answersCounted(host), "a person");
        });
    }

    @Test
    @DisplayName("JU-W93 on the real screens the game of two goes on against the computer, when the guest leaves and when the host leaves")
    void goesOnAgainstComputer() throws Exception {
        for (int stays = 0; stays < 2; stays++) {
            startGame();
            Program here = programs.get(stays);
            int seat = stays;
            boolean[] computerRolled = {false};
            swing(() -> {
                set(here.games, "instantComputer", true);
                here.frame.getGamePanel().getBoardPanel().setFastPawns(true);
                here.game().addListener(new GameListener() {
                    @Override
                    public void onRolled(RollResult r) {
                        computerRolled[0] |= r.getPlayer().getTurnOrder() != seat;
                    }
                });
                programs.get(1 - seat).main.showMenu();
            });
            await(() -> here.game().getPlayers().get(1 - seat).isComputer());
            // the person rolls until the computer also had a turn, and then the dice are open for the person again
            for (int turn = 0; turn < 3 || !computerRolled[0]; turn++) {
                await(() -> here.game().getCurrentPlayer().getTurnOrder() == seat && here.game().getPhase() == GamePhase.ROLL
                        && here.frame.getGamePanel().getRollButton().isEnabled());
                swing(() -> here.frame.getGamePanel().getRollButton().doClick(0));
                await(() -> {
                    if (here.game().getPhase() == GamePhase.MOVE && here.game().getPlayerToAct().getTurnOrder() == seat
                            && !here.frame.getGamePanel().getBoardPanel().isAnimating()) {
                        here.game().move(here.game().getLegalMoves().get(0)); // a 6 took a pawn out
                    }
                    return here.game().getCurrentPlayer().getTurnOrder() != seat || here.game().getPhase() == GamePhase.ROLL;
                });
            }
            swing(() -> {
                assertEquals(MainFrame.GAME, here.frame.getCurrentCard());
                assertEquals(0, windows().size());
            });
            close();
            programs.clear();
        }
    }

    /** What a key does in a text field. The page is not shown here, so a real key would not arrive. */
    private static void type(JTextField field, String action, String key) {
        field.getActionMap().get(action).actionPerformed(new ActionEvent(field, ActionEvent.ACTION_PERFORMED, key));
    }

    @Test
    @DisplayName("JU-W94 the field of the code keeps only digits, at most 28, however the code is typed or pasted")
    void codeField() throws Exception {
        swing(() -> {
            JTextField field = (JTextField) field(new RoomPanel(new GameSetupPanel()), "codeField");
            for (String key : "1,9,a,2, ,-,1".split(",")) {
                type(field, DefaultEditorKit.defaultKeyTypedAction, key);
            }
            assertEquals("1921", field.getText());
            type(field, DefaultEditorKit.deletePrevCharAction, "");
            assertEquals("192", field.getText());
            field.selectAll();
            field.replaceSelection("1921-6800-1023-5432-1748-2095-1368"); // as pasting does it
            assertEquals("1921680010235432174820951368", field.getText());
            type(field, DefaultEditorKit.defaultKeyTypedAction, "9");
            assertEquals(28, field.getText().length(), "it is full");
            field.setText(" \u0661\u0662\u0663 4 "); // the digits of an Arabic keyboard
            assertEquals("1234", field.getText());
        });
    }

    @Test
    @DisplayName("JU-W95 a room for four starts with two people and one computer, and the free place is left out")
    void startsWithComputer() throws Exception {
        swing(() -> {
            new Program("host").open("Ben", 4);
            RoomPanel page = programs.get(0).page;
            assertFalse(page.getStartNowButton().isEnabled(), "nobody to play with yet");
            new Program("guest").join("Ann", page.getShownCode(), PlayerColor.BLUE);
        });
        Program host = programs.get(0);
        await(() -> host.page.getStartNowButton().isEnabled());
        swing(() -> {
            assertEquals(0, host.page.getComputers());
            button((Container) ((List<?>) field(host.page, "placeRows")).get(3), "מחשב").doClick(0);
            assertEquals(1, host.page.getComputers());
            assertTrue(host.text("status").contains("להתחיל עכשיו"), host.text("status"));
            host.page.getStartNowButton().doClick(0);
        });
        await(() -> programs.get(1).game() != null);
        swing(() -> {
            for (Program p : programs) {
                assertEquals(MainFrame.GAME, p.frame.getCurrentCard());
                List<Model.Player> players = p.game().getPlayers();
                assertEquals(3, players.size());
                assertEquals("המחשב", players.get(2).getName());
                assertTrue(players.get(2).isComputer());
                assertFalse(players.get(0).isComputer() || players.get(1).isComputer());
            }
            assertEquals(programs.get(0).game().getPlayers().get(2).getColor(), programs.get(1).game().getPlayers().get(2).getColor());
        });
    }

    @Test
    @DisplayName("JU-W96 the choice of a computer stays when somebody joins, and a full room still opens the game alone")
    void choiceStays() throws Exception {
        swing(() -> {
            new Program("host").open("Ben", 3);
            button((Container) ((List<?>) field(programs.get(0).page, "placeRows")).get(1), "מחשב").doClick(0);
            new Program("guest").join("Ann", programs.get(0).page.getShownCode(), PlayerColor.BLUE);
        });
        Program host = programs.get(0);
        await(() -> ((JLabel) ((List<?>) field(host.page, "seats")).get(1)).getText().equals("Ann"));
        swing(() -> {
            assertEquals(1, host.page.getComputers(), "Ann took the free place, and the computer has the last one");
            assertEquals("אפשר להתחיל.", host.text("status"));
            assertNull(host.game(), "the host decides when");
            new Program("second").join("Dana", host.page.getShownCode(), PlayerColor.GREEN);
        });
        await(() -> host.game() != null);
        swing(() -> assertFalse(host.game().getPlayers().get(2).isComputer(), "a person comes before the computer"));
    }

    private static JDialog windowOf(Program p) {
        for (JDialog w : windows()) {
            if (w.getOwner() == p.frame) {
                return w;
            }
        }
        return null;
    }

    @Test
    @DisplayName("JU-W101 on the real screens: a window with the time while the game waits, it closes when the guest is back, or when the host does not wait")
    void pauseWindow() throws Exception {
        startGame();
        Program host = programs.get(0);
        Program guest = programs.get(1);
        Room room = (Room) field(guest.rooms, "room");
        Game before = guest.game();
        swing(() -> {
            room.againMillis = 700;
            room.connections.get(0).close();
        });
        await(() -> windowOf(host) != null && windowOf(guest) != null);
        swing(() -> {
            assertFalse(host.frame.getGamePanel().getRollButton().isEnabled(), "the game stands still");
            assertNotNull(button(windowOf(host), "להמשיך עם המחשב"));
            assertNotNull(button(windowOf(guest), "לא לחכות"));
        });
        await(() -> guest.game() != before && windows().isEmpty());
        swing(() -> {
            assertTrue(host.frame.getGamePanel().getRollButton().isEnabled(), "the host rolls, as before");
            assertFalse(guest.frame.getGamePanel().getRollButton().isEnabled());
            assertFalse(host.game().getPlayers().get(1).isComputer());
            room.waitMillis = -1; // this time the guest does not come back
            room.againMillis = 20;
            room.connections.get(0).close();
        });
        await(() -> windowOf(host) != null);
        swing(() -> ((AbstractButton) button(windowOf(host), "להמשיך עם המחשב")).doClick(0));
        await(() -> host.game().getPlayers().get(1).isComputer() && guest.game().getPlayers().get(0).isComputer()
                && windows().isEmpty());
        assertTrue(Computer.swing(() -> host.frame.getGamePanel().getRollButton().isEnabled()));
    }

    @Test
    @DisplayName("JU-R11 a question that was open when the connection was lost closes when the guest is back, so it is not answered twice")
    void oldQuestionCloses() throws Exception {
        startGame();
        Program guest = programs.get(1);
        Room room = (Room) field(guest.rooms, "room");
        Game before = guest.game();
        swing(() -> {
            askQuestion(guest, 1);
            Method ask = guest.games.getClass().getDeclaredMethod("askPendingQuestions");
            ask.setAccessible(true);
            SwingUtilities.invokeLater(() -> {
                try {
                    ask.invoke(guest.games); // waits until its window is closed
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
        });
        await(() -> windowOf(guest) != null);
        JDialog question = Computer.swing(() -> windowOf(guest));
        swing(() -> {
            room.againMillis = 100;
            room.connections.get(0).close();
        });
        await(() -> guest.game() != null && guest.game() != before);
        swing(() -> assertFalse(question.isShowing(), "the window of the old game"));
        await(() -> windows().isEmpty() && !(Boolean) field(guest.games, "asking"));
    }

    @Test
    @DisplayName("JU-W102 after a Wi-Fi game a room that could not be opened can be opened with a second press")
    void opensAfterFailure() throws Exception {
        startGame();
        Program p = programs.get(0);
        swing(() -> {
            p.main.showMenu();
            p.openWith((level, players, name, colour, all) -> {
                throw new IOException("no network");
            });
            p.open("Ben", 2);
            assertFalse(p.isWaiting());
            p.openWith((level, players, name, colour, all) -> new Host(InetAddress.getLoopbackAddress(), level, players,
                    name, colour, all, (Room.Listener) p.rooms));
            p.page.getStartButton().doClick(0); // the network is back, and the message says to try again
            assertTrue(p.isWaiting());
        });
    }

    @Test
    @DisplayName("JU-W103 the colour that the player chose stays when the form comes back, and without a choice the first colours are different")
    void colourStays() throws Exception {
        swing(() -> {
            Program p = new Program("one");
            p.choose(GameMode.JOIN_ROOM);
            assertEquals(PlayerColor.GREEN, p.page.getColor());
            p.choose(GameMode.OPEN_ROOM);
            assertEquals(PlayerColor.RED, p.page.getColor());
            ((JComboBox<?>) field(p.page, "colorBox")).setSelectedItem(PlayerColor.GREEN);
            ((JTextField) field(p.page, "nameField")).setText("Ben");
            p.page.getStartButton().doClick(0);
            assertTrue(p.isWaiting());
            p.page.getLeaveButton().doClick(0);
            assertEquals(PlayerColor.GREEN, p.page.getColor(), "the host who left the room");
            p.join("Ben", "1270-0000-0001-0000-1000-0000-0000", PlayerColor.RED);
        });
        Program p = programs.get(0);
        await(() -> !p.isWaiting());
        swing(() -> {
            assertFalse(p.text("generalError").trim().isEmpty());
            assertEquals(PlayerColor.RED, p.page.getColor(), "the guest whose code was wrong");
        });
    }

    private static int answersCounted(Program p) throws Exception {
        return ((QuestionRepository) field(p.games, "questions")).loadStats().values().stream()
                .mapToInt(stat -> stat.getAsked()).sum();
    }

    private static int y(JComponent page, JComponent part) {
        return SwingUtilities.convertPoint(part, 0, 0, page).y;
    }

    private static void inside(JComponent page, JComponent last, int[] size) {
        page.setSize(size[0], size[1]);
        for (int i = 0; i < 3; i++) { // the sizes of the form follow the height of the page
            layOut(page);
        }
        Component holder = page.getComponent(0);
        int bottom = y(page, last) + last.getHeight();
        assertTrue(bottom <= holder.getY() + holder.getHeight(), size[0] + "x" + size[1] + ": ends at " + bottom);
    }

    private static void layOut(Container c) {
        c.doLayout();
        for (Component k : c.getComponents()) {
            if (k instanceof Container) {
                layOut((Container) k);
            }
        }
    }
}
