package gr.tuc.tuclines.persistence.dao;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import gr.tuc.tuclines.model.schedule.SailingTemplate;

/**
 * [Lab 7 — DAO] Υλοποίηση στη μνήμη (in-memory): αντίστοιχο της {@code lab.af.dao.dao.FsRecipeDao}.
 * Λαμβάνει το DataSource της (το {@code Map}) από το {@link InMemoryDAOFactory}, όπως η
 * {@code FsRecipeDao} λαμβάνει τον φάκελο {@code recipes} από το {@code FsDAOFactory}.
 */
public class InMemorySailingTemplateDao implements SailingTemplateDAO {

    /** In-memory αποθήκη προτύπων δρομολογίων με κλειδί τον κωδικό προτύπου. */
    private Map<String, SailingTemplate> sailingTemplateStore;

    /** Δημιουργεί το DAO προτύπων δρομολογίων πάνω στο καθορισμένο {@code Map}. */
    public InMemorySailingTemplateDao(Map<String, SailingTemplate> sailingTemplateStore) {
        this.sailingTemplateStore = sailingTemplateStore;
    }

    // Μέθοδοι CRUD του interface SailingTemplateDAO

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
