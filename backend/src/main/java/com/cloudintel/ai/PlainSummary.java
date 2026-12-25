package com.cloudintel.ai;

import com.cloudintel.ai.AiService.SummaryText;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Writes a short summary without AI, for servers with no API key or when Claude can't be reached. */
final class PlainSummary {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.US);

    private PlainSummary() {}

    static SummaryText write(CostFacts facts) {
        String headline = "You spent " + dollars(facts.totalCost()) + " in the last 30 days";
        BigDecimal before = facts.previousPeriodCost();
        if (before != null && before.signum() > 0) {
            BigDecimal change = facts.totalCost()
                    .subtract(before)
                    .movePointRight(2)
                    .divide(before, 0, RoundingMode.HALF_UP);
            headline += switch (change.signum()) {
                case 1 -> ", " + change + "% more than the 30 days before";
                case -1 -> ", " + change.abs() + "% less than the 30 days before";
                default -> ", about the same as the 30 days before";
            };
        }
        List<String> points = new ArrayList<>();
        if (!facts.topServices().isEmpty()) {
            var top = facts.topServices().getFirst();
            points.add(top.name() + " is your largest cost at " + dollars(top.cost()) + ".");
        }
        if (!facts.unusualSpend().isEmpty()) {
            var spike = facts.unusualSpend().getFirst();
            points.add(spike.service() + " in " + spike.account() + " cost " + dollars(spike.extraCost())
                    + " more than usual from " + DAY.format(spike.from())
                    + " to " + DAY.format(spike.to()) + ".");
        }
        if (facts.totalMonthlySaving().signum() > 0) {
            points.add("The savings found so far add up to about " + dollars(facts.totalMonthlySaving()) + " a month.");
        }
        return new SummaryText(headline + ".", points);
    }

    private static String dollars(BigDecimal value) {
        return "$" + String.format(Locale.US, "%,.0f", value);
    }
}
