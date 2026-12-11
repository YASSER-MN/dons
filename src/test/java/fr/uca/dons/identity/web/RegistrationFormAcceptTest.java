package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class RegistrationFormAcceptTest extends FunctionalTest {

  @Test
  @Req({"F-14", "H-05"})
  void returns406AndCreatesNoUserWhenAcceptIsJson() {
    TestUsers.OpenForm open = TestUsers.openForm(http, form());

    Http.Response refused = post(open, MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.LINK))
        .singleElement()
        .asString()
        .contains("<" + http.url(form()) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(refused.body())
        .contains("\"status\":406", "\"title\":\"Non acceptable\"")
        .doesNotContain("boule-de-suif-1880", "maupassant");

    Http.Response accepted = post(open, BROWSER_ACCEPT);

    assertThat(accepted.code()).as("the refused request created no user").isEqualTo(303);
  }

  private Http.Response post(TestUsers.OpenForm open, String accept) {
    return http.send(
        HttpMethod.POST,
        form(),
        TestUsers.fields(
            "_csrf",
            open.token(),
            "username",
            "maupassant",
            "displayName",
            "Guy de Maupassant",
            "password",
            "boule-de-suif-1880"),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.COOKIE,
        open.cookie());
  }

  private String form() {
    return contract.path("user-create-form");
  }
}
