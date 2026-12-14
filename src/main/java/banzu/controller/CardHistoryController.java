package banzu.controller;

import banzu.data.DatabaseException;
import banzu.model.CardHistoryEntry;
import banzu.model.CardHistoryResult;
import banzu.model.CardHistoryService;
import banzu.model.FillUp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The logic behind the card history screen (US5). It asks CardHistoryService for a card
 * and turns the answer into the text and rows the screen shows.
 * No Swing in here, so the tests also run on the CI machine.
 */
public class CardHistoryController {

    static final String MSG_NO_CARD = "No card found";
    static final String MSG_NO_FILL_UPS = "This card has no fill-ups yet.";
    static final String MSG_ONE_FOUND = "1 fill-up.";
    static final String MSG_FOUND = "%d fill-ups, newest first.";
    static final String MSG_NOT_LOADED = "Could not load the card history. Try again.";
    static final String MSG_NO_SCANNER = "Scanner not connected. Type the card ID instead.";
    static final String STATUS = "Card %s: %s";

    // Hours and minutes are enough for the supervisor, seconds only clutter the table.
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * One row of the history table, already turned into text.
     *
     * @param date      day of the fill-up, e.g. "2026-12-14"
     * @param time      time of the fill-up, e.g. "10:30"
     * @param station   the station's number
     * @param worker    the worker's staff ID
     * @param amountIqd money paid, in IQD
     * @param litres    fuel given
     * @param override  "Yes" if a supervisor approved it as an override, otherwise "No"
     */
    public record Row(String date, String time, int station, int worker,
                      int amountIqd, double litres, String override) {
    }

    /**
     * What a search found.
     *
     * @param status  the card and its state for the top of the screen, or "" if there is no card
     * @param message what to tell the supervisor
     * @param rows    the fill-ups, newest first (empty if there are none)
     */
    public record Result(String status, String message, List<Row> rows) {

        /** Copies the rows so the screen can't change the history afterwards. */
        public Result {
            rows = List.copyOf(rows);
        }
    }

    private final CardHistoryService service;

    /**
     * Makes the controller.
     *
     * @param service finds the card and its fill-ups
     */
    public CardHistoryController(CardHistoryService service) {
        this.service = service;
    }

    /**
     * Runs when Search is pressed. It never throws: every problem becomes a message.
     *
     * @param typedCardID what was typed in the card ID box
     * @return the status, a message and the rows to show
     */
    public Result search(String typedCardID) {
        try {
            Optional<CardHistoryResult> found = service.findHistory(typedCardID);
            if (found.isEmpty()) {
                return new Result("", MSG_NO_CARD, List.of());
            }
            return toResult(found.get());
        } catch (IllegalArgumentException emptyBox) {
            return new Result("", emptyBox.getMessage(), List.of()); // "Please enter a card ID."
        } catch (DatabaseException broken) {
            return new Result("", MSG_NOT_LOADED, List.of()); // not the raw database text
        }
    }

    /**
     * Tidies the card ID from a tap so the box shows it like the card table does.
     *
     * @param cardID the card ID the tap turned into, like " c0000010"
     * @return the same ID trimmed and in capitals, like "C0000010" ("" if there was none)
     */
    public String cardIDFromTap(String cardID) {
        return cardID == null ? "" : cardID.strip().toUpperCase(Locale.ROOT);
    }

    /**
     * What to show when no scanner is plugged in, so the supervisor types the card ID.
     *
     * @return the message, the same one Aran's supervisor windows show
     */
    public String scannerMissingMessage() {
        return MSG_NO_SCANNER;
    }

    private Result toResult(CardHistoryResult history) {
        String status = String.format(Locale.ROOT, STATUS,
                history.card().getCardID(), history.card().getState());
        List<Row> rows = new ArrayList<>();
        for (CardHistoryEntry entry : history.fillUps()) {
            rows.add(toRow(entry));
        }
        return new Result(status, countMessage(rows.size()), rows);
    }

    /** "1 fill-up." for one, so it never says "1 fill-ups". */
    private static String countMessage(int count) {
        if (count == 0) {
            return MSG_NO_FILL_UPS;
        }
        return count == 1 ? MSG_ONE_FOUND : String.format(Locale.ROOT, MSG_FOUND, count);
    }

    private static Row toRow(CardHistoryEntry entry) {
        FillUp fillUp = entry.fillUp();
        return new Row(fillUp.getDateTime().toLocalDate().toString(),
                fillUp.getDateTime().format(TIME),
                fillUp.getStationId(), fillUp.getWorkerId(),
                fillUp.getAmountIqd(), fillUp.getLitres(),
                entry.overridden() ? "Yes" : "No");
    }
}
