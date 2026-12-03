package gr.tuc.tuclines.integration.payment;

import gr.tuc.tuclines.model.finance.PaymentMethod;

/** Πάροχος πληρωμών (Κάρτα / IRIS). Νέος πάροχος = νέα υλοποίηση (NFR-11). */
public interface PaymentProvider {

    /** @return αναφορά του παρόχου για το καθολικό, ή null αν απορρίφθηκε */
    String charge(PaymentMethod method, double amount, String bookingCode);

    /** @return αναφορά του παρόχου, ή null αν απέτυχε */
    String refund(PaymentMethod method, double amount, String bookingCode);
}
