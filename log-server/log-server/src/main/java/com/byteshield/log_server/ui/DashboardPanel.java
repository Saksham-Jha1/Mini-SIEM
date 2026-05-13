package com.byteshield.log_server.ui;

import javax.swing.*;
import java.awt.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class DashboardPanel extends JPanel {

    private JLabel totalLogsLabel;
    private JLabel totalAlertsLabel;
    private JLabel statusLabel;
    private Timer refreshTimer;

    public DashboardPanel() {
        setLayout(new BorderLayout());
        setBackground(UIUtils.DARK_BG);

        // Title
        JLabel title = new JLabel("Dashboard Overview", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        title.setForeground(UIUtils.ACCENT);
        title.setBorder(BorderFactory.createEmptyBorder(20, 0, 20, 0));
        add(title, BorderLayout.NORTH);

        // Stats panel
        JPanel statsPanel = new JPanel(new GridLayout(1, 2, 20, 0));
        statsPanel.setBackground(UIUtils.DARK_BG);
        statsPanel.setBorder(BorderFactory.createEmptyBorder(30, 60, 30, 60));

        totalLogsLabel = createStatCard("Total Logs", "0", new Color(52, 152, 219));
        totalAlertsLabel = createStatCard("High Alerts", "0", new Color(231, 76, 60));

        statsPanel.add(totalLogsLabel.getParent());
        statsPanel.add(totalAlertsLabel.getParent());
        add(statsPanel, BorderLayout.CENTER);

        // Bottom bar
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        bottomPanel.setBackground(UIUtils.DARK_BG);

        JButton refreshBtn = new JButton("Refresh Now");
        refreshBtn.setBackground(UIUtils.ACCENT);
        refreshBtn.setForeground(Color.WHITE);
        refreshBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        refreshBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        refreshBtn.addActionListener(e -> fetchStats());

        statusLabel = new JLabel("Auto-refreshing every 5s");
        statusLabel.setForeground(Color.GRAY);
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        bottomPanel.add(refreshBtn);
        bottomPanel.add(statusLabel);
        add(bottomPanel, BorderLayout.SOUTH);

        // Auto-refresh every 5 seconds
        refreshTimer = new Timer(5000, e -> fetchStats());
        refreshTimer.start();

        // Initial fetch
        fetchStats();
    }

    private JLabel createStatCard(String title, String value, Color cardColor) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(cardColor);
        card.setBorder(BorderFactory.createEmptyBorder(30, 20, 30, 20));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        titleLbl.setForeground(Color.WHITE);
        titleLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel valueLbl = new JLabel(value);
        valueLbl.setFont(new Font("Segoe UI", Font.BOLD, 48));
        valueLbl.setForeground(Color.WHITE);
        valueLbl.setAlignmentX(Component.CENTER_ALIGNMENT);

        card.add(titleLbl);
        card.add(Box.createRigidArea(new Dimension(0, 10)));
        card.add(valueLbl);

        // Store the value label so we can update it
        if (title.equals("Total Logs")) {
            totalLogsLabel = valueLbl;
        } else {
            totalAlertsLabel = valueLbl;
        }

        return valueLbl;
    }

    public void fetchStats() {
        SwingWorker<int[], Void> worker = new SwingWorker<>() {
            @Override
            protected int[] doInBackground() {
                int totalLogs = 0;
                int totalAlerts = 0;
                try {
                    // Fetch all logs
                    String allLogs = httpGet("http://localhost:8080/api/logs");
                    if (allLogs != null && !allLogs.equals("[]")) {
                        totalLogs = countJsonObjects(allLogs);
                    }

                    // Fetch high alerts
                    String highLogs = httpGet("http://localhost:8080/api/logs/high");
                    if (highLogs != null && !highLogs.equals("[]")) {
                        totalAlerts = countJsonObjects(highLogs);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
                return new int[]{totalLogs, totalAlerts};
            }

            @Override
            protected void done() {
                try {
                    int[] stats = get();
                    totalLogsLabel.setText(String.valueOf(stats[0]));
                    totalAlertsLabel.setText(String.valueOf(stats[1]));
                    statusLabel.setText("Last refreshed: " + java.time.LocalTime.now()
                            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
                } catch (Exception e) {
                    statusLabel.setText("Connection error — is server running?");
                }
            }
        };
        worker.execute();
    }

    private String httpGet(String urlStr) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(3000);

        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();
        conn.disconnect();
        return sb.toString();
    }

    // Counts number of JSON objects in an array string: [{...},{...}] → 2
    private int countJsonObjects(String json) {
        int count = 0;
        for (int i = 0; i < json.length(); i++) {
            if (json.charAt(i) == '{') count++;
        }
        return count;
    }

    public void updateStats(int logs, int alerts) {
        totalLogsLabel.setText(String.valueOf(logs));
        totalAlertsLabel.setText(String.valueOf(alerts));
    }
}
