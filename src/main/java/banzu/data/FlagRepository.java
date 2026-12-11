package banzu.data;

import banzu.model.Flag;

/**
 * Where refused taps get stored (the flag table).
 * The supervisor's daily summary reads them back (US7).
 */
public interface FlagRepository {

    /**
     * Stores one refused tap.
     *
     * @param flag what happened, where and why
     */
    void save(Flag flag);
}
