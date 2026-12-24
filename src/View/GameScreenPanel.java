package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

import Model.DiceRoll;
import Model.Difficulty;
import Model.Game;
import Model.Pawn;
import Model.Player;

/**
 * מסך המשחק: הלוח, השחקן שתורו, הקובייה, השעון, מצב השחקנים ויומן הפעולות (FR-12, FR-13).
 * <p>
 * מבוסס על {@code WindowInterface.GamePanel} בפרויקט המקור (פאנל מידע עם תור, קובייה ויומן הודעות
 * לצד הלוח). כאן המסך רק מציג; ה-Controller מעדכן אותו ומאזין לכפתורים.
 */
public class GameScreenPanel extends JPanel {

    private final BoardPanel boardPanel = new BoardPanel();
    private final JLabel levelLabel = UiTheme.label(" ", UiTheme.HEADING, UiTheme.PRIMARY);
    private final JLabel clockLabel = UiTheme.label("00:00:00", UiTheme.SUBTITLE, UiTheme.TEXT);
    private final SoundButton soundButton = new SoundButton(false);
    private final JLabel turnLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel diceLabel = dieLabel();
    private final JLabel multiplierLabel = dieLabel();
    private final JLabel stepsLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel hintLabel = UiTheme.label(" ", UiTheme.SMALL, UiTheme.MUTED);
    private final JButton rollButton = UiTheme.primaryButton("הטל קובייה");
    private final JButton exitButton = UiTheme.secondaryButton("יציאה לתפריט");
    /** גובה הרשימה תמיד כגובה השורות שבה, כדי שלא תימתח או תידחס (2 עד 4 שחקנים). */
    private final JPanel playersPanel = new JPanel() {
        @Override
        public Dimension getMinimumSize() {
            return new Dimension(0, getPreferredSize().height);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    };
    private final JTextArea log = new JTextArea();

    public GameScreenPanel() {
        setLayout(new BorderLayout(12, 0));
        setBackground(UiTheme.BACKGROUND);
        setBorder(new EmptyBorder(12, 12, 12, 12));

        add(boardPanel, BorderLayout.CENTER);

        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(UiTheme.SURFACE);
        side.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE0D8C8)), new EmptyBorder(14, 14, 14, 14)));
        side.setPreferredSize(new Dimension(300, 600));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(levelLabel, BorderLayout.LINE_START);
        JPanel clockAndSound = new JPanel();
        clockAndSound.setLayout(new BoxLayout(clockAndSound, BoxLayout.LINE_AXIS));
        clockAndSound.setOpaque(false);
        clockAndSound.add(clockLabel);
        clockAndSound.add(Box.createHorizontalStrut(6));
        clockAndSound.add(soundButton);
        top.add(clockAndSound, BorderLayout.LINE_END);
        addRow(side, top);
        side.add(Box.createVerticalStrut(12));

        turnLabel.setFont(UiTheme.HEADING);
        turnLabel.setOpaque(true);
        turnLabel.setForeground(Color.WHITE);
        turnLabel.setBorder(new EmptyBorder(8, 10, 8, 10));
        addRow(side, turnLabel);
        side.add(Box.createVerticalStrut(10));

        // the step die, and next to it the multiplier die of the level (FR-15)
        JPanel dice = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        dice.setOpaque(false);
        dice.add(diceLabel);
        dice.add(multiplierLabel);
        addRow(side, dice);
        stepsLabel.setFont(UiTheme.BODY);
        stepsLabel.setForeground(UiTheme.TEXT);
        addRow(side, stepsLabel);
        side.add(Box.createVerticalStrut(8));
        addRow(side, rollButton);
        side.add(Box.createVerticalStrut(4));
        addRow(side, hintLabel);
        side.add(Box.createVerticalStrut(12));

        playersPanel.setOpaque(false);
        playersPanel.setLayout(new GridLayout(0, 1, 0, 4));
        addRow(side, playersPanel);
        side.add(Box.createVerticalStrut(10));

        log.setEditable(false);
        log.setLineWrap(true);
        log.setWrapStyleWord(true);
        log.setFont(UiTheme.SMALL);
        log.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        JScrollPane scroll = new JScrollPane(log);
        scroll.setPreferredSize(new Dimension(270, 180));
        // היומן הוא החלק היחיד שמשנה גובה: בחלון נמוך רק הוא מתקצר, וכל השאר נשאר במקום
        scroll.setMinimumSize(new Dimension(0, 60));
        scroll.setAlignmentX(Component.CENTER_ALIGNMENT);
        side.add(scroll);
        side.add(Box.createVerticalStrut(10));
        addRow(side, exitButton);

        add(side, BorderLayout.LINE_END);
        applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
    }

    /**
     * מוסיף שורה בגובה קבוע. גם הגובה המינימלי נקבע לגובה הרגיל: אחרת, בחלון נמוך, BoxLayout דוחס
     * שורות לפי הגובה המינימלי שלהן, וזה משתנה עם התוכן (למשל כשמופיעה תמונת קובייה), כך שכל מה
     * שמתחת קופץ למעלה ולמטה במהלך המשחק.
     */
    private static void addRow(JPanel parent, java.awt.Container c) {
        if (c instanceof javax.swing.JComponent) {
            ((javax.swing.JComponent) c).setAlignmentX(Component.CENTER_ALIGNMENT);
        }
        if (c.getComponentCount() > 0 || !(c instanceof JPanel)) { // רשימת השחקנים קובעת גובה בעצמה
            int h = c.getPreferredSize().height;
            c.setMinimumSize(new Dimension(0, h));
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
        }
        parent.add(c);
    }

    /** מכין את המסך למשחק חדש. */
    public void showGame(Game game) {
        boardPanel.setGame(game);
        Difficulty d = game.getBoard().getDifficulty();
        levelLabel.setText("רמה: " + d.getHebrewName());
        log.setText("");
        showDice(0);
        multiplierLabel.setVisible(d.getMultiplierFaces() > 0);
        stepsLabel.setVisible(d.getMultiplierFaces() > 0);
        hintLabel.setText(" ");
        updatePlayers(game);
        showTurn(game.getCurrentPlayer());
    }

    /** מציג את השחקן שתורו. */
    public void showTurn(Player player) {
        turnLabel.setText("תור: " + player.getName());
        turnLabel.setBackground(UiTheme.toAwt(player.getColor()));
        turnLabel.setForeground(player.getColor() == Model.PlayerColor.YELLOW ? UiTheme.TEXT : Color.WHITE);
    }

    /** מציג את תוצאת הקובייה, או מנקה אותה (0). */
    public void showDice(int value) {
        showDie(diceLabel, value, "");
        showDie(multiplierLabel, 0, "");
        stepsLabel.setText(" ");
    }

    /**
     * Shows every die of a roll and how the steps were calculated (FR-15, FR-16).
     *
     * @param roll           the dice that were thrown
     * @param multiplierName the name of the multiplier die (Boost or UltraBoost)
     */
    public void showRoll(DiceRoll roll, String multiplierName) {
        showDice(roll.getStep());
        if (roll.hasMultiplierDie()) {
            showDie(diceLabel, roll.getStep(), "צעדים");
            showDie(multiplierLabel, roll.getMultiplierDie(), multiplierName);
            stepsLabel.setText(roll.getStep() + " × (" + roll.getMultiplierDie() + " − 1) = " + roll.getSteps());
        }
    }

    private static JLabel dieLabel() {
        JLabel label = new JLabel("", SwingConstants.CENTER);
        label.setPreferredSize(new Dimension(110, 122));
        label.setHorizontalTextPosition(SwingConstants.CENTER);
        label.setVerticalTextPosition(SwingConstants.BOTTOM);
        label.setFont(UiTheme.SMALL);
        label.setForeground(UiTheme.TEXT);
        return label;
    }

    /** Shows one die with a caption under it, or clears it (value 0). */
    private static void showDie(JLabel label, int value, String caption) {
        Image img = value < 1 ? null : Images.dice(value);
        label.setIcon(img == null ? null : new ImageIcon(img.getScaledInstance(96, 96, Image.SCALE_SMOOTH)));
        label.setText(img != null || value < 1 ? caption : value + (caption.isEmpty() ? "" : " – " + caption));
    }

    /** מעדכן את רשימת השחקנים: כמה כלים בבית, ומקום למי שסיים. */
    public void updatePlayers(Game game) {
        playersPanel.removeAll();
        List<Player> players = game.getPlayers();
        for (Player p : players) {
            int home = 0;
            for (Pawn pawn : p.getPawns()) {
                if (game.isFinished(pawn)) {
                    home++;
                }
            }
            String status = p.getPlace() > 0 ? "מקום " + p.getPlace() : home + "/4 בבית";
            JLabel l = new JLabel((p.getTurnOrder() + 1) + ". " + p.getName() + "  ·  " + status);
            l.setFont(UiTheme.BODY);
            l.setIcon(new ColorDot(UiTheme.toAwt(p.getColor())));
            l.setIconTextGap(8);
            l.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
            playersPanel.add(l);
        }
        playersPanel.revalidate();
        playersPanel.repaint();
    }

    /** מוסיף שורה ליומן הפעולות. */
    public void appendLog(String line) {
        if (log.getText().isEmpty()) {
            log.setText(line);
        } else {
            log.append("\n" + line);
        }
        log.setCaretPosition(log.getDocument().getLength());
    }

    public void setClock(String text) {
        clockLabel.setText(text);
    }

    public void setHint(String text) {
        hintLabel.setText(text == null || text.isEmpty() ? " " : text);
    }

    public void setRollEnabled(boolean enabled) {
        rollButton.setEnabled(enabled);
    }

    public BoardPanel getBoardPanel() {
        return boardPanel;
    }

    public JButton getRollButton() {
        return rollButton;
    }

    public SoundButton getSoundButton() {
        return soundButton;
    }

    public JButton getExitButton() {
        return exitButton;
    }

    /** נקודת צבע קטנה ליד שם השחקן. */
    private static final class ColorDot implements javax.swing.Icon {
        private final Color color;

        ColorDot(Color color) {
            this.color = color;
        }

        @Override
        public void paintIcon(Component c, java.awt.Graphics g, int x, int y) {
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
