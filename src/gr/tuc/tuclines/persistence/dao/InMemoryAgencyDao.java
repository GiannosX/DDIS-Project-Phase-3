package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.agency.Agency;

/**
 * [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}.
 * Λαμβάνει το DataSource της (το {@code Map}) από το {@link InMemoryDAOFactory}, όπως η
 * {@code FsRecipeDao} λαμβάνει τον φάκελο {@code recipes} από το {@code FsDAOFactory}.
 */
public class InMemoryAgencyDao implements AgencyDAO {

    /** In-memory αποθήκη πρακτορείων με κλειδί τον κωδικό πρακτορείου. */
    private Map<String, Agency> agencyStore;

    /** Δημιουργεί το DAO πρακτορείων πάνω στο καθορισμένο {@code Map}. */
    public InMemoryAgencyDao(Map<String, Agency> agencyStore) {
        this.agencyStore = agencyStore;
    }

    // Μέθοδοι CRUD του interface AgencyDAO

    @Override
    public List<Agency> loadAgencies() {
        List<Agency> r = new LinkedList<Agency>();
        for (Agency agency : agencyStore.values()) {
            r.add(agency);
        }
        return r;
    }

    @Override
    public Agency loadAgency(String code) {
        return agencyStore.get(code);
    }

    @Override
    public boolean storeAgency(Agency agency) {
        agencyStore.put(agency.getCode(), agency);
        return true;
    }

    @Override
    public boolean deleteAgency(String code) {
        if (agencyStore.containsKey(code)) {
            agencyStore.remove(code);
            System.out.println("Agency " + code + " deleted.");
            return true;
        } else {
            System.out.println("Could not find agency " + code + " to delete.");
            return false;
        }
    }
}
