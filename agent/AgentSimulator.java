import java.io.*;
import java.net.*;
import java.lang.management.*;
import java.util.*;

public class AgentSimulator {

    private static final String SERVER_URL = "http://localhost:8080/api/logs";
    private static final String MACHINE_ID;
    // Track already-sent events to avoid duplicates
    private static final Set<String> sentEvents = new HashSet<>();

    static {
        String name = "UNKNOWN-PC";
        try { name = InetAddress.getLocalHost().getHostName(); } catch (Exception ignored) {}
        MACHINE_ID = name;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.println("║   ByteShield Real-Time Agent Running     ║");
        System.out.println("╚══════════════════════════════════════════╝");
        System.out.println("Machine  : " + MACHINE_ID);
        System.out.println("Server   : " + SERVER_URL);
        System.out.println("Press Ctrl+C to stop.\n");

        // Start all monitors in parallel
        new Thread(AgentSimulator::monitorWindowsLoginEvents).start();
        new Thread(AgentSimulator::monitorWindowsFileAccess).start();
        new Thread(AgentSimulator::monitorCPU).start();
        new Thread(AgentSimulator::monitorMemory).start();
        new Thread(AgentSimulator::monitorDiskSpace).start();
        new Thread(AgentSimulator::monitorNetwork).start();

        // Keep alive
        while (true) Thread.sleep(1000);
    }

