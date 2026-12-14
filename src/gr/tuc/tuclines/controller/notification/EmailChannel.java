package gr.tuc.tuclines.controller.notification;

import gr.tuc.tuclines.model.notification.Notification;

public class EmailChannel implements ChannelSender {

    @Override
    public void send(Notification notification) {
        // TODO: προσομοίωση αποστολής (π.χ. καταγραφή στο log)
    }
}
