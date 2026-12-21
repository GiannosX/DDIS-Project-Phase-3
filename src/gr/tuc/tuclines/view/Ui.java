package gr.tuc.tuclines.view;

import java.awt.Component;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Enumeration;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.FontUIResource;

/** Κοινά βοηθητικά των οθονών: γραμματοσειρές (NFR-02), τίτλοι, φόρμες, μορφοποίηση. */
public final class Ui {

    // Μορφοποιητές ημερομηνίας και ώρας
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    /** Κανονικό και μεγάλο μέγεθος γραμμάτων (NFR-02: ηλικιωμένοι χρήστες). */
    public static final int NORMAL_FONT = 14;
    public static final int LARGE_FONT = 19;

    // Κλάση βοηθητικών μεθόδων — δεν αρχικοποιείται.
    private Ui() {
    }

    /** Μορφοποιεί χρηματικό ποσό σε ευρώ με δύο δεκαδικά ψηφία. */
    public static String money(double amount) {
        return String.format("%.2f €", amount);
    }

    /** Μορφοποιεί {@link LocalDateTime} ή επιστρέφει {@code "-"} αν είναι {@code null}. */
    public static String format(LocalDateTime t) {
        return t == null ? "-" : t.format(DATE_TIME);
    }

    /** Διαβάζει ημερομηνία-ώρα της μορφής 25/07/2027 21:00. */
    public static LocalDateTime parseDateTime(String text) {
        try {
            return LocalDateTime.parse(text.trim(), DATE_TIME);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Η ημερομηνία πρέπει να έχει τη μορφή ηη/μμ/εεεε ωω:λλ (π.χ. 25/07/2027 21:00).");
        }
    }

    /** Διαβάζει ημερομηνία της μορφής 25/07/2027. */
    public static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Η ημερομηνία πρέπει να έχει τη μορφή ηη/μμ/εεεε (π.χ. 25/07/2027).");
        }
    }

    /** Διαβάζει ώρα της μορφής 21:00. */
    public static LocalTime parseTime(String text) {
        try {
            return LocalTime.parse(text.trim(), TIME);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Η ώρα πρέπει να έχει τη μορφή ωω:λλ (π.χ. 21:00).");
        }
    }

    /** Διαβάζει ποσό, με κόμμα ή τελεία (π.χ. 34,50). */
    public static double parseMoney(String text) {
        try {
            return new BigDecimal(text.trim().replace(',', '.')).doubleValue();
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Το ποσό πρέπει να είναι αριθμός (π.χ. 34,50).");
        }
    }

    /** Δημιουργεί κεντραρισμένη ετικέτα τίτλου με έντονη και μεγαλύτερη γραμματοσειρά. */
    public static JLabel title(String text) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setFont(l.getFont().deriveFont(Font.BOLD, l.getFont().getSize2D() + 6f));
        l.setAlignmentX(Component.CENTER_ALIGNMENT);
        l.setBorder(BorderFactory.createEmptyBorder(8, 8, 12, 8));
        return l;
    }

    /** Δημιουργεί {@link JButton} με καθορισμένο κείμενο και {@code actionCommand}. */
    public static JButton button(String text, String command) {
        JButton b = new JButton(text);
        b.setActionCommand(command);
        return b;
    }

    /** Δημιουργεί σύνθετο περίγραμμα ενότητας με τίτλο και εσωτερικό περιθώριο. */
    public static Border section(String title) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(4, 8, 8, 8));
    }

    /** Φόρμα δύο στηλών: ετικέτα | πεδίο. */
    public static JPanel form(String[] labels, JComponent[] fields) {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        for (int i = 0; i < labels.length; i++) {
            c.gridx = 0;
            c.gridy = i;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            c.anchor = GridBagConstraints.LINE_END;
            p.add(new JLabel(labels[i]), c);
            c.gridx = 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.anchor = GridBagConstraints.LINE_START;
            p.add(fields[i], c);
        }
        // Κενό στο τέλος: οι γραμμές μένουν στο πάνω μέρος όταν περισσεύει χώρος.
        c.gridx = 0;
        c.gridy = labels.length;
        c.weighty = 1;
        p.add(new JLabel(), c);
        return p;
    }

    private static int currentSize = -1;

    /**
     * Αλλάζει το μέγεθος όλων των γραμματοσειρών της εφαρμογής (NFR-02) και ξαναζωγραφίζει τα
     * παράθυρα. Οι «δικές μας» γραμματοσειρές (τίτλοι, έντονα) κρατούν τη διαφορά τους από το βασικό
     * μέγεθος, και οι γραμμές των πινάκων ψηλώνουν ανάλογα.
     */
    public static void setFontSize(int size) {
        int previous = currentSize < 0 ? size : currentSize;
        currentSize = size;
        Enumeration<Object> keys = UIManager.getDefaults().keys();
        while (keys.hasMoreElements()) {
            Object key = keys.nextElement();
            Object value = UIManager.get(key);
            if (value instanceof FontUIResource) {
                FontUIResource f = (FontUIResource) value;
                UIManager.put(key, new FontUIResource(f.getFamily(), f.getStyle(), size));
            }
        }
        for (Window w : Window.getWindows()) {
            SwingUtilities.updateComponentTreeUI(w);
            rescale(w, previous, size);
            w.validate();
        }
    }

    /** Αναπροσαρμόζει αναδρομικά το μέγεθος γραμματοσειράς και το ύψος γραμμών πινάκων στα συστατικά. */
    private static void rescale(Component c, int previous, int size) {
        Font f = c.getFont();
        if (c instanceof JComponent && f != null && !(f instanceof javax.swing.plaf.UIResource)) {
            JComponent jc = (JComponent) c;
            Object delta = jc.getClientProperty("tuc.fontDelta");
            if (delta == null) {
                delta = f.getSize2D() - previous;
                jc.putClientProperty("tuc.fontDelta", delta);
            }
            jc.setFont(f.deriveFont(size + (Float) delta));
        }
        if (c instanceof javax.swing.JTable) {
            ((javax.swing.JTable) c).setRowHeight(size + 12);
        }
        if (c instanceof java.awt.Container) {
            for (Component child : ((java.awt.Container) c).getComponents()) {
                rescale(child, previous, size);
            }
        }
        if (c instanceof javax.swing.JMenu) {
            for (Component child : ((javax.swing.JMenu) c).getMenuComponents()) {
                rescale(child, previous, size);
            }
        }
    }
}
