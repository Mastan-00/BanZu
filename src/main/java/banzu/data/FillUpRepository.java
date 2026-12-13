package banzu.data;

import banzu.model.FillUp;
import java.util.List;
import java.util.Optional;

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

    /**
     * Finds the most recent fill-up for a card. WeeklyCheckService uses
     * it to see if the card was already used this week.
     *
     * @param cardID the card, e.g. "C0000001"
     * @return the latest fill-up, or empty if the card was never used
     */
    Optional<FillUp> findLastForCard(String cardID);

    /**
     * Finds every fill-up of one card, newest first, for the card history screen (US5).
     *
     * <p>It has a default body so test fakes that never need the history don't have to
     * write this method. SqliteFillUpRepository replaces it with the real SQL.</p>
     *
     * @param cardID the card, e.g. "C0000001"
     * @return all its fill-ups; an empty list (never null) if the card was never used
     * @throws IllegalArgumentException if the card ID is empty
     * @throws UnsupportedOperationException if this repository can't search the history
     */
    default List<FillUp> findByCard(String cardID) {
        throw new UnsupportedOperationException("This FillUpRepository can't search a card's history.");
    }
}
