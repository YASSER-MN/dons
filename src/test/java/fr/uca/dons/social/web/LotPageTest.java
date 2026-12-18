package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Alternates;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class LotPageTest extends FunctionalTest {

  @Test
  @Req("H-10")
  void showsTheListingsAndMarksTheGivenOne() {
    String path = contract.path("lot", TestLots.DOMINIQUE_REQUEST_ID);

    Http.Response response =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE)));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"2-");
    assertThat(response.headerValues(HttpHeaders.LINK))
        .singleElement()
        .satisfies(link ->
            assertThat(link)
                .contains(
                    "<" + http.url(path) + ">",
                    "rel=\"alternate\"",
                    "type=\"application/hal+json\""));
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>Lot</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(path)
                + "\">")
        .containsSubsequence(
            "<a rel=\"collection\" href=\""
                + http.url(contract.path("lots", TestUsers.CAMILLE_ID))
                + "\">Mes lots</a>",
            "<a rel=\"author\" href=\""
                + http.url(contract.path("user", TestUsers.DOMINIQUE_ID))
                + "\">Profil du créateur</a>",
            "<a href=\""
                + http.url(contract.path("user", TestUsers.CAMILLE_ID))
                + "\">Profil du donateur</a>",
            "<dd>Demande</dd>",
            "<time datetime=\"2026-06-11T08:00:00Z\">11 juin 2026</time>",
            "<li><a rel=\"item\" href=\""
                + http.url(contract.path("listing", TestListings.OLD_NEWEST_ID))
                + "\">Jeu de société</a></li>",
            "<li><a rel=\"item\" href=\""
                + http.url(contract.path("listing", TestListings.LAMP_ID))
                + "\">Lampe de bureau</a> (objet déjà donné)</li>")
        .doesNotContain(
            http.url(contract.path("listing", TestListings.DELETED_ID)), "<form", "_csrf");
  }

  /** The creator has templates, so HAL-FORMS exists for the creator. */
  @Test
  void namesHalFormsAsTheAlternateOfThePageOfTheCreator() {
    String path = contract.path("lot", TestLots.CAMILLE_OFFER_ID);

    Http.Response page =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE)));

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    Alternates.assertTheAlternates(
        http.url(path),
        page.headerValues(HttpHeaders.LINK),
        List.of("application/prs.hal-forms+json"));
    assertThat(page.body())
        .containsOnlyOnce("<link rel=\"alternate\"")
        .contains(
            "<link rel=\"alternate\" type=\"application/prs.hal-forms+json\" href=\""
                + http.url(path)
                + "\">");
  }

  @Test
  void linksTheCreatorToTheEditForm() {
    Http.Response page = pageOf(TestLots.DOMINIQUE_REQUEST_ID, TestUsers.DOMINIQUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .containsOnlyOnce(
            "<a rel=\"edit-form\" href=\""
                + http.url(contract.path("lot-edit-form", TestLots.DOMINIQUE_REQUEST_ID))
                + "\">Modifier le lot</a>");
  }

  /** The donor of a request reads the lot and cannot write it. */
  @Test
  void hidesTheEditFormFromAReaderWhoIsNotTheCreator() {
    Http.Response page = pageOf(TestLots.DOMINIQUE_REQUEST_ID, TestUsers.CAMILLE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .contains("<h1>Lot</h1>")
        .doesNotContain("edit-form", contract.path("lot-edit-form", TestLots.DOMINIQUE_REQUEST_ID));
  }

  @Test
  void namesTheCreatorAndTheDonorUnderTheTitle() {
    Http.Response page = pageOf(TestLots.DOMINIQUE_REQUEST_ID, TestUsers.CAMILLE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .containsOnlyOnce(
            "<h1>Lot</h1>\n<p class=\"meta\"><a rel=\"author\" href=\""
                + http.url(contract.path("user", TestUsers.DOMINIQUE_ID))
                + "\">Profil du créateur</a> <span aria-hidden=\"true\">&middot;</span> <a href=\""
                + http.url(contract.path("user", TestUsers.CAMILLE_ID))
                + "\">Profil du donateur</a></p>\n");
  }

  enum Action {
    EDIT,
    START_A_CONVERSATION
  }

  enum Reader {
    CREATOR_OF_AN_OFFER(TestLots.CAMILLE_OFFER_ID, TestUsers.CAMILLE, List.of(Action.EDIT)),
    READER_OF_AN_OFFER(
        TestLots.CAMILLE_OFFER_ID, TestUsers.DOMINIQUE, List.of(Action.START_A_CONVERSATION)),
    CREATOR_OF_A_REQUEST(
        TestLots.DOMINIQUE_REQUEST_ID,
        TestUsers.DOMINIQUE,
        List.of(Action.EDIT, Action.START_A_CONVERSATION)),
    DONOR_OF_A_REQUEST(
        TestLots.DOMINIQUE_REQUEST_ID, TestUsers.CAMILLE, List.of(Action.START_A_CONVERSATION));

    private final String lotId;
    private final TestUsers.Account account;
    private final List<Action> actions;

    Reader(String lotId, TestUsers.Account account, List<Action> actions) {
      this.lotId = lotId;
      this.account = account;
      this.actions = actions;
    }
  }

  @ParameterizedTest
  @EnumSource(Reader.class)
  void holdsTheActionsOfEachReader(Reader reader) {
    Http.Response page = pageOf(reader.lotId, reader.account);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(Pages.actions(page.body()))
        .containsExactlyElementsOf(
            reader.actions.stream().map(action -> lineOf(action, reader.lotId)).toList());
  }

  private String lineOf(Action action, String lotId) {
    return switch (action) {
      case EDIT ->
          "<p><a rel=\"edit-form\" href=\""
              + http.url(contract.path("lot-edit-form", lotId))
              + "\">Modifier le lot</a></p>";
      case START_A_CONVERSATION ->
          "<p><a href=\""
              + MessagingRequests.hrefOf(http, MessagingRequests.formAbout(contract, "lot", lotId))
              + "\">Commencer une conversation</a></p>";
    };
  }

  @ParameterizedTest
  @EnumSource(value = Reader.class, mode = EnumSource.Mode.EXCLUDE, names = "CREATOR_OF_AN_OFFER")
  @Req("F-12")
  void linksToTheConversationForm(Reader starter) {
    Http.Response page = pageOf(starter.lotId, starter.account);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.body())
        .containsOnlyOnce(
            "<p><a href=\""
                + MessagingRequests.hrefOf(
                    http, MessagingRequests.formAbout(contract, "lot", starter.lotId))
                + "\">Commencer une conversation</a></p>");
  }

  @Test
  void showsNoConversationFormLinkToTheDonorOfAnOffer() {
    Http.Response page = pageOf(TestLots.CAMILLE_OFFER_ID, TestUsers.CAMILLE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.body())
        .contains("<h1>Lot</h1>")
        .doesNotContain(contract.path("conversation-create-form"), "Commencer une conversation");
  }

  private Http.Response pageOf(String lotId, TestUsers.Account reader) {
    return http.get(
        contract.path("lot", lotId),
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT,
        HttpHeaders.COOKIE,
        TestUsers.authCookie(TestUsers.login(http, contract, reader)));
  }
}
