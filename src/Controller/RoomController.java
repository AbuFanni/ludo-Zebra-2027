package Controller;

import static Model.Texts.t;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import Model.Difficulty;
import Model.GameSetupValidator;
import Model.PlayerColor;
import Model.Question;
import Network.Guest;
import Network.Host;
import Network.OnlineGame;
import Network.Room;
import Network.RoomCode;
import View.GameMode;
import View.RoomPanel;

/**
 * Opening and joining a room, on the New game page (bonus, Exercise 7). It listens to the room and tells the
 * page who is here. When everybody is here it gives the room to the game screen
 * ({@link MainController#startOnline}), and from then on it only hears when the room is closed.
 *
 * @author Nimer Ziad (Zebra) – Exercise 7
 */
public class RoomController implements Room.Listener {

    private static final String NO_NETWORK = "המחשב לא מחובר לרשת. התחברו ל-Wi-Fi ונסו שוב.";

    /** How a room is opened. The tests open one that only this computer can reach, so they need no network. */
    interface Opener {
        Host open(Difficulty level, int players, String name, PlayerColor colour, List<Question> questions,
                  Room.Listener listener) throws IOException;
    }

    private final RoomPanel view;
    private final GameController games;
    private final MainController main;
    private Opener opener = Host::new;
    /** The room that this player waits in or plays in, or null. */
    private Room room;
    private boolean playing;

    RoomController(RoomPanel view, GameController games, MainController main) {
        this.view = view;
        this.games = games;
        this.main = main;
    }

    void bind() {
        view.getStartButton().addActionListener(e -> onStart());
        view.getBackButton().addActionListener(e -> main.showMenu());
        view.getLeaveButton().addActionListener(e -> {
            leave();
            view.showForm(view.getMode());
        });
        view.getCopyButton().addActionListener(e -> copyCode());
        view.getStartNowButton().addActionListener(e -> {
            if (room instanceof Host && !playing) {
                ((Host) room).startNow(view.getComputers());
            }
        });
        view.onModeChosen(mode -> {
            view.clearErrors();
            main.showGameMode(mode);
        });
    }

    /** Leaves the room while still waiting. In a game the game screen does it. */
    void leave() {
        if (room != null && !playing) {
            room.close();
            room = null;
        }
    }

    private void onStart() {
        if (room != null && !playing) {
            return; // already waiting: a second click, or Enter
        }
        view.clearErrors();
        String nameError = nameProblem(view.getPlayerName(), view.getColor());
        if (nameError != null) {
            view.showNameError(nameError);
        }
        RoomCode code = null;
        if (view.getMode() == GameMode.JOIN_ROOM) {
            try {
                code = new RoomCode(view.getCodeText());
            } catch (IllegalArgumentException e) {
                view.showCodeError(e.getMessage());
                return;
            }
        }
        if (nameError == null) {
            playing = false;
            room = null; // the room of the last game: if this one cannot be opened, the button has to work again
            if (code == null) {
                open();
            } else {
                room = new Guest(code, view.getPlayerName(), view.getColor(), this);
                view.showWaiting(null);
            }
        }
    }

    private void open() {
        Difficulty level = view.getDifficulty();
        List<Question> questions = games.questionsFor(level);
        if (questions == null) {
            return; // the player was told that the file is damaged (FR-43)
        }
        try {
            Host host = opener.open(level, view.getPlayerCount(), view.getPlayerName(), view.getColor(), questions, this);
            room = host;
            view.showWaiting(host.getCode().toString());
            waiting(Arrays.asList(view.getPlayerName()), Arrays.asList(view.getColor()), view.getPlayerCount());
        } catch (IOException e) {
            view.showGeneralError(t(NO_NETWORK));
        }
    }

    /** The name is checked by the rules of the setup page (FR-04). If it is taken, only the host knows, and says so. */
    private static String nameProblem(String name, PlayerColor colour) {
        if (GameSetupValidator.isComputerName(name)) {
            return t(GameSetupValidator.COMPUTER_NAME);
        }
        return GameSetupValidator.validate(2, Difficulty.EASY, Arrays.asList(name, ""), Arrays.asList(colour, null))
                .getNameErrors().get(0);
    }

    private void copyCode() {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(view.getShownCode()), null);
            view.showCopied();
        } catch (IllegalStateException e) {
            // another program holds the clipboard right now: the code is still on the screen
        }
    }

    // ------------------------------------------------------------ what the room tells

    @Override
    public void waiting(List<String> names, List<PlayerColor> colours, int of) {
        view.showPlayers(names, colours, of);
    }

    @Override
    public void started(OnlineGame online) {
        playing = true;
        main.startOnline(room, online);
    }

    @Override
    public void closed(String reason) {
        if (room == null) {
            return; // the player left at the same moment
        }
        room = null;
        if (playing) {
            playing = false;
            main.roomClosed(reason);
        } else {
            view.showForm(view.getMode());
            view.showGeneralError(reason);
        }
    }
}
