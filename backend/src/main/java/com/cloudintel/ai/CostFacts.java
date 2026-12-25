package com.cloudintel.ai;

import com.cloudintel.insight.Anomaly;
import com.cloudintel.insight.Recommendation;
import com.cloudintel.usage.DashboardService.CostLine;
import com.cloudintel.usage.DashboardService.Forecast;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Everything Claude is told. All figures are calculated by this app, and no cloud account IDs or roles are included. */
record CostFacts(
        String currency,
        LocalDate from,
        LocalDate to,
        BigDecimal totalCost,
        BigDecimal previousPeriodCost,
        Forecast currentMonth,
        List<Line> accounts,
        List<Line> topServices,
        BigDecimal totalMonthlySaving,
        List<Recommendation> recommendations,
        List<Anomaly> unusualSpend) {

    record Line(String name, String provider, BigDecimal cost, BigDecimal previousPeriodCost) {
        static Line of(CostLine line) {
            return new Line(line.label(), line.provider(), line.cost(), line.previousCost());
        }
    }
}
