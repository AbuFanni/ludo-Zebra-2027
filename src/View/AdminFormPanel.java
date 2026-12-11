package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingConstants;

/**
 * Base of the admin form screens (US-11): the zebra stripe on top and one card in the middle with
 * the logo, a title, a short explanation, the fields, one error line and the buttons.
 * The login screen and the password screen only add their own fields and buttons.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11
 */
abstract class AdminFormPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final Dimension FIELD_SIZE = new Dimension(260, 36);
    private static final int TEXT_WIDTH = 360;
    private static final String SHOW = "הצגה";
    private static final String HIDE = "הסתרה";

    private final JLabel heading = UiTheme.label(" ", UiTheme.HEADING, UiTheme.INK);
    private final JLabel subtitle = UiTheme.label(" ", UiTheme.BODY, UiTheme.MUTED);
    private final JPanel fields = new JPanel(new GridBagLayout());
    private final JLabel error = UiTheme.label(" ", UiTheme.SMALL, UiTheme.ERROR);
    private final JPanel buttons = new JPanel(new GridLayout(1, 0, 12, 0));
    private final List<JPasswordField> passwordFields = new ArrayList<JPasswordField>();
    private final List<JButton> showButtons = new ArrayList<JButton>();
    private char hiddenChar;
    private int rows;

    protected AdminFormPanel(String title) {
        this(title, true);
    }

    /**
     * @param withLogo false for a form with many rows, which needs the height of the logo
     */
    protected AdminFormPanel(String title, boolean withLogo) {
        super(new BorderLayout());
        setBackground(UiTheme.BACKGROUND);
        add(new PlaceholderPanel.StripeBand(), BorderLayout.NORTH);

        JPanel card = new JPanel();
        card.setBackground(UiTheme.SURFACE);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xDCDCD5), 1),
                BorderFactory.createEmptyBorder(28, 40, 28, 40)));

        JComponent logo = new JComponent() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                ZebraArt.paintLogo((Graphics2D) g, 0, 0, Math.min(getWidth(), getHeight()));
            }
        };
        logo.setPreferredSize(new Dimension(72, 72));
        logo.setMaximumSize(new Dimension(72, 72));

        heading.setText(title);
        subtitle.setHorizontalAlignment(SwingConstants.CENTER);
        error.setHorizontalAlignment(SwingConstants.CENTER);
        fields.setOpaque(false);
        buttons.setOpaque(false);

        for (JComponent c : new JComponent[]{logo, heading, subtitle, fields, error, buttons}) {
            c.setAlignmentX(Component.CENTER_ALIGNMENT);
        }
        if (withLogo) {
            card.add(logo);
            card.add(Box.createVerticalStrut(14));
        }
        card.add(heading);
        card.add(Box.createVerticalStrut(6));
        card.add(subtitle);
        card.add(Box.createVerticalStrut(16));
        card.add(fields);
        card.add(Box.createVerticalStrut(8));
        card.add(error);
        card.add(Box.createVerticalStrut(14));
        card.add(buttons);

        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        center.add(card);
        add(center, BorderLayout.CENTER);
    }

    /** Replaces the title of the card. */
    protected final void setHeading(String text) {
        heading.setText(text);
    }

    /** Sets the explanation under the title. */
    protected final void setSubtitle(String text) {
        subtitle.setText("<html><div style='width:" + TEXT_WIDTH + "px;text-align:center'>" + text
                + "</div></html>");
    }

    /** Adds one row: the label, and the field next to it. */
    protected final <T extends JComponent> T addField(String labelText, T field) {
        return addField(labelText, field, FIELD_SIZE.width);
    }

    /** Adds one row with a field of the given width, for long text. */
    protected final <T extends JComponent> T addField(String labelText, T field, int width) {
        field.setFont(UiTheme.BODY);
        field.setPreferredSize(new Dimension(width, FIELD_SIZE.height));
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = rows++;
        c.insets = new Insets(5, 6, 5, 6);
        c.gridx = 0;
        c.anchor = GridBagConstraints.LINE_START;
        fields.add(UiTheme.label(labelText, UiTheme.BODY, UiTheme.TEXT), c);
        c.gridx = 1;
        fields.add(field, c);
        return field;
    }

    /**
     * Adds one password row. The password is typed in hidden characters (FR-61); the small
     * button next to the field shows what was typed, and hides it again.
     */
    protected final JPasswordField addPasswordField(String labelText) {
        JPasswordField field = addField(labelText, new JPasswordField(18));
        hiddenChar = field.getEchoChar();
        JButton show = UiTheme.secondaryButton(SHOW);
        show.setFont(UiTheme.SMALL);
        // a small button: less padding than the wide buttons of the system
        show.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        show.setPreferredSize(new Dimension(84, FIELD_SIZE.height));
        show.setMinimumSize(show.getPreferredSize());
        // the button is for the mouse; Tab goes from field to field
        show.setFocusable(false);
        show.addActionListener(e -> setShown(field, show, !isShown(field)));
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = rows - 1;
        c.gridx = 2;
        fields.add(show, c);
        passwordFields.add(field);
        showButtons.add(show);
        return field;
    }

    /** Hides every password of the screen again. Called whenever the screen is emptied. */
    protected final void hidePasswords() {
        for (int i = 0; i < passwordFields.size(); i++) {
            setShown(passwordFields.get(i), showButtons.get(i), false);
        }
    }

    /** @return true while the typed password of this field can be read on the screen */
    public static boolean isShown(JPasswordField field) {
        return field.getEchoChar() == 0;
    }

    private void setShown(JPasswordField field, JButton button, boolean shown) {
        field.setEchoChar(shown ? (char) 0 : hiddenChar);
        button.setText(shown ? HIDE : SHOW);
    }

    /** @return the show buttons of the password rows, in the order of the rows */
    public List<JButton> getShowButtons() {
        return new ArrayList<JButton>(showButtons);
    }

    /** Adds the buttons under the fields, all with the same width. */
    protected final void addButtons(JButton... all) {
        for (JButton b : all) {
            b.setPreferredSize(new Dimension(190, 46));
            buttons.add(b);
        }
    }

    /** Shows one error line under the fields. */
    public void showError(String message) {
        error.setText("<html><div style='width:" + TEXT_WIDTH + "px;text-align:center'>" + message
                + "</div></html>");
    }

    /** Removes the error line. */
    public void clearError() {
        error.setText(" ");
    }

    /** @return true while an error line is shown */
    public boolean hasError() {
        return !" ".equals(error.getText());
    }

    /** @return the text of the error line, without markup; empty when there is none */
    public String getErrorText() {
        return hasError() ? error.getText().replaceAll("<[^>]+>", "") : "";
    }
}
