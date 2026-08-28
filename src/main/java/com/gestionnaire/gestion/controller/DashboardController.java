package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.dashboard.DashboardStats;
import com.gestionnaire.gestion.service.DashboardStatsService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardStatsService dashboardStatsService;

    public DashboardController(DashboardStatsService dashboardStatsService) {
        this.dashboardStatsService = dashboardStatsService;
    }

    @GetMapping("/stats")
    public DashboardStats getStats(@RequestParam(defaultValue = "annee") String period) {
        return dashboardStatsService.getStats(period);
    }
}