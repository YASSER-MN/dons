package fr.uca.dons.social.web;

import static fr.uca.dons.support.LotForms.choice;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.LotForms;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

/** The donor is registered for each test, so the form shows only the listings of that test. */
class LotCreateFormTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots created = new CreatedLots();
  private TestUsers.Registered donor;

  @BeforeEach
  void registerDonor() {
    donor = TestUsers.register(http, contract, "formdonor");
  }

  @AfterEach
  void deleteTheLotsAndTheirListings() {
    created.deleteAll(http);
    published.deleteAll(http, donor.account());
  }

  @Test
  void showsTheAvailableListingsOfTheUser() {
    String plates = publish("Assiettes");
    String glasses = publish("Verres <à pied>");
    published.give(http, donor.account(), publish("Carafe"));
    String form = formOf(donor);

    Http.Response page = open(form, donor);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.body())
        .contains(
            "<html lang=\"fr\">",
            "<h1>Créer un lot</h1>",
            "<form method=\"post\" action=\"" + http.url(form) + "\">",
            "<legend>Annonces disponibles</legend>\n"
                + choice(glasses, "Verres &lt;à pied&gt;", false)
                + choice(plates, "Assiettes", false)
                + "</fieldset>",
            "<button type=\"submit\">Créer le lot</button>")
        .containsOnlyOnce("<h1>")
        .doesNotContain("role=\"alert\"");
    assertThat(TestUsers.CSRF_FIELD.matcher(page.body()).find())
        .as("the hidden CSRF field")
        .isTrue();
  }

  /** The form shows 50 listings, so the oldest of 51 is on it only because the URL names it. */
  @Test
  void showsTheListingsOfTheDonorWithTheNamedOneChecked() {
    TestUsers.Registered taker = TestUsers.register(http, contract, "formtaker");
    List<String> locations =
        IntStream.rangeClosed(0, 50).mapToObj(number -> publish("Verre " + number)).toList();
    String form = formFor(taker, Urls.lastSegment(locations.get(0)));

    Http.Response page = open(form, taker);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    String theNewestFirst =
        IntStream.iterate(50, number -> number >= 2, number -> number - 1)
            .mapToObj(number -> choice(locations.get(number), "Verre " + number, false))
            .collect(Collectors.joining());
    assertThat(page.body())
        .contains(
            "<form method=\"post\" action=\""
                + actionFor(taker, Urls.lastSegment(locations.get(0)))
                + "\">",
            "<legend>Annonces disponibles</legend>\n"
                + choice(locations.get(0), "Verre 0", true)
                + theNewestFirst
                + "</fieldset>");
  }

  @Test
  void showsTheNamedListingOnceWhenItIsAmongTheNewest() {
    String plates = publish("Assiettes");
    String glasses = publish("Verres");

    Http.Response page = open(formFor(donor, Urls.lastSegment(plates)), donor);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.body())
        .contains(
            "<legend>Annonces disponibles</legend>\n"
                + choice(plates, "Assiettes", true)
                + choice(glasses, "Verres", false)
                + "</fieldset>");
  }

  @ParameterizedTest
  @ValueSource(strings = {TestListings.NO_SUCH_ID, TestListings.DELETED_ID})
  @Req("H-11")
  void returns404WhenTheNamedListingIsGone(String listingId) {
    Http.Response refused = open(formFor(donor, listingId), donor);

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("<form");
  }

  @Test
  void returns409WhenTheNamedListingIsGiven() {
    Http.Response refused = open(formFor(donor, TestListings.LAMP_ID), donor);

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 409, "Conflit");
    assertThat(refused.body()).doesNotContain("<form");
  }

  @Test
  void returns400WhenTheNamedListingIsNoId() {
    Http.Response refused = open(formFor(donor, "verre"), donor);

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 400, "Requête incorrecte");
    assertThat(refused.body()).doesNotContain("<form", "Exception");
  }

  @Test
  @Req({"H-11", "H-12"})
  void returns404WhenTheFormIsOfAnotherUser() {
    Http.Response refused = open(formOf(donor), camille());

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("<form");
  }

  @Test
  @Req({"F-11", "H-02", "H-03"})
  void returns303ToTheNewLotWhenTheListingsHaveOneDonor() {
    TestUsers.Registered taker = TestUsers.register(http, contract, "formtaker");
    String plates = publish("Assiettes");
    String glasses = publish("Verres");

    Http.Response answer =
        submit(taker, formOf(taker), Urls.lastSegment(plates), Urls.lastSegment(glasses));

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).hasSize(1);
    String location = created.add(answer.header(HttpHeaders.LOCATION), taker.account());
    assertThat(location).isEqualTo(http.url(contract.path("lot", Urls.lastSegment(location))));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    Http.Response lot = readJson(location, taker);
    assertThat(JsonPath.<String>read(lot.body(), "$.kind")).isEqualTo("request");
    assertThat(JsonPath.<List<String>>read(lot.body(), "$._embedded.item[*].title"))
        .containsExactlyInAnyOrder("Assiettes", "Verres");
  }

  @Test
  @Req("F-11")
  void returns409WithTheChecksKeptWhenTheListingsHaveTwoDonors() {
    String plates = publish("Assiettes");
    String glasses = publish("Verres");

    Http.Response answer =
        submit(donor, formOf(donor), Urls.lastSegment(plates), TestListings.BICYCLE_ID);

    assertFormWithError(
        answer,
        409,
        "Toutes les annonces d&#39;un lot viennent du même donateur. La première annonce fixe ce"
            + " donateur pour toute la vie du lot, et la requête nomme une annonce d&#39;une autre"
            + " personne.",
        http.url(formOf(donor)),
        choice(plates, "Assiettes", true) + choice(glasses, "Verres", false));
    assertThat(lotsOf(donor)).isEmpty();
  }

  /** The given listing is the one that the URL names, so the form still shows its donor's. */
  @Test
  void returns409WithTheChecksKeptWhenAListingWasGivenMeanwhile() {
    TestUsers.Registered taker = TestUsers.register(http, contract, "formtaker");
    String plates = publish("Assiettes");
    String glasses = publish("Verres");
    String jug = publish("Carafe");
    String form = formFor(taker, Urls.lastSegment(plates));
    published.give(http, donor.account(), plates);

    Http.Response answer = submit(taker, form, Urls.lastSegment(plates), Urls.lastSegment(glasses));

    assertFormWithError(
        answer,
        409,
        "L&#39;objet de cette annonce est déjà donné. Une annonce donnée ne peut plus entrer dans"
            + " un lot.",
        actionFor(taker, Urls.lastSegment(plates)),
        choice(glasses, "Verres", true) + choice(jug, "Carafe", false));
    assertThat(lotsOf(taker)).isEmpty();
  }

  @Test
  @Req("H-03")
  void returns422WithTheListingsOfTheDonorWhenNothingIsChecked() {
    TestUsers.Registered taker = TestUsers.register(http, contract, "formtaker");
    String plates = publish("Assiettes");
    String glasses = publish("Verres");
    String form = formFor(taker, Urls.lastSegment(plates));

    Http.Response answer = submit(taker, form);

    assertFormWithError(
        answer,
        422,
        "Un lot se crée avec 1 à 50 annonces.",
        actionFor(taker, Urls.lastSegment(plates)),
        choice(plates, "Assiettes", false) + choice(glasses, "Verres", false));
    assertThat(lotsOf(taker)).isEmpty();
  }

  /** The deleted listing is the one that the URL names, so only its tombstone gives the donor. */
  @Test
  @Req("H-03")
  void returns422WithTheChecksKeptWhenAListingWasDeletedMeanwhile() {
    TestUsers.Registered taker = TestUsers.register(http, contract, "formtaker");
    String plates = publish("Assiettes");
    String glasses = publish("Verres");
    String jug = publish("Carafe");
    String form = formFor(taker, Urls.lastSegment(plates));
    published.delete(http, donor.account(), plates);

    Http.Response answer = submit(taker, form, Urls.lastSegment(plates), Urls.lastSegment(glasses));

    assertFormWithError(
        answer,
        422,
        "Une annonce cochée n&#39;est plus disponible.",
        actionFor(taker, Urls.lastSegment(plates)),
        choice(glasses, "Verres", true) + choice(jug, "Carafe", false));
    assertThat(lotsOf(taker)).isEmpty();
  }

  /** The deleted listing gives the 422: a given one alone gets 409. */
  @Test
  void offersNoCheckedListingAgainWhenItIsGiven() {
    String plates = publish("Assiettes");
    String glasses = publish("Verres");
    published.give(http, donor.account(), glasses);

    Http.Response answer =
        submit(donor, formOf(donor), TestListings.DELETED_ID, Urls.lastSegment(glasses));

    assertFormWithError(
        answer,
        422,
        "Une annonce cochée n&#39;est plus disponible.",
        http.url(formOf(donor)),
        choice(plates, "Assiettes", false));
  }

  /** The deleted listing gives the 422: two donors alone get 409. */
  @Test
  void offersNoCheckedListingAgainWhenItIsOfAnotherDonor() {
    String plates = publish("Assiettes");

    Http.Response answer =
        submit(donor, formOf(donor), TestListings.DELETED_ID, TestListings.BICYCLE_ID);

    assertFormWithError(
        answer,
        422,
        "Une annonce cochée n&#39;est plus disponible.",
        http.url(formOf(donor)),
        choice(plates, "Assiettes", false));
  }

  @Test
  void returns400AndCreatesNothingWhenAValueIsNoId() {
    String plates = publish("Assiettes");

    Http.Response refused = submit(donor, formOf(donor), Urls.lastSegment(plates), "verre");

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 400, "Requête incorrecte");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.body()).doesNotContain("<form", "Exception");
    assertThat(lotsOf(donor)).isEmpty();
  }

  @Test
  @Req({"H-11", "H-12"})
  void returns404AndCreatesNothingWhenTheSubmittedFormIsOfAnotherUser() {
    String plates = publish("Assiettes");

    Http.Response refused = submit(camille(), formOf(donor), Urls.lastSegment(plates));

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("<form");
    assertThat(lotsOf(donor)).isEmpty();
  }

  /** Only the validation refuses an empty choice: a 404 shows that the owner check hides it. */
  @Test
  @Req({"H-11", "H-12"})
  void returns404WhenAnEmptyFormOfAnotherUserIsSubmitted() {
    Http.Response refused = submit(camille(), formOf(donor));

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("<form");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("S-02")
  void returns403AndCreatesNothingWhenTheFormCarriesNoToken(String accept) {
    String plates = publish("Assiettes");

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            formOf(donor),
            TestUsers.fields("listings", Urls.lastSegment(plates)),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            TestUsers.authCookie(TestUsers.login(http, contract, donor.account())));

    Refusals.assertRefused(refused, accept, 403, "Interdit");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(lotsOf(donor)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndCreatesNothingWhenTheBodyIsJson(String accept) {
    String plates = publish("Assiettes");

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            formOf(donor),
            CreatedLots.body(Urls.lastSegment(plates)),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            donor.account().basic());

    Refusals.assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    assertThat(lotsOf(donor)).isEmpty();
  }

  @Test
  @Req("H-05")
  void returns406AndCreatesNothingWhenTheFormIsSentForJson() {
    String plates = publish("Assiettes");

    Http.Response refused =
        submitAccepting(
            MediaType.APPLICATION_JSON_VALUE, donor, formOf(donor), Urls.lastSegment(plates));

    Refusals.assertRefused(refused, MediaType.APPLICATION_JSON_VALUE, 406, "Non acceptable");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.LINK))
        .singleElement()
        .asString()
        .contains("<" + http.url(formOf(donor)) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(lotsOf(donor)).isEmpty();
  }

  private static void assertFormWithError(
      Http.Response answer, int status, String message, String action, String choices) {
    LotForms.assertPageWithError(answer, status, message);
    assertThat(answer.body())
        .contains(
            "<form method=\"post\" action=\"" + action + "\">",
            "<legend>Annonces disponibles</legend>\n" + choices + "</fieldset>");
  }

  private static TestUsers.Registered camille() {
    return new TestUsers.Registered(TestUsers.CAMILLE, TestUsers.CAMILLE_ID);
  }

  private String formOf(TestUsers.Registered user) {
    return contract.path("lot-create-form", user.id());
  }

  private String formFor(TestUsers.Registered user, String listingId) {
    return withListing(formOf(user), listingId);
  }

  /** JMustache writes {@code =} as {@code &#x3D;} in an attribute value. */
  private String actionFor(TestUsers.Registered user, String listingId) {
    return withListing(http.url(formOf(user)), listingId).replace("=", "&#x3D;");
  }

  private static String withListing(String url, String listingId) {
    return UriComponentsBuilder.fromUriString(url)
        .queryParam("listing", listingId)
        .build()
        .toUriString();
  }

  /** Sends the form as a browser does, with the cookie and the token of a form page of the user. */
  private Http.Response submit(TestUsers.Registered user, String form, String... listingIds) {
    return submitAccepting(BROWSER_ACCEPT, user, form, listingIds);
  }

  private Http.Response submitAccepting(
      String accept, TestUsers.Registered user, String form, String... listingIds) {
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, user.account()));
    TestUsers.OpenForm open =
        TestUsers.openForm(http, formOf(user), HttpHeaders.COOKIE, authCookie);
    Stream<String> checked = Arrays.stream(listingIds).flatMap(id -> Stream.of("listings", id));
    return http.send(
        HttpMethod.POST,
        form,
        TestUsers.fields(
            Stream.concat(Stream.of("_csrf", open.token()), checked).toArray(String[]::new)),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.COOKIE,
        authCookie + "; " + open.cookie());
  }

  /** HAL leaves out an empty {@code _embedded}. */
  private List<String> lotsOf(TestUsers.Registered user) {
    Http.Response list = readJson(contract.path("lots", user.id()), user);
    return JsonPath.read(list.body(), "$..item[*]._links.self.href");
  }

  private Http.Response readJson(String url, TestUsers.Registered reader) {
    Http.Response read =
        http.get(
            url,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            reader.account().basic());
    assertThat(read.code()).isEqualTo(200);
    return read;
  }

  private String publish(String title) {
    return published.publish(http, contract, donor.account(), TestLots.listingTitled(title));
  }

  private Http.Response open(String form, TestUsers.Registered reader) {
    return http.get(
        form,
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT,
        HttpHeaders.AUTHORIZATION,
        reader.account().basic());
  }
}
