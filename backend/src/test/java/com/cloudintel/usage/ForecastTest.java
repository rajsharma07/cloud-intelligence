package com.cloudintel.usage;

import static org.assertj.core.api.Assertions.assertThat;

import com.cloudintel.usage.UsageRepository.DailyCost;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ForecastTest {

    private static final YearMonth JUNE = YearMonth.of(2026, 6);

    private static List<DailyCost> tenADay(LocalDate last) {
        return last.minusDays(59)
                .datesUntil(last.plusDays(1))
                .map(day -> new DailyCost(day, UUID.randomUUID(), "AWS", "S3", BigDecimal.TEN))
                .toList();
    }

    @Test
    void addsTheRestOfTheMonthToSpendSoFar() {
        LocalDate last = LocalDate.of(2026, 6, 18);
        var forecast = DashboardService.forecast(tenADay(last), JUNE, last);
        assertThat(forecast.spentSoFar()).isEqualByComparingTo("180");
        assertThat(forecast.expected()).isEqualByComparingTo("300");
    }

    @Test
    void worksBeforeTheFirstDayOfTheMonthIsReported() {
        LocalDate last = LocalDate.of(2026, 5, 30);
        var forecast = DashboardService.forecast(tenADay(last), JUNE, last);
        assertThat(forecast.spentSoFar()).isEqualByComparingTo("0");
        assertThat(forecast.expected()).isEqualByComparingTo("300");
    }
}
