package gr.tuc.tuclines.controller.notification;

import gr.tuc.tuclines.model.notification.Notification;

/** Strategy: αποστολή σε ένα κανάλι (NFR-11: νέο κανάλι = νέα κλάση). */
public interface ChannelSender {

    void send(Notification notification);
}
