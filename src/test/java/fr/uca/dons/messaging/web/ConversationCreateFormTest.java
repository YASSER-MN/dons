package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class ConversationCreateFormTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots lots = new CreatedLots();
  private TestUsers.Registered donor;
  private TestUsers.Registered reader;

  @BeforeEach
  void registerTheDonorAndAReader() {
    donor = TestUsers.register(http, contract, "writedonor");
    reader = TestUsers.register(http, contract, "writereader");
  }

  @AfterEach
  void deleteTheLotsAndTheListings() {
    lots.deleteAll(http);
    published.deleteAll(http, donor.account());
  }

  @Test
  @Req("F-12")
  void showsTheFormAboutAListing() {
    String plates = publish("Assiettes <bleues>");
    String form = formAboutListing(plates);

    Http.Response page = open(form);

    assertThatItIsAForm(page, form);
    assertThat(page.body())
        .contains(
            "<a href=\"" + plates + "\">Assiettes &lt;bleues&gt;</a>",
            "<a href=\""
                + http.url(contract.path("user", donor.id()))
                + "\">Profil du donateur</a>")
        .doesNotContain("role=\"alert\"");
  }

  @Test
  @Req("F-12")
  void showsTheFormAboutALot() {
    String offer = lots.create(http, contract, donor, publish("Verres"));
    String form = formAboutLot(offer);

    Http.Response page = open(form);

    assertThatItIsAForm(page, form);
    assertThat(page.body())
        .contains(
            "<a href=\"" + offer + "\">Un lot</a>",
            "<a href=\""
                + http.url(contract.path("user", donor.id()))
                + "\">Profil du donateur</a>")
        .doesNotContain("role=\"alert\"");
  }

  @Test
  void leadsToTheListingsWhenNoSubjectIsNamed() {
    Http.Response page = open(contract.path("conversation-create-form"));

    assertThatItIsAPage(page);
    assertThat(page.body())
        .contains(
            "<p>Une conversation commence depuis une annonce ou un lot.</p>",
            "<a rel=\"collection\" href=\""
                + http.url(contract.path("listings"))
                + "\">Toutes les annonces</a>")
        .doesNotContain("<form", "<textarea");
  }

  @Test
  @Req({"F-12", "H-02", "H-03"})
  void returns303ToTheNewConversation() {
    String form = formAboutListing(publish("Assiettes"));

    Http.Response answer = submit(form, "Bonjour,\nest-ce disponible ?");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).hasSize(1);
    String location = answer.header(HttpHeaders.LOCATION);
    String id = Urls.lastSegment(location);
    assertThat(location).isEqualTo(http.url(contract.path("conversation", id)));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    assertThat(MessagingRequests.conversationsOf(http, contract, reader)).containsExactly(location);
    assertThat(textsOf(location)).containsExactly("Bonjour,\nest-ce disponible ?");
  }

  /** A browser sends CRLF for a line break that {@code maxlength} counts as one character. */
  @Test
  void countsALineBreakOfABrowserAsOneCharacter() {
    String form = formAboutListing(publish("Assiettes"));

    Http.Response answer = submit(form, "Bonjour,\r\n" + "m".repeat(3991));

    assertThat(answer.code()).isEqualTo(303);
    assertThat(textsOf(answer.header(HttpHeaders.LOCATION)))
        .containsExactly("Bonjour,\n" + "m".repeat(3991));
  }

  @Test
  void returns409WhenTheListingIsGiven() {
    String plates = publish("Assiettes");
    published.give(http, donor.account(), plates);

    Http.Response refused = open(formAboutListing(plates));

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 409, "Conflit");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.body()).doesNotContain("<form");
  }

  @Test
  void returns409WithTheTextKeptWhenTheListingIsGivenMeanwhile() {
    String plates = publish("Assiettes");
    published.give(http, donor.account(), plates);

    Http.Response answer = submit(formAboutListing(plates), "Est-ce <encore> disponible ?");

    assertThatItShowsTheError(
        answer,
        409,
        "L&#39;objet de cette annonce est déjà donné. Personne ne peut commencer une conversation à"
            + " son sujet.",
        formAboutListing(plates),
        "Est-ce &lt;encore&gt; disponible ?");
    assertThat(answer.body()).doesNotContain("Voir la conversation");
    assertThat(MessagingRequests.conversationsOf(http, contract, reader)).isEmpty();
  }

  @Test
  void leadsToTheExistingConversation() {
    String plates = publish("Assiettes");
    String existing = startAbout(plates);

    assertThatItLeadsTo(existing, open(formAboutListing(plates)));
  }

  @Test
  void leadsToTheExistingConversationWhenTheListingIsGivenSince() {
    String plates = publish("Assiettes");
    String existing = startAbout(plates);
    published.give(http, donor.account(), plates);

    assertThatItLeadsTo(existing, open(formAboutListing(plates)));
  }

  /** Both participants of a request have the same conversation, whoever wrote first. */
  @Test
  void leadsTheDonorOfARequestToTheConversationOfItsCreator() {
    String request = lots.create(http, contract, reader, publish("Couverts"));
    String existing =
        TestConversations.start(
            http,
            contract,
            reader.account(),
            TestConversations.bodyAboutLot(Urls.lastSegment(request), "Je passe ?"));

    Http.Response answer =
        MessagingRequests.open(http, formAboutLot(request), donor.account(), BROWSER_ACCEPT);

    assertThatItLeadsTo(existing, answer);
  }

  @Test
  void returns409WithALinkToTheExistingConversation() {
    String plates = publish("Assiettes");
    String existing = startAbout(plates);

    Http.Response answer = submit(formAboutListing(plates), "Une <autre> question");

    assertThatItShowsTheError(
        answer,
        409,
        "Ces deux personnes ont déjà une conversation sur cette annonce ou sur ce lot. Un nouveau"
            + " message s&#39;écrit dans cette conversation.",
        formAboutListing(plates),
        "Une &lt;autre&gt; question");
    assertThat(answer.body()).contains("<a href=\"" + existing + "\">Voir la conversation</a>");
    assertThat(MessagingRequests.conversationsOf(http, contract, reader)).containsExactly(existing);
  }

  @Test
  @Req("H-03")
  void returns422WithTheFormWhenTheTextIsBlank() {
    String form = formAboutListing(publish("Assiettes"));

    Http.Response answer = submit(form, " \n ");

    assertThatItShowsTheError(answer, 422, "Le message est obligatoire.", form, "");
    assertThat(MessagingRequests.conversationsOf(http, contract, reader)).isEmpty();
  }

  @Test
  @Req("H-03")
  void returns422WithTheTextKeptWhenItIsTooLong() {
    String form = formAboutListing(publish("Assiettes"));

    Http.Response answer = submit(form, "<b>" + "m".repeat(3998));

    assertThatItShowsTheError(
        answer,
        422,
        "Le message compte au plus 4000 caractères.",
        form,
        "&lt;b&gt;" + "m".repeat(3998));
    assertThat(MessagingRequests.conversationsOf(http, contract, reader)).isEmpty();
  }

  private void assertThatItIsAForm(Http.Response page, String form) {
    assertThatItIsAPage(page);
    assertThatItHoldsTheForm(page, form, "");
    assertThat(TestUsers.CSRF_FIELD.matcher(page.body()).find())
        .as("the hidden CSRF field")
        .isTrue();
  }

  private static void assertThatItIsAPage(Http.Response page) {
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.body())
        .contains("<html lang=\"fr\">", "<h1>Commencer une conversation</h1>")
        .containsOnlyOnce("<h1>");
  }

  /** The message stands directly before the label of the field that it is about. */
  private void assertThatItShowsTheError(
      Http.Response answer, int status, String message, String form, String text) {
    assertThat(answer.code()).isEqualTo(status);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n<li>" + message + "</li>\n</ul>\n<p>\n<label for=\"text\">");
    assertThatItHoldsTheForm(answer, form, text);
  }

  private void assertThatItHoldsTheForm(Http.Response page, String form, String text) {
    assertThat(page.body())
        .contains(
            "<form method=\"post\" action=\"" + MessagingRequests.hrefOf(http, form) + "\">",
            "<label for=\"text\">Votre message</label>\n"
                + "<textarea id=\"text\" name=\"text\" maxlength=\"4000\" required>"
                + text
                + "</textarea>",
            "<button type=\"submit\">Envoyer le message</button>");
  }

  private static void assertThatItLeadsTo(String existing, Http.Response answer) {
    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(existing);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
  }

  private String formAboutListing(String listing) {
    return MessagingRequests.formAbout(contract, "listing", Urls.lastSegment(listing));
  }

  private String formAboutLot(String lot) {
    return MessagingRequests.formAbout(contract, "lot", Urls.lastSegment(lot));
  }

  private String publish(String title) {
    return published.publish(http, contract, donor.account(), TestLots.listingTitled(title));
  }

  private List<String> textsOf(String conversation) {
    Http.Response messages =
        http.get(
            contract.path("messages", Urls.lastSegment(conversation)),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            donor.account().basic());
    return JsonPath.read(messages.body(), "$._embedded.item[*].text");
  }

  private String startAbout(String listing) {
    return TestConversations.start(
        http,
        contract,
        reader.account(),
        TestConversations.bodyAboutListing(Urls.lastSegment(listing), "Est-ce disponible ?"));
  }

  private Http.Response open(String form) {
    return MessagingRequests.open(http, form, reader.account(), BROWSER_ACCEPT);
  }

  private Http.Response submit(String form, String text) {
    return MessagingRequests.submit(http, contract, form, reader.account(), BROWSER_ACCEPT, text);
  }
}
