package View;

import static Model.Texts.t;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.ComponentOrientation;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.geom.RoundRectangle2D;
import java.util.function.IntFunction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;

import Model.AnswerCheck;
import Model.AnswerResult;
import Model.Pawn;
import Model.Player;
import Model.Question;
import Model.QuestionLevel;
import Model.Texts;

/**
 * חלון השאלה (FR-38, FR-41): רמת השאלה בצבע שלה, מי עונה, השאלה ו-4 כפתורי תשובה, בלי הגבלת זמן.
 * <p>
 * אחרי הבחירה התשובה נשלחת מיד למשחק והכלי זז על הלוח מאחורי החלון. הכפתורים ננעלים, התשובה
 * שנבחרה נצבעת בירוק או באדום, אחרי טעות מסומנת גם התשובה הנכונה, וההודעה מתארת את התנועה שקרתה
 * בפועל – כולל עצירה במשבצת ההתחלה או לפני Double Block. אחר כך מופיע כפתור "המשך".
 *
 * @author Mohamed Shini (Zebra) – Iteration 2, US-7 (FR-38, FR-41)
 */
public final class QuestionDialog {

    private static final Color CORRECT = new Color(0x1E8E3E);
    private static final Color WRONG = UiTheme.ERROR;
    private static final int TEXT_WIDTH = 470;

    private final Question question;
    private final IntFunction<AnswerResult> onAnswer;
    private final JDialog dialog;
    private final AnswerButton[] buttons = new AnswerButton[Question.ANSWERS];
    private final JLabel feedback = new JLabel(" ");
    private final JButton continueButton = UiTheme.primaryButton(t("המשך"));
    private int chosen = -1;
    /** true when the computer answers: the buttons only show, and do not react to a click. */
    private boolean watching;
    private AnswerResult result;

