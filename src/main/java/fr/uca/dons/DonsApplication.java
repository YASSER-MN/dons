package fr.uca.dons;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/** The excluded configuration would create a default account with a generated password. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class DonsApplication {

  public static void main(String[] args) {
    SpringApplication.run(DonsApplication.class, args);
  }
}
