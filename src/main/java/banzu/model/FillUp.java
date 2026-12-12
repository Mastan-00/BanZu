package banzu.model;

import banzu.data.FillUpRepository;
import java.time.LocalDateTime;

/**
 * One fill-up at a station: who got fuel, where, when, and how much.
 *
 * <p>Before anything is saved we check the weekly fuel limits. If the
 * amount is too big we refuse it here, so bad data never reaches the
 * database.</p>
 */
public class FillUp {

    /** Most money one fill-up can be, in IQD. */
    public static final int MAX_IQD = 30_000;

    /** Most fuel one fill-up can be, in litres. */
    public static final double MAX_LITRES = 40.0;

    // 0 means "not saved yet". The database gives it a real number on save.
    private static final int NOT_SAVED = 0;

    private int fillUpId;
    private final String cardID;           // text, e.g. "C0000001", same as FuelCard
    private final int stationId;
    private final int workerId;            // the station worker who served the citizen
    private final LocalDateTime dateTime;
    private final int amountIqd;           // whole dinars, there are no smaller coins
    private final double litres;           // can have decimals, e.g. 26.5

    /**
     * Makes a new fill-up that hasn't been saved yet.
     *
     * @param cardID    the card that was tapped, e.g. "C0000001"
     * @param stationId the station where it happened
     * @param workerId  the worker who entered the amount
     * @param dateTime  when it happened
     * @param amountIqd how much the citizen paid, in IQD
     * @param litres    how much fuel they got
     */
    public FillUp(String cardID, int stationId, int workerId,
                  LocalDateTime dateTime, int amountIqd, double litres) {
        this(NOT_SAVED, cardID, stationId, workerId, dateTime, amountIqd, litres);
    }

    /**
     * Makes a fill-up that's already in the database.
     * FillUpRepository uses this when it loads one back.
     *
     * @param fillUpId  the number the database gave it
     * @param cardID    the card that was tapped
     * @param stationId the station where it happened
     * @param workerId  the worker who entered the amount
     * @param dateTime  when it happened
     * @param amountIqd how much the citizen paid, in IQD
     * @param litres    how much fuel they got
     */
    public FillUp(int fillUpId, String cardID, int stationId, int workerId,
                  LocalDateTime dateTime, int amountIqd, double litres) {
        this.fillUpId = fillUpId;
        this.cardID = cardID;
        this.stationId = stationId;
        this.workerId = workerId;
        this.dateTime = dateTime;
        this.amountIqd = amountIqd;
        this.litres = litres;
    }

    /**
     * Checks this fill-up is allowed. Throws an error if it isn't.
     * Refuses more than 30,000 IQD or more than 40 litres, and
     * any fill-up with a missing card, station, worker, date or amount.
     */
    public void validate() {
        requireDetails();
        requireAmountInLimit();
        requireLitresInLimit();
    }

    /**
     * Checks the fill-up, then hands it to the database to keep.
     * If the check fails, nothing gets saved.
     *
     * @param repository where fill-ups are stored (Diya's database code)
     */
    public void save(FillUpRepository repository) {
        if (isSaved()) {
            // Saving twice would count the same fuel twice in the reports.
            throw new IllegalStateException("Fill-up " + fillUpId + " is already saved.");
        }
        validate();
        fillUpId = repository.save(this);
    }

    /** @return true once the database has given this fill-up a number */
    public boolean isSaved() {
        return fillUpId != NOT_SAVED;
    }

    /** @return the database number, or 0 if not saved yet */
    public int getFillUpId() {
        return fillUpId;
    }

    /** @return the card that was tapped, e.g. "C0000001" */
    public String getCardID() {
        return cardID;
    }

    /** @return the station where it happened */
    public int getStationId() {
        return stationId;
    }

    /** @return the worker who entered the amount */
    public int getWorkerId() {
        return workerId;
    }

    /** @return when it happened */
    public LocalDateTime getDateTime() {
        return dateTime;
    }

    /** @return how much the citizen paid, in IQD */
    public int getAmountIqd() {
        return amountIqd;
    }

    /** @return how much fuel they got, in litres */
    public double getLitres() {
        return litres;
    }

    /** Every fill-up needs a card, a station, a worker and a time, or the reports can't use it. */
    private void requireDetails() {
        if (cardID == null || cardID.isBlank()) {
            throw new IllegalArgumentException("A fill-up needs a card ID.");
        }
        if (dateTime == null) {
            throw new IllegalArgumentException("A fill-up needs a date and time.");
        }
        // IDs start at 1 in the database, so 0 or less means it was never filled in.
        if (stationId <= 0 || workerId <= 0) {
            throw new IllegalArgumentException("A fill-up needs a real station and worker.");
        }
    }

    /** Money has to be more than 0 and at most MAX_IQD. */
    private void requireAmountInLimit() {
        if (amountIqd <= 0 || amountIqd > MAX_IQD) {
            throw new IllegalArgumentException(
                    "Amount must be between 1 and " + MAX_IQD + " IQD, got " + amountIqd + ".");
        }
    }

    /** Fuel has to be more than 0 and at most MAX_LITRES. */
    private void requireLitresInLimit() {
        if (litres <= 0 || litres > MAX_LITRES) {
            throw new IllegalArgumentException(
                    "Litres must be more than 0 and at most " + MAX_LITRES + ", got " + litres + ".");
        }
    }
}
