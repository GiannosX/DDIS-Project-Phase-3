package gr.tuc.tuclines.persistence.dao;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.agency.Agency;
import gr.tuc.tuclines.model.finance.FinancialTransaction;

/**
 * [Lab 7 — DAO] File implementation, like {@code FsRecipeDao}: an agency, its balance, the message
 * history and the settlements. The transactions of a booking are in the file of the booking.
 */
public class FsAgencyDao extends FsDao<Agency> implements AgencyDAO {

    private final SailingDAO sailingDAO;

    public FsAgencyDao(FsFolder<Agency> folder, SailingDAO sailingDAO) {
        super(folder);
        this.sailingDAO = sailingDAO;
    }

    @Override
    public List<Agency> loadAgencies() {
        return loadAll();
    }

    @Override
    public Agency loadAgency(String code) {
        return load(code);
    }

    @Override
    public boolean storeAgency(Agency agency) {
        return store(agency);
    }

    @Override
    public boolean deleteAgency(String code) {
        return delete(code);
    }

    @Override
    protected String entity() {
        return "Agency";
    }

    @Override
    protected String keyOf(Agency agency) {
        return agency.getCode();
    }

    @Override
    protected Map<String, Object> marshal(Agency a) {
        Map<String, Object> f = new LinkedHashMap<String, Object>();
        f.put("code", a.getCode());
        f.put("name", a.getName());
        f.put("commissionRate", a.getCommissionRate());
        f.put("creditLimit", a.getCreditLimit());
        f.put("balance", a.getBalance());
        List<FinancialTransaction> settlements = new ArrayList<FinancialTransaction>();
        for (FinancialTransaction t : a.getTransactions()) {
            if (t.getBooking() == null) {
                settlements.add(t);
            }
        }
        f.put("transactions", FsHistory.marshalTransactions(settlements));
        f.put("notifications", FsHistory.marshalNotifications(a.getNotifications()));
        return f;
    }

    @Override
    protected Agency unMarshal(Map<String, Object> f) {
        Agency agency = new Agency(text(f, "code"), text(f, "name"), decimal(f, "commissionRate"),
                decimal(f, "creditLimit"), decimal(f, "balance"));
        FsHistory.unMarshalTransactions(list(f, "transactions"), null, agency);
        FsHistory.unMarshalNotifications(list(f, "notifications"), sailingDAO, null, agency);
        return agency;
    }
}
