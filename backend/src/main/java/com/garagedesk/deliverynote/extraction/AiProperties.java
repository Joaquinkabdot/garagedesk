package com.garagedesk.deliverynote.extraction;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code provider}: {@code auto} (Claude if an API key is present, otherwise the offline parser),
 * {@code claude} (fail fast without a key) or {@code rule-based}.
 */
@ConfigurationProperties("garagedesk.ai")
public record AiProperties(String provider, String model, String apiKey) {

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }
}
