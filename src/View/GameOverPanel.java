package View;

import static Model.Texts.t;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

import Model.Player;
import Model.Texts;

/**
 * מסך הסיום (טבלה 2 ב-SRS, FR-53, FR-54), באותו עיצוב כמו שאר המסכים: כרטיס בהיר עם הלוגו על רקע זברה
 * כהה. בכרטיס יש פודיום שעולה מהמקום האחרון לראשון, זמן המשחק ורמת הקושי, ו"משחק חדש" / "לתפריט".
 * בצד אחד של הכרטיס עומד הכלי של המנצח עם כתר, ובצד השני הכלים של שאר השחקנים לפי המקומות. כשהמסך
 * מופיע יורד קונפטי בצבעי השחקנים.
 * <p>
 * המסך רק מציג. ה-Controller, שמאזין למשחק (Observer, {@code GameListener.onGameOver}), ממלא אותו
 * כשהמשחק נגמר ומחליט לאן עוברים בלחיצה על הכפתורים.
 *
 * @author Nour Eldin Khatib (Zebra) – Iteration 2, US-9 (FR-53, FR-54); the card design: Exercise 7
 */
public class GameOverPanel extends WideCardPanel {

    private static final long serialVersionUID = 1L;
    static final Color[] MEDALS = {
        new Color(0xE3A417), new Color(0xA7A9AC), new Color(0xB87333), new Color(0xD9D9D2)
    };

    private static final int FORM_WIDTH = 520;
    /** From this height of the screen the parts of the card stand further from each other. */
    private static final int ROOMY_FROM = 690;
    /** Width of the save note in HTML units. Swing draws one such unit as 1.3 pixels. */
    private static final int NOTE_WIDTH = (int) ((FORM_WIDTH - 20) / 1.3);

    private final JLabel winnerLine = UiTheme.label(" ", UiTheme.HEADING, UiTheme.TEXT);
    private final Podium podium = new Podium();
    private final JLabel others = UiTheme.label(" ", UiTheme.BODY, UiTheme.MUTED);
    private final JLabel duration = UiTheme.label(" ", UiTheme.HEADING.deriveFont(19f), UiTheme.TEXT);
    private final JLabel difficulty = UiTheme.label(" ", UiTheme.HEADING.deriveFont(19f), UiTheme.TEXT);
    private final JLabel note = UiTheme.label(" ", UiTheme.SMALL, UiTheme.MUTED);
    private final JButton newGameButton = UiTheme.primaryButton(t("משחק חדש"));
    private final JButton menuButton = UiTheme.secondaryButton(t("לתפריט"));
    /** "נסה שוב" אחרי שמירה שנכשלה (FR-57); מוסתר כשהשמירה הצליחה. */
    private final JButton retryButton = UiTheme.secondaryButton(t("נסה שוב"));
    private final transient Party party = new Party(this);
    private final JPanel buttons = new JPanel(new GridLayout(1, 0, 12, 0));
    /** The spaces between the parts of the card. */
    private final List<Box.Filler> gaps = new ArrayList<Box.Filler>();

    public GameOverPanel() {
        super(FORM_WIDTH);
        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        stack(column, title(t("המשחק נגמר!"), true));
        gap(column);
        stack(column, winnerLine);
        stack(column, podium);
        gap(column);
        stack(column, others);
        gap(column);

        JPanel facts = new JPanel(new GridLayout(1, 2, 12, 0));
        facts.setOpaque(false);
        facts.add(new Fact(t("זמן המשחק"), duration));
        facts.add(new Fact(t("רמת קושי"), difficulty));
        facts.setMaximumSize(new Dimension(FORM_WIDTH, 44));
        stack(column, facts);
        gap(column);
        stack(column, note);
        gap(column);

        // "try again" stands in the same row, so the card with the save error is not much higher (FR-57)
        buttons.setOpaque(false);
        for (JButton b : new JButton[]{newGameButton, retryButton, menuButton}) {
            b.setPreferredSize(new Dimension(150, 50));
            b.setBorder(new EmptyBorder(10, 8, 10, 8)); // three of them stand in one row
        }
        retryButton.setVisible(false);
        buttons.add(newGameButton);
        buttons.add(menuButton);
        buttons.setMaximumSize(new Dimension(FORM_WIDTH, 50));
        buttons.setMinimumSize(new Dimension(FORM_WIDTH, 50));
        stack(column, buttons);
        content.add(column, BorderLayout.CENTER);
        applyComponentOrientation(UiTheme.orientation());
    }

