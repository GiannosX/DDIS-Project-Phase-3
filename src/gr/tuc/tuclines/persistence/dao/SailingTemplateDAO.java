package gr.tuc.tuclines.persistence.dao;

import java.util.List;

import gr.tuc.tuclines.model.schedule.SailingTemplate;

/**
 * [Lab 6 — DAO] DAO interface for SailingTemplate: counterpart of {@code lab.af.dao.dao.RecipeDAO}.
 * Key: template code, e.g. T101.
 */
public interface SailingTemplateDAO {
    List<SailingTemplate> loadSailingTemplates();

    // [Lab 6 — DAO] loadRecipe(code) from slide 20; in the FULL code the lookup is done in RecipeManager.getRecipe
    SailingTemplate loadSailingTemplate(String code);

    boolean storeSailingTemplate(SailingTemplate sailingTemplate);

    boolean deleteSailingTemplate(String code);
}
