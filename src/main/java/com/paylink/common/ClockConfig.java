package com.paylink.common;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** One clock for the whole application. Its zone decides when a business day starts. */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(@Value("${paylink.time-zone:Africa/Cairo}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
