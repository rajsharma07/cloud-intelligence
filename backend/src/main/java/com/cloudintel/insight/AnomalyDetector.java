package com.cloudintel.insight;

import com.cloudintel.usage.UsageRepository.UsageTypeCost;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Flags a day when a service costs at least 50% and $10 more than its usual day. "Usual" is the median of the 28 days
 * before the checked period, so a spike never raises its own baseline.
 */
final class AnomalyDetector {

    static final int CHECKED_DAYS = 14;
    static final int BASELINE_DAYS = 28;

    private static final BigDecimal MIN_RATIO = new BigDecimal("1.5");
    private static final BigDecimal MIN_EXTRA = new BigDecimal("10");

    private record Group(UUID connectionId, String service) {}

    private AnomalyDetector() {}

    static List<Anomaly> detect(List<UsageTypeCost> costs, LocalDate lastDay) {
        LocalDate firstChecked = lastDay.minusDays(CHECKED_DAYS - 1L);
        LocalDate firstBaseline = firstChecked.minusDays(BASELINE_DAYS);
        Map<UUID, LocalDate> accountStart = costs.stream()
                .collect(Collectors.toMap(UsageTypeCost::connectionId, UsageTypeCost::date, (a, b) -> a.isBefore(b) ? a : b));

        List<Anomaly> found = new ArrayList<>();
        costs.stream()
                .collect(Collectors.groupingBy(c -> new Group(c.connectionId(), c.service())))
                .forEach((group, lines) -> {
                    // Without a full baseline, a newly used account would look like one big spike.
                    if (accountStart.get(group.connectionId()).isAfter(firstBaseline)) {
                        return;
                    }
                    Map<LocalDate, BigDecimal> perDay = lines.stream()
                            .collect(Collectors.groupingBy(
                                    UsageTypeCost::date,
                                    Collectors.reducing(BigDecimal.ZERO, UsageTypeCost::cost, BigDecimal::add)));
                    BigDecimal usual = median(firstBaseline
                            .datesUntil(firstChecked)
                            .map(day -> perDay.getOrDefault(day, BigDecimal.ZERO))
                            .sorted()
                            .toList());
                    found.addAll(runs(lines.getFirst(), perDay, usual, firstChecked, lastDay));
                });
        found.sort(Comparator.comparing(Anomaly::extraCost).reversed());
        return found;
    }

    /** Joins neighbouring unusual days into one entry. */
    private static List<Anomaly> runs(
            UsageTypeCost source, Map<LocalDate, BigDecimal> perDay, BigDecimal usual, LocalDate first, LocalDate last) {
        List<Anomaly> result = new ArrayList<>();
        LocalDate start = null;
        BigDecimal highest = BigDecimal.ZERO;
        BigDecimal extra = BigDecimal.ZERO;
        for (LocalDate day = first; !day.isAfter(last.plusDays(1)); day = day.plusDays(1)) {
            BigDecimal cost = day.isAfter(last) ? BigDecimal.ZERO : perDay.getOrDefault(day, BigDecimal.ZERO);
            boolean unusual = cost.subtract(usual).compareTo(MIN_EXTRA) >= 0
                    && cost.compareTo(usual.multiply(MIN_RATIO)) >= 0;
            if (unusual) {
                if (start == null) start = day;
                highest = highest.max(cost);
                extra = extra.add(cost.subtract(usual));
            } else if (start != null) {
                result.add(new Anomaly(
                        source.connectionName(), source.provider(), source.service(),
                        start, day.minusDays(1), money(usual), money(highest), money(extra)));
                start = null;
                highest = BigDecimal.ZERO;
                extra = BigDecimal.ZERO;
            }
        }
        return result;
    }

    private static BigDecimal median(List<BigDecimal> sorted) {
        int middle = sorted.size() / 2;
        return sorted.size() % 2 == 1
                ? sorted.get(middle)
                : sorted.get(middle - 1).add(sorted.get(middle)).divide(BigDecimal.TWO, 6, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
