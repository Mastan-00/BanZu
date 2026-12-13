package banzu.data;

import banzu.model.FillUp;
import banzu.model.SupervisorOverride;
import java.util.Optional;

/**
 * Where supervisor overrides get stored (the override table).
 * Like the other repositories, this is just the plug. SqliteOverrideRepository does the SQL.
 */
public interface OverrideRepository {

    /**
     * Stores the fill-up and its override together. Either both are saved or neither,
     * so we never end up with a second fill-up that has no override behind it.
     *
     * @param fillUp   the new fill-up, already passed validate()
     * @param override who approved it, why and when
     * @return the new fill_up_id the database gave the fill-up
     */
    int saveWithFillUp(FillUp fillUp, SupervisorOverride override);

    /**
     * Finds the override behind a fill-up, if there was one.
     * The daily summary uses this to mark overridden fill-ups (US7).
     *
     * @param fillUpId the fill-up to look up
     * @return the override, or empty if it was a normal fill-up
     */
    Optional<SupervisorOverride> findByFillUp(int fillUpId);
}
