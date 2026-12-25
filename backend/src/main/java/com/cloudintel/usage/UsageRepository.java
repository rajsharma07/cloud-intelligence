package com.cloudintel.usage;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class UsageRepository {

    private final JdbcTemplate template;
    private final JdbcClient jdbc;

    UsageRepository(JdbcTemplate template, JdbcClient jdbc) {
        this.template = template;
        this.jdbc = jdbc;
    }

    /** Which usage to read. A null filter matches everything. */
    public record Filter(UUID workspaceId, String provider, UUID connectionId, String service) {
        public static Filter all(UUID workspaceId) {
            return new Filter(workspaceId, null, null, null);
        }
    }

    public record DailyCost(LocalDate date, UUID connectionId, String provider, String service, BigDecimal cost) {}

    /** Daily cost of one usage type in one account and region. */
    public record UsageTypeCost(
            LocalDate date,
            UUID connectionId,
            String connectionName,
            String provider,
            String service,
            String region,
            String usageType,
            BigDecimal cost) {}

    /** Replaces everything from {@code from} onwards, so corrected and removed lines are both picked up. */
    @Transactional
    public void replace(UUID connectionId, LocalDate from, List<UsageRow> rows) {
        template.update(
                "delete from usage_cost_daily where connection_id = ? and usage_date >= ?",
                connectionId,
                Date.valueOf(from));
        template.batchUpdate(
                """
                insert into usage_cost_daily
                    (connection_id, usage_date, service, region, usage_type, cost_usd, quantity, unit)
                values (?, ?, ?, ?, ?, ?, ?, ?)""",
                rows.stream()
                        .map(row -> new Object[] {
                            connectionId,
                            row.date(),
                            row.service(),
                            row.region(),
                            row.usageType(),
                            row.costUsd(),
                            row.quantity(),
                            row.unit()
                        })
                        .toList());
    }

    /** Cost per day, account and service, both dates included. */
    public List<DailyCost> dailyCosts(Filter filter, LocalDate from, LocalDate to) {
        Map<String, Object> params = params(filter, from, to);
        return jdbc.sql("""
                        select u.usage_date, u.connection_id, c.provider, u.service, sum(u.cost_usd) as cost
                        """ + fromWhere(filter) + """

                        group by u.usage_date, u.connection_id, c.provider, u.service
                        order by u.usage_date""")
                .params(params)
                .query((rs, n) -> new DailyCost(
                        rs.getObject("usage_date", LocalDate.class),
                        rs.getObject("connection_id", UUID.class),
                        rs.getString("provider"),
                        rs.getString("service"),
                        rs.getBigDecimal("cost")))
                .list();
    }

    public List<UsageTypeCost> usageTypeCosts(UUID workspaceId, LocalDate from, LocalDate to) {
        Filter filter = Filter.all(workspaceId);
        return jdbc.sql("""
                        select u.usage_date, u.connection_id, c.name, c.provider,
                               u.service, u.region, u.usage_type, u.cost_usd
                        """ + fromWhere(filter) + " order by u.usage_date")
                .params(params(filter, from, to))
                .query((rs, n) -> new UsageTypeCost(
                        rs.getObject("usage_date", LocalDate.class),
                        rs.getObject("connection_id", UUID.class),
                        rs.getString("name"),
                        rs.getString("provider"),
                        rs.getString("service"),
                        rs.getString("region"),
                        rs.getString("usage_type"),
                        rs.getBigDecimal("cost_usd")))
                .list();
    }

    private static String fromWhere(Filter filter) {
        return " from usage_cost_daily u join cloud_connection c on c.id = u.connection_id"
                + " where c.workspace_id = :workspace and u.usage_date between :from and :to"
                + (filter.provider() == null ? "" : " and c.provider = :provider")
                + (filter.connectionId() == null ? "" : " and c.id = :connection")
                + (filter.service() == null ? "" : " and u.service = :service");
    }

    private static Map<String, Object> params(Filter filter, LocalDate from, LocalDate to) {
        Map<String, Object> params = new HashMap<>();
        params.put("workspace", filter.workspaceId());
        params.put("from", from);
        params.put("to", to);
        if (filter.provider() != null) params.put("provider", filter.provider());
        if (filter.connectionId() != null) params.put("connection", filter.connectionId());
        if (filter.service() != null) params.put("service", filter.service());
        return params;
    }
}
