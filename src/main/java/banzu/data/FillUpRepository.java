package banzu.data;

import banzu.model.FillUp;

/**
 * Where fill-ups get stored.
 *
 * <p>This is only the "plug". Diya's database class plugs into it and
 * does the real SQL. Because FillUp only knows about this interface, we
 * can test FillUp with a fake one before the database is ready.</p>
 */
public interface FillUpRepository {

    /**
     * Stores one fill-up in the fill_up table.
     *
     * @param fillUp a fill-up that already passed validate()
     * @return the new fill_up_id the database gave it
     */
    int save(FillUp fillUp);
}
