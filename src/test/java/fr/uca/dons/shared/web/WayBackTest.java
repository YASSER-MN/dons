package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.util.regex.Matcher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** The link from an item page or a form page to its collection or its parent. */
class WayBackTest extends FunctionalTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "listing|collection|listings|Toutes les annonces",
        "listing-create-form|collection|listings|Toutes les annonces",
        "listing-edit-form|up|listing|Voir l&#39;annonce",
        "zone|collection|zones|Zones",
        "condition|collection|conditions|États",
        "delivery|collection|deliveries|Modes de remise",
        "keyword|collection|keywords|Mots-clés",
        "search|collection|searches|Recherches enregistrées",
        "search-create-form|collection|searches|Recherches enregistrées",
        "search-edit-form|up|search|Voir la recherche",
        "lot|collection|lots|Mes lots",
        "lot-create-form|collection|lots|Mes lots",
        "lot-edit-form|up|lot|Voir le lot",
        "conversation|collection|user-conversations|Mes conversations",
        "conversation-create-form|collection|listings|Toutes les annonces",
        "messages|up|conversation|Voir la conversation",
        "message|collection|messages|Messages de la conversation",
        "message-create-form|up|conversation|Voir la conversation"
      })
  @Req("T-09")
  void leadsFromTheItemOrTheFormToItsParent(
      String name, String relation, String parent, String text) {
    Http.Response page =
        readAsTheOwner(contract.resource(name), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertLeadsBack(page, relation, contract.examplePath(contract.resource(parent)), text);
  }

  @Test
  @Req("T-09")
  void leadsFromTheFavouriteFormToTheListing() {
    Http.Response page =
        readAsTheOwner(contract.resource("favorite-form"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertLeadsBack(
        page, "up", contract.path("listing", TestListings.PERCENT_ID), "Voir l&#39;annonce");
  }

  @Test
  @Req("T-09")
  void leadsFromTheFormAboutAListingToTheListing() {
    Http.Response page =
        readAs(
            TestUsers.DOMINIQUE,
            MessagingRequests.formAbout(contract, "listing", TestListings.OLD_NEWEST_ID));

    assertThat(page.code()).isEqualTo(200);
    assertLeadsBack(
        page, "up", contract.path("listing", TestListings.OLD_NEWEST_ID), "Voir l&#39;annonce");
  }

  @Test
  @Req("T-09")
  void leadsFromTheFormAboutALotToTheLot() {
    Http.Response page =
        readAs(
            TestUsers.CAMILLE, MessagingRequests.formAbout(contract, "lot", TestLots.TIE_LOWER_ID));

    assertThat(page.code()).isEqualTo(200);
    assertLeadsBack(page, "up", contract.path("lot", TestLots.TIE_LOWER_ID), "Voir le lot");
  }

  @Test
  @Req("T-09")
  void leadsTheDonorOfARequestToTheirLots() {
    Http.Response page =
        readAs(TestUsers.CAMILLE, contract.path("lot", TestLots.DOMINIQUE_REQUEST_ID));

    assertThat(page.code()).isEqualTo(200);
    assertLeadsBack(page, "collection", contract.path("lots", TestUsers.CAMILLE_ID), "Mes lots");
  }

  @Test
  @Req("T-09")
  void leadsAThirdPersonFromTheLotToTheListings() {
    Http.Response page =
        readAs(TestUsers.DOMINIQUE, contract.path("lot", TestLots.CAMILLE_OFFER_ID));

    assertThat(page.code()).isEqualTo(200);
    assertLeadsBack(page, "collection", contract.path("listings"), "Toutes les annonces");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "listing-create-form",
        "listing-edit-form",
        "lot-create-form",
        "message-create-form"
      })
  @Req("H-03")
  void keepsTheLinkOnARefusedForm(String name) {
    OpenForm open = openAsCamille(name);

    Http.Response refused = submitEmpty(open, versionOf(open.form().page()));

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(backOf(refused.body())).isEqualTo(backOf(open.form().page()));
  }

  @Test
  void keepsTheLinkOnAFormWithAnOldVersion() {
    OpenForm open = openAsCamille("search-edit-form");

    Http.Response refused = submitEmpty(open, "99");

    assertThat(refused.code()).isEqualTo(409);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(backOf(refused.body())).isEqualTo(backOf(open.form().page()));
  }

  private record OpenForm(String path, String authCookie, TestUsers.OpenForm form) {}

  private OpenForm openAsCamille(String name) {
    String path = contract.examplePath(contract.resource(name));
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
    return new OpenForm(
        path, authCookie, TestUsers.openForm(http, path, HttpHeaders.COOKIE, authCookie));
  }

  private Http.Response submitEmpty(OpenForm open, String version) {
    return http.send(
        HttpMethod.POST,
        open.path(),
        TestUsers.fields("_csrf", open.form().token(), "version", version),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT,
        HttpHeaders.COOKIE,
        open.authCookie() + "; " + open.form().cookie());
  }

  private Http.Response readAs(TestUsers.Account reader, String path) {
    return http.get(
        path, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.AUTHORIZATION, reader.basic());
  }

  private void assertLeadsBack(Http.Response page, String relation, String parent, String text) {
    assertThat(backOf(page.body()))
        .isEqualTo(
            "<a rel=\"" + relation + "\" href=\"" + http.url(parent) + "\">" + text + "</a>");
  }

  /** The one link back of the page, which stands first in the main content, before the heading. */
  private static String backOf(String body) {
    String main = Pages.main(body).strip();
    assertThat(main).startsWith("<p class=\"back\">").containsOnlyOnce("class=\"back\"");
    return main.substring("<p class=\"back\">".length(), main.indexOf("</p>"));
  }

  private static String versionOf(String page) {
    Matcher version = Pages.VERSION_FIELD.matcher(page);
    return version.find() ? version.group(1) : "";
  }
}
