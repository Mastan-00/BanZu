package banzu;

import banzu.controller.RFIDScanner;
import banzu.controller.WorkerScreenController;
import banzu.data.DatabaseConnection;
import banzu.data.SqliteCardRepository;
import banzu.data.SqliteFillUpRepository;
import banzu.data.SqliteFlagRepository;
import banzu.model.WeeklyCheckService;
import banzu.view.WorkerScreen;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.Clock;

/** For trying the worker screen without the scanner. Not part of the app, don't commit. */
public final class WorkerScreenDemo {

    private WorkerScreenDemo() { }

    /**
     * Opens the screen on a fresh throwaway database with the sample data.
     *
     * @param args unused
     * @throws IOException if the temporary file can't be made
     */
    public static void main(String[] args) throws IOException {
        File file = File.createTempFile("banzu-demo", ".db");
        file.deleteOnExit();
        DatabaseConnection database = new DatabaseConnection("jdbc:sqlite:" + file);
        database.runScript(Path.of("db/schema.sql"));
        database.runScript(Path.of("db/sample_data.sql"));
        SqliteFillUpRepository fillUps = new SqliteFillUpRepository(database);
        WeeklyCheckService check = new WeeklyCheckService(
                new SqliteCardRepository(database), fillUps, new SqliteFlagRepository(database));
        WorkerScreenController controller =
                new WorkerScreenController(check, fillUps, 1, 4, Clock.systemDefaultZone());
        RFIDScanner scanner = new RFIDScanner(1, 4, check, controller,
                InputStream.nullInputStream(), new ByteArrayOutputStream());
        new WorkerScreen(scanner).setVisible(true);
    }
}
