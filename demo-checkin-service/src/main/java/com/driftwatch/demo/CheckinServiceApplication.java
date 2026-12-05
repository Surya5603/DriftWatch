package com.driftwatch.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * A deliberately tiny "airline online check-in" service. It exists only to be watched by DriftWatch:
 * it runs twice (profiles sit and uat) with config that drifts on purpose.
 */
@SpringBootApplication
@RestController
public class CheckinServiceApplication {

    @Value("${checkin.window-hours}")
    private int windowHours;

    @Value("${feature.flags.mobile-boarding-pass:false}")
    private boolean mobileBoardingPass;

    @Value("${payments.timeout-ms}")
    private int paymentsTimeoutMs;

    public static void main(String[] args) {
        SpringApplication.run(CheckinServiceApplication.class, args);
    }

    @GetMapping("/api/checkin/{pnr}")
    public Map<String, Object> checkin(@PathVariable String pnr) {
        return Map.of(
                "pnr", pnr,
                "status", "CHECKED_IN",
                "windowHours", windowHours,
                "mobileBoardingPass", mobileBoardingPass,
                "paymentsTimeoutMs", paymentsTimeoutMs);
    }
}
