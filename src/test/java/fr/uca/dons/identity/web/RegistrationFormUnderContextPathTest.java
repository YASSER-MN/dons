package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

// Not a subclass of the registration form test: every context of the test run shares one database,
// and a second registration of the same usernames would fail.
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class RegistrationFormUnderContextPathTest extends FunctionalTest {

  @Test
  @Req({"T-06", "H-03"})
  void returns303ToTheNewProfileUnderTheContextPath() {
    String form = contract.path("user-create-form");
    Http.Response page = http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    TestUsers.OpenForm open = TestUsers.openForm(http, form);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields(
                "_csrf",
                open.token(),
                "username",
                "prosper",
                "displayName",
                "Prosper Mérimée",
                "password",
                "colomba-1840"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            open.cookie());

    assertThat(form).startsWith("/dons/");
    assertThat(page.body())
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(form) + "\">");
    assertThat(answer.code()).isEqualTo(303);
    String location = answer.header(HttpHeaders.LOCATION);
    String profile = URI.create(location).getPath();
    assertThat(profile).startsWith("/dons/");
    assertThat(location).isEqualTo(http.url(profile));
    assertThat(contract.variables("user", profile)).containsOnlyKeys("id");

    Http.Response stored = http.get(profile, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(stored.code()).isEqualTo(200);
    assertThat(stored.body()).contains("<h1>Prosper Mérimée</h1>");
  }
}
