package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class RelationTest extends FunctionalTest {

  @Test
  @Req({"T-09", "H-07"})
  void returnsTheRelationPageInFrenchWithTheCacheOfTheRow() {
    Http.Response french = http.get(me(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(french.code()).isEqualTo(200);
    assertThat(french.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(french.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(french.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(french.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(french.body())
        .contains("<html lang=\"fr\">", "<h1>Relation : Utilisateur authentifié</h1>")
        .containsOnlyOnce("<h1>")
        .contains("<p>Ce lien mène au profil de la personne authentifiée.");
  }

  @Test
  @Req({"T-09", "T-10"})
  void returnsTheRelationPageInEnglishWhenAcceptLanguageIsEnglish() {
    Http.Response english =
        http.get(me(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, "en");

    assertThat(english.code()).isEqualTo(200);
    assertThat(english.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(english.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(english.body())
        .contains(
            "<html lang=\"en\">",
            "<h1>Relation: Authenticated user</h1>",
            "<p>This link leads to the profile of the authenticated person.");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "favorites|Favoris|Ce lien mène aux favoris de la personne authentifiée, du plus récent au"
            + " plus ancien. Seule cette personne peut le suivre.",
        "favorite|Favori|Ce lien mène au favori que forment la personne authentifiée et cette"
            + " annonce. Une requête PUT ajoute cette annonce aux favoris, une requête DELETE la"
            + " retire. Seule cette personne peut le suivre.",
        "searches|Recherches enregistrées|Ce lien mène aux recherches enregistrées de la personne"
            + " authentifiée, de la plus récente à la plus ancienne. Seule cette personne peut le"
            + " suivre.",
        "results|Résultats|Ce lien mène aux annonces qui correspondent aux filtres de la recherche"
            + " enregistrée, de la plus récente à la plus ancienne."
      })
  @Req("T-09")
  void documentsTheOwnerRelationsInFrench(String rel, String title, String text) {
    Http.Response french =
        http.get(contract.path("relation", rel), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(french.code()).isEqualTo(200);
    assertThat(french.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(french.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(french.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(french.body())
        .contains("<html lang=\"fr\">", "<h1>Relation : " + title + "</h1>", "<p>" + text);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "favorites|Favourites|This link leads to the favourites of the authenticated person,"
            + " newest first. Only that person can follow it.",
        "favorite|Favourite|This link leads to the favourite that the authenticated person and"
            + " this listing make. A PUT request adds this listing to the favourites, a DELETE"
            + " request removes it. Only that person can follow it.",
        "searches|Saved searches|This link leads to the saved searches of the authenticated"
            + " person, newest first. Only that person can follow it.",
        "results|Results|This link leads to the listings that match the filters of the saved"
            + " search, newest first."
      })
  @Req({"T-09", "T-10"})
  void documentsTheOwnerRelationsInEnglish(String rel, String title, String text) {
    Http.Response english =
        http.get(
            contract.path("relation", rel),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en");

    assertThat(english.code()).isEqualTo(200);
    assertThat(english.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(english.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(english.body())
        .contains("<html lang=\"en\">", "<h1>Relation: " + title + "</h1>", "<p>" + text);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "donor|fr|Relation : Donateur|Ce lien mène au profil de la personne qui donne les annonces de ce lot,"
            + " ou l&#39;annonce de cette conversation. Le lien author mène au profil de la"
            + " personne qui a créé le lot.",
        "donor|en|Relation: Donor|This link leads to the profile of the person who gives the listings of this"
            + " lot, or the listing of this conversation. The author link leads to the profile of"
            + " the person who created the lot.",
        "lot-item|fr|Relation : Annonce du lot|Ce lien mène à une annonce de ce lot, à partir de son"
            + " identifiant. Une requête PUT ajoute cette annonce au lot, une requête DELETE la"
            + " retire. Seule la personne qui a créé le lot reçoit ce lien.",
        "lot-item|en|Relation: Lot item|This link leads to one listing of this lot, given its id. A PUT"
            + " request adds this listing to the lot, a DELETE request removes it. Only the person"
            + " who created the lot receives this link.",
        "lot|fr|Relation : Lot|Ce lien mène à un lot que le donateur de cette annonce propose et qui la"
            + " contient. L&#39;annonce porte un lien vers chacun de ses dix lots les plus récents."
            + " Seule une personne authentifiée reçoit ce lien.",
        "lot|en|Relation: Lot|This link leads to a lot that the donor of this listing offers and that holds"
            + " it. The listing carries one link to each of its ten newest lots. Only an"
            + " authenticated person receives this link.",
        "conversations|fr|Relation : Conversations|Ce lien mène aux conversations de la personne authentifiée,"
            + " celle dont le dernier message est le plus récent en premier. Seule cette personne"
            + " peut le suivre.",
        "conversations|en|Relation: Conversations|This link leads to the conversations of the authenticated"
            + " person, the one with the latest message first. Only that person can follow it.",
        "start-conversation|fr|Relation : Commencer une conversation|Une requête POST vers ce lien crée une"
            + " conversation à propos d&#39;une annonce ou d&#39;un lot, avec son premier message."
            + " Seule une personne authentifiée peut l&#39;envoyer.",
        "start-conversation|en|Relation: Start a conversation|A POST request to this link creates a"
            + " conversation about a listing or a lot, with its first message. Only an"
            + " authenticated person can send it.",
        "taker|fr|Relation : Preneur|Ce lien mène au profil de la personne qui échange avec le donateur dans"
            + " cette conversation.",
        "taker|en|Relation: Taker|This link leads to the profile of the person who talks with the donor in"
            + " this conversation.",
        "messages|fr|Relation : Messages|Ce lien mène aux messages de la conversation, du plus récent au plus"
            + " ancien. Une requête POST vers ce lien y envoie un message. Seuls les deux"
            + " participants y ont accès.",
        "messages|en|Relation: Messages|This link leads to the messages of the conversation, from the newest"
            + " to the oldest. A POST request to this link sends a message there. Only the two"
            + " participants have access to them."
      })
  @Req({"T-09", "T-10"})
  void documentsTheRelationsOfLotsAndConversations(
      String rel, String language, String title, String text) {
    Http.Response page =
        http.get(
            contract.path("relation", rel),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            language);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo(language);
    assertThat(page.body())
        .contains(
            "<html lang=\"" + language + "\">", "<h1>" + title + "</h1>", "<p>" + text + "</p>");
  }

  @Test
  @Req("H-10")
  void returnsPrivateNoCacheForAnAuthenticatedUser() {
    Http.Response authenticated =
        http.get(
            me(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(authenticated.code()).isEqualTo(200);
    assertThat(authenticated.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(authenticated.body()).contains("<h1>Relation : Utilisateur authentifié</h1>");
  }

  @Test
  @Req("H-07")
  void returnsTheHeadersOfGetAndNoBodyOnHead() {
    Http.Response head = http.head(me(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(head.code()).isEqualTo(200);
    assertThat(head.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(head.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("public, max-age=86400");
    assertThat(head.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(head.body()).isEmpty();
  }

  @Test
  @Req("H-11")
  void returns404ForAnUnknownRelation() {
    Http.Response response =
        http.get(contract.path("relation", "no-such-relation"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(404);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.body()).contains("<h1>Non trouvé</h1>");
  }

  @Test
  @Req("T-04")
  void setsNoCookieOnAnonymousGet() {
    Http.Response response = http.get(me(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  private String me() {
    return contract.path("relation", "me");
  }
}
