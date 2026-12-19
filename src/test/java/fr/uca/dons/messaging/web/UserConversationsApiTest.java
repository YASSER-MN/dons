package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class UserConversationsApiTest extends FunctionalTest {

  private final PublishedListings ofTheUser = new PublishedListings();
  private final PublishedListings ofTheOther = new PublishedListings();
  private TestUsers.Registered user;
  private TestUsers.Registered other;

  @BeforeEach
  void registerTheTwoDonors() {
    user = TestUsers.register(http, contract, "lister");
    other = TestUsers.register(http, contract, "partner");
  }

  @AfterEach
  void deleteTheListings() {
    ofTheUser.deleteAll(http, user.account());
    ofTheOther.deleteAll(http, other.account());
  }

  /** The user is the taker of one conversation and the donor of the other. */
  @Test
  @Req("F-12")
  void listsTheConversationWithTheLatestMessageFirst() {
    TestUsers.Registered third = TestUsers.register(http, contract, "outsider");
    String plates =
        ofTheOther.publish(http, contract, other.account(), TestLots.listingTitled("Assiettes"));
    String glasses =
        ofTheUser.publish(http, contract, user.account(), TestLots.listingTitled("Verres"));
    String asTaker = start(user, plates);
    String asDonor = start(third, glasses);
    start(third, plates);

    Http.Response page = read(user.account(), user.id(), MediaTypes.HAL_JSON_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<String>read(page.body(), "$._links.self.href"))
        .isEqualTo(http.url(contract.path("user-conversations", user.id())));
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*]._links.self.href"))
        .containsExactly(asDonor, asTaker);
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*]._links.about.href"))
        .containsExactly(glasses, plates);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"F-12", "H-11", "H-12"})
  void returns404ForTheListOfAnotherUser(String accept) {
    Http.Response refused = read(other.account(), user.id(), accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
  }

  @Test
  @Req("H-12")
  void returns401ToAnAnonymousApiClient() {
    Http.Response refused =
        http.get(
            contract.path("user-conversations", user.id()),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    Refusals.assertChallenged(refused, MediaType.APPLICATION_JSON_VALUE);
  }

  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserToTheLogin() {
    String path = contract.path("user-conversations", user.id());

    Http.Response answer = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), path);
  }

  @Test
  void offersTheTemplateThatStartsAConversation() {
    Http.Response page = read(user.account(), user.id(), MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    String conversations = http.url(contract.path("conversations"));
    assertThat(JsonPath.<String>read(page.body(), "$._links['dons:start-conversation'].href"))
        .isEqualTo(conversations);
    assertThat(JsonPath.<Map<String, Object>>read(page.body(), "$._templates"))
        .containsOnlyKeys("default");
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.method")).isEqualTo("POST");
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.target"))
        .isEqualTo(conversations);
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.contentType"))
        .isEqualTo(MediaType.APPLICATION_JSON_VALUE);
    assertThat(JsonPath.<List<String>>read(page.body(), "$._templates.default.properties[*].name"))
        .containsExactly("listing", "lot", "text");
    assertThat(
            JsonPath.<List<String>>read(
                page.body(), "$._templates.default.properties[?(@.required == true)].name"))
        .containsExactly("text");
    assertThat(
            JsonPath.<List<String>>read(page.body(), "$._templates.default.properties[*].prompt"))
        .containsExactly("Identifiant de l'annonce", "Identifiant du lot", "Premier message");
  }

  @Test
  void definesThePrefixOnceWhenTheCollectionAndItsItemsHavePrefixedRelations() {
    String plates =
        ofTheOther.publish(http, contract, other.account(), TestLots.listingTitled("Assiettes"));
    start(user, plates);

    Http.Response page = read(user.account(), user.id(), MediaTypes.HAL_JSON_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(page.body(), "$._links"))
        .containsKey("dons:start-conversation");
    assertThat(JsonPath.<Map<String, Object>>read(page.body(), "$._embedded.item[0]._links"))
        .containsKey("dons:messages");
    assertThat(JsonPath.<List<String>>read(page.body(), "$..curies[*].name"))
        .containsExactly("dons");
  }

  private String start(TestUsers.Registered writer, String listing) {
    return TestConversations.start(
        http,
        contract,
        writer.account(),
        TestConversations.bodyAboutListing(Urls.lastSegment(listing), "Toujours disponible ?"));
  }

  private Http.Response read(TestUsers.Account reader, String userId, String accept) {
    return http.get(
        contract.path("user-conversations", userId),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        reader.basic());
  }
}
