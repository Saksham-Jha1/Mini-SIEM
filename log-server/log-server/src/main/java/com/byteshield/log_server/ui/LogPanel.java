package com.byteshield.log_server.ui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class LogPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JLabel statusLabel;
    private Timer autoRefreshTimer;

    public LogPanel() {
        setLayout(new BorderLayout());
        setBackground(new Color(30, 30, 30));

        JLabel title = new JLabel("All Logs", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setForeground(new Color(52, 152, 219));
        title.setBorder(BorderFactory.createEmptyBorder(15, 0, 10, 0));
        add(title, BorderLayout.NORTH);

        String[] columns = {"ID", "Machine ID", "Event Type", "Message", "Risk Score", "Severity"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        JTable table = new JTable(tableModel);
        table.setBackground(new Color(30, 30, 30));
        table.setForeground(Color.WHITE);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.setRowHeight(28);
        table.getTableHeader().setBackground(new Color(45, 45, 45));
        table.getTableHeader().setForeground(new Color(52, 152, 219));
        table.setGridColor(new Color(60, 60, 60));

        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(new Color(30, 30, 30));
        scroll.setBorder(BorderFactory.createEmptyBorder());
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 8));
        bottom.setBackground(new Color(30, 30, 30));

        JButton refreshBtn = new JButton("Refresh Logs");
        refreshBtn.setBackground(new Color(52, 152, 219));
        refreshBtn.setForeground(Color.WHITE);
        refreshBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        refreshBtn.addActionListener(e -> fetchLogs());

        statusLabel = new JLabel("Auto-refreshing every 5s");
        statusLabel.setForeground(Color.GRAY);
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        bottom.add(refreshBtn);
        bottom.add(statusLabel);
        add(bottom, BorderLayout.SOUTH);

        autoRefreshTimer = new Timer(5000, e -> fetchLogs());
        autoRefreshTimer.start();
        fetchLogs();
    }

    public void fetchLogs() {
        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() {
                try {
                    URL url = new URL("http://localhost:8080/api/logs");
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setConnectTimeout(3000);
                    BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    reader.close();
                    conn.disconnect();
                    return sb.toString();
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            protected void done() {
                try {
                    String response = get();
                    tableModel.setRowCount(0);
                    if (response == null || response.equals("[]")) {
                        statusLabel.setText("No logs yet — run AgentSimulator");
                        return;
                    }
                    // Parse JSON manually using simple string splitting
                    // Format: [{"id":1,"machineId":"PC-01","eventType":"FAILED_LOGIN",...}, ...]
                    String[] objects = splitJsonObjects(response);
                    for (String obj : objects) {
                        tableModel.addRow(new Object[]{
                            extractValue(obj, "id"),
                            extractValue(obj, "machineId"),
                            extractValue(obj, "eventType"),
                            extractValue(obj, "message"),
                            extractValue(obj, "riskScore"),
                            extractValue(obj, "severity")
                        });
                    }
                    statusLabel.setText("Loaded " + objects.length + " log(s) — " +
                        java.time.LocalTime.now()
                            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
                } catch (Exception e) {
                    statusLabel.setText("Error: " + e.getMessage());
                }
            }
        };
        worker.execute();
    }

    // Splits a JSON array string into individual object strings
    private String[] splitJsonObjects(String json) {
        // Remove outer brackets
        json = json.trim();
        if (json.startsWith("[")) json = json.substring(1);
        if (json.endsWith("]")) json = json.substring(0, json.length() - 1);
        json = json.trim();
        if (json.isEmpty()) return new String[0];

        // Split on },{ boundary
        java.util.List<String> parts = new java.util.ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) {
                    parts.add(json.substring(start, i + 1));
                    start = i + 2; // skip comma
                }
            }
        }
        return parts.toArray(new String[0]);
    }

    // Extracts a value for a given key from a JSON object string
    private String extractValue(String obj, String key) {
        String search = "\"" + key + "\":";
        int idx = obj.indexOf(search);
        if (idx == -1) return "";
        int valueStart = idx + search.length();
        char first = obj.charAt(valueStart);
        if (first == '"') {
            // String value
            int end = obj.indexOf('"', valueStart + 1);
            return obj.substring(valueStart + 1, end);
        } else {
            // Number or boolean
            int end = valueStart;
            while (end < obj.length() && obj.charAt(end) != ',' && obj.charAt(end) != '}') end++;
            return obj.substring(valueStart, end).trim();
        }
    }
}