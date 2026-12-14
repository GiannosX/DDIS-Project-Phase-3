package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.fleet.Port;

/**
 * [Lab 6 — DAO] DAO interface for Port: counterpart of {@code lab.af.dao.dao.RecipeDAO}.
 * Key: port code, e.g. CHQ.
 */
public interface PortDAO {
    List<Port> loadPorts();

    // [Lab 6 — DAO] loadRecipe(code) from slide 20; in the FULL code the lookup is done in RecipeManager.getRecipe
    Port loadPort(String code);

    boolean storePort(Port port);

    boolean deletePort(String code);
}
