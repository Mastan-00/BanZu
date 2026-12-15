package banzu;

import banzu.controller.AdminScreenController;
import banzu.controller.BlockCardController;
import banzu.controller.CardHistoryController;
import banzu.controller.DemoCardList;
import banzu.controller.HomeOverrideController;
import banzu.controller.LoginController;
import banzu.controller.OverrideController;
import banzu.controller.RFIDScanner;
import banzu.controller.ReviewFlaggedController;
import banzu.controller.ScannerListener;
import banzu.controller.SupervisorHomeController;
import banzu.controller.SupervisorHomeController.Choice;
import banzu.controller.UsbPort;
import banzu.controller.WorkerScreenController;
import banzu.data.DatabaseConnection;
import banzu.data.SqliteCardBlockRepository;
import banzu.data.SqliteCardRepository;
import banzu.data.SqliteFillUpRepository;
import banzu.data.SqliteFlagRepository;
import banzu.data.SqliteOverrideRepository;
import banzu.data.SqliteReportRepository;
import banzu.data.SqliteStaffRepository;
import banzu.model.BlockCardService;
import banzu.model.CardHistoryService;
import banzu.model.OverrideService;
import banzu.model.ReportService;
import banzu.model.StaffService;
import banzu.model.WeeklyCheckService;
import banzu.view.AdminScreen;
import banzu.view.BlockCardDialog;
import banzu.view.CardHistoryScreen;
import banzu.view.LoginView;
import banzu.view.ReportScreen;
import banzu.view.ReviewFlaggedScreen;
import banzu.view.SupervisorHomeScreen;
import banzu.view.Theme;
import banzu.view.WorkerScreen;
import banzu.view.CitizenDisplay;
import banzu.view.HomeOverride;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Optional;
import java.util.function.Consumer;
import javax.swing.JFrame;

/**
 * Where the app starts. It shows the login window first, then opens the right screen for
 * whoever logged in: the scan screen for workers, the supervisor home for supervisors,
 * and the admin screen for admins.
 */
public final class Main {

    /** The station this laptop sits at. Set to 1 for now, until the team decides where it should come from. */
    private static final int STATION_ID = 1;

    private final DatabaseConnection database = new DatabaseConnection();
    private final StaffService staffService = new StaffService(new SqliteStaffRepository(database));
    private final LoginController login = new LoginController(staffService);
    private final LoginView loginView = new LoginView(login, this::openHomeScreen);
    private final CitizenDisplay citizenDisplay = new CitizenDisplay();
    private Main() { }

