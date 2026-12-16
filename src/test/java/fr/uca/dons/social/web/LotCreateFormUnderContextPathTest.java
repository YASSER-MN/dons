package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "server.servlet.context-path=/dons")
class LotCreateFormUnderContextPathTest extends FunctionalTest {

  private final CreatedLots created = new CreatedLots();

  @AfterEach
  void deleteTheLots() {
    created.deleteAll(http);
  }

  @Test
  @Req("T-06")
  void returnsTheFormWithItsActionUnderTheContextPath() {
    String form = contract.path("lot-create-form", TestUsers.CAMILLE_ID);

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(form).startsWith("/dons/");
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.body())
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(form) + "\">");
  }

  @Test
  @Req({"T-06", "H-02"})
  void returns303ToTheNewLotUnderTheContextPathWhenTheFormIsValid() {
    String form = contract.path("lot-create-form", TestUsers.CAMILLE_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields("_csrf", open.token(), "listings", TestListings.BICYCLE_ID),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(answer.code()).isEqualTo(303);
    String location = created.add(answer.header(HttpHeaders.LOCATION), TestUsers.CAMILLE);
    assertThat(location)
        .contains("/dons/")
        .isEqualTo(http.url(contract.path("lot", Urls.lastSegment(location))));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    Http.Response page =
        http.get(location, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, authCookie);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("Vélo de ville");
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }
}
