package com.cloudintel.insight;

import com.cloudintel.usage.DashboardService;
import com.cloudintel.usage.UsageRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class InsightService {

    private final UsageRepository usage;
    private final DashboardService dashboard;

    InsightService(UsageRepository usage, DashboardService dashboard) {
        this.usage = usage;
        this.dashboard = dashboard;
    }

    public record Insights(
            LocalDate from,
            LocalDate to,
            BigDecimal totalMonthlySaving,
            List<Recommendation> recommendations,
            List<Anomaly> anomalies) {}

    public Insights insights(UUID workspaceId) {
        LocalDate to = dashboard.lastCompleteDay();
        LocalDate from = to.minusDays(RecommendationRules.PERIOD_DAYS - 1L);
        LocalDate anomalyFrom = to.minusDays(AnomalyDetector.CHECKED_DAYS + AnomalyDetector.BASELINE_DAYS - 1L);
        var costs = usage.usageTypeCosts(workspaceId, anomalyFrom, to);
        var recommendations = RecommendationRules.evaluate(
                costs.stream().filter(c -> !c.date().isBefore(from)).toList());
        BigDecimal saving = recommendations.stream()
                .map(Recommendation::monthlySaving)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Insights(from, to, saving, recommendations, AnomalyDetector.detect(costs, to));
    }
}
