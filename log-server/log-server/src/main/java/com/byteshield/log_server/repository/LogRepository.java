package com.byteshield.log_server.repository;

import com.byteshield.log_server.model.LogEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LogRepository extends JpaRepository<LogEvent, Long> {

    //  Filter by severity
    List<LogEvent> findBySeverity(String severity);
}