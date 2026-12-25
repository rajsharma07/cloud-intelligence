package com.cloudintel.insight;

import com.cloudintel.auth.CurrentUser;
import com.cloudintel.insight.InsightService.Insights;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class InsightController {

    private final InsightService insights;

    InsightController(InsightService insights) {
        this.insights = insights;
    }

    @GetMapping("/api/insights")
    Insights insights(@AuthenticationPrincipal CurrentUser user) {
        return insights.insights(user.workspaceId());
    }
}
