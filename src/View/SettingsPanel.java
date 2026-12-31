package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

import Model.Settings;

/**
 * The settings page: the volume of the sounds and of the music, the song, the speed of the pawns and the
 * animations. Every change works at once, so there is no "save" button.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public class SettingsPanel extends WideCardPanel {

    private static final long serialVersionUID = 1L;
    private static final int FORM_WIDTH = 600;
    private static final int ROOMY_FROM = 770;
    static final String CREDIT = "\u200EDance of the Sugar Plum Fairy: Kevin MacLeod (incompetech.com), CC BY 3.0";

    private final VolumeSlider soundSlider = new VolumeSlider("עוצמת הצלילים");
    private final VolumeSlider musicSlider = new VolumeSlider("עוצמת המוזיקה");
    private final JComboBox<Song> songBox = new JComboBox<Song>(Song.values());
    private final JComboBox<String> speedBox = new JComboBox<String>(new String[]{"רגילה", "מהירה"});
    private final JComboBox<String> animationBox = new JComboBox<String>(new String[]{"פועלות", "כבויות"});
    private final JLabel message = UiTheme.label(" ", UiTheme.SMALL, UiTheme.ERROR);
    private final JButton backButton = UiTheme.primaryButton("חזרה לתפריט");
    private final JButton resetButton = UiTheme.secondaryButton("איפוס ההגדרות");
    private final List<JComponent> pillRows = new ArrayList<JComponent>();
    private final JPanel form = new JPanel(new GridBagLayout());
    private Boolean roomy;

    public SettingsPanel() {
        super(FORM_WIDTH);
        content.add(title("הגדרות", true), BorderLayout.NORTH);
        form.setOpaque(false);
        row(0, "עוצמת הצלילים", soundSlider);
        row(1, "עוצמת המוזיקה", musicSlider);
        row(2, "שיר הרקע", pills(songBox));
        row(3, "מהירות הכלים", pills(speedBox));
        row(4, "אנימציות", pills(animationBox));
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 5;
        c.gridwidth = 2;
        c.insets = new Insets(4, 8, 0, 8);
        form.add(UiTheme.label(CREDIT, UiTheme.SMALL, UiTheme.MUTED), c);
        c.gridy = 6;
        c.insets = new Insets(0, 8, 0, 8);
        form.add(message, c);
        content.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(1, 2, 12, 0));
        buttons.setOpaque(false);
        buttons.setBorder(new EmptyBorder(0, 8, 0, 8));
        buttons.add(backButton);
        buttons.add(resetButton);
        content.add(buttons, BorderLayout.SOUTH);
        applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
    }

    private JComponent pills(JComboBox<?> box) {
        JComponent row = FormStyle.pills(box, new Color[box.getItemCount()]);
        pillRows.add(row);
        return row;
    }

    private void row(int y, String name, JComponent control) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = y;
        c.anchor = GridBagConstraints.LINE_START;
        c.insets = new Insets(5, 8, 5, 8);
        form.add(UiTheme.label(name, UiTheme.BUTTON.deriveFont(15f), UiTheme.INK), c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = control instanceof VolumeSlider ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        form.add(control, c);
    }

    /** The sizes follow the height of the screen, as on the page of a new game. */
    @Override
    protected void fit(int height) {
        boolean wanted = height >= ROOMY_FROM;
        if (roomy != null && roomy == wanted) {
            return;
        }
        roomy = wanted;
        for (Component slider : new Component[]{soundSlider, musicSlider}) {
            size(slider, wanted ? 46 : 38);
        }
        for (JComponent row : pillRows) {
            FormStyle.height(row, wanted ? 42 : 36);
        }
        size(backButton, wanted ? 52 : 46);
        size(resetButton, wanted ? 52 : 46);
        ((BorderLayout) content.getLayout()).setVgap(wanted ? 18 : 8);
    }

    private static void size(Component part, int height) {
        part.setPreferredSize(new Dimension(10, height));
        part.invalidate();
    }

    /** Shows the settings as they are now. */
    public void show(Settings settings) {
        soundSlider.setValue(settings.getSoundVolume());
        musicSlider.setValue(settings.getMusicVolume());
        songBox.setSelectedItem(Song.of(settings.getSong()));
        speedBox.setSelectedIndex(settings.isFastPawns() ? 1 : 0);
        animationBox.setSelectedIndex(settings.isAnimations() ? 0 : 1);
    }

    /** @param text a problem to tell the player, or null when there is none */
    public void showMessage(String text) {
        message.setText(text == null ? " " : text);
    }

    public String getMessage() {
        return message.getText();
    }

    public VolumeSlider getSoundSlider() {
        return soundSlider;
    }

    public VolumeSlider getMusicSlider() {
        return musicSlider;
    }

    public JComboBox<Song> getSongBox() {
        return songBox;
    }

    /** @return the first choice is the normal speed, and the second is fast */
    public JComboBox<String> getSpeedBox() {
        return speedBox;
    }

    /** @return the first choice is on, and the second is off */
    public JComboBox<String> getAnimationBox() {
        return animationBox;
    }

    public JButton getBackButton() {
        return backButton;
    }

    public JButton getResetButton() {
        return resetButton;
    }
}
