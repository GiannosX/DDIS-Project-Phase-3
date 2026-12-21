package gr.tuc.tuclines.controller.notification;

import gr.tuc.tuclines.model.notification.Notification;

/** Προσομοιωμένη αποστολή SMS: καταγραφή στο log (μόνο οι πρώτοι 160 χαρακτήρες). */
public class SmsChannel implements ChannelSender {

    /** Μέγιστο μήκος μηνύματος SMS σε χαρακτήρες. */
    private static final int SMS_LENGTH = 160;

    /** Καταγράφει την αποστολή SMS, περικόπτοντας το κείμενο στους 160 χαρακτήρες. */
    @Override
    public void send(Notification notification) {
        String to = notification.getCustomer() != null ? notification.getCustomer().getMobile() : "-";
        String text = notification.getText();
        if (text.length() > SMS_LENGTH) {
            text = text.substring(0, SMS_LENGTH - 1) + "…";
        }
        System.out.println("[SMS → " + to + "] " + text);
    }
}
