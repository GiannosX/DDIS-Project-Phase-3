package gr.tuc.tuclines.persistence.memory;

import gr.tuc.tuclines.model.schedule.Sailing;
import gr.tuc.tuclines.persistence.dao.SailingDAO;

class InMemorySailingDAO extends InMemoryDAO<Sailing, String> implements SailingDAO {

    InMemorySailingDAO() {
        super(Sailing::getId);
    }
}
