package gr.tuc.tuclines.integration.payment;

import java.io.StringReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.helpers.DefaultHandler;

import gr.tuc.tuclines.integration.GatewayException;
import gr.tuc.tuclines.integration.NetDataManager;
import gr.tuc.tuclines.integration.payment.PaymentResult.Reason;
import gr.tuc.tuclines.model.finance.PaymentMethod;
import gr.tuc.tuclines.model.finance.PaymentType;

/**
 * [Lab 5 — Adapter] Προσαρμόζει το ErmisGate (XML, ποσά "125,50", οδηγός §5.3–§5.4) στη διεπαφή
 * {@link PaymentProvider}. Εξυπηρετεί κάρτες και IRIS.
 * <ul>
 *   <li>Ο monadikos_kodikos είναι το κλειδί της προσπάθειας: μια επανάληψη επιστρέφει την ίδια
 *       συναλλαγή, χωρίς δεύτερη χρέωση. Αν το αποτέλεσμα μείνει άγνωστο, η πληρωμή αναζητείται
 *       με αυτόν ({@code ermisFindPayment}).</li>
 *   <li>Τα επιχειρηματικά σφάλματα έρχονται με HTTP 200 και {@code <apotelesma>SFALMA</apotelesma>}:
 *       ελέγχεται πάντα το σώμα.</li>
 *   <li>IRIS: η πληρωμή ξεκινά EKKREMEI και κρίνεται στους ελέγχους του {@link #check}. Ένας έλεγχος
 *       που αποτυγχάνει ή επιστρέφει κομμένο XML σημαίνει «άγνωστη κατάσταση», όχι απόρριψη.</li>
 * </ul>
 */
public class ErmisGateAdapter implements PaymentProvider {

    private final NetDataManager gateway;

    /** Δημιουργεί τον adapter πάνω στο κοινό σημείο σύνδεσης με τον server. */
    public ErmisGateAdapter(NetDataManager gateway) {
        this.gateway = Objects.requireNonNull(gateway, "gateway");
    }

    @Override
    public boolean supports(PaymentType type) {
        return type == PaymentType.CARD || type == PaymentType.IRIS;
    }

    // ---------------- Χρέωση ----------------

    @Override
    public PaymentResult charge(PaymentMethod method, String cvv, double amount, String bookingCode, String paymentKey)
            throws GatewayException {
        StringBuilder xml = new StringBuilder("<pliromi>");
        element(xml, "monadikos_kodikos", paymentKey);
        if (method.getType() == PaymentType.CARD) {
            if (method.getExpiry() == null) {
                throw new IllegalArgumentException("The card has no expiry date");
            }
            element(xml, "methodos", "KARTA");
            element(xml, "poso", toPoso(amount));
            element(xml, "nomisma", "EUR");
            element(xml, "perigrafi", "Κράτηση " + bookingCode);
            xml.append("<karta>");
            element(xml, "arithmos", method.getDetails());
            element(xml, "lixi", String.format("%02d/%d", method.getExpiry().getMonthValue(), method.getExpiry().getYear()));
            element(xml, "cvv", cvv == null ? "" : cvv);
            element(xml, "katoxos", method.getHolder());
            xml.append("</karta>");
        } else {
            element(xml, "methodos", "IRIS");
            element(xml, "poso", toPoso(amount));
            element(xml, "nomisma", "EUR");
            element(xml, "perigrafi", "Κράτηση " + bookingCode);
            xml.append("<iris>");
            element(xml, "kinito", method.getDetails());
            xml.append("</iris>");
        }
        xml.append("</pliromi>");

        Reply reply;
        try {
            reply = gateway.ermisCreatePayment(xml.toString(), ErmisGateAdapter::readReply);
        } catch (GatewayException e) {
            if (!e.isTransient()) {
                throw e;
            }
            // Δεν ξέρουμε αν η πληρωμή δημιουργήθηκε: την αναζητούμε με τον μοναδικό κωδικό (§5.4).
            reply = find(paymentKey);
            if (reply == null) {
                throw e;
            }
        }
        if (!reply.ok && "E04".equals(reply.errorCode)) {
            return PaymentResult.declined(null, Reason.INVALID_DETAILS, reply.errorText);
        }
        return toResult(reply);
    }

    /** Η πληρωμή με αυτόν τον μοναδικό κωδικό, ή null αν δεν βρέθηκε ή αν η αναζήτηση απέτυχε. */
    private Reply find(String paymentKey) {
        try {
            Reply found = gateway.ermisFindPayment(paymentKey, ErmisGateAdapter::readReply);
            return found.ok ? found : null;
        } catch (GatewayException e) {
            System.err.println("[ErmisGate] Payment " + paymentKey + " not found: " + e.getMessage());
            return null;
        }
    }

    /** Ένας έλεγχος κατάστασης (polling): μία κλήση, όπως ορίζει ο οδηγός για το IRIS. */
    @Override
    public PaymentResult check(String reference) throws GatewayException {
        return toResult(gateway.ermisCheckPayment(reference, ErmisGateAdapter::readReply));
    }

    // ---------------- Επιστροφή χρημάτων ----------------

    @Override
    public String refund(String reference, double amount, String refundKey, String reason) throws GatewayException {
        StringBuilder xml = new StringBuilder("<epistrofi>");
        element(xml, "monadikos_kodikos", refundKey);
        element(xml, "poso", toPoso(amount));
        element(xml, "aitiologia", reason);
        xml.append("</epistrofi>");
        Reply reply = gateway.ermisRefund(reference, xml.toString(), ErmisGateAdapter::readRefundReply);
        if (!reply.ok) {
            throw new GatewayException("ErmisGate " + reply.errorCode + ": " + reply.errorText, 200, false, null);
        }
        return reply.refundCode;
    }

