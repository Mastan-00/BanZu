package banzu.data;

/**
 * Something went wrong talking to the database.
 * It's unchecked, so the rest of the app doesn't need try/catch for SQL everywhere.
 */
public class DatabaseException extends RuntimeException {

    /**
     * @param message what we were trying to do
     * @param cause   the real error underneath
     */
    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }
}
