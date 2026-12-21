package gr.tuc.tuclines.model.agency;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import gr.tuc.tuclines.model.booking.SeatCategory;
import gr.tuc.tuclines.model.booking.VehicleType;

/**
 * Ένα αίτημα του Agency Service (RESERVE, ISSUE, CANCEL, SETTLEMENT), μετά το parsing (οδηγός §3.2).
 * Μη έγκυρα/κακοσχηματισμένα αιτήματα που διαθέτουν requestId φέρουν μη-null {@code parseError},
 * ώστε ο επεξεργαστής να υποβάλει αποτέλεσμα REJECTED αντί να καταρρεύσει.
 */
public class AgencyRequest {

    /** Τύπος αιτήματος του Agency Service. */
    public enum Type { RESERVE, ISSUE, CANCEL, SETTLEMENT }

    /** Μία γραμμή στο πεδίο RESERVE.accommodations. */
    public static final class AccommodationItem {
        private final SeatCategory category;
        private final String rawCategory;
        private final int quantity;
        private final Integer occupantsPerCabin;

        public AccommodationItem(SeatCategory category, String rawCategory, int quantity, Integer occupantsPerCabin) {
            this.category = category;
            this.rawCategory = rawCategory;
            this.quantity = quantity;
            this.occupantsPerCabin = occupantsPerCabin;
        }

        // Getters
        public SeatCategory getCategory() { return category; }
        public String getRawCategory() { return rawCategory; }
        public int getQuantity() { return quantity; }
        public Integer getOccupantsPerCabin() { return occupantsPerCabin; }
    }

    /** Μία γραμμή στο πεδίο RESERVE.vehicles. */
    public static final class VehicleItem {
        private final VehicleType category;
        private final String rawCategory;
        private final int quantity;

        public VehicleItem(VehicleType category, String rawCategory, int quantity) {
            this.category = category;
            this.rawCategory = rawCategory;
            this.quantity = quantity;
        }

        // Getters
        public VehicleType getCategory() { return category; }
        public String getRawCategory() { return rawCategory; }
        public int getQuantity() { return quantity; }
    }

    /** Ένας επιβάτης στο πεδίο ISSUE.passengers. */
    public static final class PassengerItem {
        private final int index;
        private final String firstName;
        private final String lastName;
        private final String sex;
        private final String birthDate;
        private final String nationality;
        private final String idDocument;
        private final String discountCategory;
        private final String discountDocument;
        private final Integer accommodationIndex;
        private final Integer cabinNo;
        private final boolean needsAssistance;

        public PassengerItem(int index, String firstName, String lastName, String sex, String birthDate,
                             String nationality, String idDocument, String discountCategory,
                             String discountDocument, Integer accommodationIndex, Integer cabinNo,
                             boolean needsAssistance) {
            this.index = index;
            this.firstName = firstName;
            this.lastName = lastName;
            this.sex = sex;
            this.birthDate = birthDate;
            this.nationality = nationality;
            this.idDocument = idDocument;
            this.discountCategory = discountCategory;
            this.discountDocument = discountDocument;
            this.accommodationIndex = accommodationIndex;
            this.cabinNo = cabinNo;
            this.needsAssistance = needsAssistance;
        }

        // Getters
        public int getIndex() { return index; }
        public String getFirstName() { return firstName; }
        public String getLastName() { return lastName; }
        public String getFullName() {
            String f = firstName == null ? "" : firstName.trim();
            String l = lastName == null ? "" : lastName.trim();
            return (f + " " + l).trim();
        }
        public String getSex() { return sex; }
        public String getBirthDate() { return birthDate; }
        public String getNationality() { return nationality; }
        public String getIdDocument() { return idDocument; }
        public String getDiscountCategory() { return discountCategory; }
        public String getDiscountDocument() { return discountDocument; }
        public Integer getAccommodationIndex() { return accommodationIndex; }
        public Integer getCabinNo() { return cabinNo; }
        public boolean isNeedsAssistance() { return needsAssistance; }
    }

    /** Ένα όχημα στο πεδίο ISSUE.vehicles. */
    public static final class IssueVehicleItem {
        private final int index;
        private final VehicleType category;
        private final String rawCategory;
        private final String plateNumber;
        private final Integer driverIndex;

        public IssueVehicleItem(int index, VehicleType category, String rawCategory,
                                String plateNumber, Integer driverIndex) {
            this.index = index;
            this.category = category;
            this.rawCategory = rawCategory;
            this.plateNumber = plateNumber;
            this.driverIndex = driverIndex;
        }

        // Getters
        public int getIndex() { return index; }
        public VehicleType getCategory() { return category; }
        public String getRawCategory() { return rawCategory; }
        public String getPlateNumber() { return plateNumber; }
        public Integer getDriverIndex() { return driverIndex; }
    }

    private final String requestId;
    private final Type type;
    private final String agencyCode;
    private final String agencyRef;
    private final LocalDateTime createdAt;

