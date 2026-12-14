package banzu.data;

import banzu.model.CardState;
import banzu.model.FuelCard;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Loads and saves fuel cards in the card table.
 *
 * <p>The table only keeps the long-lasting states (AVAILABLE, DEACTIVATED,
 * FLAGGED, CANCELLED). "Used this week" is worked out from fill-ups by
 * WeeklyCheckService, so it's never stored here.</p>
 */
public class SqliteCardRepository implements CardRepository {

    private static final String FIND = "SELECT status FROM card WHERE card_id = ?";
    private static final String FIND_BY_STATE =
            "SELECT card_id FROM card WHERE status = ? ORDER BY card_id";
    private static final String UPDATE = "UPDATE card SET status = ? WHERE card_id = ?";

    private final DatabaseConnection database;

    /** @param database where to connect */
    public SqliteCardRepository(DatabaseConnection database) {
        this.database = database;
    }

    @Override
    public Optional<FuelCard> findById(String cardID) {
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(FIND)) {
            select.setString(1, cardID);
            try (ResultSet row = select.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty(); // no such card: fake or unknown
                }
                // The status text is the CardState name, so valueOf turns it straight back.
                CardState state = CardState.valueOf(row.getString("status"));
                return Optional.of(new FuelCard(cardID, state));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load card " + cardID, e);
        }
    }

    @Override
    public void updateState(FuelCard card) {
        try (Connection connection = database.open();
             PreparedStatement update = connection.prepareStatement(UPDATE)) {
            update.setString(1, card.getState().name());
            update.setString(2, card.getCardID());
            update.executeUpdate();
        } catch (SQLException e) {
            // Also happens if someone tries to store USED_THIS_WEEK: the table's CHECK refuses it.
            throw new DatabaseException("Could not save state of card " + card.getCardID(), e);
        }
    }

    @Override
    public List<FuelCard> findByState(CardState state) {
        List<FuelCard> found = new ArrayList<>();
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(FIND_BY_STATE)) {
            select.setString(1, state.name());
            try (ResultSet row = select.executeQuery()) {
                while (row.next()) {
                    found.add(new FuelCard(row.getString("card_id"), state));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load " + state + " cards", e);
        }
        return found;
    }
}
