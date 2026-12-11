package fr.uca.dons.shared;

import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ClockConfig {

  /** Whole microseconds, the precision of the time columns, so an answer shows the stored time. */
  private static final Duration TICK = Duration.ofNanos(1000);

  /** The one clock of the application: every date that the code creates comes from it. */
  @Bean
  Clock clock() {
    return Clock.tick(Clock.systemUTC(), TICK);
  }
}
