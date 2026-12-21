package gr.tuc.tuclines.controller.notification;

import gr.tuc.tuclines.model.notification.Notification;

/**
 * Ειδοποίηση μέσα στην εφαρμογή. Δεν χρειάζεται εξωτερική αποστολή: η Notification έχει ήδη
 * μπει στη λίστα του πελάτη και φαίνεται στην οθόνη «Ειδοποιήσεις» (NotificationsView).
 */
public class InAppChannel implements ChannelSender {

    /** Καταγράφει την ειδοποίηση εντός της εφαρμογής (IN_APP). */
    @Override
    public void send(Notification notification) {
        System.out.println("[IN-APP] " + notification.getType() + ": " + notification.getText());
    }
}
