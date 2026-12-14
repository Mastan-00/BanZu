package banzu.controller;

import banzu.data.DatabaseException;
import banzu.model.Unit;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * The logic behind the Override button on the supervisor home screen.
 * The supervisor types a card ID, approves it in Mastan's OverrideDialog,
 * then types the amount. The approving itself is done by OverrideController.
 */
public class HomeOverrideController {

    /** Shown when the card ID box is left empty. */
    public static final String MSG_NO_CARD = "Please type a card ID.";
    /** Shown when the amount isn't a number. */
    public static final String MSG_NOT_A_NUMBER = "Please type a number.";
    /** Shown when the amount is typed before the override was approved. */
    public static final String MSG_NOT_APPROVED = "This card hasn't been approved yet.";
    /** Shown when saving fails because the database is down. */
    public static final String MSG_NO_DATABASE = "Can't reach the database. Please tell an admin.";

    private final OverrideController override;

    /**
     * Makes the controller.
     *
     * @param override approves the override and saves the fill-up
     * @throws NullPointerException if override is null, so a wiring mistake in Main shows up straight away
     */
    public HomeOverrideController(OverrideController override) {
        this.override = Objects.requireNonNull(override, "override");
    }

    /**
     * Tidies up the typed card ID, so " c0000003 " works the same as "C0000003".
     *
     * @param typed what the supervisor typed, may be null if they pressed Cancel
     * @return the card ID, or empty if nothing was typed
     */
    public Optional<String> cardIdFrom(String typed) {
        if (typed == null || typed.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(typed.strip().toUpperCase(Locale.ROOT));
    }

    /**
     * Checks if the dialog approved this card, so we know whether to ask for the amount.
     *
     * @param cardId the card that was typed
     * @return true if the supervisor approved it
     */
    public boolean isApproved(String cardId) {
        return override.isApprovedFor(cardId);
    }

    /**
     * Saves the fill-up with its override. The amount is in IQD, like on the worker screen.
     *
     * @param cardId      the approved card
     * @param typedAmount what the supervisor typed in the amount box
     * @return empty if it was saved, otherwise the message to show
     */
    public Optional<String> saveAmount(String cardId, String typedAmount) {
        if (!override.isApprovedFor(cardId)) {
            return Optional.of(MSG_NOT_APPROVED);
        }
        if (typedAmount == null) {
            return Optional.of(MSG_NOT_A_NUMBER);
        }
        try {
            double amount = Double.parseDouble(typedAmount.strip());
            override.save(Unit.IQD.toIqd(amount), Unit.IQD.toLitres(amount));
            return Optional.empty();
        } catch (NumberFormatException notANumber) {
            return Optional.of(MSG_NOT_A_NUMBER);
        } catch (IllegalArgumentException | IllegalStateException refused) {
            return Optional.of(refused.getMessage()); // e.g. over 30,000 IQD: nothing was saved
        } catch (DatabaseException broken) {
            return Optional.of(MSG_NO_DATABASE);
        }
    }

    /** Drops the approval when the supervisor gives up before saving. */
    public void cancel() {
        override.cancel();
    }
}
