package com.cloudintel.insight;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A run of days on which a service cost far more than usual. */
public record Anomaly(
        String account,
        String provider,
        String service,
        LocalDate from,
        LocalDate to,
        BigDecimal usualDailyCost,
        BigDecimal highestDailyCost,
        BigDecimal extraCost) {}
