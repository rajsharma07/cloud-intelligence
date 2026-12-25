package com.cloudintel.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredOutputConfig;
import com.cloudintel.config.AppProperties;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Sends cost facts to Claude and returns a typed answer. */
@Component
class ClaudeClient {

    static class UnavailableException extends RuntimeException {
        UnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private static final Logger log = LoggerFactory.getLogger(ClaudeClient.class);

    private final AnthropicClient client;
    private final String model;

    ClaudeClient(AppProperties properties) {
        var ai = properties.ai();
        this.model = ai.model();
        this.client = ai.configured()
                ? AnthropicOkHttpClient.builder()
                        .apiKey(ai.apiKey())
                        .baseUrl(ai.baseUrl())
                        .timeout(Duration.ofSeconds(90))
                        .maxRetries(1)
                        .build()
                : null;
    }

    boolean configured() {
        return client != null;
    }

    <T> T ask(String system, String message, Class<T> answerType) {
        var params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(system)
                .addUserMessage(message)
                // If the model's safety checks decline a request, the API retries it on another model.
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .outputConfig(StructuredOutputConfig.<T>builder()
                        .format(answerType)
                        .effort(BetaOutputConfig.Effort.MEDIUM)
                        .build())
                .build();
        try {
            var response = client.beta().messages().create(params);
            log.info(
                    "Claude used {} input and {} output tokens",
                    response.usage().inputTokens(),
                    response.usage().outputTokens());
            BetaStopReason stop = response.stopReason().orElse(null);
            if (!BetaStopReason.END_TURN.equals(stop)) {
                throw new UnavailableException("Claude stopped early: " + stop, null);
            }
            return response.content().stream()
                    .flatMap(block -> block.text().stream())
                    .reduce((earlier, last) -> last)
                    .orElseThrow(() -> new UnavailableException("Claude returned no text", null))
                    .text();
        } catch (AnthropicException e) {
            throw new UnavailableException("The Claude request failed", e);
        }
    }
}
