package banzu.model;

/**
 * A fill-up record (row) together with whether a supervisor approved it as an override.
 *
 * @param fillUp the recorded fill-up
 * @param overridden whether the fill-up has a supervisor override
 */
public record CardHistoryEntry(FillUp fillUp, boolean overridden) {
}
