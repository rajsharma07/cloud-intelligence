package com.cloudintel.insight;

import com.cloudintel.insight.Recommendation.Effort;
import com.cloudintel.usage.UsageRepository.UsageTypeCost;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Finds savings from billing lines alone. Discounts are list-price differences in us-east-1 or deliberately low
 * assumptions, so real savings can differ.
 */
final class RecommendationRules {

    static final int PERIOD_DAYS = 30;

    private static final BigDecimal MIN_MONTHLY_COST = new BigDecimal("5");
    private static final BigDecimal COMMITMENT_COVERAGE = new BigDecimal("0.80");

    private static final Pattern OLD_INSTANCE = Pattern.compile("BoxUsage:(t2|m4|c4|r4)\\.");
    private static final Map<String, String> REPLACEMENT = Map.of("t2", "t3", "m4", "m5", "c4", "c5", "r4", "r5");
    private static final Map<String, BigDecimal> REPLACEMENT_DISCOUNT = Map.of(
            "t2", new BigDecimal("0.10"),
            "m4", new BigDecimal("0.04"),
            "c4", new BigDecimal("0.14"),
            "r4", new BigDecimal("0.05"));

    private record Group(String account, String provider, String region, String variant) {}

    private RecommendationRules() {}

    /** @param costs the last {@link #PERIOD_DAYS} complete days */
    static List<Recommendation> evaluate(List<UsageTypeCost> costs) {
        List<Recommendation> found = new ArrayList<>();

        found.addAll(match(costs, usageType("EBS:VolumeUsage.gp2"), (group, cost) -> new Recommendation(
                "aws-gp2-to-gp3",
                "Move gp2 disks to gp3",
                "Change the volume type to gp3. This works while the disk is in use. For volumes over 1 TB, set the IOPS you need, because gp3 starts at 3,000.",
                group.account(), group.provider(), group.region(),
                cost, percent(cost, "0.20"),
                "gp3 storage is listed at 20% less than gp2: 20% of " + dollars(cost) + ".",
                Effort.LOW)));

        found.addAll(match(costs, usageType(":IdleAddress"), (group, cost) -> new Recommendation(
                "aws-idle-ip",
                "Release unused public IP addresses",
                "Release the Elastic IP addresses that are not attached to a running resource.",
                group.account(), group.provider(), group.region(),
                cost, cost,
                "Unused addresses are pure waste, so the full " + dollars(cost) + " is saved.",
                Effort.LOW)));

        found.addAll(match(costs, usageType("NatGateway-Bytes"), (group, cost) -> new Recommendation(
                "aws-nat-traffic",
                "Check what is sent through the NAT gateway",
                "Traffic to S3 and DynamoDB can use a gateway endpoint for free. VPC flow logs show how much of this traffic qualifies.",
                group.account(), group.provider(), group.region(),
                cost, null,
                "Billing data does not show where the traffic goes, so the saving is unknown.",
                Effort.MEDIUM)));

        found.addAll(match(costs, usageType("EBS:SnapshotUsage"), (group, cost) -> new Recommendation(
                "aws-snapshots",
                "Clean up old disk snapshots",
                "Delete snapshots you no longer need and set a retention rule with Data Lifecycle Manager.",
                group.account(), group.provider(), group.region(),
                cost, null,
                "Billing data does not show how old the snapshots are, so the saving is unknown.",
                Effort.LOW)));

        found.addAll(match(costs, RecommendationRules::oldFamily, (group, cost) -> {
            String family = group.variant();
            BigDecimal discount = REPLACEMENT_DISCOUNT.get(family);
            return new Recommendation(
                    "aws-old-instances",
                    "Replace " + family + " servers with " + REPLACEMENT.get(family),
                    "Stop each server, change its type and start it again. Test one first, because older images may lack the needed drivers.",
                    group.account(), group.provider(), group.region(),
                    cost, percent(cost, discount.toPlainString()),
                    REPLACEMENT.get(family) + " is listed at about " + discount.movePointRight(2).toBigInteger()
                            + "% less than " + family + ".",
                    Effort.MEDIUM);
        }));

        found.addAll(commitments(costs, "AWS", c -> c.usageType().contains("BoxUsage:") && oldFamily(c) == null,
                "aws-savings-plan", "Compute Savings Plan", new BigDecimal("0.20")));
        found.addAll(commitments(costs, "AZURE", c -> c.service().equals("Virtual Machines"),
                "azure-savings-plan", "Azure savings plan for compute", new BigDecimal("0.10")));
        found.addAll(commitments(costs, "GCP", c -> c.service().equals("Compute Engine") && c.usageType().contains("Instance"),
                "gcp-commitment", "flexible committed use discount", new BigDecimal("0.20")));

        found.sort(Comparator.comparing(Recommendation::monthlySaving, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Recommendation::monthlyCost)
                .reversed());
        return found;
    }

