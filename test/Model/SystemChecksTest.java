package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * בדיקות זמן של ה-Model מול ה-SRS (NFR-02, NFR-03, NFR-04), בלי חלונות, כך שהן רצות בכל build
 * ומזהירות מוקדם אם קוד חדש מאט את הלוגיקה: JU-P01 עד JU-P05.
 * <p>
 * הבדיקה של קובץ ההרצה עצמו, עם החלונות, נמצאת ב-{@code Perf.SystemChecks} ({@code system-checks.sh}).
 * כאן המגבלות של ה-SRS נבדקות על הלוגיקה בלבד: אם היא כבר לוקחת יותר מהמגבלה, המסך בטוח לא יעמוד בה.
 *
 * @author Nimer Ziad (Zebra) – Iteration 3, Scrum Master (NFR-02 to NFR-04)
 */
class SystemChecksTest {

    @TempDir
    Path dir;

    private static long ms(long nanos) {
        return nanos / 1_000_000;
    }

    @Test
    @DisplayName("JU-P01 NFR-02: a new board of every level is built well within 2 seconds (worst of 20)")
    void boardBuildTime() {
        for (Difficulty d : Difficulty.values()) {
            long worst = 0;
            for (int i = 0; i < 20; i++) {
                long t0 = System.nanoTime();
                BoardBuilder.build(d, new Random(i));
                worst = Math.max(worst, System.nanoTime() - t0);
            }
            assertTrue(ms(worst) < 2000, d + " board took " + ms(worst) + " ms");
        }
    }

    @Test
    @DisplayName("JU-P02 NFR-03: every roll of whole games, on every level, takes under 1 second")
    void rollTime() {
        long worst = 0;
        int rolls = 0;
        for (Difficulty d : Difficulty.values()) {
            for (int seed = 0; seed < 5; seed++) {
                Random r = new Random(seed);
                Game g = newGame(d, r);
                for (int step = 0; !g.isOver() && step < 200000; step++) {
                    if (g.getPhase() == GamePhase.ROLL) {
                        long t0 = System.nanoTime();
                        g.roll();
                        worst = Math.max(worst, System.nanoTime() - t0);
                        rolls++;
                    } else {
                        playOne(g, r);
                    }
                }
                assertTrue(g.isOver(), d + " seed " + seed + " did not finish");
            }
        }
        assertTrue(rolls > 1000, "enough rolls measured: " + rolls);
        assertTrue(ms(worst) < 1000, "worst roll took " + ms(worst) + " ms");
    }

    @Test
    @DisplayName("JU-P03 NFR-03: after a move, the question or surprise is ready well within 1 second")
    void landingTime() {
        long worst = 0;
        int landings = 0;
        for (Difficulty d : new Difficulty[]{Difficulty.MEDIUM, Difficulty.HARD}) {
            for (int seed = 0; seed < 5; seed++) {
                Random r = new Random(seed);
                Game g = newGame(d, r);
                for (int step = 0; !g.isOver() && step < 200000; step++) {
                    if (g.getPhase() == GamePhase.MOVE) {
                        List<Move> moves = g.getLegalMoves();
                        long t0 = System.nanoTime();
                        g.move(moves.get(r.nextInt(moves.size())));
                        long t = System.nanoTime() - t0;
                        if (g.getPhase() == GamePhase.QUESTION || g.getPhase() == GamePhase.SURPRISE) {
                            worst = Math.max(worst, t);
                            landings++;
                        }
                    } else {
                        playOne(g, r);
                    }
                }
            }
        }
        assertTrue(landings > 50, "enough landings on ? and ! measured: " + landings);
        assertTrue(ms(worst) < 1000, "worst move to a ? or ! square took " + ms(worst) + " ms");
    }

    @Test
    @DisplayName("JU-P04 NFR-03: a history file of 5,000 games is read in under 2 seconds")
    void historyLoadTime() throws Exception {
        File f = dir.resolve("History-DataBase.csv").toFile();
        StringBuilder sb = new StringBuilder(HistoryRepository.HEADER).append("\r\n");
        for (int i = 1; i <= 5000; i++) {
            sb.append(i).append(i % 2 == 0 ? ",easy," : ",hard,")
                    .append(String.format(Locale.ROOT, "%02d/%02d/2026;%02d:%02d:00", 1 + i % 28, 1 + i % 12, i % 24, i % 60))
                    .append(",Nimer,Nour,Wasim,Mohamed,00:12:30\r\n");
        }
        Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        HistoryRepository repo = new HistoryRepository(f);
        long t0 = System.nanoTime();
        List<GameRecord> all = repo.loadAll();
        long t = System.nanoTime() - t0;
        assertEquals(5000, all.size());
        assertTrue(ms(t) < 2000, "5,000 games took " + ms(t) + " ms");
    }

    @Test
    @DisplayName("JU-P05 NFR-04: 30 whole games in a row keep the used memory far below 512MB")
    void memoryAfterManyGames() {
        Runtime rt = Runtime.getRuntime();
        List<Game> keep = new ArrayList<Game>();
        for (int i = 0; i < 30; i++) {
            Random r = new Random(100 + i);
            Game g = newGame(Difficulty.values()[i % 3], r);
            for (int step = 0; !g.isOver() && step < 200000; step++) {
                if (g.getPhase() == GamePhase.ROLL) {
                    g.roll();
                } else {
                    playOne(g, r);
                }
            }
            keep.add(g); // even if every game stayed in memory
        }
        System.gc();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        assertEquals(30, keep.size());
        assertTrue(usedMb < 512, "used " + usedMb + " MB after 30 games");
    }

    // ------------------------------------------------------------------ עזר

    private static Game newGame(Difficulty d, Random r) {
        List<Player> players = new ArrayList<Player>();
        PlayerColor[] colors = PlayerColor.values();
        for (int i = 0; i < colors.length; i++) {
            players.add(new Player("P" + i, colors[i], i));
        }
        return new Game(BoardBuilder.build(d, r), players, DiceSet.forLevel(d, r), () -> 0L,
                new QuestionDeck(DefaultQuestions.all(), r), new SurpriseDeck(r));
    }

    /** פעולה אחת שאינה הטלה: מהלך אקראי, תשובה אקראית, או טיפול בהפתעה. */
    private static void playOne(Game g, Random r) {
        switch (g.getPhase()) {
            case ROLL:
                g.roll();
                break;
            case MOVE:
                List<Move> moves = g.getLegalMoves();
                g.move(moves.get(r.nextInt(moves.size())));
                break;
            case QUESTION:
                g.answer(r.nextInt(Question.ANSWERS));
                break;
            case SURPRISE:
                SurpriseHandler s = g.getSurprises();
                SurpriseEvent e = s.getPendingSurprise();
                if (e == SurpriseEvent.ULTRA_BOOST) {
                    s.rollUltraBoost();
                } else if (e == SurpriseEvent.MOVE_OPPONENT && !s.surpriseOpponents().isEmpty()) {
                    List<Player> opp = s.surpriseOpponents();
                    List<Pawn> targets = s.surpriseTargets(opp.get(r.nextInt(opp.size())));
                    s.moveOpponent(targets.get(r.nextInt(targets.size())));
                } else {
                    s.resolveSurprise();
                }
                break;
            default:
                break;
        }
    }
}
