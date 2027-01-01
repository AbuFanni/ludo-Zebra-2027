package View;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;

/**
 * The window over the game while it waits for a player who lost the connection (bonus, Exercise 7). It counts
 * the seconds, and nobody can play behind it. The game closes it when the player is back or the time is over.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class PauseWindow {

    private final JDialog dialog;
    private final JLabel time = UiTheme.label(" ", UiTheme.HEADING, UiTheme.INK);
    private final JButton button;
    private final Timer clock;
    private final long end;
    private boolean closed;

    /**
     * Opens the window a moment later, so the code that opens it goes on.
     *
     * @param title   who is missing
     * @param text    what happens now
     * @param seconds how long the game waits
     * @param button  the text of the button that does not wait, or null for no button
     * @param pressed what the button does
     */
    public PauseWindow(Component parent, String title, String text, int seconds, String button, Runnable pressed) {
        Window owner = parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
        dialog = new JDialog(owner, "המשחק בהפסקה", JDialog.DEFAULT_MODALITY_TYPE);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        end = System.currentTimeMillis() + seconds * 1000L;

        JPanel lines = new JPanel(new BorderLayout(0, 10));
        lines.setOpaque(false);
        JLabel head = UiTheme.label(title, UiTheme.HEADING, UiTheme.INK);
        JLabel body = UiTheme.label(text, UiTheme.BODY, UiTheme.TEXT);
        for (JLabel l : new JLabel[]{head, body, time}) {
            l.setHorizontalAlignment(JLabel.CENTER);
        }
        lines.add(head, BorderLayout.NORTH);
        lines.add(body, BorderLayout.CENTER);
        lines.add(time, BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout(0, 18));
        root.setBackground(UiTheme.SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(24, 32, 22, 32));
        root.add(lines, BorderLayout.CENTER);
        this.button = button == null ? null : UiTheme.primaryButton(button);
        if (button != null) {
            this.button.setPreferredSize(new Dimension(260, 46));
            this.button.addActionListener(e -> pressed.run());
            JPanel low = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
            low.setOpaque(false);
            low.add(this.button);
            root.add(low, BorderLayout.SOUTH);
        }
        root.applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        dialog.setContentPane(root);
        showTime();
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(owner);
        clock = new Timer(250, e -> showTime());
        clock.start();
        SwingUtilities.invokeLater(() -> {
            if (!closed) {
                dialog.setVisible(true);
            }
        });
    }

    private void showTime() {
        long left = Math.max(0, (end - System.currentTimeMillis() + 999) / 1000);
        time.setText(String.format("%d:%02d", left / 60, left % 60));
    }

    public void close() {
        closed = true;
        clock.stop();
        dialog.dispose();
    }

    /** @return true if this is the window itself; it does not count as an open question or surprise */
    public boolean is(Window window) {
        return window == dialog;
    }

    /** @return the button that does not wait, or null */
    public JButton getButton() {
        return button;
    }
}
