package com.cloudintel.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.costexplorer.CostExplorerClient;
import software.amazon.awssdk.services.costexplorer.model.GetCostAndUsageRequest;
import software.amazon.awssdk.services.costexplorer.model.GetCostAndUsageResponse;
import software.amazon.awssdk.services.costexplorer.model.Group;
import software.amazon.awssdk.services.costexplorer.model.MetricValue;
import software.amazon.awssdk.services.costexplorer.model.ResultByTime;

class AwsUsageSourceTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);

    private static GetCostAndUsageResponse page(String next, String usageType, String cost, String currency) {
        var group = Group.builder()
                .keys("EC2 - Other", usageType)
                .metrics(Map.of(
                        "UnblendedCost", MetricValue.builder().amount(cost).unit(currency).build(),
                        "UsageQuantity", MetricValue.builder().amount("3").unit("GB-Mo").build()))
                .build();
        return GetCostAndUsageResponse.builder()
                .nextPageToken(next)
                .resultsByTime(ResultByTime.builder()
                        .timePeriod(p -> p.start("2026-12-01").end("2026-12-02"))
                        .groups(group)
                        .build())
                .build();
    }

    @Test
    void readsEveryPageAndSkipsZeroCosts() {
        var client = mock(CostExplorerClient.class);
        when(client.getCostAndUsage(any(GetCostAndUsageRequest.class)))
                .thenReturn(
                        page("2", "EUC1-EBS:VolumeUsage.gp2", "1.25", "USD"),
                        page("3", "EBS:VolumeUsage.gp3", "0", "USD"),
                        page(null, "EBS:VolumeUsage.gp2", "2.5", "USD"));

        var rows = AwsUsageSource.fetch(client, FROM, FROM.plusDays(1));

        assertThat(rows).extracting(UsageRow::region).containsExactly("eu-central-1", "us-east-1 or global");
        assertThat(rows.getFirst().costUsd()).isEqualByComparingTo("1.25");
        assertThat(rows.getFirst().date()).isEqualTo(FROM);
    }

    @Test
    void refusesOtherCurrencies() {
        var client = mock(CostExplorerClient.class);
        when(client.getCostAndUsage(any(GetCostAndUsageRequest.class))).thenReturn(page(null, "x", "1", "CNY"));
        assertThatThrownBy(() -> AwsUsageSource.fetch(client, FROM, FROM.plusDays(1))).hasMessageContaining("CNY");
    }
}
