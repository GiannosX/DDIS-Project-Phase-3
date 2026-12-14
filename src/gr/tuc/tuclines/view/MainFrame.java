package gr.tuc.tuclines.view;

import javax.swing.JFrame;

/** «boundary» Κύριο παράθυρο: πρώτη οθόνη των storyboards (επιλογή ρόλου). */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    public MainFrame() {
        super("TUC Lines");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 700);
        setLocationRelativeTo(null);
        // TODO: επιλογή ρόλου → οθόνες customer / admin / employee
    }
}
