package fr.uca.dons.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Replaces the clock of the application with one that stands still at a known instant. */
@TestConfiguration
public class FixedClock {

  public static final String NOW = "2026-06-15T08:30:00Z";

  @Bean
  @Primary
  Clock fixedClock() {
    return Clock.fixed(Instant.parse(NOW), ZoneOffset.UTC);
  }
}
