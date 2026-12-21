package gr.tuc.tuclines.view.customer;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.view.Ui;

/**
 * «boundary» Ιστορικό ειδοποιήσεων του πελάτη: κανάλι και ακριβές κείμενο (FR-OPS-06..08,
 * FR-OPS-07). Πρόσβαση από το μενού «Ειδοποιήσεις» των storyboards.
 */
public class NotificationsView extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String[] COLUMNS = {"Ημ/νία", "Τύπος", "Κανάλι", "Δρομολόγιο", "Κείμενο"};

    JTable table;
    DefaultTableModel tableModel;
    JTextArea fullText;
    JButton refreshButton;
    private final List<Notification> shown = new ArrayList<>();

    /** Δημιουργεί την οθόνη ιστορικού ειδοποιήσεων με πίνακα και περιοχή πλήρους κειμένου. */
    public NotificationsView() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        tableModel = new DefaultTableModel(COLUMNS, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(table.getFont().getSize() + 12);
        table.getColumnModel().getColumn(4).setPreferredWidth(420);
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            fullText.setText(row < 0 ? "" : shown.get(row).getText());
        });

        fullText = new JTextArea(4, 40);
        fullText.setEditable(false);
        fullText.setLineWrap(true);
        fullText.setWrapStyleWord(true);
        fullText.setBorder(Ui.section("Πλήρες κείμενο"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(table), new JScrollPane(fullText));
        split.setResizeWeight(0.7);

        refreshButton = Ui.button("Ανανέωση", "MenuNotifications");
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(refreshButton);

        add(Ui.title("ΕΙΔΟΠΟΙΗΣΕΙΣ"), BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    /** Εμφανίζει τις ειδοποιήσεις του πελάτη στον πίνακα. */
    public void showNotifications(List<Notification> notifications) {
        shown.clear();
        shown.addAll(notifications);
        tableModel.setRowCount(0);
        for (Notification n : notifications) {
            tableModel.addRow(new Object[] {
                Ui.format(n.getSentAt()), n.getType(), n.getChannel(), n.getSailing().getId(), n.getText()
            });
        }
        fullText.setText(notifications.isEmpty() ? "Δεν υπάρχουν ειδοποιήσεις." : "");
    }

    /** Συνδέει παρατηρητή στο κουμπί ανανέωσης ειδοποιήσεων. */
    public void addButtonObserver(ActionListener listener) {
        refreshButton.addActionListener(listener);
    }
}
