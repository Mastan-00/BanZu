package banzu;

import banzu.controller.DemoCardList;
import banzu.controller.LoginController;
import banzu.controller.RFIDScanner;
import banzu.controller.ScannerListener;
import banzu.controller.UsbPort;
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
import banzu.view.CitizenDisplay;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Optional;
import javax.swing.JFrame;

/** Where the app starts. It shows the login window first and opens the worker screen once a worker has logged in. */
public final class Main {

    /** The station this laptop sits at. Set to 1 for now, until the team decides where it should come from. */
    private static final int STATION_ID = 1;

    private final DatabaseConnection database = new DatabaseConnection();
    private final LoginController login =
            new LoginController(new StaffService(new SqliteStaffRepository(database)));
    private final LoginView loginView = new LoginView(login, this::openWorkerScreen);
    private final CitizenDisplay citizenDisplay = new CitizenDisplay();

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
        // No Arduino plugged in: empty streams, and cards are typed in instead.
        Optional<UsbPort> usb = UsbPort.openArduino();
        InputStream fromArduino = usb.map(UsbPort::input).orElse(InputStream.nullInputStream());
        OutputStream toArduino = usb.map(UsbPort::output).orElse(OutputStream.nullOutputStream());
        RFIDScanner scanner = new RFIDScanner(STATION_ID, workerId, weeklyCheck, controller,
                fromArduino, toArduino);
        WorkerScreen screen = new WorkerScreen(scanner, citizenDisplay::print);
        citizenDisplay.setVisible(true);
        Optional<ScannerListener> listener =
                usb.map(port -> new ScannerListener(scanner, new DemoCardList(), port));
        listener.ifPresent(ScannerListener::start);
        screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        screen.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                listener.ifPresent(Main::stopListening);
                login.logout();
                loginView.showAgain();
                citizenDisplay.setVisible(false);
            }
        });
        screen.setVisible(true);
    }

    private static void stopListening(ScannerListener listener) {
        try {
            listener.close();
        } catch (Exception e) {
            System.err.println("Could not close the scanner port: " + e.getMessage());
        }
    }
}