    // Πεδία για RESERVE
    private String sailingId;
    private String routeCode;
    private String fromPort;
    private String toPort;
    private LocalDateTime departure;
    private String shipCode;
    private List<AccommodationItem> accommodations = Collections.emptyList();
    private List<VehicleItem> vehicles = Collections.emptyList();
    private int infantsWithoutSeat;

    // Πεδία για ISSUE
    private List<PassengerItem> passengers = Collections.emptyList();
    private List<IssueVehicleItem> issueVehicles = Collections.emptyList();
    private String contactEmail;
    private String contactPhone;

    // Πεδία για CANCEL
    private List<Integer> passengerIndexes = Collections.emptyList();
    private List<Integer> vehicleIndexes = Collections.emptyList();

    // Πεδία για SETTLEMENT
    private Double amount;
    private String currency;
    private String paymentReference;
    private LocalDateTime paidAt;

    // Σφάλμα επιπέδου parsing (αν είναι μη-null -> απόρριψη χωρίς κατάρρευση)
    private String parseError;

    /** Constructor αιτήματος πρακτορείου με τα βασικά αναγνωριστικά πεδία. */
    public AgencyRequest(String requestId, Type type, String agencyCode, String agencyRef, LocalDateTime createdAt) {
        this.requestId = requestId;
        this.type = type;
        this.agencyCode = agencyCode;
        this.agencyRef = agencyRef;
        this.createdAt = createdAt;
    }

    /** Δημιουργεί ένα κακοσχηματισμένο αίτημα που διατηρεί το requestId και το μήνυμα σφάλματος parsing. */
    public static AgencyRequest malformed(String requestId, String agencyCode, LocalDateTime createdAt, String parseError) {
        AgencyRequest r = new AgencyRequest(requestId, null, agencyCode, null, createdAt);
        r.setParseError(parseError);
        return r;
    }

    // Getters και setters του αιτήματος
    public String getRequestId() { return requestId; }
    public Type getType() { return type; }
    public String getAgencyCode() { return agencyCode; }
    public String getAgencyRef() { return agencyRef; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public String getSailingId() { return sailingId; }
    public void setSailingId(String sailingId) { this.sailingId = sailingId; }

    public String getRouteCode() { return routeCode; }
    public void setRouteCode(String routeCode) { this.routeCode = routeCode; }

    public String getFromPort() { return fromPort; }
    public void setFromPort(String fromPort) { this.fromPort = fromPort; }

    public String getToPort() { return toPort; }
    public void setToPort(String toPort) { this.toPort = toPort; }

    public LocalDateTime getDeparture() { return departure; }
    public void setDeparture(LocalDateTime departure) { this.departure = departure; }

    public String getShipCode() { return shipCode; }
    public void setShipCode(String shipCode) { this.shipCode = shipCode; }

    public List<AccommodationItem> getAccommodations() { return accommodations; }
    public void setAccommodations(List<AccommodationItem> accommodations) {
        this.accommodations = accommodations == null ? Collections.emptyList() : Collections.unmodifiableList(accommodations);
    }

    public List<VehicleItem> getVehicles() { return vehicles; }
    public void setVehicles(List<VehicleItem> vehicles) {
        this.vehicles = vehicles == null ? Collections.emptyList() : Collections.unmodifiableList(vehicles);
    }

    public int getInfantsWithoutSeat() { return infantsWithoutSeat; }
    public void setInfantsWithoutSeat(int infantsWithoutSeat) { this.infantsWithoutSeat = infantsWithoutSeat; }

    public List<PassengerItem> getPassengers() { return passengers; }
    public void setPassengers(List<PassengerItem> passengers) {
        this.passengers = passengers == null ? Collections.emptyList() : Collections.unmodifiableList(passengers);
    }

    public List<IssueVehicleItem> getIssueVehicles() { return issueVehicles; }
    public void setIssueVehicles(List<IssueVehicleItem> issueVehicles) {
        this.issueVehicles = issueVehicles == null ? Collections.emptyList() : Collections.unmodifiableList(issueVehicles);
    }

    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }

    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }

    public List<Integer> getPassengerIndexes() { return passengerIndexes; }
    public void setPassengerIndexes(List<Integer> passengerIndexes) {
        this.passengerIndexes = passengerIndexes == null ? Collections.emptyList() : Collections.unmodifiableList(passengerIndexes);
    }

    public List<Integer> getVehicleIndexes() { return vehicleIndexes; }
    public void setVehicleIndexes(List<Integer> vehicleIndexes) {
        this.vehicleIndexes = vehicleIndexes == null ? Collections.emptyList() : Collections.unmodifiableList(vehicleIndexes);
    }

    public Double getAmount() { return amount; }
    public void setAmount(Double amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String paymentReference) { this.paymentReference = paymentReference; }

    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }

    public String getParseError() { return parseError; }
    public void setParseError(String parseError) { this.parseError = parseError; }
}
