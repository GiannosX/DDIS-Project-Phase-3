package gr.tuc.tuclines.controller.notification;

import gr.tuc.tuclines.model.notification.Notification;

/** Προσομοιωμένη αποστολή email: καταγραφή στο log. */
public class EmailChannel implements ChannelSender {

    /** Καταγράφει την αποστολή email προς πελάτη ή πρακτορείο. */
    @Override
    public void send(Notification notification) {
        String to = notification.getCustomer() != null
                ? notification.getCustomer().getEmail()
                : notification.getAgency().getCode();
        System.out.println("[EMAIL → " + to + "] " + notification.getType() + ": " + notification.getText());
    }
}
