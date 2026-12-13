package banzu.data;

import banzu.model.FillUp;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Saves and loads fill-ups in the fill_up table. */
public class SqliteFillUpRepository implements FillUpRepository {

    private static final String INSERT =
            "INSERT INTO fill_up (card_id, station_id, worker_id, date_time, amount_iqd, litres) "
            + "VALUES (?, ?, ?, ?, ?, ?)";

    // One card's fill-ups, newest first. If two have the same time, the one saved later
    // comes first. Shared by both find methods, so the order is written only once.
    private static final String FIND_BY_CARD =
            "SELECT fill_up_id, card_id, station_id, worker_id, date_time, amount_iqd, litres "
            + "FROM fill_up WHERE card_id = ? ORDER BY date_time DESC, fill_up_id DESC";

    // Just the newest one, for the weekly check.
    private static final String FIND_LAST = FIND_BY_CARD + " LIMIT 1";

    static final String MSG_NO_CARD_ID = "Please enter a card ID";

    private final DatabaseConnection database;

    /** @param database where to connect */
    public SqliteFillUpRepository(DatabaseConnection database) {
        this.database = database;
    }

    @Override
    public int save(FillUp fillUp) {
        try (Connection connection = database.open()) {
            return insert(connection, fillUp);
        } catch (SQLException e) {
            throw new DatabaseException("Could not save fill-up for card " + fillUp.getCardID(), e);
        }
    }

    /**
     * Inserts one fill-up on a connection we're handed. SqliteOverrideRepository uses this
     * so the fill-up and its override go in the same transaction.
     *
     * @param connection an open connection (the caller closes it)
     * @param fillUp     a fill-up that already passed validate()
     * @return the new fill_up_id
     * @throws SQLException if the insert fails
     */
    static int insert(Connection connection, FillUp fillUp) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            // "?" placeholders, never string gluing, so a card ID can't sneak in SQL.
            insert.setString(1, fillUp.getCardID());
            insert.setInt(2, fillUp.getStationId());
            insert.setInt(3, fillUp.getWorkerId());
            insert.setString(4, DatabaseConnection.toText(fillUp.getDateTime()));
            insert.setInt(5, fillUp.getAmountIqd());
            insert.setDouble(6, fillUp.getLitres());
            insert.executeUpdate();
            return newId(insert);
        }
    }

    @Override
    public Optional<FillUp> findLastForCard(String cardID) {
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(FIND_LAST)) {
            select.setString(1, cardID);
            try (ResultSet row = select.executeQuery()) {
                return row.next() ? Optional.of(toFillUp(row)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load fill-ups for card " + cardID, e);
        }
    }

    @Override
    public List<FillUp> findByCard(String cardID) {
        if (cardID == null || cardID.isBlank()) {
            throw new IllegalArgumentException(MSG_NO_CARD_ID);
        }
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(FIND_BY_CARD)) {
            select.setString(1, cardID.strip());
            List<FillUp> history = new ArrayList<>();
            try (ResultSet row = select.executeQuery()) {
                while (row.next()) {
                    history.add(toFillUp(row));
                }
            }
            return history;
        } catch (SQLException e) {
            throw new DatabaseException("Could not load the history of card " + cardID, e);
        }
    }

    /** The database picks the fill_up_id itself, so we read it back after the insert. */
    private static int newId(PreparedStatement insert) throws SQLException {
        try (ResultSet keys = insert.getGeneratedKeys()) {
            keys.next();
            return keys.getInt(1);
        }
    }

    /** Turns one table row into a FillUp object. */
    private FillUp toFillUp(ResultSet row) throws SQLException {
        return new FillUp(
                row.getInt("fill_up_id"),
                row.getString("card_id"),
                row.getInt("station_id"),
                row.getInt("worker_id"),
                DatabaseConnection.toDateTime(row.getString("date_time")),
                row.getInt("amount_iqd"),
                row.getDouble("litres"));
    }
}