    @Override
    protected void fit(int height) {
        for (Box.Filler gap : gaps) {
            MenuCard.resize(gap, height >= ROOMY_FROM ? 10 : 4);
        }
    }

    /** The background and the card, and on them the pieces of the players and the confetti. */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int side = (getWidth() - FORM_WIDTH) / 2 - MenuCard.PAD;
        party.paint((Graphics2D) g, getWidth(), getHeight(), side, Texts.isRightToLeft());
    }

    /**
     * ממלא את המסך בתוצאות המשחק ומפעיל את האנימציות.
     *
     * @param ranking        השחקנים לפי המקומות; האחרון הוא מי שנשאר בסוף (FR-54)
     * @param durationText   זמן המשחק (HH:MM:SS)
     * @param difficultyName רמת הקושי בשפת המשחק
     * @param saveNote       הודעה על השמירה בהיסטוריה, או ריק
     */
    public void showResults(List<Player> ranking, String durationText, String difficultyName, String saveNote) {
        Player winner = ranking.isEmpty() ? null : ranking.get(0);
        // RLM בהתחלה: שם באנגלית לא יהפוך את כיוון השורה
        winnerLine.setText(winner == null ? " " : (Texts.isRightToLeft() ? "\u200F" : "")
                + t("{0} ניצח!", winner.getName()));
        podium.setRanking(ranking);
        if (ranking.size() > 3) {
            StringBuilder sb = new StringBuilder();
            for (int i = 3; i < ranking.size(); i++) {
                Player p = ranking.get(i);
                sb.append(sb.length() == 0 ? "" : ", ").append(t("מקום {0}: {1}", p.getPlace(), p.getName()));
            }
            others.setText(sb.toString());
        }
        others.setVisible(ranking.size() > 3);
        duration.setText(durationText);
        difficulty.setText(difficultyName);
        showSaveStatus(saveNote, false);
        party.setRanking(ranking);
        applyComponentOrientation(UiTheme.orientation());
        revalidate();
        repaint();
        if (SurpriseDialog.animate) {
            podium.animate();
            party.celebrate();
        } else {
            podium.finish();
        }
    }

    /**
     * מעדכן את שורת השמירה בלי לסגור את המסך (FR-57): שגיאה באדום עם "נסה שוב", או הצלחה.
     *
     * @param text   ההודעה, או ריק
     * @param failed true אם השמירה נכשלה, ואז מוצג "נסה שוב"
     */
    public void showSaveStatus(String text, boolean failed) {
        // הודעה ארוכה נשברת לכמה שורות ברוחב העמודה
        note.setText(text == null || text.isEmpty() ? " "
                : "<html><div style='width:" + NOTE_WIDTH
                + "px; text-align:center'>" + text + "</div></html>");
        note.setForeground(failed ? UiTheme.ERROR : UiTheme.MUTED);
        retryButton.setVisible(failed);
        if (failed) {
            buttons.add(retryButton, 1);
        } else {
            buttons.remove(retryButton); // a hidden button still takes a place in the row
        }
        retryButton.setEnabled(true);
        revalidate();
        repaint();
    }

    public JButton getRetryButton() {
        return retryButton;
    }

    public JButton getNewGameButton() {
        return newGameButton;
    }

    public JButton getMenuButton() {
        return menuButton;
    }

    private static void stack(JPanel column, JComponent c) {
        c.setAlignmentX(Component.CENTER_ALIGNMENT);
        column.add(c);
    }

    private void gap(JPanel column) {
        Box.Filler gap = MenuCard.gap(10);
        gaps.add(gap);
        column.add(gap);
    }

    /** A white box with the name of a fact and its value, like the fields on the other pages. */
    private static final class Fact extends JPanel {

        private static final long serialVersionUID = 1L;

        Fact(String name, JLabel value) {
            super(new FlowLayout(FlowLayout.CENTER, 10, 9));
            setOpaque(false);
            setPreferredSize(new Dimension(FORM_WIDTH / 2, 44));
            add(UiTheme.label(name, UiTheme.BODY, UiTheme.MUTED));
            add(value);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            RoundRectangle2D box = new RoundRectangle2D.Double(.5, .5, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.setColor(UiTheme.PAPER);
            g2.fill(box);
            g2.setColor(new Color(0xD5D5CE));
            g2.draw(box);
            g2.dispose();
        }
    }

    /** easeOutBack: עולה קצת מעבר ליעד וחוזר, כמו קפיץ. */
    private static double easeOutBack(double t) {
        double c1 = 1.70158;
        double c3 = c1 + 1;
        return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
    }

    // ------------------------------------------------------------------ פודיום

    /**
     * פודיום של שלושת המקומות הראשונים (2 – 1 – 3). הבמות עולות אחת אחרי השנייה, מהמקום האחרון
     * לראשון, ועל כל במה יש מדליה, נקודת צבע ושם.
     */
    private static final class Podium extends JComponent {

        private static final long serialVersionUID = 1L;
        private static final double[] HEIGHTS = {118, 86, 62};
        private static final long STAGGER = 380;
        private static final long RISE = 520;

        private List<Player> top = Collections.emptyList();
        private long startMillis = -1;
        private transient Timer timer;

        Podium() {
            setPreferredSize(new Dimension(400, 230));
            setMaximumSize(new Dimension(400, 230));
            // the podium never gets lower, also when the column is tight
            setMinimumSize(new Dimension(400, 230));
        }

        void setRanking(List<Player> ranking) {
            top = new ArrayList<Player>(ranking.subList(0, Math.min(3, ranking.size())));
        }

        void animate() {
            startMillis = System.currentTimeMillis();
            if (timer != null) {
                timer.stop();
            }
            timer = new Timer(16, e -> {
                repaint();
                if (System.currentTimeMillis() - startMillis > STAGGER * 3 + RISE + 100) {
                    ((Timer) e.getSource()).stop();
                }
            });
            timer.start();
        }

        void finish() {
            startMillis = -1;
            repaint();
        }

        /** כמה הבמה של המקום ה-place (0 = ראשון) כבר עלתה, 0 עד בערך 1. */
        private double progress(int place) {
            if (startMillis < 0) {
                return 1;
            }
            int order = top.size() - 1 - place; // האחרון עולה ראשון
            double t = (System.currentTimeMillis() - startMillis - order * STAGGER) / (double) RISE;
            t = Math.max(0, Math.min(1, t));
            return t == 0 ? 0 : easeOutBack(t);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            ZebraArt.smooth(g);
            int w = getWidth();
            int h = getHeight();
            double base = h - 4;
            g.setColor(UiTheme.INK);
            g.fillRect(0, (int) base, w, 4);
            // סדר הבמות משמאל לימין: שני, ראשון, שלישי
            int[] visual = top.size() >= 3 ? new int[]{1, 0, 2} : top.size() == 2 ? new int[]{1, 0} : new int[]{0};
            double colW = w / 3.0;
            double startX = (w - colW * visual.length) / 2;
            for (int i = 0; i < visual.length; i++) {
                int place = visual[i];
                Player p = top.get(place);
                double prog = progress(place);
                double bh = HEIGHTS[place] * prog;
                double x = startX + i * colW + 8;
                double bw = colW - 16;
                double y = base - bh;
                // הבמה: לבנה עם פסי זברה עדינים ופס בצבע השחקן למעלה
                RoundRectangle2D block = new RoundRectangle2D.Double(x, y, bw, bh + 8, 10, 10);
                g.setColor(UiTheme.PAPER);
                g.fill(block);
                Graphics2D clip = (Graphics2D) g.create();
                clip.clip(block);
                clip.translate(x, y);
                ZebraArt.paintStripes(clip, bw, Math.max(1, bh), 22, -30, 7L + place,
                        UiTheme.mix(UiTheme.INK, UiTheme.PAPER, 0.09));
                clip.dispose();
                g.setColor(UiTheme.toAwt(p.getColor()));
                g.fill(new RoundRectangle2D.Double(x, y, bw, Math.min(10, bh), 10, 10));
                g.setColor(UiTheme.INK);
                g.setStroke(new BasicStroke(2f));
                g.draw(block);
                if (prog <= 0.05) {
                    continue;
                }
                // מספר המקום על הבמה
                g.setFont(UiTheme.DISPLAY.deriveFont(Math.max(12f, (float) Math.min(40, bh * 0.45))));
                FontMetrics fm = g.getFontMetrics();
                String num = String.valueOf(p.getPlace());
                g.setColor(UiTheme.INK);
                if (bh > 30) {
                    g.drawString(num, (float) (x + (bw - fm.stringWidth(num)) / 2), (float) (y + bh / 2 + fm.getAscent() / 3.0 + 6));
                }
                // מדליה ושם מעל הבמה
                double alpha = Math.min(1, prog);
                Graphics2D a = (Graphics2D) g.create();
                a.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, (float) alpha));
                double md = 30;
                double mx = x + (bw - md) / 2;
                double my = y - md - 30;
                a.setColor(MEDALS[Math.min(place, MEDALS.length - 1)]);
                a.fill(new Ellipse2D.Double(mx, my, md, md));
                a.setColor(UiTheme.INK);
                a.setStroke(new BasicStroke(2f));
                a.draw(new Ellipse2D.Double(mx, my, md, md));
                if (place == 0) {
                    paintCrown(a, mx + md * 0.15, my - md * 0.45, md * 0.7);
                }
                a.setFont(UiTheme.BUTTON);
                FontMetrics nf = a.getFontMetrics();
                String name = p.getName();
                double nameW = nf.stringWidth(name) + 18;
                double nx = x + (bw - nameW) / 2;
                a.setColor(UiTheme.toAwt(p.getColor()));
                a.fill(new Ellipse2D.Double(nx, y - 22, 12, 12));
                a.setColor(UiTheme.INK);
                a.drawString(name, (float) (nx + 18), (float) (y - 12));
                a.dispose();
            }
            g.dispose();
        }
    }

    /** כתר קטן בצבע הדגש עם מתאר שחור. */
    static void paintCrown(Graphics2D g, double x, double y, double w) {
        double h = w * 0.62;
        Path2D.Double crown = new Path2D.Double();
        crown.moveTo(x, y + h);
        crown.lineTo(x, y + h * 0.3);
        crown.lineTo(x + w * 0.27, y + h * 0.62);
        crown.lineTo(x + w * 0.5, y);
        crown.lineTo(x + w * 0.73, y + h * 0.62);
        crown.lineTo(x + w, y + h * 0.3);
        crown.lineTo(x + w, y + h);
        crown.closePath();
        g.setColor(UiTheme.ACCENT);
        g.fill(crown);
        g.setColor(UiTheme.INK);
        g.setStroke(new BasicStroke((float) Math.max(1.5, w * 0.06), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(crown);
    }

    // ------------------------------------------------------------------ the two sides of the card

    /**
     * What is around the card: the piece of the winner with a crown on one side, the pieces of the other
     * players on the other side, and confetti in their colours.
     */
    private static final class Party {

        private static final int PIECES = 170;
        private static final long DURATION = 4200;
        /** With less space than this on each side only the confetti is painted. */
        private static final int ROOM = 150;

        private final JComponent screen;
        private final List<Color> colors = new ArrayList<Color>();
        private final double[][] confetti = new double[PIECES][7];
        private long start = -1;
        private Timer timer;

        Party(JComponent screen) {
            this.screen = screen;
        }

        void setRanking(List<Player> ranking) {
            colors.clear();
            for (Player p : ranking) {
                colors.add(UiTheme.toAwt(p.getColor()));
            }
            start = -1;
        }

        void celebrate() {
            Random r = new Random();
            for (double[] c : confetti) {
                c[0] = r.nextDouble();                 // x יחסי
                c[1] = -0.1 - r.nextDouble() * 0.9;    // y יחסי, מעל המסך
                c[2] = 0.18 + r.nextDouble() * 0.22;   // מהירות נפילה (גבהי מסך לשנייה)
                c[3] = r.nextDouble() * Math.PI * 2;   // זווית
                c[4] = (r.nextDouble() - 0.5) * 8;     // מהירות סיבוב
                c[5] = r.nextInt(colors.size() + 2);   // the two extra ones are gold
                c[6] = r.nextDouble() * Math.PI * 2;   // שלב התנודה לצדדים
            }
            start = System.currentTimeMillis();
            if (timer != null) {
                timer.stop();
            }
            timer = new Timer(16, e -> {
                if (System.currentTimeMillis() - start > DURATION || !screen.isShowing()) {
                    ((Timer) e.getSource()).stop();
                    start = -1;
                }
                screen.repaint();
            });
            timer.start();
        }

        /** @param side the space on each side of the card; the winner is where the reading starts */
        void paint(Graphics2D base, int w, int h, int side, boolean rightToLeft) {
            if (colors.isEmpty()) {
                return;
            }
            Graphics2D g = (Graphics2D) base.create();
            ZebraArt.smooth(g);
            if (side >= ROOM) {
                double first = rightToLeft ? w - side / 2.0 : side / 2.0;
                double big = Math.min(h * 0.42, side * 0.8);
                double ground = h * 0.5 + big * 0.5;
                pawn(g, first, ground, big, colors.get(0));
                double crown = big * 0.36;
                paintCrown(g, first - crown / 2, ground - big - crown * 0.66, crown);
                int rest = colors.size() - 1;
                double small = Math.min(big * 0.55, side * 0.88 / Math.max(2, rest) / 0.82);
                double step = small * 0.82;
                for (int i = 0; i < rest; i++) {
                    double from = w - first - (rest - 1) * step / 2;
                    int place = rightToLeft ? rest - 1 - i : i;
                    pawn(g, from + i * step, ground, small * (1 - place * 0.1), colors.get(1 + place));
                }
            }
            if (start >= 0) {
                paintConfetti(g, w, h);
            }
            g.dispose();
        }

        /** @param ground where the piece stands; x is its middle */
        private static void pawn(Graphics2D g, double x, double ground, double height, Color color) {
            g.setColor(new Color(0, 0, 0, 110));
            g.fill(new Ellipse2D.Double(x - height * 0.42, ground - height * 0.05, height * 0.84, height * 0.14));
            Shape pawn = ZebraArt.pawn(x - 0.39 * height, ground - height, height);
            g.setColor(color);
            g.fill(pawn);
            g.setColor(UiTheme.mix(color, UiTheme.INK, 0.55));
            g.setStroke(new BasicStroke((float) Math.max(2, height * 0.022), BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            g.draw(pawn);
        }

        private void paintConfetti(Graphics2D g, int w, int h) {
            double t = (System.currentTimeMillis() - start) / 1000.0;
            double fade = Math.max(0, Math.min(1, (DURATION / 1000.0 - t) / 0.8));
            g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, (float) fade));
            for (double[] c : confetti) {
                double y = (c[1] + c[2] * t) * h;
                if (y < -20 || y > h + 20) {
                    continue;
                }
                Graphics2D p = (Graphics2D) g.create();
                p.translate(c[0] * w + Math.sin(c[6] + t * 3) * 18, y);
                p.rotate(c[3] + c[4] * t);
                p.setColor(c[5] < colors.size() ? colors.get((int) c[5]) : UiTheme.ACCENT);
                p.fillRect(-5, -3, 10, 6);
                p.dispose();
            }
        }
    }
}
