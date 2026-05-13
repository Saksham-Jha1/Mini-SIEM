package com.byteshield.log_server.controller;

import com.byteshield.log_server.model.LogEvent;
import com.byteshield.log_server.repository.LogRepository;
import com.byteshield.log_server.service.DetectionService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class LogController {

    @Autowired
    private LogRepository repo;

    @Autowired
    private DetectionService detectionService;

    //  POST: Receive logs
    @PostMapping("/logs")
    public String receiveLog(@RequestBody LogEvent log) {

        int riskScore = detectionService.calculateRisk(log);
        log.setRiskScore(riskScore);

        repo.save(log);

        return "Log stored successfully";
    }

    // GET: All logs
    @GetMapping("/logs")
    public List<LogEvent> getLogs() {
        return repo.findAll();
    }

    //  GET: High severity logs
    @GetMapping("/logs/high")
    public List<LogEvent> getHighRiskLogs() {
        return repo.findBySeverity("HIGH");
    }
}