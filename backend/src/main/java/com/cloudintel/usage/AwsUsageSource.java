package com.cloudintel.usage;

import com.cloudintel.connection.AwsAccess;
import com.cloudintel.connection.Connection;
import com.cloudintel.connection.Provider;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.costexplorer.CostExplorerClient;
import software.amazon.awssdk.services.costexplorer.model.Dimension;
import software.amazon.awssdk.services.costexplorer.model.Expression;
import software.amazon.awssdk.services.costexplorer.model.GetCostAndUsageRequest;
import software.amazon.awssdk.services.costexplorer.model.GetCostAndUsageResponse;
import software.amazon.awssdk.services.costexplorer.model.Granularity;
import software.amazon.awssdk.services.costexplorer.model.GroupDefinition;
import software.amazon.awssdk.services.costexplorer.model.GroupDefinitionType;

/** Reads daily costs from AWS Cost Explorer. */
@Component
class AwsUsageSource implements UsageSource {

    private static final String COST = "UnblendedCost";
    private static final String QUANTITY = "UsageQuantity";

    /** Credits, refunds and tax arrive as lump sums that would hide what usage really costs. */
    private static final Expression USAGE_ONLY = Expression.builder()
            .not(not -> not.dimensions(
                    d -> d.key(Dimension.RECORD_TYPE).values("Credit", "Refund", "Tax")))
            .build();

    private final AwsAccess access;

    AwsUsageSource(AwsAccess access) {
        this.access = access;
    }

    @Override
    public boolean supports(Connection connection) {
        return connection.provider() == Provider.AWS && !connection.demo();
    }

    @Override
    public List<UsageRow> fetch(Connection connection, LocalDate from, LocalDate to) {
        AwsCredentials credentials = access.credentials(connection.roleArn(), connection.externalId());
        try (var client = CostExplorerClient.builder()
                .region(Region.US_EAST_1)
                .credentialsProvider(StaticCredentialsProvider.create(credentials))
                .build()) {
            return fetch(client, from, to);
        }
    }

    static List<UsageRow> fetch(CostExplorerClient client, LocalDate from, LocalDate to) {
        List<UsageRow> rows = new ArrayList<>();
        String page = null;
        do {
            var request = GetCostAndUsageRequest.builder()
                    .timePeriod(period -> period.start(from.toString()).end(to.toString()))
                    .granularity(Granularity.DAILY)
                    .metrics(COST, QUANTITY)
                    .groupBy(group("SERVICE"), group("USAGE_TYPE"))
                    .filter(USAGE_ONLY)
                    .nextPageToken(page)
                    .build();
            GetCostAndUsageResponse response = client.getCostAndUsage(request);
            for (var day : response.resultsByTime()) {
                LocalDate date = LocalDate.parse(day.timePeriod().start());
                for (var group : day.groups()) {
                    var cost = group.metrics().get(COST);
                    var quantity = group.metrics().get(QUANTITY);
                    BigDecimal amount = new BigDecimal(cost.amount());
                    if (amount.signum() == 0) {
                        continue;
                    }
                    if (!"USD".equals(cost.unit())) {
                        throw new UnsupportedCurrencyException(cost.unit());
                    }
                    String usageType = group.keys().get(1);
                    rows.add(new UsageRow(
                            date,
                            group.keys().get(0),
                            AwsRegions.fromUsageType(usageType),
                            usageType,
                            amount,
                            new BigDecimal(quantity.amount()),
                            quantity.unit() == null ? "" : quantity.unit()));
                }
            }
            page = response.nextPageToken();
        } while (page != null);
        return rows;
    }

    private static GroupDefinition group(String key) {
        return GroupDefinition.builder()
                .type(GroupDefinitionType.DIMENSION)
                .key(key)
                .build();
    }

    static class UnsupportedCurrencyException extends RuntimeException {
        UnsupportedCurrencyException(String currency) {
            super("Accounts billed in " + currency + " are not supported yet, only US dollars.");
        }
    }
}
