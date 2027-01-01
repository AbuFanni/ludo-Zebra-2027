package Network;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;

import Model.AnswerResult;
import Model.DefaultQuestions;
import Model.Difficulty;
import Model.Game;
import Model.GameListener;
import Model.Move;
import Model.MoveResult;
import Model.Pawn;
import Model.Player;
import Model.PlayerColor;
import Model.Question;
import Model.RollResult;
import Model.SurpriseEvent;
import Model.SurpriseHandler;
import Model.SurpriseResult;

/**
 * One computer in the tests of the game over Wi-Fi: a room and a player who plays at random, without a
 * screen. The connections are real; all the computers are in this one.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class Computer implements Room.Listener {

    private static final PlayerColor[] COLOURS = PlayerColor.values();

    final String name;
    final PlayerColor colour;
    /** The board after everything that happened in the game. */
    final List<String> boards = new ArrayList<String>();
    Room room;
    OnlineGame online;
    /** How many players are in the room, as this computer was told. */
    int here;
    /** Who they are. */
    String who;
    /** Why the room was closed, or null. */
    String reason;
    /** A pawn that walks on the screen now; the move is made when it gets there. */
    private Move walking;

    Computer(String name, int colour) {
        this.name = name;
        this.colour = COLOURS[colour];
    }

    @Override
    public void waiting(List<String> names, List<PlayerColor> colours, int of) {
        here = names.size();
        who = names + " " + colours + " of " + of;
    }

    @Override
    public void started(OnlineGame online) {
        this.online = online;
        walking = null;
        boards.clear(); // who comes back sees the game from here on
        online.getGame().addListener(new Watcher());
    }

    @Override
    public void closed(String reason) {
        this.reason = reason;
    }

    // ------------------------------------------------------------ rooms

    /** Opens a room on this computer. */
    static Computer host(Difficulty level, int players) throws Exception {
        List<Question> questions = level == Difficulty.EASY ? Collections.<Question>emptyList() : DefaultQuestions.all();
        Computer c = new Computer("Host", 0);
        c.room = swing(() -> {
            try {
                return new Host(InetAddress.getLoopbackAddress(), level, players, c.name, c.colour, questions, c);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        });
        c.here = 1;
        return c;
    }

    String code() {
        return ((Host) room).getCode().toString();
    }

    Computer join(String code) throws Exception {
        room = swing(() -> new Guest(new RoomCode(code), name, colour, this));
        return this;
    }

    /** @return the computers of a game that has just started; the first one is the host */
    static List<Computer> game(Difficulty level, int players) throws Exception {
        List<Computer> all = new ArrayList<Computer>();
        all.add(host(level, players));
        for (int i = 1; i < players; i++) {
            Computer guest = new Computer("Guest" + i, i).join(all.get(0).code());
            all.add(guest);
            int here = i + 1;
            await(() -> guest.here == here);
        }
        for (Computer c : all) {
            await(() -> c.online != null);
        }
        return all;
    }

    // ------------------------------------------------------------ playing

    /** A moment on this computer. Sometimes it is slow and does nothing, so the messages wait. */
    void step(Random random) {
        Game game = online.getGame();
        if (random.nextInt(3) == 0) {
            return;
        }
        if (walking != null) {
            Move move = walking;
            walking = null;
            game.move(move);
        } else if (online.isNewsNext()) {
            online.showNext(move -> walking = move); // who left or is back does not wait for a turn
        } else if (online.isMyTurn() || online.playsForComputers()) {
            act(random);
        } else {
            online.showNext(move -> walking = move);
        }
    }

    /** Does one of the things that the player of this computer can do now. */
    void act(Random random) {
        Game game = online.getGame();
        SurpriseHandler surprises = game.getSurprises();
        switch (game.getPhase()) {
            case ROLL:
                game.roll();
                break;
            case MOVE:
                walking = any(game.getLegalMoves(), random);
                break;
            case QUESTION:
                game.answer(random.nextInt(Question.ANSWERS));
                break;
            default:
                List<Player> others = surprises.surpriseOpponents();
                if (surprises.getPendingSurprise() == SurpriseEvent.ULTRA_BOOST) {
                    surprises.rollUltraBoost();
                } else if (others.isEmpty()) {
                    surprises.resolveSurprise();
                } else {
                    surprises.moveOpponent(any(surprises.surpriseTargets(any(others, random)), random));
                }
                break;
        }
    }

    private static <T> T any(List<T> list, Random random) {
        return list.get(random.nextInt(list.size()));
    }

    /** Writes down the whole board after everything that the game reports. */
    private final class Watcher implements GameListener {

        private void write(String what) {
            online.isMyTurn(); // the screen asks this in the middle of every report, so it always has an answer
            StringBuilder s = new StringBuilder(what);
            for (Player p : online.getGame().getPlayers()) {
                s.append(" |");
                for (Pawn pawn : p.getPawns()) {
                    s.append(' ').append(pawn.getPathIndex());
                }
            }
            boards.add(s.toString());
        }

        @Override
        public void onRolled(RollResult r) {
            write(r.getPlayer().getName() + " rolled " + r.getDice().getStep() + " x " + r.getDice().getMultiplierDie());
        }

        @Override
        public void onMoved(MoveResult r) {
            write(r.getMove().getPawn().getOwner().getName() + " moved, captured " + r.getCaptured().size()
                    + (r.getQuestion() == null ? "" : ", question " + r.getQuestion().getText()));
        }

        @Override
        public void onAnswered(AnswerResult r) {
            write(r.getPawn().getOwner().getName() + " answered " + r.getCheck().getChosenIndex() + " " + r.getCheck().isCorrect()
                    + (r.getNextQuestion() == null ? "" : ", question " + r.getNextQuestion().getText()));
        }

        @Override
        public void onSurprise(SurpriseEvent event, Pawn pawn) {
            write(pawn.getOwner().getName() + " surprise " + event);
        }

        @Override
        public void onSurpriseResolved(SurpriseResult r) {
            write(r.getEvent() + " done " + r.getStepRoll() + " " + r.getUltraBoostRoll());
        }

        @Override
        public void onTurnSkipped(Player p) {
            write(p.getName() + " loses a turn");
        }

        @Override
        public void onTurnChanged(Player p) {
            write("turn of " + p.getName());
        }

        @Override
        public void onGameOver(List<Player> ranking) {
            StringBuilder s = new StringBuilder("over:");
            for (Player p : ranking) {
                s.append(' ').append(p.getName());
            }
            write(s.toString());
        }
    }

    // ------------------------------------------------------------ the Swing thread

    /** Everything of a room is done on the Swing thread, as in the program. */
    static <T> T swing(Supplier<T> what) throws Exception {
        List<T> result = new ArrayList<T>();
        List<RuntimeException> problem = new ArrayList<RuntimeException>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.add(what.get());
            } catch (RuntimeException e) {
                problem.add(e);
            }
        });
        if (!problem.isEmpty()) {
            throw problem.get(0);
        }
        return result.get(0);
    }

    static void run(Runnable what) throws Exception {
        swing(() -> {
            what.run();
            return null;
        });
    }

    /** Waits until something is true, and fails after 10 seconds. */
    static void await(BooleanSupplier what) throws Exception {
        long end = System.nanoTime() + 10_000_000_000L;
        while (!swing(what::getAsBoolean)) {
            if (System.nanoTime() > end) {
                throw new AssertionError("it did not happen in 10 seconds");
            }
            Thread.sleep(2);
        }
    }
}
