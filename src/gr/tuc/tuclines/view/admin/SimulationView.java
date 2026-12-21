package gr.tuc.tuclines.view.admin;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.time.LocalDateTime;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import gr.tuc.tuclines.view.Ui;

/** «boundary» Εκτέλεση προσομοίωσης και αποτελέσματα βημάτων (FR-SIM-01..03). */
public class SimulationView extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String PAUSE = "Παύση";
    private static final String RESUME = "Συνέχεια";

    JTextField from, to;
    JButton runButton, stepButton, pauseButton, stopButton, clearButton;
    JLabel clock;
    JProgressBar progress;
    JTextArea log;

    /** Δημιουργεί την οθόνη ελέγχου και καταγραφής της προσομοίωσης. */
    public SimulationView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        from = new JTextField(14);
        to = new JTextField(14);
        runButton = Ui.button("▶ Εκτέλεση", "SimRun");
        stepButton = Ui.button("Ένα βήμα (1 ώρα)", "SimStep");
        pauseButton = Ui.button(PAUSE, "SimPause");
        pauseButton.setEnabled(false);
        stopButton = Ui.button("■ Διακοπή", "SimStop");
        stopButton.setEnabled(false);
        clearButton = Ui.button("Καθαρισμός", "SimClear");
        clock = new JLabel(" ");
        clock.setFont(clock.getFont().deriveFont(Font.BOLD));
        progress = new JProgressBar();
        progress.setStringPainted(true);

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        form.add(new JLabel("Έναρξη:"));
        form.add(from);
        form.add(new JLabel("Λήξη:"));
        form.add(to);
        form.add(runButton);
        form.add(stepButton);
        form.add(pauseButton);
        form.add(stopButton);
        form.add(clearButton);

        JPanel status = new JPanel(new BorderLayout(8, 0));
        status.add(clock, BorderLayout.WEST);
        status.add(progress, BorderLayout.CENTER);

        JPanel top = new JPanel(new BorderLayout());
        top.add(Ui.title("ΠΡΟΣΟΜΟΙΩΣΗ"), BorderLayout.NORTH);
        top.add(form, BorderLayout.CENTER);
        top.add(status, BorderLayout.SOUTH);

        log = new JTextArea();
        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, log.getFont().getSize()));

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(log), BorderLayout.CENTER);
    }

    /** Ορίζει το χρονικό διάστημα έναρξης και λήξης της προσομοίωσης στα πεδία. */
    public void setRange(LocalDateTime start, LocalDateTime end) {
        from.setText(start.format(Ui.DATE_TIME));
        to.setText(end.format(Ui.DATE_TIME));
    }

    // Getters χρονικών ορίων προσομοίωσης
    public String getFrom() {
        return from.getText();
    }

    public String getTo() {
        return to.getText();
    }

    /** Ενώ τρέχει ο SwingWorker επιτρέπονται μόνο η «Παύση» και η «Διακοπή». */
    public void setRunning(boolean running) {
        runButton.setEnabled(!running);
        stepButton.setEnabled(!running);
        pauseButton.setEnabled(running);
        setPaused(false);
        stopButton.setEnabled(running);
        from.setEnabled(!running);
        to.setEnabled(!running);
    }

    /** Το ίδιο κουμπί κάνει παύση και συνέχεια. */
    public void setPaused(boolean paused) {
        pauseButton.setText(paused ? RESUME : PAUSE);
    }

    /** Επιστρέφει {@code true} αν η προσομοίωση βρίσκεται σε παύση. */
    public boolean isPaused() {
        return RESUME.equals(pauseButton.getText());
    }

    /** Ενημερώνει την ένδειξη ώρας προσομοίωσης και τη μπάρα προόδου. */
    public void showClock(LocalDateTime now, int stepsDone, int stepsTotal) {
        clock.setText("Ώρα προσομοίωσης: " + Ui.format(now) + "   ");
        progress.setMaximum(Math.max(1, stepsTotal));
        progress.setValue(stepsDone);
        progress.setString(stepsDone + " / " + stepsTotal + " βήματα");
    }

    /** Μπορεί να κληθεί από οποιοδήποτε thread (π.χ. από τις ειδοποιήσεις μέσα στο βήμα). */
    public void appendLog(List<String> lines) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> appendLog(lines));
            return;
        }
        for (String line : lines) {
            log.append(line);
            log.append("\n");
        }
        log.setCaretPosition(log.getDocument().getLength());
    }

    /** Καθαρίζει το ημερολόγιο (log) της προσομοίωσης. */
    public void clearLog() {
        log.setText("");
    }

    /** Συνδέει παρατηρητή στα κουμπιά ελέγχου της προσομοίωσης. */
    public void addButtonObserver(ActionListener listener) {
        runButton.addActionListener(listener);
        stepButton.addActionListener(listener);
        pauseButton.addActionListener(listener);
        stopButton.addActionListener(listener);
        clearButton.addActionListener(listener);
    }
}
