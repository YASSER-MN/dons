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

/** A taker edits a request to a donor who is registered for each test. */
class LotEditFormTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots created = new CreatedLots();
  private TestUsers.Registered donor;
  private TestUsers.Registered taker;

  @BeforeEach
  void registerTheDonorAndTheTaker() {
    donor = TestUsers.register(http, contract, "editdonor");
    taker = TestUsers.register(http, contract, "edittaker");
  }

  @AfterEach
  void deleteTheLotsAndTheirListings() {
    created.deleteAll(http);
    published.deleteAll(http, donor.account());
  }

  @Test
  void showsTheItemsAndTheListingsToAdd() {
    String plates = publish("Assiettes");
    String lot = created.create(http, contract, taker, plates);
    String glasses = publish("Verres <à pied>");
    String jug = publish("Carafe");

    Http.Response page = open(formOf(lot), taker);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(withoutTokens(page))
        .contains(
            "<html lang=\"fr\">",
            "<h1>Modifier le lot</h1>",
            "<ul role=\"list\">\n" + item(lot, plates, "Assiettes") + "</ul>",
            additions(
                lot,
                choice(jug, "Carafe", false) + choice(glasses, "Verres &lt;à pied&gt;", false)),
            deletion(lot, 0))
        .containsOnlyOnce("<h1>")
        .doesNotContain("role=\"alert\"");
  }

  /** A given listing stays an item, and the lot can no longer take it once it is removed. */
  @Test
  void marksTheItemThatWasGivenMeanwhile() {
    String plates = publish("Assiettes");
    String lot = created.create(http, contract, taker, plates);
    published.give(http, donor.account(), plates);

    Http.Response page = open(formOf(lot), taker);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.body())
        .contains(
            "Assiettes</span> (objet déjà donné) <button type=\"submit\"",
            "<input type=\"hidden\" name=\"listing\" value=\"" + Urls.lastSegment(plates) + "\">");
  }

  @Test
  void showsTheFormInEnglish() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));

    Http.Response page =
        http.get(
            formOf(lot),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en",
            HttpHeaders.AUTHORIZATION,
            taker.account().basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(page.body())
        .contains(
            "<html lang=\"en\">",
            "<h1>Edit the lot</h1>",
            ">Remove from the lot</button>",
            "<legend>Available listings</legend>",
            ">Add to the lot</button>",
            ">Delete the lot</button>");
  }

  @Test
  @Req({"F-11", "H-03"})
  void returns303ToTheLotWhenAListingIsAdded() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String glasses = publish("Verres");
    String jug = publish("Carafe");

    Http.Response answer =
        submit(
            taker,
            lot,
            "action",
            "add",
            "listings",
            Urls.lastSegment(glasses),
            "listings",
            Urls.lastSegment(jug));

    assertSeeOther(answer, lot);
    assertThat(titlesOf(lot)).containsExactlyInAnyOrder("Assiettes", "Verres", "Carafe");
  }

  @Test
  @Req("H-03")
  void returns303ToTheLotWhenAListingIsRemoved() {
    String plates = publish("Assiettes");
    String lot = created.create(http, contract, taker, plates, publish("Verres"));

    Http.Response answer =
        submit(taker, lot, "action", "remove", "listing", Urls.lastSegment(plates));

    assertSeeOther(answer, lot);
    assertThat(titlesOf(lot)).containsExactly("Verres");
  }

  @Test
  void changesNothingWhenAListingIsRemovedAgain() {
    String plates = publish("Assiettes");
    String lot = created.create(http, contract, taker, plates, publish("Verres"));
    submit(taker, lot, "action", "remove", "listing", Urls.lastSegment(plates));
    String tag = readLot(lot).header(HttpHeaders.ETAG);

    Http.Response answer =
        submit(taker, lot, "action", "remove", "listing", Urls.lastSegment(plates));

    assertSeeOther(answer, lot);
    assertThat(readLot(lot).header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  /** The newest listing of the donor is an item: it takes the place of no other listing. */
  @Test
  void showsFiftyListingsBesideTheItems() {
    List<String> locations =
        IntStream.rangeClosed(0, 50).mapToObj(number -> publish("Verre " + number)).toList();
    String lot = created.create(http, contract, taker, locations.get(50));

    Http.Response page = open(formOf(lot), taker);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    String theNewestFirst =
        IntStream.iterate(49, number -> number >= 0, number -> number - 1)
            .mapToObj(number -> choice(locations.get(number), "Verre " + number, false))
            .collect(Collectors.joining());
    assertThat(withoutTokens(page)).contains(additions(lot, theNewestFirst));
  }

  /** The checked listing that the lot can take comes first: the refusal must undo its addition. */
  @Test
  void returns409WithTheChecksKeptWhenAListingWasGivenMeanwhile() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String glasses = publish("Verres");
    String jug = publish("Carafe");
    String bowl = publish("Saladier");
    published.give(http, donor.account(), glasses);

    Http.Response answer = submitAdditions(lot, Urls.lastSegment(jug), Urls.lastSegment(glasses));

    assertFormWithError(
        answer,
        409,
        "L&#39;objet de cette annonce est déjà donné. Une annonce donnée ne peut plus entrer dans"
            + " un lot.",
        additions(lot, choice(jug, "Carafe", true) + choice(bowl, "Saladier", false)));
    assertThat(titlesOf(lot)).containsExactly("Assiettes");
  }

  @Test
  @Req("F-11")
  void returns409WithTheChecksKeptWhenAListingIsOfAnotherDonor() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String jug = publish("Carafe");

    Http.Response answer = submitAdditions(lot, Urls.lastSegment(jug), TestListings.BICYCLE_ID);

    assertFormWithError(
        answer,
        409,
        "Toutes les annonces d&#39;un lot viennent du même donateur. La première annonce fixe ce"
            + " donateur pour toute la vie du lot, et la requête nomme une annonce d&#39;une autre"
            + " personne.",
        additions(lot, choice(jug, "Carafe", true)));
    assertThat(titlesOf(lot)).containsExactly("Assiettes");
  }

  @Test
  @Req("H-03")
  void returns422WithTheFormWhenNothingIsChecked() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String jug = publish("Carafe");

    Http.Response answer = submitAdditions(lot);

    assertFormWithError(
        answer, 422, "Cochez 1 à 50 annonces.", additions(lot, choice(jug, "Carafe", false)));
  }

  @Test
  @Req("H-03")
  void returns422WithTheChecksKeptWhenAListingWasDeletedMeanwhile() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String jug = publish("Carafe");

    Http.Response answer = submitAdditions(lot, Urls.lastSegment(jug), TestListings.DELETED_ID);

    assertFormWithError(
        answer,
        422,
        "Une annonce cochée n&#39;est plus disponible.",
        additions(lot, choice(jug, "Carafe", true)));
    assertThat(titlesOf(lot)).containsExactly("Assiettes");
  }

  /** Fifty newer listings fill the form, so the oldest one is on it only because it is checked. */
  @Test
  void keepsTheCheckOfAListingThatIsNotAmongTheNewest() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String jug = publish("Carafe");
    IntStream.rangeClosed(1, 50).forEach(number -> publish("Verre " + number));

    Http.Response answer = submitAdditions(lot, Urls.lastSegment(jug), TestListings.DELETED_ID);

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body())
        .contains("<legend>Annonces disponibles</legend>\n" + choice(jug, "Carafe", true));
  }

  @Test
  @Req("H-03")
  void returns303ToTheLotsWhenTheLotIsDeleted() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));

    Http.Response answer = submit(taker, lot, "action", "delete", "version", "0");

    assertSeeOther(answer, http.url(contract.path("lots", taker.id())));
    assertThat(read(lot).code()).isEqualTo(404);
    created.forget(lot);
  }

  @Test
  void returns409WithTheCurrentVersionWhenTheDeletedLotChanged() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    submitAdditions(lot, Urls.lastSegment(publish("Verres")));

    Http.Response answer = submit(taker, lot, "action", "delete", "version", "0");

    assertFormWithError(
        answer,
        409,
        "Ce lot a changé depuis l&#39;ouverture du formulaire. Relisez-le avant de le supprimer.",
        deletion(lot, 1));
    assertThat(titlesOf(lot)).containsExactlyInAnyOrder("Assiettes", "Verres");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "action=publish",
        "version=0",
        "action=delete",
        "action=delete&version=",
        "action=delete&version=first",
        "action=remove",
        "action=remove&listing=",
        "action=remove&listing=verre",
        "action=add&listings=verre"
      })
  void returns400AndChangesNothingWhenTheFieldsAreInvalid(String fields) {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String tag = readLot(lot).header(HttpHeaders.ETAG);

    Http.Response refused =
        submit(
            taker,
            lot,
            Arrays.stream(fields.split("&"))
                .flatMap(field -> Arrays.stream(field.split("=", 2)))
                .toArray(String[]::new));

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 400, "Requête incorrecte");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.body()).doesNotContain("<form", "Exception");
    assertThat(readLot(lot).header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  @Test
  @Req("H-12")
  void returns403WhenTheDonorOpensTheFormOfARequest() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));

    Http.Response refused = open(formOf(lot), donor);

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 403, "Interdit");
    assertThat(refused.body()).doesNotContain("<form");
  }

  @ParameterizedTest
  @ValueSource(strings = {"add", "remove", "delete"})
  @Req("H-12")
  void returns403AndChangesNothingWhenTheDonorSubmitsTheForm(String action) {
    String plates = publish("Assiettes");
    String lot = created.create(http, contract, taker, plates);
    String tag = readLot(lot).header(HttpHeaders.ETAG);

    Http.Response refused = submitEveryField(donor, lot, action, plates, publish("Verres"));

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 403, "Interdit");
    assertThat(refused.body()).doesNotContain("<form");
    assertThat(readLot(lot).header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  /** The donor of the listings creates an offer, which every user can read. */
  @ParameterizedTest
  @ValueSource(strings = {"add", "remove", "delete"})
  @Req("H-12")
  void returns403AndChangesNothingWhenAnotherUserSubmitsTheFormOfAnOffer(String action) {
    String plates = publish("Assiettes");
    String offer = created.create(http, contract, donor, plates);
    String tag = readLot(offer).header(HttpHeaders.ETAG);

    Http.Response refused = submitEveryField(taker, offer, action, plates, publish("Verres"));

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 403, "Interdit");
    assertThat(refused.body()).doesNotContain("<form");
    assertThat(readLot(offer).header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  @Test
  @Req({"H-11", "H-12"})
  void returns404WhenTheReaderCannotReadTheLot() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));

    Http.Response refused = open(formOf(lot), stranger());

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("<form");
  }

  @ParameterizedTest
  @ValueSource(strings = {"add", "remove", "delete"})
  @Req({"H-11", "H-12"})
  void returns404AndChangesNothingWhenAStrangerSubmitsTheForm(String action) {
    String plates = publish("Assiettes");
    String lot = created.create(http, contract, taker, plates);
    String tag = readLot(lot).header(HttpHeaders.ETAG);

    Http.Response refused = submitEveryField(stranger(), lot, action, plates, publish("Verres"));

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("<form");
    assertThat(readLot(lot).header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  /** Only the validation refuses an empty choice: a 404 shows that the access rule hides it. */
  @Test
  @Req({"H-11", "H-12"})
  void returns404WhenAStrangerSubmitsAnEmptyChoice() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));

    Http.Response refused = submit(stranger(), lot, "action", "add");

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("<form");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("S-02")
  void returns403AndChangesNothingWhenTheFormCarriesNoToken(String accept) {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String tag = readLot(lot).header(HttpHeaders.ETAG);

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            formOf(lot),
            TestUsers.fields("action", "delete", "version", "0"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            TestUsers.authCookie(TestUsers.login(http, contract, taker.account())));

    Refusals.assertRefused(refused, accept, 403, "Interdit");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(readLot(lot).header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndChangesNothingWhenTheBodyIsJson(String accept) {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String tag = readLot(lot).header(HttpHeaders.ETAG);

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            formOf(lot),
            "{\"action\":\"delete\",\"version\":0}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            taker.account().basic());

    Refusals.assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    assertThat(readLot(lot).header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  @Test
  @Req("H-05")
  void returns406AndChangesNothingWhenTheFormIsSentForJson() {
    String lot = created.create(http, contract, taker, publish("Assiettes"));
    String tag = readLot(lot).header(HttpHeaders.ETAG);

    Http.Response refused =
        submitAccepting(
            MediaType.APPLICATION_JSON_VALUE, taker, lot, "action", "delete", "version", "0");

    Refusals.assertRefused(refused, MediaType.APPLICATION_JSON_VALUE, 406, "Non acceptable");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.LINK))
        .singleElement()
        .asString()
        .contains("<" + http.url(formOf(lot)) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(readLot(lot).header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  private TestUsers.Registered stranger() {
    return TestUsers.register(http, contract, "editstranger");
  }

  private Http.Response submitAdditions(String lot, String... listingIds) {
    return submit(
        taker,
        lot,
        Stream.concat(
                Stream.of("action", "add"),
                Arrays.stream(listingIds).flatMap(id -> Stream.of("listings", id)))
            .toArray(String[]::new));
  }

  /** Every field is valid for its action, so only the access rule can refuse the form. */
  private Http.Response submitEveryField(
      TestUsers.Registered user, String lot, String action, String item, String addition) {
    return submit(
        user,
        lot,
        "action",
        action,
        "version",
        "0",
        "listing",
        Urls.lastSegment(item),
        "listings",
        Urls.lastSegment(addition));
  }

  private static void assertFormWithError(
      Http.Response answer, int status, String message, String form) {
    LotForms.assertPageWithError(answer, status, message);
    assertThat(withoutTokens(answer)).contains(form);
  }

  private static void assertSeeOther(Http.Response answer, String location) {
    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).containsExactly(location);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
  }

  private List<String> titlesOf(String lot) {
    return JsonPath.read(readLot(lot).body(), "$..item[*].title");
  }

  private Http.Response readLot(String lot) {
    Http.Response read = read(lot);
    assertThat(read.code()).isEqualTo(200);
    return read;
  }

  private Http.Response read(String lot) {
    return http.get(
        lot,
        HttpHeaders.ACCEPT,
        MediaTypes.HAL_JSON_VALUE,
        HttpHeaders.AUTHORIZATION,
        taker.account().basic());
  }

  /**
   * Sends the form as a browser does, with the cookie and the token of a page that the user can
   * open: the form of a lot is closed to a user who did not create it.
   */
  private Http.Response submit(TestUsers.Registered user, String lot, String... namesAndValues) {
    return submitAccepting(BROWSER_ACCEPT, user, lot, namesAndValues);
  }

  private Http.Response submitAccepting(
      String accept, TestUsers.Registered user, String lot, String... namesAndValues) {
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, user.account()));
    TestUsers.OpenForm open =
        TestUsers.openForm(
            http, contract.path("lot-create-form", user.id()), HttpHeaders.COOKIE, authCookie);
    return http.send(
        HttpMethod.POST,
        formOf(lot),
        TestUsers.fields(
            Stream.concat(Stream.of("_csrf", open.token()), Arrays.stream(namesAndValues))
                .toArray(String[]::new)),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.COOKIE,
        authCookie + "; " + open.cookie());
  }

  private String formOf(String lot) {
    return contract.path("lot-edit-form", Urls.lastSegment(lot));
  }

  private String formStart(String lot) {
    return "<form method=\"post\" action=\""
        + http.url(formOf(lot))
        + "\">\n<input type=\"hidden\" name=\"_csrf\" value=\"\">\n";
  }

  private String item(String lot, String listing, String title) {
    String id = Urls.lastSegment(listing);
    return "<li>\n"
        + formStart(lot)
        + """
        <input type="hidden" name="action" value="remove">
        <input type="hidden" name="listing" value="%s">
        <p><span id="item-%s">%s</span> \
        <button type="submit" aria-describedby="item-%s">Retirer du lot</button></p>
        </form>
        </li>
        """
            .formatted(id, id, title, id);
  }

  private String additions(String lot, String choices) {
    return formStart(lot)
        + "<input type=\"hidden\" name=\"action\" value=\"add\">\n"
        + "<fieldset>\n<legend>Annonces disponibles</legend>\n"
        + choices
        + "</fieldset>\n"
        + "<p><button type=\"submit\">Ajouter au lot</button></p>\n</form>";
  }

  private String deletion(String lot, int version) {
    return formStart(lot)
        + "<input type=\"hidden\" name=\"action\" value=\"delete\">\n"
        + "<input type=\"hidden\" name=\"version\" value=\""
        + version
        + "\">\n<p><button type=\"submit\">Supprimer le lot</button></p>\n</form>";
  }

  /** The page with the value of each CSRF field left out: it differs between two answers. */
  private static String withoutTokens(Http.Response page) {
    return page.body().replaceAll("(name=\"_csrf\" value=\")[^\"]+", "$1");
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
