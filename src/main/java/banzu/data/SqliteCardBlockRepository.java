package banzu.data;

import banzu.model.CardBlock;
import banzu.model.FuelCard;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Saves blocks and unblocks in the card_block table, and the new status in the card table. */
public class SqliteCardBlockRepository implements CardBlockRepository {

    private static final String UPDATE_CARD = "UPDATE card SET status = ? WHERE card_id = ?";
    private static final String INSERT =
            "INSERT INTO card_block (card_id, supervisor_id, action, reason, date_time) VALUES (?, ?, ?, ?, ?)";
    private static final String FIND_BY_CARD =
            "SELECT supervisor_id, action, reason, date_time FROM card_block "
            + "WHERE card_id = ? ORDER BY card_block_id";

    private final DatabaseConnection database;

    /** @param database where to connect */
    public SqliteCardBlockRepository(DatabaseConnection database) {
        this.database = database;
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
