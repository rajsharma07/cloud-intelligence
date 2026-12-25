package com.cloudintel.usage;

import com.cloudintel.auth.CurrentUser;
import com.cloudintel.config.ApiException;
import com.cloudintel.connection.Provider;
import com.cloudintel.usage.DashboardService.Dashboard;
import com.cloudintel.usage.DashboardService.GroupBy;
import com.cloudintel.usage.UsageRepository.Filter;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DashboardController {

    private static final Set<Integer> PERIODS = Set.of(7, 30, 90);

    private final DashboardService service;

    DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/api/dashboard")
    Dashboard dashboard(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "PROVIDER") GroupBy groupBy,
            @RequestParam(required = false) Provider provider,
            @RequestParam(required = false) UUID connectionId,
            @RequestParam(required = false) String service) {
        if (!PERIODS.contains(days)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose 7, 30 or 90 days.");
        }
        var filter = new Filter(
                user.workspaceId(), provider == null ? null : provider.name(), connectionId, service);
        return this.service.dashboard(filter, days, groupBy);
    }
}
