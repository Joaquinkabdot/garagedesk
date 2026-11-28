package com.garagedesk.common;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /** Injected wherever "now" matters so tests can pin the time. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
