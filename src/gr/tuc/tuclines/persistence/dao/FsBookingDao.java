package gr.tuc.tuclines.persistence.dao;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.booking.Booking;
import gr.tuc.tuclines.model.booking.BookingStatus;
import gr.tuc.tuclines.model.booking.Passenger;
import gr.tuc.tuclines.model.booking.PassengerCategory;
import gr.tuc.tuclines.model.booking.SalesChannel;
import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.Ticket;
import gr.tuc.tuclines.model.booking.TicketStatus;
import gr.tuc.tuclines.model.booking.Vehicle;
import gr.tuc.tuclines.model.booking.VehicleType;
import gr.tuc.tuclines.model.finance.PromoCode;
import gr.tuc.tuclines.model.finance.PromoType;
import gr.tuc.tuclines.model.fleet.Cabin;
import gr.tuc.tuclines.model.fleet.Ship;
import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.model.users.Customer;

/**
 * [Lab 7 — DAO] Υλοποίηση αρχείων, όπως η {@code FsRecipeDao}: μία κράτηση με τους επιβάτες,
 * τα οχήματα, τα εισιτήρια και τις συναλλαγές της. Κατά τη φόρτωση συνδέεται ξανά με το δρομολόγιο
 * και με τον πελάτη ή το πρακτορείο της. Τα προσωπικά δεδομένα (PII) κρυπτογραφούνται (NFR-08).
 */
public class FsBookingDao extends FsDao<Booking> implements BookingDAO {

    // Εξαρτώμενα DAO για την επίλυση συσχετίσεων κατά το unMarshal
    private final SailingDAO sailingDAO;
    private final CustomerDAO customerDAO;
    private final AgencyDAO agencyDAO;
    private final ShipDAO shipDAO;

    /** Δημιουργεί το DAO κρατήσεων με τις απαραίτητες εξαρτήσεις DAO. */
    public FsBookingDao(FsFolder<Booking> folder, SailingDAO sailingDAO, CustomerDAO customerDAO,
                        AgencyDAO agencyDAO, ShipDAO shipDAO) {
        super(folder);
        this.sailingDAO = sailingDAO;
        this.customerDAO = customerDAO;
        this.agencyDAO = agencyDAO;
        this.shipDAO = shipDAO;
    }

    @Override
    public List<Booking> loadBookings() {
        return loadAll();
    }

    @Override
    public Booking loadBooking(String code) {
        return load(code);
    }

    @Override
    public boolean storeBooking(Booking booking) {
        return store(booking);
    }

    @Override
    public boolean deleteBooking(String code) {
        return delete(code);
    }

    @Override
    protected String entity() {
        return "Booking";
    }

    @Override
    protected String keyOf(Booking booking) {
        return booking.getCode();
    }

    /** Ταξινόμηση από την παλαιότερη προς τη νεότερη, ώστε κάθε πελάτης να βλέπει τις κρατήσεις με τη σειρά που έγιναν. */
    @Override
    protected void sort(List<Map<String, Object>> files) {
        files.sort(Comparator.comparing(f -> time(f, "createdAt")));
    }

    // ---------------- booking -> πεδία JSON ----------------

