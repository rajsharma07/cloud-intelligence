package com.cloudintel.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(boolean registrationEnabled, String syncCron, Aws aws, Ai ai) {

    public record Aws(String principalArn) {
        public boolean configured() {
            return principalArn != null && !principalArn.isBlank();
        }
    }

    public record Ai(String apiKey, String baseUrl, String model, int dailyRequestLimit) {
        public boolean configured() {
            return apiKey != null && !apiKey.isBlank();
        }
    }
}
