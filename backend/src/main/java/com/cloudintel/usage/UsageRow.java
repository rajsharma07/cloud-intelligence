package com.cloudintel.usage;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One day of cost for one kind of usage. Every provider's data is converted to this shape. */
public record UsageRow(
        LocalDate date,
        String service,
        String region,
        String usageType,
        BigDecimal costUsd,
        BigDecimal quantity,
        String unit) {}
