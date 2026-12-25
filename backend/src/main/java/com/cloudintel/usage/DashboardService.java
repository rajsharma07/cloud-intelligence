package com.cloudintel.usage;

import com.cloudintel.connection.Connection;
import com.cloudintel.connection.ConnectionRepository;
import com.cloudintel.usage.UsageRepository.DailyCost;
import com.cloudintel.usage.UsageRepository.Filter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

    /** Providers can take up to two days to finish reporting a day. */
    public static final int REPORTING_DELAY_DAYS = 2;

    private static final int MAX_SERIES = 6;

    private final UsageRepository usage;
    private final ConnectionRepository connections;
    private final Clock clock;

    DashboardService(UsageRepository usage, ConnectionRepository connections, Clock clock) {
        this.usage = usage;
        this.connections = connections;
        this.clock = clock;
    }

    public enum GroupBy {
        PROVIDER,
        ACCOUNT,
        SERVICE
    }

    /**
     * @param previousTotal cost of the same number of days before, or null when that history was not imported
     */
    public record Dashboard(
            LocalDate from,
            LocalDate to,
            BigDecimal total,
            BigDecimal previousTotal,
            Forecast forecast,
            List<LocalDate> dates,
            List<Series> series,
            List<CostLine> services,
            List<CostLine> accounts,
            List<String> serviceOptions) {}

    public record Forecast(String month, BigDecimal spentSoFar, BigDecimal expected) {}

    public record Series(String key, String label, List<BigDecimal> values) {}

    public record CostLine(String key, String label, String provider, BigDecimal cost, BigDecimal previousCost) {}

    private record Key(String key, String label, String provider) {}

    /** The last day that every provider has finished reporting. */
    public LocalDate lastCompleteDay() {
        return LocalDate.now(clock).minusDays(REPORTING_DELAY_DAYS);
    }

    public Dashboard dashboard(Filter filter, int days, GroupBy groupBy) {
        LocalDate to = lastCompleteDay();
        LocalDate from = to.minusDays(days - 1L);
        LocalDate previousFrom = from.minusDays(days);
        YearMonth month = YearMonth.now(clock);
        LocalDate earliest = Comparator.<LocalDate>naturalOrder().compare(previousFrom, month.atDay(1)) < 0
                ? previousFrom
                : month.atDay(1);

        Map<String, Connection> accounts = connections.list(filter.workspaceId()).stream()
                .collect(Collectors.toMap(c -> c.id().toString(), Function.identity()));
        List<DailyCost> all = usage.dailyCosts(filter, earliest, to);
        List<DailyCost> current = between(all, from, to);
        List<DailyCost> previous = between(all, previousFrom, from.minusDays(1));
        boolean hasPrevious = previous.stream().anyMatch(c -> c.date().equals(previousFrom));

        Function<DailyCost, Key> byService =
                c -> new Key(c.provider() + "/" + c.service(), c.service(), c.provider());
        Function<DailyCost, Key> byAccount = c -> new Key(
                c.connectionId().toString(),
                accounts.containsKey(c.connectionId().toString())
                        ? accounts.get(c.connectionId().toString()).name()
                        : "Removed account",
                c.provider());
        Function<DailyCost, Key> byProvider = c -> new Key(c.provider(), c.provider(), c.provider());

        List<LocalDate> dates = from.datesUntil(to.plusDays(1)).toList();
        return new Dashboard(
                from,
                to,
                money(sum(current)),
                hasPrevious ? money(sum(previous)) : null,
                forecast(all, month, to),
                dates,
                series(current, dates, switch (groupBy) {
                    case PROVIDER -> byProvider;
                    case ACCOUNT -> byAccount;
                    case SERVICE -> byService;
                }),
                lines(current, previous, hasPrevious, byService),
                lines(current, previous, hasPrevious, byAccount),
                serviceOptions(filter, from, to));
    }

    /** Spend so far this month, plus the average of the last 7 complete days for each day still to come. */
    static Forecast forecast(List<DailyCost> costs, YearMonth month, LocalDate lastCompleteDay) {
        BigDecimal spent = sum(between(costs, month.atDay(1), lastCompleteDay));
        BigDecimal lastWeek = sum(between(costs, lastCompleteDay.minusDays(6), lastCompleteDay));
        LocalDate lastCounted =
                lastCompleteDay.isBefore(month.atDay(1)) ? month.atDay(1).minusDays(1) : lastCompleteDay;
        long remaining = ChronoUnit.DAYS.between(lastCounted, month.atEndOfMonth());
        BigDecimal rest = lastWeek.multiply(BigDecimal.valueOf(remaining)).divide(BigDecimal.valueOf(7), 6, RoundingMode.HALF_UP);
        return new Forecast(month.toString(), money(spent), money(spent.add(rest)));
    }

    private List<String> serviceOptions(Filter filter, LocalDate from, LocalDate to) {
        var anyService = new Filter(filter.workspaceId(), filter.provider(), filter.connectionId(), null);
        return usage.dailyCosts(anyService, from, to).stream()
                .map(DailyCost::service)
                .collect(Collectors.toCollection(TreeSet::new))
                .stream()
                .toList();
    }

    /** One line per group, largest first. Groups past the limit are added up as "Other". */
    private static List<Series> series(List<DailyCost> costs, List<LocalDate> dates, Function<DailyCost, Key> grouping) {
        Map<Key, List<DailyCost>> groups = costs.stream().collect(Collectors.groupingBy(grouping));
        List<Map.Entry<Key, List<DailyCost>>> ranked = groups.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<Key, List<DailyCost>> e) -> sum(e.getValue()))
                        .reversed()
                        .thenComparing(e -> e.getKey().key()))
                .toList();
        int shown = ranked.size() > MAX_SERIES ? MAX_SERIES - 1 : ranked.size();
        List<Series> result = new ArrayList<>();
        for (var entry : ranked.subList(0, shown)) {
            result.add(new Series(entry.getKey().key(), entry.getKey().label(), perDay(entry.getValue(), dates)));
        }
        if (shown < ranked.size()) {
            List<DailyCost> rest = ranked.subList(shown, ranked.size()).stream()
                    .flatMap(e -> e.getValue().stream())
                    .toList();
            result.add(new Series("other", "Other", perDay(rest, dates)));
        }
        return result;
    }

    private static List<BigDecimal> perDay(List<DailyCost> costs, List<LocalDate> dates) {
        Map<LocalDate, BigDecimal> totals = costs.stream()
                .collect(Collectors.groupingBy(
                        DailyCost::date, Collectors.reducing(BigDecimal.ZERO, DailyCost::cost, BigDecimal::add)));
        return dates.stream()
                .map(date -> money(totals.getOrDefault(date, BigDecimal.ZERO)))
                .toList();
    }

    private static List<CostLine> lines(
            List<DailyCost> current, List<DailyCost> previous, boolean hasPrevious, Function<DailyCost, Key> grouping) {
        Map<Key, BigDecimal> now = totals(current, grouping);
        Map<Key, BigDecimal> before = totals(previous, grouping);
        Map<Key, BigDecimal> all = new LinkedHashMap<>(now);
        before.keySet().forEach(key -> all.putIfAbsent(key, BigDecimal.ZERO));
        return all.entrySet().stream()
                .sorted(Map.Entry.<Key, BigDecimal>comparingByValue().reversed())
                .map(e -> new CostLine(
                        e.getKey().key(),
                        e.getKey().label(),
                        e.getKey().provider(),
                        money(e.getValue()),
                        hasPrevious ? money(before.getOrDefault(e.getKey(), BigDecimal.ZERO)) : null))
                .toList();
    }

    private static Map<Key, BigDecimal> totals(List<DailyCost> costs, Function<DailyCost, Key> grouping) {
        return costs.stream()
                .collect(Collectors.groupingBy(
                        grouping, Collectors.reducing(BigDecimal.ZERO, DailyCost::cost, BigDecimal::add)));
    }

    private static List<DailyCost> between(List<DailyCost> costs, LocalDate from, LocalDate to) {
        return costs.stream()
                .filter(c -> !c.date().isBefore(from) && !c.date().isAfter(to))
                .toList();
    }

    private static BigDecimal sum(List<DailyCost> costs) {
        return costs.stream().map(DailyCost::cost).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