    @Override
    protected Map<String, Object> marshal(Booking b) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", b.getCode());
        f.put("sailing", b.getSailing().getId());
        f.put("customer", b.getCustomer() == null ? null : PersonalData.encrypt(b.getCustomer().getEmail()));
        f.put("agency", b.getAgency() == null ? null : b.getAgency().getCode());
        f.put("agencyRef", b.getAgencyRef());
        f.put("salesChannel", b.getSalesChannel().name());
        f.put("createdAt", b.getCreatedAt());
        f.put("holdExpiresAt", b.getHoldExpiresAt());
        f.put("status", b.getStatus().name());
        f.put("totalAmount", b.getTotalAmount());
        f.put("promoCode", marshalPromo(b.getPromoCode()));
        List<Object> reservedSeats = new ArrayList<Object>();
        for (Map.Entry<SeatCategory, Integer> line : b.getReservedLines()) {
            Map<String, Object> seats = new LinkedHashMap<String, Object>();
            seats.put("category", line.getKey().name());
            seats.put("quantity", line.getValue());
            reservedSeats.add(seats);
        }
        f.put("reservedSeats", reservedSeats);
        f.put("reservedVehicles", b.getReservedVehicles());
        List<Object> passengers = new ArrayList<Object>();
        for (Passenger p : b.getPassengers()) {
            passengers.add(marshalPassenger(p));
        }
        f.put("passengers", passengers);
        List<Object> vehicles = new ArrayList<Object>();
        for (Vehicle v : b.getVehicles()) {
            Map<String, Object> vehicle = new LinkedHashMap<String, Object>();
            vehicle.put("type", v.getType().name());
            vehicle.put("licensePlate", PersonalData.encrypt(v.getLicensePlate()));
            vehicle.put("driver", b.getPassengers().indexOf(v.getDriver()));
            vehicle.put("boarded", v.isBoarded());
            vehicles.add(vehicle);
        }
        f.put("vehicles", vehicles);
        List<Object> tickets = new ArrayList<Object>();
        for (Ticket t : b.getTickets()) {
            Map<String, Object> ticket = new LinkedHashMap<String, Object>();
            ticket.put("number", t.getNumber());
            ticket.put("passenger", b.getPassengers().indexOf(t.getPassenger()));   // -1: εισιτήριο οχήματος
            ticket.put("vehicle", b.getVehicles().indexOf(t.getVehicle()));         // -1: εισιτήριο επιβάτη
            ticket.put("fare", t.getFare());
            ticket.put("discount", t.getDiscount());
            ticket.put("fee", t.getFee());
            ticket.put("status", t.getStatus().name());
            tickets.add(ticket);
        }
        f.put("tickets", tickets);
        f.put("transactions", FsHistory.marshalTransactions(b.getTransactions()));
        return f;
    }

    /** Μετατρέπει έναν επιβάτη σε πεδία JSON κρυπτογραφώντας τα προσωπικά του στοιχεία. */
    private static Map<String, Object> marshalPassenger(Passenger p) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("fullName", PersonalData.encrypt(p.getFullName()));
        f.put("idNumber", PersonalData.encrypt(p.getIdNumber()));
        f.put("category", p.getCategory().getName());
        f.put("discountDocNumber", PersonalData.encrypt(p.getDiscountDocNumber()));
        f.put("seatCategory", p.getSeatCategory().name());
        f.put("needsAssistance", p.isNeedsAssistance());
        f.put("cabinShip", p.getCabin() == null ? null : p.getCabin().getShip().getCode());
        f.put("cabin", p.getCabin() == null ? null : p.getCabin().getNumber());
        f.put("boarded", p.isBoarded());
        return f;
    }

    /** Μετατρέπει έναν κωδικό προσφοράς (PromoCode) σε πεδία JSON. */
    private static Map<String, Object> marshalPromo(PromoCode promo) {
        if (promo == null) {
            return null;
        }
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", promo.getCode());
        f.put("type", promo.getType().name());
        f.put("value", promo.getValue());
        f.put("validUntil", promo.getValidUntil());
        return f;
    }

    // ---------------- πεδία JSON -> booking ----------------

    @Override
    protected Booking unMarshal(Map<String, Object> f) {
        Sailing sailing = found(sailingDAO.loadSailing(text(f, "sailing")), "sailing " + text(f, "sailing"));
        Customer customer = null;
        if (f.get("customer") != null) {
            customer = found(customerDAO.loadCustomer(PersonalData.decrypt(text(f, "customer"))), "a customer");
        }
        Agency agency = null;
        if (f.get("agency") != null) {
            agency = found(agencyDAO.loadAgency(text(f, "agency")), "agency " + text(f, "agency"));
        }

        Booking booking = Booking.restore(text(f, "code"), sailing, customer, agency, text(f, "agencyRef"),
                SalesChannel.valueOf(text(f, "salesChannel")), time(f, "createdAt"), time(f, "holdExpiresAt"));
        try {
            unMarshalContents(f, booking);
            FsHistory.unMarshalTransactions(list(f, "transactions"), booking, agency);
        } catch (RuntimeException e) {
            booking.discard();   // Ένα αρχείο που διαβάστηκε ημιτελώς δεν πρέπει να δεσμεύει θέσεις
            throw e;
        }
        booking.restoreState(BookingStatus.valueOf(text(f, "status")), decimal(f, "totalAmount"));
        return booking;
    }

    /** Ανακατασκευάζει τα περιεχόμενα της κράτησης (κρατημένες θέσεις/οχήματα, επιβάτες, οχήματα, εισιτήρια). */
    private void unMarshalContents(Map<String, Object> f, Booking booking) {
        if (f.get("promoCode") != null) {
            booking.setPromoCode(unMarshalPromo((Map<?, ?>) f.get("promoCode")));
        }
        for (Map<String, Object> seats : list(f, "reservedSeats")) {
            booking.reserve(SeatCategory.valueOf(text(seats, "category")), integer(seats, "quantity"));
        }
        for (Map.Entry<?, ?> e : ((Map<?, ?>) f.get("reservedVehicles")).entrySet()) {
            booking.reserve(VehicleType.valueOf((String) e.getKey()), ((Number) e.getValue()).intValue());
        }
        for (Map<String, Object> p : list(f, "passengers")) {
            Passenger passenger = new Passenger(PersonalData.decrypt(text(p, "fullName")),
                    PersonalData.decrypt(text(p, "idNumber")), PassengerCategory.byName(text(p, "category")),
                    SeatCategory.valueOf(text(p, "seatCategory")), PersonalData.decrypt(text(p, "discountDocNumber")),
                    flag(p, "needsAssistance"));
            booking.addPassenger(passenger);
            passenger.restore(cabin(text(p, "cabinShip"), text(p, "cabin")), flag(p, "boarded"));
        }
        for (Map<String, Object> v : list(f, "vehicles")) {
            Vehicle vehicle = new Vehicle(VehicleType.valueOf(text(v, "type")),
                    PersonalData.decrypt(text(v, "licensePlate")), booking.getPassengers().get(integer(v, "driver")));
            booking.addVehicle(vehicle);
            vehicle.restore(flag(v, "boarded"));
        }
        for (Map<String, Object> t : list(f, "tickets")) {
            int passenger = integer(t, "passenger");
            booking.restoreTicket(text(t, "number"),
                    passenger >= 0 ? booking.getPassengers().get(passenger) : null,
                    passenger >= 0 ? null : booking.getVehicles().get(integer(t, "vehicle")),
                    decimal(t, "fare"), decimal(t, "discount"), decimal(t, "fee"),
                    TicketStatus.valueOf(text(t, "status")));
        }
    }

    private static PromoCode unMarshalPromo(Map<?, ?> f) {
        return new PromoCode((String) f.get("code"), PromoType.valueOf((String) f.get("type")),
                ((Number) f.get("value")).doubleValue(), LocalDate.parse((String) f.get("validUntil")));
    }

    /** Αναζητά την καμπίνα ενός πλοίου βάσει κωδικού πλοίου και αριθμού καμπίνας. */
    private Cabin cabin(String shipCode, String number) {
        if (number == null) {
            return null;
        }
        Ship ship = found(shipDAO.loadShip(shipCode), "ship " + shipCode);
        for (Cabin c : ship.getCabins()) {
            if (c.getNumber().equals(number)) {
                return c;
            }
        }
        throw new IllegalArgumentException("it refers to cabin " + number + " of " + shipCode + ", which is not stored");
    }
}
