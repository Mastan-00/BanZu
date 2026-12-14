package banzu.controller;

/** The screen that opens after someone logs in. Which one depends on their role. */
public enum HomeScreen {
    /** The scan screen for station workers. */
    WORKER_SCREEN,
    /** The supervisor's menu with Override, Card history and Reports. */
    SUPERVISOR_HOME,
    /** The admin's staff screen. */
    ADMIN_SCREEN,
    /** Nobody is logged in, so nothing should open. */
    NONE
}
