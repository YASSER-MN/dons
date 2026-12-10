package fr.uca.dons.identity.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.identity.application.UserRepository;
import fr.uca.dons.identity.domain.User;
import fr.uca.dons.identity.domain.Username;
import fr.uca.dons.support.FixedClock;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

@Import(FixedClock.class)
class RegistrationStorageTest extends FunctionalTest {

  private final UserRepository users;

  RegistrationStorageTest(@Autowired UserRepository users) {
    this.users = users;
  }

  @Test
  @Req("S-01")
  void storesABcryptHashOnly() {
    TestUsers.Account account = new TestUsers.Account("gustave", "bovary-1857");

    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"username": "gustave", "displayName": "Gustave Flaubert", "password": "bovary-1857"}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(created.code()).isEqualTo(201);
    String stored = users.findByUsername(new Username("gustave")).orElseThrow().passwordHash();
    // The modular crypt format of bcrypt: version 2a, then the cost, 4 in the tests.
    assertThat(stored).startsWith("{bcrypt}$2a$04$").hasSize(68).doesNotContain("bovary-1857");

    Http.Response accepted =
        http.send(
            HttpMethod.GET,
            contract.path("root"),
            null,
            HttpHeaders.AUTHORIZATION,
            account.basic());
    Http.Response refused =
        http.send(
            HttpMethod.GET,
            contract.path("root"),
            null,
            HttpHeaders.AUTHORIZATION,
            account.basic("bovary-1856"));

    assertThat(accepted.code()).isEqualTo(200);
    assertThat(accepted.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-store");
    assertThat(refused.code()).isEqualTo(401);
  }

  @Test
  @Req("S-09")
  void ignoresAnIdAndAVersionInTheBody() {
    String sentId = "3f0c8a52-6d1e-4b7a-9c35-2e8d4f6a1b90";

    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"id": "3f0c8a52-6d1e-4b7a-9c35-2e8d4f6a1b90", "version": 7,
             "registeredAt": "2001-01-01T00:00:00Z", "passwordHash": "{noop}beyle-1830",
             "username": "stendhal", "displayName": "Stendhal", "password": "rouge-noir-1830"}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(created.code()).isEqualTo(201);
    String profile = URI.create(created.header(HttpHeaders.LOCATION)).getPath();
    assertThat(contract.variables("user", profile).get("id")).isNotEqualTo(sentId);
    assertThat(JsonPath.<String>read(created.body(), "$.registeredAt"))
        .isEqualTo("2026-06-15T08:30:00Z");
    User stored = users.findByUsername(new Username("stendhal")).orElseThrow();
    assertThat(stored.id().toString()).isNotEqualTo(sentId);
    assertThat(stored.version()).isEqualTo(0L);
    assertThat(stored.passwordHash()).startsWith("{bcrypt}");
  }
}
