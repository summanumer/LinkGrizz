package com.whatsappconnect.dashboard;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("database")
public class DashboardConfiguration {
    @Bean
    DashboardService dashboardService() {
        return new DashboardService(Clock.systemUTC());
    }
}
