package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.schedule.SailingTemplate;

/**
 * [Lab 6 — DAO] In-memory implementation: counterpart of {@code lab.af.dao.dao.FsRecipeDao}.
 * Receives its DataSource (the {@code Map}) from {@link InMemoryDAOFactory}, just as
 * {@code FsRecipeDao} receives the {@code recipes} folder from {@code FsDAOFactory}.
 */
public class InMemorySailingTemplateDao implements SailingTemplateDAO {

    private Map<String, SailingTemplate> sailingTemplateStore;

    public InMemorySailingTemplateDao(Map<String, SailingTemplate> sailingTemplateStore) {
        this.sailingTemplateStore = sailingTemplateStore;
    }

    @Override
    public List<SailingTemplate> loadSailingTemplates() {
        List<SailingTemplate> r = new LinkedList<SailingTemplate>();
        for (SailingTemplate sailingTemplate : sailingTemplateStore.values()) {
            r.add(sailingTemplate);
        }
        return r;
    }

    @Override
    public SailingTemplate loadSailingTemplate(String code) {
        return sailingTemplateStore.get(code);
    }

    @Override
    public boolean storeSailingTemplate(SailingTemplate sailingTemplate) {
        sailingTemplateStore.put(sailingTemplate.getCode(), sailingTemplate);
        return true;
    }

    @Override
    public boolean deleteSailingTemplate(String code) {
        if (sailingTemplateStore.containsKey(code)) {
            sailingTemplateStore.remove(code);
            System.out.println("Sailing template " + code + " deleted.");
            return true;
        } else {
            System.out.println("Could not find sailing template " + code + " to delete.");
            return false;
        }
    }
}
