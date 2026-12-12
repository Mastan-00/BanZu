package banzu;

import banzu.controller.LoginController;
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
        WorkerScreen screen = new WorkerScreen(new WorkerScreenController(
                weeklyCheck, fillUps, STATION_ID, login.getStaffId(), Clock.systemDefaultZone()));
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
