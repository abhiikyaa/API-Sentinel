package com.apisentinel.api_sentinel.controller;

import com.apisentinel.api_sentinel.dto.DashboardSummaryResponse;
import com.apisentinel.api_sentinel.security.SentinelUserDetails;
import com.apisentinel.api_sentinel.service.DashboardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public DashboardSummaryResponse summary(@AuthenticationPrincipal SentinelUserDetails actor) {
        return dashboardService.summary(actor);
    }
}
