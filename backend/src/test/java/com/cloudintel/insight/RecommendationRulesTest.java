package com.cloudintel.insight;

import static org.assertj.core.api.Assertions.assertThat;

import com.cloudintel.usage.UsageRepository.UsageTypeCost;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class RecommendationRulesTest {

    private static final UUID ACCOUNT = UUID.randomUUID();

    private static List<UsageTypeCost> days(int count, String usageType, String daily) {
        return IntStream.range(0, count)
                .mapToObj(i -> new UsageTypeCost(
                        LocalDate.of(2026, 11, 1).plusDays(i), ACCOUNT, "Main", "AWS", "EC2", "us-east-1",
                        usageType, new BigDecimal(daily)))
                .toList();
    }

    @Test
    void gp2SavingIsTwentyPercentOfTheMonth() {
        var found = RecommendationRules.evaluate(days(30, "USE1-EBS:VolumeUsage.gp2", "10"));
        assertThat(found).singleElement().satisfies(r -> {
            assertThat(r.rule()).isEqualTo("aws-gp2-to-gp3");
            assertThat(r.monthlyCost()).isEqualByComparingTo("300");
            assertThat(r.monthlySaving()).isEqualByComparingTo("60");
        });
    }

    @Test
    void commitmentUsesTheQuietestDay() {
        var costs = Stream.concat(
                        days(29, "BoxUsage:m6i.large", "100").stream(),
                        days(30, "BoxUsage:m6i.large", "50").stream().skip(29))
                .toList();
        // 50 a day * 30 days * 80% covered * 20% discount
        assertThat(RecommendationRules.evaluate(costs)).singleElement().satisfies(r -> {
            assertThat(r.rule()).isEqualTo("aws-savings-plan");
            assertThat(r.monthlySaving()).isEqualByComparingTo("240");
        });
    }

    @Test
    void oldInstancesAreNotAlsoSuggestedForACommitment() {
        assertThat(RecommendationRules.evaluate(days(30, "BoxUsage:t2.large", "10")))
                .extracting(Recommendation::rule)
                .containsExactly("aws-old-instances");
    }

    @Test
    void noCommitmentWithoutAFullMonth() {
        assertThat(RecommendationRules.evaluate(days(29, "BoxUsage:m6i.large", "100"))).isEmpty();
    }

    @Test
    void unknownSavingsComeLastAndSmallCostsAreIgnored() {
        var costs = Stream.of(
                        days(30, "NatGateway-Bytes", "100"),
                        days(30, "PublicIPv4:IdleAddress", "1"),
                        days(30, "EBS:SnapshotUsage", "0.1"))
                .flatMap(List::stream)
                .toList();
        assertThat(RecommendationRules.evaluate(costs))
                .extracting(Recommendation::rule)
                .containsExactly("aws-idle-ip", "aws-nat-traffic");
    }
}
