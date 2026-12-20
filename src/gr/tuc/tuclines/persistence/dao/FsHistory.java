package gr.tuc.tuclines.persistence.dao;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.finance.FinancialTransaction;
import gr.tuc.tuclines.model.finance.TransactionType;
import gr.tuc.tuclines.model.notification.Notification;
import gr.tuc.tuclines.model.notification.NotificationChannel;
import gr.tuc.tuclines.model.notification.NotificationType;
import gr.tuc.tuclines.model.users.Customer;

/**
 * The two lists that more than one file DAO writes: the notifications of a customer or an agency
 * (FR-OPS-07) and the financial transactions of a booking or an agency (NFR-09).
 */
final class FsHistory {

    private FsHistory() {
    }

    static List<Object> marshalNotifications(List<Notification> notifications) {
        List<Object> result = new ArrayList<Object>();
        for (Notification n : notifications) {
            Map<String, Object> f = new LinkedHashMap<String, Object>();
            f.put("type", n.getType().name());
            f.put("channel", n.getChannel().name());
            f.put("text", n.getText());
            f.put("sentAt", n.getSentAt());
            f.put("sailing", n.getSailing().getId());
            result.add(f);
        }
        return result;
    }

    /** Makes the notifications again. The constructor gives each one to its receiver and sailing. */
    static void unMarshalNotifications(List<Map<String, Object>> notifications, SailingDAO sailingDAO,
                                       Customer customer, Agency agency) {
        for (Map<String, Object> f : notifications) {
            String sailing = FsDao.text(f, "sailing");
            Notification.restore(NotificationType.valueOf(FsDao.text(f, "type")),
                    NotificationChannel.valueOf(FsDao.text(f, "channel")), FsDao.text(f, "text"),
                    FsDao.found(sailingDAO.loadSailing(sailing), "sailing " + sailing),
                    customer, agency, FsDao.time(f, "sentAt"));
        }
    }

    static List<Object> marshalTransactions(List<FinancialTransaction> transactions) {
        List<Object> result = new ArrayList<Object>();
        for (FinancialTransaction t : transactions) {
            Map<String, Object> f = new LinkedHashMap<String, Object>();
            f.put("type", t.getType().name());
            f.put("amount", t.getAmount());
            f.put("timestamp", t.getTimestamp());
            f.put("reason", t.getReason());
            f.put("providerReference", t.getProviderReference());
            // a reversal says which transaction of the same list it reverses
            f.put("reverses", t.getReverses() == null ? null : transactions.indexOf(t.getReverses()));
            result.add(f);
        }
        return result;
    }

    /** Makes the transactions again. The constructor gives each one to its booking and agency. */
    static void unMarshalTransactions(List<Map<String, Object>> transactions, Booking booking, Agency agency) {
        List<FinancialTransaction> made = new ArrayList<FinancialTransaction>();
        for (Map<String, Object> f : transactions) {
            TransactionType type = TransactionType.valueOf(FsDao.text(f, "type"));
            if (type == TransactionType.REVERSAL) {
                made.add(made.get(FsDao.integer(f, "reverses"))
                        .reverse(FsDao.time(f, "timestamp"), FsDao.text(f, "reason")));
            } else {
                made.add(new FinancialTransaction(type, FsDao.decimal(f, "amount"), FsDao.time(f, "timestamp"),
                        FsDao.text(f, "reason"), FsDao.text(f, "providerReference"), booking, agency));
            }
        }
    }
}
