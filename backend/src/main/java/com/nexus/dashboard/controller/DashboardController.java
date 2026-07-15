package com.nexus.dashboard.controller;

import com.nexus.common.response.ApiResponse;
import com.nexus.dashboard.dto.DashboardDtos;
import com.nexus.dashboard.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<DashboardDtos.StatsResponse>> stats() {
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getStats()));
    }
}
