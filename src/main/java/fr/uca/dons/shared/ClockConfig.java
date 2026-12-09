package fr.uca.dons.shared;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ClockConfig {

  /** The one clock of the application: every date that the code creates comes from it. */
  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
