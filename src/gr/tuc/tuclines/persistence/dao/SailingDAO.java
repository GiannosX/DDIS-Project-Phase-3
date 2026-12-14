package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.schedule.Sailing;

/**
 * [Lab 6 — DAO] DAO interface for Sailing: counterpart of {@code lab.af.dao.dao.RecipeDAO}.
 * Key: sailingId, e.g. T101-20270706 (ReadMe §3.1).
 */
public interface SailingDAO {
    // TODO: specific queries, e.g. search by date or port

    List<Sailing> loadSailings();

    // [Lab 6 — DAO] loadRecipe(code) from slide 20; in the FULL code the lookup is done in RecipeManager.getRecipe
    Sailing loadSailing(String sailingId);

    boolean storeSailing(Sailing sailing);

    boolean deleteSailing(String sailingId);
}
