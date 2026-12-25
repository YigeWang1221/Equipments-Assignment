package com.example.emb.analytics;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * REST API exposing lab equipment utilization, borrow breakdowns, and trend analytics.
 */
@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getOverview() {
        return ResponseEntity.ok(analyticsService.getOverview());
    }

    @GetMapping("/equipment-utilization")
    public ResponseEntity<List<Map<String, Object>>> getEquipmentUtilization() {
        return ResponseEntity.ok(analyticsService.getEquipmentUtilization());
    }

    @GetMapping("/borrow-breakdown")
    public ResponseEntity<Map<String, Long>> getBorrowBreakdown() {
        return ResponseEntity.ok(analyticsService.getBorrowStatusBreakdown());
    }

    @GetMapping("/borrow-trends")
    public ResponseEntity<List<Map<String, Object>>> getBorrowTrends() {
        return ResponseEntity.ok(analyticsService.getBorrowTrends());
    }
}
