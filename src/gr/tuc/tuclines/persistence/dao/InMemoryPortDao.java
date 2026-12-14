package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.fleet.Port;

/**
 * [Lab 6 — DAO] In-memory implementation: counterpart of {@code lab.af.dao.dao.FsRecipeDao}.
 * Receives its DataSource (the {@code Map}) from {@link InMemoryDAOFactory}, just as
 * {@code FsRecipeDao} receives the {@code recipes} folder from {@code FsDAOFactory}.
 */
public class InMemoryPortDao implements PortDAO {

    private Map<String, Port> portStore;

    public InMemoryPortDao(Map<String, Port> portStore) {
        this.portStore = portStore;
    }

    @Override
    public List<Port> loadPorts() {
        List<Port> r = new LinkedList<Port>();
        for (Port port : portStore.values()) {
            r.add(port);
        }
        return r;
    }

    @Override
    public Port loadPort(String code) {
        return portStore.get(code);
    }

    @Override
    public boolean storePort(Port port) {
        portStore.put(port.getCode(), port);
        return true;
    }

    @Override
    public boolean deletePort(String code) {
        if (portStore.containsKey(code)) {
            portStore.remove(code);
            System.out.println("Port " + code + " deleted.");
            return true;
        } else {
            System.out.println("Could not find port " + code + " to delete.");
            return false;
        }
    }
}
