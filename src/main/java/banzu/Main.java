package banzu;

import banzu.view.LoginView;

/** Application entry point. Opens the login screen. */
public final class Main {

    private Main() { }

    /**
     * Starts the application.
     *
     * @param args command line arguments (unused)
     */
    public static void main(String[] args) {
        new LoginView().setVisible(true);
    }
}