    // ── Monitor 1: Real Windows Failed Logins ────────────────────────────────
    static void monitorWindowsLoginEvents() {
        System.out.println("[Monitor] Watching Windows Security Event Log (Event ID 4625 = Failed Login)");
        while (true) {
            try {
                // Query Windows Event Log for failed logins (Event ID 4625)
                String cmd = "wevtutil qe Security /q:\"*[System[(EventID=4625)]]\" " +
                             "/f:text /c:5 /rd:true";
                Process process = Runtime.getRuntime().exec(new String[]{"cmd", "/c", cmd});
                BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()));

                StringBuilder output = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
                reader.close();

                String result = output.toString();
                if (!result.trim().isEmpty()) {
                    // Extract account name from event
                    String accountName = "unknown";
                    for (String l : result.split("\n")) {
                        if (l.trim().startsWith("Account Name:") && 
                            !l.contains("-") && !l.trim().equals("Account Name:")) {
                            accountName = l.replace("Account Name:", "").trim();
                            break;
                        }
                    }

                    // Use first 100 chars as unique key to avoid duplicates
                    String key = result.substring(0, Math.min(100, result.length()));
                    if (!sentEvents.contains(key)) {
                        sentEvents.add(key);
                        sendLog("FAILED_LOGIN",
                            "Real failed login detected for account: " + accountName);
                        System.out.println("[!] REAL FAILED LOGIN detected: " + accountName);
                    }
                }
                Thread.sleep(5000); // check every 5 seconds
            } catch (Exception e) {
                System.err.println("[Login Monitor] " + e.getMessage());
                try { Thread.sleep(10000); } catch (Exception ignored) {}
            }
        }
    }

    // ── Monitor 2: Real Windows File Access Violations ───────────────────────
    static void monitorWindowsFileAccess() {
        System.out.println("[Monitor] Watching Windows Event Log (Event ID 4663 = File Access)");
        while (true) {
            try {
                // Event ID 4663 = file access attempt
                String cmd = "wevtutil qe Security " +
                    "/q:\"*[System[(EventID=4663)]]\" /f:text /c:3 /rd:true";
                Process process = Runtime.getRuntime().exec(new String[]{"cmd", "/c", cmd});
                BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()));

                StringBuilder output = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) output.append(line).append("\n");
                reader.close();

                String result = output.toString();
                if (!result.trim().isEmpty()) {
                    String key = "FA_" + result.substring(0, Math.min(80, result.length()));
                    if (!sentEvents.contains(key)) {
                        sentEvents.add(key);
                        sendLog("UNAUTHORIZED_ACCESS",
                            "File access event detected on " + MACHINE_ID);
                        System.out.println("[!] REAL FILE ACCESS event detected");
                    }
                }
                Thread.sleep(7000);
            } catch (Exception e) {
                try { Thread.sleep(10000); } catch (Exception ignored) {}
            }
        }
    }

    // ── Monitor 3: CPU Usage ─────────────────────────────────────────────────
    static void monitorCPU() {
        System.out.println("[Monitor] Watching CPU usage");
        OperatingSystemMXBean os =
            (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        while (true) {
            try {
                double cpu = 0;
                try {
                    var method = os.getClass().getDeclaredMethod("getCpuLoad");
                    method.setAccessible(true);
                    cpu = (double) method.invoke(os) * 100;
                } catch (Exception e) {
                    cpu = os.getSystemLoadAverage();
                }

                if (cpu > 80) {
                    sendLog("CPU_HIGH_USAGE",
                        String.format("CPU critical: %.1f%%", cpu));
                    System.out.println("[!] CPU HIGH: " + String.format("%.1f%%", cpu));
                } else if (cpu > 60) {
                    sendLog("CPU_HIGH_USAGE",
                        String.format("CPU elevated: %.1f%%", cpu));
                } else if (cpu >= 0) {
                    sendLog("CPU_NORMAL",
                        String.format("CPU normal: %.1f%%", cpu));
                }
                Thread.sleep(10000);
            } catch (Exception e) {
                try { Thread.sleep(10000); } catch (Exception ignored) {}
            }
        }
    }

    // ── Monitor 4: Memory ────────────────────────────────────────────────────
    static void monitorMemory() {
        System.out.println("[Monitor] Watching Memory usage");
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        while (true) {
            try {
                long used = mem.getHeapMemoryUsage().getUsed() / (1024 * 1024);
                long max  = mem.getHeapMemoryUsage().getMax()  / (1024 * 1024);
                double pct = max > 0 ? (used * 100.0 / max) : 0;

                if (pct > 85) {
                    sendLog("MEMORY_HIGH",
                        String.format("Memory critical: %dMB/%dMB (%.1f%%)", used, max, pct));
                } else {
                    sendLog("MEMORY_NORMAL",
                        String.format("Memory normal: %dMB/%dMB (%.1f%%)", used, max, pct));
                }
                Thread.sleep(15000);
            } catch (Exception e) {
                try { Thread.sleep(15000); } catch (Exception ignored) {}
            }
        }
    }

    // ── Monitor 5: Disk Space ────────────────────────────────────────────────
    static void monitorDiskSpace() {
        System.out.println("[Monitor] Watching Disk space");
        while (true) {
            try {
                for (File root : File.listRoots()) {
                    long total = root.getTotalSpace();
                    long free  = root.getFreeSpace();
                    if (total == 0) continue;
                    double usedPct = ((total - free) * 100.0) / total;

                    if (usedPct > 90) {
                        sendLog("DISK_CRITICAL",
                            String.format("Disk %s critical: %.1f%% used", root, usedPct));
                    } else {
                        sendLog("DISK_NORMAL",
                            String.format("Disk %s normal: %.1f%% used", root, usedPct));
                    }
                }
                Thread.sleep(30000);
            } catch (Exception e) {
                try { Thread.sleep(30000); } catch (Exception ignored) {}
            }
        }
    }

    // ── Monitor 6: Network ───────────────────────────────────────────────────
    static void monitorNetwork() {
        System.out.println("[Monitor] Watching Network connectivity");
        String[] hosts = {"8.8.8.8", "google.com"};
        while (true) {
            try {
                int failures = 0;
                for (String host : hosts) {
                    try {
                        if (!InetAddress.getByName(host).isReachable(2000)) failures++;
                    } catch (Exception e) { failures++; }
                }

                if (failures == hosts.length) {
                    sendLog("NETWORK_DOWN", "All hosts unreachable — network failure");
                    System.out.println("[!] NETWORK DOWN detected");
                } else {
                    sendLog("NETWORK_OK", "Network connectivity normal");
                }
                Thread.sleep(20000);
            } catch (Exception e) {
                try { Thread.sleep(20000); } catch (Exception ignored) {}
            }
        }
    }

    // ── Helper: Send to server ───────────────────────────────────────────────
    static void sendLog(String eventType, String message) {
        try {
            message = message.replace("\\", "\\\\").replace("\"", "\\\"");
            String json = String.format(
                "{\"machineId\":\"%s\",\"eventType\":\"%s\",\"message\":\"%s\"}",
                MACHINE_ID, eventType, message);

            URL url = new URL(SERVER_URL);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setConnectTimeout(3000);
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(json.getBytes());
            }
            conn.getResponseCode();
            conn.disconnect();

            System.out.printf("[%s] %-20s | %s%n",
                java.time.LocalTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")),
                eventType, message);

        } catch (Exception e) {
            System.err.println("[Agent] Server unreachable: " + e.getMessage());
        }
    }
}