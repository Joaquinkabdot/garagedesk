package com.garagedesk.common;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Workshop-level settings: time zone, number of service bays, opening hours, VAT and default markup. */
@Validated
@ConfigurationProperties("garagedesk.workshop")
public record WorkshopProperties(
        @NotNull ZoneId zone,
        @Min(1) int bays,
        @NotNull LocalTime opensAt,
        @NotNull LocalTime closesAt,
        @NotNull BigDecimal vatRate,
        @NotNull BigDecimal defaultMarkup) {
}
