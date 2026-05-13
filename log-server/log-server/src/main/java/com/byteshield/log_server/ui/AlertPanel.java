package com.byteshield.log_server.ui;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class AlertPanel extends JPanel {

    private DefaultTableModel tableModel;
    private JLabel statusLabel;
    private Timer autoRefreshTimer;

    public AlertPanel() {
        setLayout(new BorderLayout());
        setBackground(new Color(30, 30, 30));

        JLabel title = new JLabel("High Severity Alerts", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setForeground(new Color(231, 76, 60));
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
        table.getTableHeader().setForeground(new Color(231, 76, 60));
        table.setGridColor(new Color(60, 60, 60));

        // Red background for all alert rows
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value,
                    boolean isSelected, boolean hasFocus, int row, int col) {
                Component c = super.getTableCellRendererComponent(
                    t, value, isSelected, hasFocus, row, col);
                c.setBackground(new Color(80, 20, 20));
                c.setForeground(Color.WHITE);
                return c;
            }
        });

        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(new Color(30, 30, 30));
        scroll.setBorder(BorderFactory.createEmptyBorder());
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 8));
        bottom.setBackground(new Color(30, 30, 30));

        JButton refreshBtn = new JButton("Refresh Alerts");
        refreshBtn.setBackground(new Color(192, 57, 43));
        refreshBtn.setForeground(Color.WHITE);
        refreshBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        refreshBtn.addActionListener(e -> fetchAlerts());

        statusLabel = new JLabel("Auto-refreshing every 5s");
        statusLabel.setForeground(Color.GRAY);
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        bottom.add(refreshBtn);
        bottom.add(statusLabel);
        add(bottom, BorderLayout.SOUTH);

        autoRefreshTimer = new Timer(5000, e -> fetchAlerts());
        autoRefreshTimer.start();
        fetchAlerts();
    }

    public void fetchAlerts() {
        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() {
                try {
                    URL url = new URL("http://localhost:8080/api/logs/high");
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
                        statusLabel.setText("No high alerts yet");
                        return;
                    }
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
                    statusLabel.setText(objects.length + " alert(s) — " +
                        java.time.LocalTime.now()
                            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
                } catch (Exception e) {
                    statusLabel.setText("Error: " + e.getMessage());
                }
            }
        };
        worker.execute();
    }

    private String[] splitJsonObjects(String json) {
        json = json.trim();
        if (json.startsWith("[")) json = json.substring(1);
        if (json.endsWith("]")) json = json.substring(0, json.length() - 1);
        json = json.trim();
        if (json.isEmpty()) return new String[0];

        java.util.List<String> parts = new java.util.ArrayList<>();
        int depth = 0, start = 0;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) {
                    parts.add(json.substring(start, i + 1));
                    start = i + 2;
                }
            }
        }
        return parts.toArray(new String[0]);
    }

    private String extractValue(String obj, String key) {
        String search = "\"" + key + "\":";
        int idx = obj.indexOf(search);
        if (idx == -1) return "";
        int valueStart = idx + search.length();
        char first = obj.charAt(valueStart);
        if (first == '"') {
            int end = obj.indexOf('"', valueStart + 1);
            return obj.substring(valueStart + 1, end);
        } else {
            int end = valueStart;
            while (end < obj.length() && obj.charAt(end) != ',' && obj.charAt(end) != '}') end++;
            return obj.substring(valueStart, end).trim();
        }
    }
}