    // ---------------- Απαντήσεις ----------------

    /** Τα στοιχεία μιας απάντησης {@code <apantisi>}. */
    private static final class Reply {
        boolean ok;
        String errorCode;
        String errorText;
        String kodikos;
        String katastasi;
        String aitia;
        String refundCode;
    }

    /** EGKRITHIKE / EKKREMEI / APORRIFTHIKE / ELIXE → APPROVED / PENDING / DECLINED. */
    private static PaymentResult toResult(Reply reply) throws GatewayException {
        if (!reply.ok) {
            throw new GatewayException("ErmisGate " + reply.errorCode + ": " + reply.errorText, 200, false, null);
        }
        switch (reply.katastasi) {
            case "EGKRITHIKE":
                return PaymentResult.approved(reply.kodikos);
            case "EKKREMEI":
                return PaymentResult.pending(reply.kodikos);
            case "APORRIFTHIKE":
                return PaymentResult.declined(reply.kodikos, reasonOf(reply.aitia, Reason.BANK_DECLINED), reply.aitia);
            case "ELIXE":
                return PaymentResult.declined(reply.kodikos, reasonOf(reply.aitia, Reason.NO_RESPONSE), reply.aitia);
            default:
                // MERIKI_EPISTROFI / EPISTRAFIKE: η πληρωμή έχει ήδη επιστραφεί, δεν πληρώνει την κράτηση.
                return PaymentResult.declined(reply.kodikos, Reason.OTHER, reply.katastasi);
        }
    }

    private static Reason reasonOf(String aitia, Reason none) {
        switch (aitia) {
            case "ANEPARKES_YPOLOIPO":
                return Reason.INSUFFICIENT_FUNDS;
            case "LIGMENI_KARTA":
                return Reason.EXPIRED_CARD;
            case "ARNISI_TRAPEZAS":
                return Reason.BANK_DECLINED;
            case "ARNISI_PELATI":
                return Reason.CUSTOMER_DECLINED;
            case "LIXI_PROTHESMIAS":
                return Reason.NO_RESPONSE;
            case "":
                return none;
            default:
                return Reason.OTHER;
        }
    }

    /**
     * Διαβάζει το {@code <apantisi>}. Κομμένο ή άκυρο XML, ή OK χωρίς {@code <synallagi>}:
     * IllegalArgumentException, οπότε η κλήση ξαναγίνεται (με τον ίδιο κωδικό).
     */
    private static Reply readReply(String body) {
        Element root = parse(body);
        if (!"apantisi".equals(root.getTagName())) {
            throw new IllegalArgumentException("Unexpected root <" + root.getTagName() + ">");
        }
        Reply reply = new Reply();
        String apotelesma = text(root, "apotelesma");
        if ("SFALMA".equals(apotelesma)) {
            Element sfalma = child(root, "sfalma");
            reply.errorCode = sfalma.getAttribute("kodikos");
            reply.errorText = sfalma.getTextContent().trim();
            return reply;
        }
        if (!"OK".equals(apotelesma)) {
            throw new IllegalArgumentException("Unknown apotelesma: " + apotelesma);
        }
        Element synallagi = child(root, "synallagi");
        reply.ok = true;
        reply.kodikos = required(synallagi, "kodikos");
        reply.katastasi = required(synallagi, "katastasi");
        reply.aitia = synallagi.getAttribute("aitia");
        NodeList refunds = root.getElementsByTagName("epistrofi");
        if (refunds.getLength() > 0) {
            reply.refundCode = ((Element) refunds.item(0)).getAttribute("kodikos");
        }
        return reply;
    }

    /** Όπως {@link #readReply}, και μια επιτυχημένη επιστροφή πρέπει να έχει κωδικό. */
    private static Reply readRefundReply(String body) {
        Reply reply = readReply(body);
        if (reply.ok && (reply.refundCode == null || reply.refundCode.isBlank())) {
            throw new IllegalArgumentException("Refund reply without <epistrofi kodikos>");
        }
        return reply;
    }

    private static Element parse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // Ασφαλής ανάγνωση: χωρίς DOCTYPE και εξωτερικές οντότητες.
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler()); // σιωπηλά: το σφάλμα γίνεται εξαίρεση
            return builder.parse(new InputSource(new StringReader(xml))).getDocumentElement();
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid ErmisGate XML: " + e.getMessage(), e);
        }
    }

    private static Element child(Element parent, String tag) {
        NodeList list = parent.getElementsByTagName(tag);
        if (list.getLength() == 0) {
            throw new IllegalArgumentException("Missing <" + tag + ">");
        }
        return (Element) list.item(0);
    }

    private static String text(Element parent, String tag) {
        return child(parent, tag).getTextContent().trim();
    }

    private static String required(Element element, String attribute) {
        String value = element.getAttribute(attribute);
        if (value.isBlank()) {
            throw new IllegalArgumentException("Missing attribute " + attribute);
        }
        return value;
    }

    // ---------------- Σύνθεση του XML ----------------

    private static void element(StringBuilder xml, String tag, String value) {
        xml.append('<').append(tag).append('>').append(escape(value)).append("</").append(tag).append('>');
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    /** Ευρώ με δεκαδικό κόμμα (125,50). */
    static String toPoso(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }
}