    private QuestionDialog(Component parent, Question question, Player answerer, IntFunction<AnswerResult> onAnswer) {
        this.question = question;
        this.onAnswer = onAnswer;
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        if (owner == null && parent instanceof Window) {
            owner = (Window) parent;
        }
        QuestionLevel level = question.getLevel();
        dialog = new JDialog(owner, t("שאלה {0}", level.getHebrewName()), JDialog.DEFAULT_MODALITY_TYPE);
        // חייבים לענות: אי אפשר לסגור את החלון בלי לבחור תשובה
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(UiTheme.SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        JLabel badge = new JLabel(t("שאלה {0}", level.getHebrewName()) + "  ·  " + steps(level.getSteps()));
        badge.setFont(UiTheme.BUTTON);
        badge.setForeground(UiTheme.TEXT);
        badge.setOpaque(true);
        badge.setBackground(UiTheme.question(level));
        badge.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        header.add(badge, BorderLayout.LINE_START);
        JLabel who = new JLabel(t("עונה: {0}", answerer.getName()));
        who.setFont(UiTheme.BODY);
        who.setForeground(UiTheme.MUTED);
        who.setIcon(new Dot(UiTheme.toAwt(answerer.getColor())));
        who.setIconTextGap(8);
        header.add(who, BorderLayout.LINE_END);
        add(root, header);
        root.add(Box.createVerticalStrut(16));

        // שאלה באנגלית מוצגת משמאל לימין, כדי שסימן השאלה והמילים יישארו במקומם
        boolean ltr = !hasRightToLeft(question.getText());
        JTextArea text = new JTextArea(question.getText());
        text.setEditable(false);
        text.setFocusable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setFont(UiTheme.SUBTITLE.deriveFont(Font.BOLD));
        text.setForeground(UiTheme.TEXT);
        text.setSize(new Dimension(TEXT_WIDTH, Short.MAX_VALUE));
        text.setComponentOrientation(UiTheme.orientation());
        add(root, text);
        root.add(Box.createVerticalStrut(16));

        JPanel answers = new JPanel(new GridLayout(0, 1, 0, 8));
        answers.setOpaque(false);
        for (int i = 0; i < Question.ANSWERS; i++) {
            final int index = i;
            buttons[i] = new AnswerButton(i + 1, question.getAnswers().get(i), ltr);
            buttons[i].addActionListener(e -> {
                if (!watching) {
                    choose(index);
                }
            });
            answers.add(buttons[i]);
        }
        add(root, answers);
        root.add(Box.createVerticalStrut(14));

        feedback.setFont(UiTheme.BODY);
        add(root, feedback);
        root.add(Box.createVerticalStrut(12));

        continueButton.setVisible(false);
        continueButton.addActionListener(e -> dialog.dispose());
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(continueButton, BorderLayout.LINE_START);
        add(root, bottom);

        root.applyComponentOrientation(UiTheme.orientation());
        if (ltr) {
            text.setComponentOrientation(ComponentOrientation.LEFT_TO_RIGHT);
        }
        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(null);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(owner);
    }

    /**
     * מציג את השאלה ומחכה לתשובה. בלחיצה על תשובה היא נשלחת מיד ל-onAnswer (שמזיז את הכלי), והחלון
     * נשאר פתוח עם המשוב עד שלוחצים "המשך".
     *
     * @param parent   החלון הראשי
     * @param question השאלה
     * @param answerer מי שעונה: בעל הכלי (FR-27)
     * @param onAnswer מקבל את האינדקס שנבחר (0 עד 3), מבצע את התשובה במשחק ומחזיר מה קרה
     * @return מה קרה אחרי התשובה
     */
    public static AnswerResult ask(Component parent, Question question, Player answerer,
                                   IntFunction<AnswerResult> onAnswer) {
        QuestionDialog d = new QuestionDialog(parent, question, answerer, onAnswer);
        d.dialog.setVisible(true);
        return d.result;
    }

    /**
     * Shows the question while the computer answers it, so everybody can follow (bonus, Exercise 7). The
     * answer appears after a moment. The window closes by itself, or earlier with the "המשך" button.
     *
     * @param answer       the answer of the computer, 0 to 3
     * @param thinkMillis  how long the question is shown before the answer
     * @param answerMillis how long the answer is shown before the window closes
     */
    public static AnswerResult watch(Component parent, Question question, Player computer, int answer,
                                     IntFunction<AnswerResult> onAnswer, int thinkMillis, int answerMillis) {
        QuestionDialog d = new QuestionDialog(parent, question, computer, onAnswer);
        d.watching = true;
        for (AnswerButton b : d.buttons) {
            b.onlyShow();
        }
        Timer close = new Timer(answerMillis, e -> d.dialog.dispose());
        Timer think = new Timer(thinkMillis, e -> {
            d.choose(answer);
            close.start();
        });
        think.setRepeats(false);
        close.setRepeats(false);
        think.start();
        d.dialog.setVisible(true); // until the window closes
        close.stop();
        return d.result;
    }

    /**
     * לחיצה על תשובה: שולח אותה למשחק, נועל את הכפתורים, מראה אם צדקו, מה הייתה התשובה הנכונה
     * (FR-41), ואיך הכלי זז בפועל (FR-40).
     */
    private void choose(int index) {
        if (chosen >= 0) {
            return;
        }
        chosen = index;
        result = onAnswer.apply(index);
        AnswerCheck check = result.getCheck();
        for (int i = 0; i < buttons.length; i++) {
            buttons[i].lock(i == question.getCorrectIndex() ? AnswerButton.State.CORRECT
                    : i == index ? AnswerButton.State.WRONG : AnswerButton.State.OTHER);
        }
        StringBuilder msg = new StringBuilder();
        if (check.isCorrect()) {
            feedback.setForeground(CORRECT);
            msg.append(t("תשובה נכונה!")).append(' ');
        } else {
            feedback.setForeground(WRONG);
            msg.append(t("תשובה שגויה. התשובה הנכונה: {0}.", check.getCorrectAnswer())).append(' ');
        }
        msg.append(describeMove(result));
        for (Pawn eaten : result.getCaptured()) {
            msg.append(t(" הכלי אכל כלי של {0}, והוא חזר לטירה.", eaten.getOwner().getName()));
        }
        if (result.isReachedFinish()) {
            msg.append(t(" הכלי הגיע לבית!"));
        }
        if (result.getNextQuestion() != null) {
            msg.append(t(" הכלי נחת על עוד משבצת שאלה – שאלה נוספת אחרי \"המשך\"."));
        }
        feedback.setText(html(msg.toString(), true));
        continueButton.setVisible(true);
        dialog.getRootPane().setDefaultButton(continueButton);
        dialog.pack();
        continueButton.requestFocusInWindow();
    }

    private static String steps(int n) {
        return Texts.steps(n);
    }

    /**
     * מתאר איך הכלי זז בפועל אחרי התשובה. משמש גם את חלון השאלה וגם את יומן הפעולות, כך ששניהם
     * תמיד אומרים אותו דבר.
     */
    public static String describeMove(AnswerResult r) {
        int moved = Math.abs(r.getStepsMoved());
        switch (r.getLimit()) {
            case FINISH_NOT_EXACT:
                return t("הכלי לא זז: נכנסים לבית רק במספר מדויק.");
            case DOUBLE_BLOCK:
                if (moved == 0) {
                    return t("הכלי לא זז: Double Block חוסם את הדרך.");
                }
                return r.getStepsMoved() > 0 ? t("הכלי התקדם {0} ונעצר לפני Double Block.", steps(moved))
                        : t("הכלי חזר {0} אחורה ונעצר לפני Double Block.", steps(moved));
            case START_SQUARE:
                return moved == 0 ? t("הכלי כבר במשבצת ההתחלה, ולא חוזר מעבר לה.")
                        : t("הכלי חזר {0} אחורה, עד משבצת ההתחלה.", steps(moved));
            case NONE:
            default:
                return r.getStepsMoved() > 0 ? t("הכלי התקדם {0}.", steps(moved))
                        : t("הכלי חזר {0} אחורה.", steps(moved));
        }
    }

    private static String html(String text, boolean bold) {
        return html(text, bold, !Texts.isRightToLeft());
    }

    /** @param ltr true לטקסט באנגלית: משמאל לימין ומיושר לשמאל */
    private static String html(String text, boolean bold, boolean ltr) {
        String safe = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<html><div dir='" + (ltr ? "ltr" : "rtl") + "' style='width:" + TEXT_WIDTH + "px;text-align:"
                + (ltr ? "left" : "right") + "'>" + (bold ? "<b>" + safe + "</b>" : safe) + "</div></html>";
    }

    /** @return true אם בטקסט יש לפחות אות אחת בעברית או בערבית */
    static boolean hasRightToLeft(String text) {
        for (int i = 0; i < text.length(); i++) {
            Character.UnicodeBlock block = Character.UnicodeBlock.of(text.charAt(i));
            if (block == Character.UnicodeBlock.HEBREW || block == Character.UnicodeBlock.ARABIC) {
                return true;
            }
        }
        return false;
    }

    /**
     * טקסט כפתור התשובה: המספר והתשובה בשני תאים נפרדים. בשאלה בעברית המספר מימין והתשובה מיושרת
     * לימין, גם כשהתשובה באנגלית; בשאלה באנגלית ({@code ltr}) המספר משמאל והתשובה מיושרת לשמאל.
     * בלי סימני RLM: ב-Windows, RLM בתוך HTML עם עברית גורם ל-IllegalArgumentException
     * ("TextHitInfo is out of range") כבר ביצירת הכפתור, החלון לא נפתח והמשחק נתקע בשלב השאלה.
     */
    static String answerHtml(int number, String text, boolean ltr) {
        String safe = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        String answer = "<td width='" + (TEXT_WIDTH - 84) + "' align='" + (ltr ? "left" : "right") + "'>"
                + safe + "</td>";
        String num = "<td width='30' align='" + (ltr ? "left" : "right") + "' valign='top'>" + number + ".</td>";
        // on Windows the table starts at the very edge of the button, without its border
        String edge = "<td width='14'></td>";
        return "<html><table cellpadding='0' cellspacing='0'><tr>"
                + (ltr ? edge + num + answer : answer + num + edge)
                + "</tr></table></html>";
    }

    private static void add(JPanel parent, JComponent c) {
        c.setAlignmentX(Component.CENTER_ALIGNMENT);
        parent.add(c);
    }

    /** כפתור תשובה: לבן עם מסגרת, ואחרי הבחירה ירוק לתשובה הנכונה ואדום לתשובה השגויה שנבחרה. */
    private static final class AnswerButton extends JButton {

        private static final long serialVersionUID = 1L;

        enum State { OPEN, CORRECT, WRONG, OTHER }

        private State state = State.OPEN;

        AnswerButton(int number, String text, boolean ltr) {
            super(answerHtml(number, text, ltr));
            setFont(UiTheme.BODY);
            setHorizontalAlignment(ltr ? LEFT : RIGHT);
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void lock(State s) {
            state = s;
            onlyShow();
            repaint();
        }

        /** No hand and no change under the mouse: a click does nothing. */
        void onlyShow() {
            setCursor(Cursor.getDefaultCursor());
            setRolloverEnabled(false);
            setFocusable(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            RoundRectangle2D.Double shape = new RoundRectangle2D.Double(1, 1, getWidth() - 3, getHeight() - 3, 12, 12);
            Color fill;
            Color line;
            Color text;
            switch (state) {
                case CORRECT:
                    fill = CORRECT;
                    line = CORRECT;
                    text = Color.WHITE;
                    break;
                case WRONG:
                    fill = WRONG;
                    line = WRONG;
                    text = Color.WHITE;
                    break;
                case OTHER:
                    fill = UiTheme.SURFACE;
                    line = new Color(0xC9C9C2);
                    text = UiTheme.MUTED;
                    break;
                case OPEN:
                default:
                    fill = getModel().isPressed() ? new Color(0xE4E4DE)
                            : getModel().isRollover() ? new Color(0xF4F4EF) : UiTheme.SURFACE;
                    line = getModel().isRollover() ? UiTheme.ACCENT : UiTheme.INK;
                    text = UiTheme.TEXT;
                    break;
            }
            g2.setColor(fill);
            g2.fill(shape);
            g2.setColor(line);
            g2.setStroke(new BasicStroke(1.6f));
            g2.draw(shape);
            g2.dispose();
            setForeground(text);
            super.paintComponent(g);
        }
    }

    /** נקודת צבע של השחקן שעונה. */
    private static final class Dot implements javax.swing.Icon {
        private final Color color;

        Dot(Color color) {
            this.color = color;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            g.setColor(color);
            g.fillOval(x, y, 14, 14);
            g.setColor(color.darker());
            g.drawOval(x, y, 14, 14);
        }

        @Override
        public int getIconWidth() {
            return 15;
        }

        @Override
        public int getIconHeight() {
            return 15;
        }
    }
}
