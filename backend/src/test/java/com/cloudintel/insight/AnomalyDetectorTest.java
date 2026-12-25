package com.cloudintel.insight;

import static org.assertj.core.api.Assertions.assertThat;

import com.cloudintel.usage.UsageRepository.UsageTypeCost;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AnomalyDetectorTest {

    private static final LocalDate LAST = LocalDate.of(2026, 12, 20);
    private static final UUID ACCOUNT = UUID.randomUUID();

    /** Costs for the given number of days up to LAST. The function gets how many days ago each one is. */
    private static List<UsageTypeCost> history(int days, IntFunction<String> cost) {
        return IntStream.range(0, days)
                .mapToObj(ago -> new UsageTypeCost(
                        LAST.minusDays(ago), ACCOUNT, "Main", "AWS", "Lambda", "us-east-1", "x",
                        new BigDecimal(cost.apply(ago))))
                .toList();
    }

    @Test
    void joinsNeighbouringDays() {
        var found = AnomalyDetector.detect(history(42, ago -> ago == 3 || ago == 4 ? "50" : "20"), LAST);
        assertThat(found).singleElement().satisfies(a -> {
            assertThat(a.from()).isEqualTo(LAST.minusDays(4));
            assertThat(a.to()).isEqualTo(LAST.minusDays(3));
            assertThat(a.usualDailyCost()).isEqualByComparingTo("20");
            assertThat(a.extraCost()).isEqualByComparingTo("60");
        });
    }

    @Test
    void reportsASpikeThatIsStillRunning() {
        assertThat(AnomalyDetector.detect(history(42, ago -> ago < 2 ? "90" : "20"), LAST))
                .singleElement()
                .extracting(Anomaly::to)
                .isEqualTo(LAST);
    }

    @Test
    void ignoresSmallAmountsAndSmallChanges() {
        assertThat(AnomalyDetector.detect(history(42, ago -> ago == 3 ? "8" : "1"), LAST)).isEmpty();
        assertThat(AnomalyDetector.detect(history(42, ago -> ago == 3 ? "130" : "100"), LAST)).isEmpty();
    }

    @Test
    void ignoresAccountsWithoutAFullBaseline() {
        assertThat(AnomalyDetector.detect(history(20, ago -> "100"), LAST)).isEmpty();
    }
}
