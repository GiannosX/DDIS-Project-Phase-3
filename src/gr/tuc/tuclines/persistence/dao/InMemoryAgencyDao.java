package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.agency.Agency;

/**
 * [Lab 6 — DAO] In-memory implementation: counterpart of {@code lab.af.dao.dao.FsRecipeDao}.
 * Receives its DataSource (the {@code Map}) from {@link InMemoryDAOFactory}, just as
 * {@code FsRecipeDao} receives the {@code recipes} folder from {@code FsDAOFactory}.
 */
public class InMemoryAgencyDao implements AgencyDAO {

    private Map<String, Agency> agencyStore;

    public InMemoryAgencyDao(Map<String, Agency> agencyStore) {
        this.agencyStore = agencyStore;
    }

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
