package com.cloudintel.insight;

import java.math.BigDecimal;

/**
 * @param monthlySaving estimated saving in USD, or null when billing data can't show how much would be saved
 * @param calculation how the saving was worked out, in words the user can check
 */
public record Recommendation(
        String rule,
        String title,
        String action,
        String account,
        String provider,
        String region,
        BigDecimal monthlyCost,
        BigDecimal monthlySaving,
        String calculation,
        Effort effort) {

    public enum Effort {
        LOW,
        MEDIUM,
        HIGH
    }
}
