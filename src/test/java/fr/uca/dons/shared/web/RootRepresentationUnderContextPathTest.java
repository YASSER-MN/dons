package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

@Req("T-06")
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class RootRepresentationUnderContextPathTest extends RootRepresentationTest {

  @Test
  @Req({"T-06", "T-09"})
  void followsTheCurieToTheRelationPageUnderTheContextPath() {
    URI relationPage = relationPageOfTheCurie(asCamille(MediaTypes.HAL_JSON_VALUE), "me");

    Http.Response page = http.get(relationPage.getRawPath(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(relationPage.getRawPath()).startsWith("/dons/");
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body()).contains("<h1>Relation : Utilisateur authentifié</h1>");
  }

  @Test
  @Req("T-06")
  void followsTheStylesheetLinkUnderTheContextPath() {
    Http.Response page = http.get(contract.path("root"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    Matcher link =
        Pattern.compile("<link rel=\"stylesheet\" href=\"([^\"]*)\">").matcher(page.body());

    assertThat(link.find()).as("a stylesheet link in the page").isTrue();
    URI target = URI.create(link.group(1));
    Http.Response stylesheet = http.get(target.getRawPath(), HttpHeaders.ACCEPT, "text/css");

    assertThat(target).hasToString(http.url("/dons/style"));
    assertThat(stylesheet.code()).isEqualTo(200);
    assertThat(stylesheet.headerValues(HttpHeaders.CONTENT_TYPE))
        .containsExactly("text/css;charset=UTF-8");
    assertThat(stylesheet.body()).contains(":where(body)");
  }

  @Test
  @Req({"T-06", "F-14"})
  void returnsTheLoginAndRegistrationLinksUnderTheContextPathForAnAnonymousBrowser() {
    Http.Response page = http.get(contract.path("root"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("public, max-age=300");
    assertThat(page.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(page.body())
        .containsOnlyOnce("<a href=\"" + http.url("/dons/login") + "\">")
        .doesNotContain("_csrf");
    assertThat(Pages.main(page.body()))
        .containsOnlyOnce("<a href=\"" + http.url("/dons/users/form") + "\">");
  }

  @Test
  @Req({"T-06", "F-14"})
  void returnsTheProfileLinkAndTheLogoutActionUnderTheContextPathForAnAuthenticatedBrowser() {
    Http.Response page = asCamille(BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-store");
    assertThat(page.body())
        .containsOnlyOnce(
            "<a href=\"" + http.url("/dons/users/" + TestUsers.CAMILLE_ID) + "\">Mon profil</a>")
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url("/dons/logout") + "\">");
  }
}
