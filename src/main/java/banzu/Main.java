package banzu;

import banzu.controller.LoginController;
import banzu.controller.RFIDScanner;
import banzu.controller.WorkerScreenController;
import banzu.data.DatabaseConnection;
import banzu.data.SqliteCardRepository;
import banzu.data.SqliteFillUpRepository;
import banzu.data.SqliteFlagRepository;
import banzu.data.SqliteStaffRepository;
import banzu.model.StaffService;
import banzu.model.WeeklyCheckService;
import banzu.view.LoginView;
import banzu.view.WorkerScreen;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.time.Clock;
import javax.swing.JFrame;

/** Where the app starts. It shows the login window first and opens the worker screen once a worker has logged in. */
public final class Main {

    /** The station this laptop sits at. Set to 1 for now, until the team decides where it should come from. */
    private static final int STATION_ID = 1;

    private final DatabaseConnection database = new DatabaseConnection();
    private final LoginController login =
            new LoginController(new StaffService(new SqliteStaffRepository(database)));
    private final LoginView loginView = new LoginView(login, this::openWorkerScreen);

    private Main() { }

    /**
     * Starts BanZu by showing the login window.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        // First run on a new laptop: make banzu.db from the scripts in the db folder.
        new DatabaseConnection().setUpIfEmpty(Path.of("db", "schema.sql"), Path.of("db", "sample_data.sql"));
        new Main().loginView.setVisible(true);
    }

    /**
     * Opens the scan screen for the worker who just logged in. When they close it we
     * log them out, so nobody can scan without logging in again (US11 AC3).
     */
    private void openWorkerScreen() {
        SqliteFillUpRepository fillUps = new SqliteFillUpRepository(database);
        WeeklyCheckService weeklyCheck = new WeeklyCheckService(
                new SqliteCardRepository(database), fillUps, new SqliteFlagRepository(database));
        int workerId = login.getStaffId();
        WorkerScreenController controller = new WorkerScreenController(
                weeklyCheck, fillUps, STATION_ID, workerId, Clock.systemDefaultZone());
        // No real scanner yet, so the USB streams are empty. Cards are typed in for now.
        RFIDScanner scanner = new RFIDScanner(STATION_ID, workerId, weeklyCheck, controller,
                InputStream.nullInputStream(), OutputStream.nullOutputStream());
        WorkerScreen screen = new WorkerScreen(scanner);
        screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        screen.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                login.logout();
                loginView.showAgain();
            }
        });
        screen.setVisible(true);
    }
}