    /** Servers that run every day are cheaper with a one-year commitment. Only the quietest day counts as steady. */
    private static List<Recommendation> commitments(
            List<UsageTypeCost> costs, String provider, Predicate<UsageTypeCost> compute,
            String rule, String product, BigDecimal discount) {
        Map<String, List<UsageTypeCost>> byAccount = costs.stream()
                .filter(c -> c.provider().equals(provider))
                .filter(compute)
                .collect(Collectors.groupingBy(c -> c.connectionId().toString()));
        List<Recommendation> found = new ArrayList<>();
        for (List<UsageTypeCost> lines : byAccount.values()) {
            Map<LocalDate, BigDecimal> perDay = lines.stream()
                    .collect(Collectors.groupingBy(
                            UsageTypeCost::date,
                            Collectors.reducing(BigDecimal.ZERO, UsageTypeCost::cost, BigDecimal::add)));
            if (perDay.size() < PERIOD_DAYS) {
                continue;
            }
            BigDecimal steady = perDay.values().stream()
                    .min(Comparator.naturalOrder())
                    .orElseThrow()
                    .multiply(BigDecimal.valueOf(PERIOD_DAYS));
            BigDecimal covered = steady.multiply(COMMITMENT_COVERAGE);
            if (covered.compareTo(MIN_MONTHLY_COST) < 0) {
                continue;
            }
            BigDecimal total = perDay.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            found.add(new Recommendation(
                    rule,
                    "Commit to your steady server usage",
                    "Buy a one-year " + product + " for part of your steady usage. You pay for the commitment even if usage drops, so confirm these servers will stay.",
                    lines.getFirst().connectionName(), provider, "all regions",
                    money(total), money(covered.multiply(discount)),
                    "Your quietest day sets a steady level of " + dollars(steady) + " a month. Committing to 80% of it at an assumed "
                            + discount.movePointRight(2).toBigInteger() + "% discount gives this saving.",
                    Effort.MEDIUM));
        }
        return found;
    }

    private static List<Recommendation> match(
            List<UsageTypeCost> costs,
            Function<UsageTypeCost, String> variant,
            BiFunction<Group, BigDecimal, Recommendation> build) {
        Map<Group, BigDecimal> totals = costs.stream()
                .filter(c -> c.provider().equals("AWS") && variant.apply(c) != null)
                .collect(Collectors.groupingBy(
                        c -> new Group(c.connectionName(), c.provider(), c.region(), variant.apply(c)),
                        Collectors.reducing(BigDecimal.ZERO, UsageTypeCost::cost, BigDecimal::add)));
        return totals.entrySet().stream()
                .filter(e -> e.getValue().compareTo(MIN_MONTHLY_COST) >= 0)
                .map(e -> build.apply(e.getKey(), money(e.getValue())))
                .toList();
    }

    private static Function<UsageTypeCost, String> usageType(String part) {
        return c -> c.usageType().contains(part) ? part : null;
    }

    private static String oldFamily(UsageTypeCost cost) {
        var matcher = OLD_INSTANCE.matcher(cost.usageType());
        return matcher.find() ? matcher.group(1) : null;
    }

    private static BigDecimal percent(BigDecimal cost, String share) {
        return money(cost.multiply(new BigDecimal(share)));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String dollars(BigDecimal value) {
        return "$" + String.format(Locale.US, "%,.2f", value);
    }
}