    /**
     * Starts BanZu by showing the login window.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        // Load the BanZu look before any window is made.
        Theme.apply();
        // First run on a new laptop: make banzu.db from the scripts in the db folder.
        new DatabaseConnection().setUpIfEmpty(Path.of("db", "schema.sql"), Path.of("db", "sample_data.sql"));
        new Main().loginView.setVisible(true);
    }

    /** Runs right after a login. Picks the screen from the person's role. */
    private void openHomeScreen() {
        switch (login.screenToOpen()) {
            case WORKER_SCREEN -> openWorkerScreen();
            case SUPERVISOR_HOME -> openSupervisorHome();
            case ADMIN_SCREEN -> openAdminScreen();
            default -> loginView.showAgain();
        }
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
        screen.setOverride(new OverrideController(newOverrideService(weeklyCheck), STATION_ID, workerId,
                Clock.systemDefaultZone()));
        Optional<ScannerListener> listener =
                usb.map(port -> new ScannerListener(scanner, new DemoCardList(), port));
        if (usb.isEmpty()) {
            screen.showScannerMissing();
        }
        listener.ifPresent(l -> l.whenLinkLost(screen::showScannerMissing));
        listener.ifPresent(l -> l.whenMisread(screen::showTapAgain));
        listener.ifPresent(ScannerListener::start);
        screen.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        screen.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                listener.ifPresent(Main::stopListening);
                citizenDisplay.setVisible(false);
                logOutAndShowLogin();
            }
        });
        screen.setVisible(true);
    }

    /**
     * Opens the supervisor's home screen. Each button gets plugged in here once its
     * screen is built. Until then the button says it isn't ready yet.
     */
    private void openSupervisorHome() {
        SupervisorHomeController controller = new SupervisorHomeController();
        controller.plugIn(Choice.BLOCK_CARD, this::openBlockCard);
        controller.plugIn(Choice.CARD_HISTORY, this::openCardHistory);
        controller.plugIn(Choice.REPORTS, this::openReports);
        controller.plugIn(SupervisorHomeController.Choice.REVIEW_FLAGGED, () -> new ReviewFlaggedScreen(
                new ReviewFlaggedController(new SqliteCardRepository(database))).setVisible(true));
        SupervisorHomeScreen home = new SupervisorHomeScreen(controller, login.getStaffName());
        WeeklyCheckService weeklyCheck = new WeeklyCheckService(new SqliteCardRepository(database),
                new SqliteFillUpRepository(database), new SqliteFlagRepository(database));
        OverrideController override = new OverrideController(newOverrideService(weeklyCheck), STATION_ID,
                login.getStaffId(), Clock.systemDefaultZone());
        controller.plugIn(Choice.OVERRIDE, () ->
                new HomeOverride(home, new HomeOverrideController(override), override,
                        Main::listenForTaps).start());
        logOutWhenClosed(home);
        home.setVisible(true);
    }

    /**
     * Opens the supervisor's reports (S4.3, US7, US13). Only the supervisor home has this
     * button, so it can only be reached after a supervisor PIN login.
     */
    private void openReports() {
        new ReportScreen(new ReportService(new SqliteReportRepository(database))).setVisible(true);
    }

    /**
     * Opens the card history screen (S4.2, US5). Only the supervisor home has this button,
     * so it can only be reached after a supervisor PIN login. A tapped card is searched straight away.
     */
    private void openCardHistory() {
        CardHistoryService service = new CardHistoryService(new SqliteCardRepository(database),
                new SqliteFillUpRepository(database), new SqliteOverrideRepository(database));
        CardHistoryScreen screen = new CardHistoryScreen(new CardHistoryController(service));
        Optional<ScannerListener> listener = listenForTaps(screen::cardTapped);
        if (listener.isEmpty()) {
            screen.showScannerMissing();
        }
        stopListeningWhenClosed(screen, listener);
        screen.setVisible(true);
    }

    /** Opens the Block / unblock card window for the supervisor who is logged in. */
    private void openBlockCard() {
        BlockCardService service = new BlockCardService(
                new SqliteCardRepository(database), new SqliteCardBlockRepository(database));
        BlockCardDialog dialog = new BlockCardDialog(new BlockCardController(service, login.getStaffId()));
        Optional<ScannerListener> listener = listenForTaps(dialog::cardTapped);
        if (listener.isEmpty()) {
            dialog.showScannerMissing();
        }
        stopListeningWhenClosed(dialog, listener);
        dialog.setVisible(true);
    }

    /**
     * Opens the scanner for a supervisor window that needs a card ID. Each tap's card ID
     * goes to whereCardsGo. Only one window can hold the USB port, so if it is busy or
     * unplugged this gives back empty and the card ID gets typed instead.
     */
    private static Optional<ScannerListener> listenForTaps(Consumer<String> whereCardsGo) {
        Optional<ScannerListener> listener = UsbPort.openArduino().map(port ->
                new ScannerListener(port.input(), new DemoCardList(), port, whereCardsGo));
        listener.ifPresent(ScannerListener::start);
        return listener;
    }

    /** Lets go of the USB port when the window closes, so the next window can use it. */
    private static void stopListeningWhenClosed(Window window, Optional<ScannerListener> listener) {
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                listener.ifPresent(Main::stopListening);
            }
        });
    }

    /**
     * Opens the staff screen for the admin (S4.4, US8, US12). Only an admin who logged in
     * with their PIN gets here, and staffService already knows who they are. Closing the
     * screen logs them out, like the supervisor home.
     */
    private void openAdminScreen() {
        AdminScreen screen = new AdminScreen(new AdminScreenController(staffService), login.getStaffName());
        logOutWhenClosed(screen);
        screen.setVisible(true);
    }

    /**
     * Builds the override service. The worker screen and the supervisor home both use this,
     * so there's one place to change if OverrideService changes.
     */
    private OverrideService newOverrideService(WeeklyCheckService weeklyCheck) {
        return new OverrideService(new SqliteStaffRepository(database), weeklyCheck,
                new SqliteOverrideRepository(database));
    }

    /** Logs the person out as soon as their window closes, so the next person has to log in. */
    private void logOutWhenClosed(JFrame screen) {
        screen.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                logOutAndShowLogin();
            }
        });
    }

    private void logOutAndShowLogin() {
        login.logout();
        loginView.showAgain();
    }

    private static void stopListening(ScannerListener listener) {
        try {
            listener.close();
        } catch (Exception e) {
            System.err.println("Could not close the scanner port: " + e.getMessage());
        }
    }
}
