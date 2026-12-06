package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.agency.Agency;

/**
 * [Lab 6 — DAO] DAO interface for Agency: counterpart of {@code lab.af.dao.dao.RecipeDAO}.
 * Key: agency code, e.g. AEGH.
 */
public interface AgencyDAO {

    List<Agency> loadAgencies();

    // [Lab 6 — DAO] loadRecipe(code) from slide 20; in the FULL code the lookup is done in RecipeManager.getRecipe
    Agency loadAgency(String code);

    boolean storeAgency(Agency agency);

    boolean deleteAgency(String code);
}
