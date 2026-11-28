package com.garagedesk.deliverynote.extraction;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ExtractorConfig {

    private static final Logger log = LoggerFactory.getLogger(ExtractorConfig.class);

    @Bean
    DeliveryNoteExtractor deliveryNoteExtractor(AiProperties ai) {
        String provider = ai.provider() == null ? "auto" : ai.provider().toLowerCase();
        boolean useClaude = switch (provider) {
            case "claude" -> {
                if (!ai.hasApiKey()) {
                    throw new IllegalStateException("garagedesk.ai.provider=claude requires ANTHROPIC_API_KEY");
                }
                yield true;
            }
            case "rule-based" -> false;
            case "auto" -> ai.hasApiKey();
            default -> throw new IllegalStateException("Unknown garagedesk.ai.provider: " + ai.provider());
        };
        if (!useClaude) {
            log.info("Delivery-note extraction: offline rule-based parser (no API key configured)");
            return new RuleBasedDeliveryNoteExtractor();
        }
        log.info("Delivery-note extraction: Claude ({})", ai.model());
        var client = AnthropicOkHttpClient.builder()
                .apiKey(ai.apiKey())
                .timeout(Duration.ofMinutes(2))
                .maxRetries(2)
                .build();
        return new ClaudeDeliveryNoteExtractor(client, ai.model());
    }
}
