package com.trackflow;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the TrackFlow real-time delivery tracker application.
 */
@SpringBootApplication
public class TrackFlowApplication {

    public static void main(String[] args) {
        // Normalize JVM timezone to UTC so PostgreSQL 18 rejects no legacy OS aliases (e.g. Asia/Calcutta)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(TrackFlowApplication.class, args);
    }
}
