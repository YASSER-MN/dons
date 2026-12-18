package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class ListingPageTest extends FunctionalTest {

  @Test
  @Req({"F-02", "T-07", "T-08"})
  void returnsThePageWithEveryFieldAndItsLabelForABrowser() {
    Http.Response response = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"");
    assertThat(response.header(HttpHeaders.LINK))
        .contains(
            "<" + http.url(bicycle()) + ">", "rel=\"alternate\"", "type=\"application/hal+json\"");
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>Vélo de ville</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(bicycle())
                + "\">")
        .contains("<p>Un vélo de ville à trois vitesses, pneus neufs.</p>")
        .contains("<dt>État</dt>\n<dd>Bon état</dd>")
        .contains("<dt>Zone</dt>\n<dd>Puy-de-Dôme (63)</dd>")
        .contains("<dt>Mode de remise</dt>\n<dd>Remise en main propre uniquement</dd>")
        .contains("<dt>Mots-clés</dt>")
        .containsSubsequence("<li>velo</li>", "<li>cadre-acier</li>", "<li>ville</li>")
        .contains("Publiée le <time datetime=\"2026-03-02T09:15:00Z\">2 mars 2026</time>")
        .doesNotContain("<script", "<form", "_csrf");
  }

  @Test
  @Req("T-10")
  void returnsThePageInEnglishWhenAcceptLanguageIsEnglish() {
    Http.Response response =
        http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, "en");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(response.body())
        .contains("<html lang=\"en\">", "<h1>Vélo de ville</h1>")
        .contains("<dt>Condition</dt>\n<dd>Good</dd>")
        .contains("<dt>Area</dt>\n<dd>Puy-de-Dôme (63)</dd>")
        .contains("<dt>Delivery</dt>\n<dd>Hand delivery only</dd>")
        .contains("<dt>Keywords</dt>")
        .contains("Published on <time datetime=\"2026-03-02T09:15:00Z\">March 2, 2026</time>");
  }

  @Test
  @Req({"F-02", "T-09"})
  void showsTheAuthorLinkToTheDonorProfile() {
    Http.Response response = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.body())
        .containsOnlyOnce("rel=\"author\"")
        .contains(
            "<a rel=\"author\" href=\""
                + http.url(contract.path("user", TestUsers.CAMILLE_ID))
                + "\">Profil du donateur</a>");
  }

  /** A visitor who is not the donor of the listing. */
  enum Visitor {
    OTHER_USER,
    ANONYMOUS
  }

  @Test
  @Req({"F-13", "H-10"})
  void showsTheEditLinkToTheDonor() {
    Http.Response donor =
        http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(donor.code()).isEqualTo(200);
    assertThat(donor.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(donor.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(donor.body())
        .containsOnlyOnce("rel=\"edit-form\"")
        .contains(
            "<a rel=\"edit-form\" href=\""
                + http.url(contract.path("listing-edit-form", TestListings.BICYCLE_ID))
                + "\">Modifier l&#39;annonce</a>");
  }

  @ParameterizedTest
  @EnumSource(Visitor.class)
  @Req({"F-13", "H-10"})
  void showsNoEditLinkToAVisitorWhoIsNotTheDonor(Visitor visitor) {
    Http.Response page =
        switch (visitor) {
          case OTHER_USER ->
              http.get(
                  bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, dominique());
          case ANONYMOUS -> http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);
        };

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body()).doesNotContain("edit-form", "Modifier l");
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
    TestListings.BICYCLE_ID + ", Ajouter aux favoris",
    TestListings.PERCENT_ID + ", Retirer des favoris"
  })
  @Req("F-10")
  void linksTheFavoriteFormForAnAuthenticatedUser(String listingId, String text) {
    Http.Response page =
        http.get(
            contract.path("listing", listingId),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(page.body())
        .containsOnlyOnce(
            "<a href=\""
                + http.url(contract.path("favorite-form", TestUsers.CAMILLE_ID, listingId))
                + "\">"
                + text
                + "</a>");
  }

  @Test
  @Req("F-10")
  void showsNoFavoriteFormLinkToAnAnonymousVisitor() {
    Http.Response page = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("public, max-age=60, s-maxage=60");
    assertThat(page.body()).doesNotContain("/favorites/", "Ajouter aux favoris");
  }

  /** An authenticated reader: a lot of the own listings is an offer, any other one a request. */
  enum LotCreator {
    DONOR(TestUsers.CAMILLE, TestUsers.CAMILLE_ID),
    OTHER_USER(TestUsers.DOMINIQUE, TestUsers.DOMINIQUE_ID);

    private final TestUsers.Account account;
    private final String id;

    LotCreator(TestUsers.Account account, String id) {
      this.account = account;
      this.id = id;
    }
  }

  @ParameterizedTest
  @EnumSource(LotCreator.class)
  void linksTheLotCreateFormForAnAuthenticatedUser(LotCreator reader) {
    Http.Response page =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            TestUsers.authCookie(TestUsers.login(http, contract, reader.account)));

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(page.body()).containsOnlyOnce(lotAction(reader.id));
  }

  @Test
  void showsNoLotCreateFormLinkToAnAnonymousVisitor() {
    Http.Response page = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("public, max-age=60, s-maxage=60");
    assertThat(page.body()).doesNotContain("/lots/", "Créer un lot");
  }

  @Test
  void showsNoLotCreateFormLinkWhenTheListingIsGiven() {
    Http.Response page =
        http.get(
            contract.path("listing", TestListings.LAMP_ID),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(page.body()).doesNotContain("/lots/", "Créer un lot");
  }

  @Test
  @Req("F-12")
  void linksToTheConversationFormForAReader() {
    Http.Response page =
        http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, dominique());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(page.body())
        .containsOnlyOnce(
            "<p><a href=\""
                + MessagingRequests.hrefOf(
                    http, MessagingRequests.formAbout(contract, "listing", TestListings.BICYCLE_ID))
                + "\">Commencer une conversation</a></p>");
  }

  @Test
  void showsNoConversationFormLinkToAnAnonymousVisitor() {
    Http.Response page = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("public, max-age=60, s-maxage=60");
    assertThatItHasNoConversationFormLink(page);
  }

  @Test
  void showsNoConversationFormLinkToTheDonor() {
    Http.Response page =
        http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThatItHasNoConversationFormLink(page);
  }

  @Test
  void showsNoConversationFormLinkWhenTheListingIsGiven() {
    Http.Response page =
        http.get(
            contract.path("listing", TestListings.LAMP_ID),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            dominique());

    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThatItHasNoConversationFormLink(page);
  }

  private void assertThatItHasNoConversationFormLink(Http.Response page) {
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .doesNotContain(contract.path("conversation-create-form"), "Commencer une conversation");
  }

  @Test
  @Req("F-13")
  void marksAGivenListing() {
    Http.Response given =
        http.get(
            contract.path("listing", TestListings.LAMP_ID), HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    Http.Response available = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(given.code()).isEqualTo(200);
    assertThat(given.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(given.body())
        .containsOnlyOnce("<h1>Lampe de bureau</h1>\n<p class=\"status\">Donné</p>");
    assertThat(available.code()).isEqualTo(200);
    assertThat(available.body()).doesNotContain("class=\"status\"", "Donné");
  }

  @Test
  void showsTheDateAndTheDonorOnOneLine() {
    Http.Response page = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .containsOnlyOnce(
            "<p class=\"meta\">Publiée le"
                + " <time datetime=\"2026-03-02T09:15:00Z\">2 mars 2026</time>"
                + " <span aria-hidden=\"true\">&middot;</span> <a rel=\"author\" href=\""
                + http.url(contract.path("user", TestUsers.CAMILLE_ID))
                + "\">Profil du donateur</a></p>");
  }

  @Test
  @Req("F-02")
  void showsTheKeywordsAsTags() {
    Http.Response page = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .containsOnlyOnce(
            "<dt>Mots-clés</dt>\n"
                + "<dd><ul role=\"list\" class=\"tags\">\n"
                + "<li>velo</li>\n"
                + "<li>cadre-acier</li>\n"
                + "<li>ville</li>\n"
                + "</ul></dd>");
  }

  @Test
  void ordersTheActionsOfTheDonor() {
    Http.Response page =
        http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.actions(page.body()))
        .containsExactly(
            "<p><a rel=\"edit-form\" href=\""
                + http.url(contract.path("listing-edit-form", TestListings.BICYCLE_ID))
                + "\">Modifier l&#39;annonce</a></p>",
            favoriteAction(TestUsers.CAMILLE_ID),
            lotAction(TestUsers.CAMILLE_ID));
  }

  @Test
  void putsTheContactLinkFirstForAnotherUser() {
    Http.Response page =
        http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, dominique());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.actions(page.body()))
        .containsExactly(
            "<p><a href=\""
                + MessagingRequests.hrefOf(
                    http, MessagingRequests.formAbout(contract, "listing", TestListings.BICYCLE_ID))
                + "\">Commencer une conversation</a></p>",
            favoriteAction(TestUsers.DOMINIQUE_ID),
            lotAction(TestUsers.DOMINIQUE_ID));
  }

  @Test
  void linksAVisitorToTheLoginPageWithTheListingAsTarget() {
    String login = Refusals.loginWithRef(http.url(contract.path("login")), bicycle());

    Http.Response page = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=60, s-maxage=60");
    assertThat(page.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(Pages.actions(page.body()))
        .containsExactly(
            "<p><a href=\""
                + login.replace("=", "&#x3D;")
                + "\">Se connecter pour contacter le donateur</a></p>");
  }

  @Test
  void holdsNoActionBlockWhenAVisitorReadsAGivenListing() {
    Http.Response page =
        http.get(
            contract.path("listing", TestListings.LAMP_ID), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body()).contains("<h1>").doesNotContain(Pages.ACTIONS_START);
  }

  /** A reader for whom the login leads to no contact with the donor. */
  enum ReaderWithNoUseOfTheLogin {
    SIGNED_IN_USER,
    VISITOR_OF_A_GIVEN_LISTING
  }

  @ParameterizedTest
  @EnumSource(ReaderWithNoUseOfTheLogin.class)
  void holdsNoLoginLinkForAReaderWhoCannotUseIt(ReaderWithNoUseOfTheLogin reader) {
    Http.Response page =
        switch (reader) {
          case SIGNED_IN_USER ->
              http.get(
                  bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, dominique());
          case VISITOR_OF_A_GIVEN_LISTING ->
              http.get(
                  contract.path("listing", TestListings.LAMP_ID),
                  HttpHeaders.ACCEPT,
                  BROWSER_ACCEPT);
        };

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.main(page.body()))
        .doesNotContain(contract.path("login"), "Se connecter pour contacter le donateur");
  }

  private String favoriteAction(String readerId) {
    return "<p><a href=\""
        + http.url(contract.path("favorite-form", readerId, TestListings.BICYCLE_ID))
        + "\">Ajouter aux favoris</a></p>";
  }

  /** JMustache writes {@code =} as {@code &#x3D;} in an attribute value. */
  private String lotAction(String readerId) {
    String form =
        UriComponentsBuilder.fromUriString(http.url(contract.path("lot-create-form", readerId)))
            .queryParam("listing", TestListings.BICYCLE_ID)
            .build()
            .toUriString();
    return "<p><a href=\""
        + form.replace("=", "&#x3D;")
        + "\">Créer un lot avec cette annonce</a></p>";
  }

  @Test
  @Req("S-03")
  void escapesTheTitleInThePage() {
    Http.Response response =
        http.get(
            contract.path("listing", TestListings.MARKUP_ID), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.body())
        .contains("<h1>Table &lt;script&gt;alert(1)&lt;/script&gt; &amp; chaises</h1>")
        .contains("<p>Une table et &lt;b&gt;quatre&lt;/b&gt; chaises.</p>")
        .doesNotContain("<script", "<b>");
  }

  private String bicycle() {
    return contract.path("listing", TestListings.BICYCLE_ID);
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }

  private String dominique() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.DOMINIQUE));
  }
}
