package ec.com.erre.plantilla.infrastructure.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** One clock for the whole service, in UTC (ADR 0029). Tests can replace it with a fixed one. */
@Configuration
class TimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** The time zone of the business: what "today" and "overdue" mean. */
    @Bean
    ZoneId businessZone(@Value("${erre.time-zone:America/Guayaquil}") String zone) {
        return ZoneId.of(zone);
    }
}
