package com.claimit.config;

import com.claimit.domain.Risk;
import com.claimit.domain.RiskEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class AppConfig {

    /** Business dates such as "today" follow South African time; stored timestamps are UTC. */
    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("Africa/Johannesburg"));
    }

    @Bean
    RiskEngine riskEngine() {
        // To change points or thresholds, change them here and give the rule set a new version.
        return new RiskEngine(Risk.Settings.defaults());
    }
}
