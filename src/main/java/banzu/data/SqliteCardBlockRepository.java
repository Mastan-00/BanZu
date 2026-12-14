package banzu.data;

import banzu.model.CardBlock;
import banzu.model.FuelCard;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Saves blocks and unblocks in the card_block table, and the new status in the card table. */
public class SqliteCardBlockRepository implements CardBlockRepository {

    // Same table as in db/schema.sql. Older banzu.db files were built before this table
    // existed, and setUpIfEmpty skips them, so we add it here when it's missing.
    private static final String CREATE_IF_MISSING =
            "CREATE TABLE IF NOT EXISTS card_block ("
            + "card_block_id INTEGER PRIMARY KEY, "
            + "card_id TEXT NOT NULL, "
            + "supervisor_id INTEGER NOT NULL, "
            + "action TEXT NOT NULL CHECK (action IN ('BLOCK', 'UNBLOCK')), "
            + "reason TEXT NOT NULL CHECK (length(trim(reason)) > 0), "
            + "date_time TEXT NOT NULL, "
            + "FOREIGN KEY (card_id) REFERENCES card(card_id), "
            + "FOREIGN KEY (supervisor_id) REFERENCES staff(staff_id))";

    private static final String UPDATE_CARD = "UPDATE card SET status = ? WHERE card_id = ?";
    private static final String INSERT =
            "INSERT INTO card_block (card_id, supervisor_id, action, reason, date_time) VALUES (?, ?, ?, ?, ?)";
    private static final String FIND_BY_CARD =
            "SELECT supervisor_id, action, reason, date_time FROM card_block "
            + "WHERE card_id = ? ORDER BY card_block_id";

    private final DatabaseConnection database;

    /**
     * Connects to the database and makes the card_block table if an older banzu.db doesn't have it.
     *
     * @param database where to connect
     */
    public SqliteCardBlockRepository(DatabaseConnection database) {
        this.database = database;
        createTableIfMissing();
    }

    private void createTableIfMissing() {
        try (Connection connection = database.open();
             Statement statement = connection.createStatement()) {
            statement.execute(CREATE_IF_MISSING);
        } catch (SQLException e) {
            throw new DatabaseException("Could not create the card_block table", e);
        }
    }

    @Override
    public void save(FuelCard card, CardBlock block) {
        try (Connection connection = database.open()) {
            connection.setAutoCommit(false); // both rows or neither
            try (PreparedStatement update = connection.prepareStatement(UPDATE_CARD);
                 PreparedStatement insert = connection.prepareStatement(INSERT)) {
                update.setString(1, card.getState().name());
                update.setString(2, card.getCardID());
                update.executeUpdate();

                insert.setString(1, block.cardID());
                insert.setInt(2, block.supervisorId());
                insert.setString(3, block.action().name());
                insert.setString(4, block.reason());
                insert.setString(5, DatabaseConnection.toText(block.dateTime()));
                insert.executeUpdate();
                connection.commit();
            } catch (SQLException e) {
                connection.rollback(); // undo the status change too
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not save block for card " + card.getCardID(), e);
        }
    }

    @Override
    public List<CardBlock> findByCard(String cardID) {
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(FIND_BY_CARD)) {
            select.setString(1, cardID);
            List<CardBlock> blocks = new ArrayList<>();
            try (ResultSet row = select.executeQuery()) {
                while (row.next()) {
                    blocks.add(new CardBlock(cardID, row.getInt("supervisor_id"),
                            CardBlock.Action.valueOf(row.getString("action")), row.getString("reason"),
                            DatabaseConnection.toDateTime(row.getString("date_time"))));
                }
            }
            return blocks;
        } catch (SQLException e) {
            throw new DatabaseException("Could not load blocks for card " + cardID, e);
        }
    }
}
