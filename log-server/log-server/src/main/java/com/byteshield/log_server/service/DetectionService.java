package com.byteshield.log_server.service;

import com.byteshield.log_server.model.LogEvent;
import org.springframework.stereotype.Service;

@Service
public class DetectionService {

    public int calculateRisk(LogEvent log) {

        int riskScore = 0;

        // Rule 1: Failed login
        if (log.getEventType() != null &&
            log.getEventType().equalsIgnoreCase("FAILED_LOGIN")) {
            riskScore += 5;
        }

        // Rule 2: Suspicious message
        if (log.getMessage() != null &&
            log.getMessage().toLowerCase().contains("failed")) {
            riskScore += 10;
        }

        // Assign severity
        if (riskScore >= 10) {
            log.setSeverity("HIGH");
        } else if (riskScore >= 5) {
            log.setSeverity("MEDIUM");
        } else {
            log.setSeverity("LOW");
        }

        return riskScore;
    }
}