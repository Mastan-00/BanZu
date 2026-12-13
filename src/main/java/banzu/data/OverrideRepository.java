package banzu.data;

import banzu.model.SupervisorOverride;
import java.util.Optional;

/**
 * Where supervisor overrides get stored (the override table).
 * Like the other repositories, this is just the plug. SqliteOverrideRepository does the SQL.
 */
public interface OverrideRepository {

    /**
     * Stores one override, linked to the fill-up it allowed.
     *
     * @param fillUpId the fill-up that was saved because of this override
     * @param override who approved it, why and when
     * @return the new override_id the database gave it
     */
    int save(int fillUpId, SupervisorOverride override);

    /**
     * Finds the override behind a fill-up, if there was one.
     * The daily summary uses this to mark overridden fill-ups (US7).
     *
     * @param fillUpId the fill-up to look up
     * @return the override, or empty if it was a normal fill-up
     */
    Optional<SupervisorOverride> findByFillUp(int fillUpId);
}
