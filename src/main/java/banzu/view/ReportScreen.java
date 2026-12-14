package banzu.view;

import banzu.data.DatabaseException;
import banzu.model.Report;
import banzu.model.ReportService;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/**
 * The supervisor's Reports screen (US7, US13): pick a station and a day or month,
 * and see the three reports in tabs. It only shows what ReportService gives it.
 */
public class ReportScreen extends JFrame {

    private static final int WINDOW_WIDTH = 760;
    private static final int WINDOW_HEIGHT = 420;
    private static final int FIELD_COLUMNS = 8;
    private static final String MSG_LOAD_FAILED = "Could not load the report. Try again.";
    private static final String MSG_BAD_DAY = "Please type the day like 2026-12-14.";
    private static final String MSG_BAD_MONTH = "Please type the month like 2026-12.";

    private final transient ReportService service;
    private final JComboBox<Integer> stationBox = new JComboBox<>();
    private final JTextField dayField = new JTextField(FIELD_COLUMNS);
    private final JTextField monthField = new JTextField(FIELD_COLUMNS);
    private final JLabel messageLabel = new JLabel(" ");
    private final DefaultTableModel summaryTable =
            readOnlyTable("Time", "Card", "Worker", "Kind", "Reason");
    private final DefaultTableModel moneyTable =
            readOnlyTable("Station", "Day", "Total IQD", "Fill-ups", "Average scan (ms)");
    private final DefaultTableModel monthTable =
            readOnlyTable("Station", "Name", "Total litres", "Total IQD");

    /**
     * Builds the window. Today's date and this month are filled in to start with.
     *
     * @param service gives the report numbers
     */
    public ReportScreen(ReportService service) {
        super("BanZu - Reports");
        this.service = service;
        for (int station = ReportService.FIRST_STATION; station <= ReportService.LAST_STATION; station++) {
            stationBox.addItem(station);
        }
        dayField.setText(LocalDate.now().toString());
        monthField.setText(YearMonth.now().toString());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Daily summary", new JScrollPane(new JTable(summaryTable)));
        tabs.addTab("Daily money", new JScrollPane(new JTable(moneyTable)));
        tabs.addTab("Monthly (government)", new JScrollPane(new JTable(monthTable)));

        messageLabel.setForeground(Theme.REFUSED_COLOUR);
        add(buildControls(), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        add(messageLabel, BorderLayout.SOUTH);
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        Theme.addHeader(this, "Reports", "Daily and monthly");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    private JPanel buildControls() {
        JButton dayButton = Theme.primary(new JButton("Show day"));
        dayButton.addActionListener(e -> showDay());
        JButton monthButton = Theme.primary(new JButton("Show month"));
        monthButton.addActionListener(e -> showMonth());
        JButton exportButton = new JButton("Export CSV", Theme.icon("file-export", 16, Theme.NAVY));
        exportButton.addActionListener(e -> exportCsv());

        // Two rows, so every button fits: the day reports on top, the month report below.
        JPanel dayRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        dayRow.add(new JLabel("Station"));
        dayRow.add(stationBox);
        dayRow.add(new JLabel("Day (yyyy-mm-dd)"));
        dayRow.add(dayField);
        dayRow.add(dayButton);
        JPanel monthRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        monthRow.add(new JLabel("Month (yyyy-mm), all stations"));
        monthRow.add(monthField);
        monthRow.add(monthButton);
        monthRow.add(exportButton);
        JPanel controls = new JPanel(new GridLayout(2, 1));
        controls.setBorder(new javax.swing.border.EmptyBorder(8, 8, 4, 8));
        controls.add(dayRow);
        controls.add(monthRow);
        return controls;
    }

    private void showDay() {
        try {
            int station = (Integer) stationBox.getSelectedItem();
            LocalDate day = LocalDate.parse(dayField.getText().strip());
            List<Report.SummaryLine> lines = service.dailySummary(station, day);
            Report.DailyMoney money = service.dailyMoney(station, day);

            summaryTable.setRowCount(0);
            for (Report.SummaryLine line : lines) {
                summaryTable.addRow(new Object[] {line.time().toLocalTime(), line.cardID(),
                    line.workerId(), line.kind(), line.reason()});
            }
            moneyTable.setRowCount(0);
            moneyTable.addRow(new Object[] {money.stationId(), money.date(), money.totalIqd(),
                money.fillUpCount(), Math.round(money.averageScanMs())});
            showMessage(lines.isEmpty() ? "No overrides or refused cards that day." : " ");
        } catch (DateTimeParseException e) {
            showMessage(MSG_BAD_DAY);
        } catch (IllegalArgumentException e) {
            showMessage(e.getMessage()); // the service's message, e.g. a day in the future
        } catch (DatabaseException e) {
            showMessage(MSG_LOAD_FAILED); // not the raw database text
        }
    }

    private void showMonth() {
        try {
            YearMonth month = YearMonth.parse(monthField.getText().strip());
            monthTable.setRowCount(0);
            for (Report.StationTotal station : service.monthlyTotals(month)) {
                monthTable.addRow(new Object[] {station.stationId(), station.stationName(),
                    station.totalLitres(), station.totalIqd()});
            }
            showMessage(" ");
        } catch (DateTimeParseException e) {
            showMessage(MSG_BAD_MONTH);
        } catch (IllegalArgumentException e) {
            showMessage(e.getMessage());
        } catch (DatabaseException e) {
            showMessage(MSG_LOAD_FAILED);
        }
    }

    private void exportCsv() {
        try {
            YearMonth month = YearMonth.parse(monthField.getText().strip());
            String csv = service.monthlyCsv(month);
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(Path.of("BanZu_government_report_" + month + ".csv").toFile());
            if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                Files.writeString(chooser.getSelectedFile().toPath(), csv, StandardCharsets.UTF_8);
                showMessage("Saved " + chooser.getSelectedFile().getName());
            }
        } catch (DateTimeParseException e) {
            showMessage(MSG_BAD_MONTH);
        } catch (IOException e) {
            showMessage("Could not save the file: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            showMessage(e.getMessage());
        } catch (DatabaseException e) {
            showMessage(MSG_LOAD_FAILED);
        }
    }

    private void showMessage(String message) {
        messageLabel.setText(message);
    }

    /** A table the supervisor can read but not type into. */
    private static DefaultTableModel readOnlyTable(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }
}
