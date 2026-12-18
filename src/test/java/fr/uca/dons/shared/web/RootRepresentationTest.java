package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PageHeader;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriTemplate;

class RootRepresentationTest extends FunctionalTest {

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"*/*", "image/avif,image/webp,*/*"})
  @Req("T-08")
  void returnsHalFormsWhenAcceptIsMissingOrWildcard(String accept) {
    Http.Response response =
        accept == null ? http.get(root()) : http.get(root(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(selfLink(response)).isEqualTo(http.url(root()));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"application/hal+json", "application/json", "application/json, */*;q=0.5"})
  @Req("T-08")
  void returnsHalWhenAcceptIsJsonOrHal(String accept) {
    MediaType expected =
        accept.startsWith(MediaTypes.HAL_JSON_VALUE)
            ? MediaTypes.HAL_JSON
            : MediaType.APPLICATION_JSON;

    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(expected)).isTrue();
    assertThat(selfLink(response)).isEqualTo(http.url(root()));
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .doesNotContainKey("_templates");
  }

  @Test
  @Req("T-08")
  void returnsHalFormsWithSelfLinkWhenAcceptIsHalForms() {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.LINK))
        .contains("<" + http.url(root()) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(selfLink(response)).isEqualTo(http.url(root()));
  }

  @Test
  @Req({"T-08", "T-07"})
  void returnsHtmlWhenAcceptIsABrowserHeader() {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.LINK))
        .contains(
            "<" + http.url(root()) + ">",
            "rel=\"alternate\"",
            "type=\"" + MediaTypes.HAL_FORMS_JSON_VALUE + "\"");
    assertThat(response.body())
        .contains("<html lang=\"fr\">")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\""
                + MediaTypes.HAL_FORMS_JSON_VALUE
                + "\" href=\""
                + http.url(root())
                + "\">")
        .doesNotContain("<script");
  }

  @Test
  @Req("H-05")
  void returns406WithLinkAlternatesWhenAcceptIsXml() {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, MediaType.APPLICATION_XML_VALUE);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertOneAlternateForEachRepresentation(response);
  }

  @Test
  @Req("H-05")
  void returns406WhenAcceptDoesNotParse() {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, "foo");

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(406);
    assertOneAlternateForEachRepresentation(response);
  }

  @Test
  @Req("T-08")
  void returnsHalFormsWhenAcceptRepeatsTheWildcardManyTimes() {
    Http.Response response =
        http.get(root(), HttpHeaders.ACCEPT, String.join(",", Collections.nCopies(40, "*/*")));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
  }

  @Test
  @Req("H-05")
  void returns406WhenAcceptHoldsMoreRangesThanTheServerSorts() {
    Http.Response api =
        http.get(root(), HttpHeaders.ACCEPT, String.join(",", Collections.nCopies(60, "*/*")));
    Http.Response browser =
        http.get(
            root(),
            HttpHeaders.ACCEPT,
            String.join(",", Collections.nCopies(60, MediaType.TEXT_HTML_VALUE)));

    for (Http.Response response : List.of(api, browser)) {
      assertThat(response.code()).isEqualTo(406);
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/prs.hal-forms+json", "application/json"})
  @Req("H-07")
  void returnsHeadersOfGetAndNoBodyOnHead(String accept) {
    Http.Response get = http.get(root(), HttpHeaders.ACCEPT, accept);
    Http.Response head = http.head(root(), HttpHeaders.ACCEPT, accept);

    assertThat(head.code()).isEqualTo(200);
    assertThat(head.body()).isEmpty();
    for (String name :
        List.of(
            HttpHeaders.CONTENT_TYPE,
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(head.header(name)).as(name).isEqualTo(get.header(name));
    }
  }

  @Test
  @Req("H-07")
  void returnsVaryOnEveryResponse() {
    Http.Response ok = http.get(root());
    Http.Response notModified =
        http.get(root(), HttpHeaders.IF_NONE_MATCH, ok.header(HttpHeaders.ETAG));
    Http.Response forbidden =
        http.send(
            HttpMethod.POST,
            root(),
            "a=b",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    Http.Response notFound = http.get(contract.unknown());
    Http.Response notAllowed = http.send(HttpMethod.DELETE, root(), null);
    Http.Response notAcceptable =
        http.get(root(), HttpHeaders.ACCEPT, MediaType.APPLICATION_XML_VALUE);

    assertThat(
            List.of(
                ok.code(),
                notModified.code(),
                forbidden.code(),
                notFound.code(),
                notAllowed.code(),
                notAcceptable.code()))
        .containsExactly(200, 304, 403, 404, 405, 406);
    for (Http.Response response :
        List.of(ok, notModified, forbidden, notFound, notAllowed, notAcceptable)) {
      assertThat(response.header(HttpHeaders.VARY)).isEqualTo(Http.VARY);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/prs.hal-forms+json"})
  @Req("T-04")
  void setsNoCookieOnAnonymousGet(String accept) {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  @Test
  @Req("T-05")
  void returnsLinksWithThePublicSchemeAndHostBehindAProxy() {
    String publicUrl =
        UriComponentsBuilder.newInstance()
            .scheme("https")
            .host("dons.example")
            .path(root())
            .toUriString();

    Http.Response response =
        http.get(
            root(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            "X-Forwarded-Proto",
            "https",
            "X-Forwarded-Host",
            "dons.example");

    assertThat(response.code()).isEqualTo(200);
    assertThat(selfLink(response)).isEqualTo(publicUrl);
    assertThat(response.header(HttpHeaders.LINK)).contains("<" + publicUrl + ">");
  }

  @Test
  @Req({"T-08", "T-09"})
  void returnsTheRegistrationTemplateWithTheTargetOfUsers() {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.method"))
        .isEqualTo("POST");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.target"))
        .isEqualTo(http.url(contract.path("users")));
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.contentType"))
        .isEqualTo("application/json");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.title"))
        .isEqualTo("Créer un compte");
    assertThat(
            JsonPath.<List<Map<String, Object>>>read(
                response.body(), "$._templates.default.properties"))
        .containsExactly(
            Map.of(
                "name", "username",
                "prompt", "Identifiant",
                "required", true,
                "regex", "[a-z0-9_-]{3,30}",
                "maxLength", 30,
                "type", "text"),
            Map.of(
                "name", "displayName",
                "prompt", "Nom affiché",
                "required", true,
                "regex", "^(?=\\s*\\S).*$",
                "maxLength", 60,
                "type", "text"),
            Map.of(
                "name",
                "password",
                "prompt",
                "Mot de passe",
                "required",
                true,
                "minLength",
                8,
                "maxLength",
                72,
                "type",
                "password"));
  }

  @Test
  @Req({"T-09", "T-10"})
  void returnsTheTitleAndThePromptsOfTheTemplateInEnglish() {
    Http.Response response =
        http.get(
            root(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.title"))
        .isEqualTo("Create an account");
    assertThat(
            JsonPath.<List<String>>read(
                response.body(), "$._templates.default.properties[*].prompt"))
        .containsExactly("Username", "Display name", "Password");
  }

  /** HAL-FORMS exists only for a representation that holds a template for this user. */
  @Test
  @Req({"T-08", "T-09"})
  void returnsTheRegistrationTemplateForAnAuthenticatedUser() {
    Http.Response response = http.get(root(), HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-store");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.method"))
        .isEqualTo("POST");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.target"))
        .isEqualTo(http.url(contract.path("users")));
  }

  @ParameterizedTest
  @ValueSource(strings = {"application/hal+json", "application/json"})
  @Req("T-08")
  void returnsNoTemplatesAsHal(String accept) {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$")).containsOnlyKeys("_links");
  }

  @ParameterizedTest
  @ValueSource(strings = {"application/prs.hal-forms+json", "application/hal+json"})
  @Req({"T-09", "H-10"})
  void returnsTheMeLinkWithTheCurieForAnAuthenticatedUserOnly(String accept) {
    Http.Response anonymous = http.get(root(), HttpHeaders.ACCEPT, accept);
    Http.Response authenticated = asCamille(accept);

    assertThat(anonymous.code()).isEqualTo(200);
    assertThat(JsonPath.<Map<String, Object>>read(anonymous.body(), "$._links"))
        .containsOnlyKeys(
            "self",
            "curies",
            "dons:listings",
            "search",
            "dons:keywords",
            "dons:zones",
            "dons:conditions",
            "dons:deliveries");

    assertThat(authenticated.code()).isEqualTo(200);
    assertThat(authenticated.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-store");
    assertThat(authenticated.header(HttpHeaders.ETAG))
        .isNotEqualTo(anonymous.header(HttpHeaders.ETAG));
    assertThat(JsonPath.<Map<String, Object>>read(authenticated.body(), "$._links"))
        .containsOnlyKeys(
            "self",
            "curies",
            "dons:listings",
            "search",
            "dons:keywords",
            "dons:zones",
            "dons:conditions",
            "dons:deliveries",
            "dons:me");
    assertThat(JsonPath.<String>read(authenticated.body(), "$._links['dons:me'].href"))
        .isEqualTo(http.url(contract.path("me")));
    assertThat(JsonPath.<List<Map<String, Object>>>read(authenticated.body(), "$._links.curies"))
        .hasSize(1);
    assertThat(JsonPath.<String>read(authenticated.body(), "$._links.curies[0].name"))
        .isEqualTo("dons");
    assertThat(JsonPath.<Boolean>read(authenticated.body(), "$._links.curies[0].templated"))
        .isTrue();
  }

  @Test
  @Req("T-09")
  void followsTheCurieOfTheMeLinkToItsRelationPage() {
    URI relationPage = relationPageOfTheCurie(asCamille(MediaTypes.HAL_JSON_VALUE), "me");

    Http.Response page = http.get(relationPage.getRawPath(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(relationPage).hasToString(http.url(contract.path("relation", "me")));
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.body()).contains("<h1>Relation : Utilisateur authentifié</h1>");
  }

  @ParameterizedTest
  @ValueSource(strings = {"application/prs.hal-forms+json", "application/hal+json"})
  @Req({"T-09", "F-03"})
  void returnsTheListingsLinkWithItsCurie(String accept) {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=300");
    assertThat(JsonPath.<String>read(response.body(), "$._links['dons:listings'].href"))
        .isEqualTo(http.url(contract.path("listings")));
    assertThat(JsonPath.<String>read(response.body(), "$._links.curies[0].name")).isEqualTo("dons");
    assertThat(relationPageOfTheCurie(response, "listings"))
        .hasToString(http.url(contract.path("relation", "listings")));
  }

  @Test
  @Req({"T-09", "F-03"})
  void returnsTheListingsLinkOnThePage() {
    Http.Response page = http.get(root(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .containsOnlyOnce(
            "<a href=\"" + http.url(contract.path("listings")) + "\">Voir les annonces</a>");
  }

  @Test
  @Req("T-09")
  void followsTheCurieOfTheListingsLinkToItsRelationPage() {
    URI relationPage =
        relationPageOfTheCurie(
            http.get(root(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE), "listings");

    Http.Response page = http.get(relationPage.getRawPath(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(page.body())
        .contains(
            "<h1>Relation : Annonces</h1>",
            "<p>Ce lien mène à la première page des annonces, de la plus récente à la plus"
                + " ancienne.");
  }

  /**
   * Each vocabulary: its relation, the title of its relation page and its text on the root page.
   */
  static Stream<Arguments> vocabularies() {
    return Stream.of(
        arguments("keywords", "Mots-clés"),
        arguments("zones", "Zones"),
        arguments("conditions", "États"),
        arguments("deliveries", "Modes de remise"));
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"keywords", "zones", "conditions", "deliveries"})
  @Req("T-09")
  void returnsTheFourVocabularyLinksWithTheirCuries(String relation) {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=300");
    assertThat(JsonPath.<String>read(response.body(), "$._links['dons:" + relation + "'].href"))
        .isEqualTo(http.url(contract.path(relation)));
    assertThat(relationPageOfTheCurie(response, relation))
        .hasToString(http.url(contract.path("relation", relation)));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("vocabularies")
  @Req("T-09")
  void followsTheCurieOfEachVocabularyLinkToItsRelationPage(String relation, String title) {
    URI relationPage =
        relationPageOfTheCurie(
            http.get(root(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE), relation);

    Http.Response page = http.get(relationPage.getRawPath(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(page.body()).containsOnlyOnce("<h1>Relation : " + title + "</h1>");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("vocabularies")
  @Req({"T-07", "T-09"})
  void returnsTheVocabularyLinksOnThePage(String relation, String title) {
    Http.Response page = http.get(root(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .containsOnlyOnce(
            "<a href=\"" + http.url(contract.path(relation)) + "\">" + title + "</a>");
  }

  /** Only one fixture listing carries both keywords; another carries only the first. */
  @Test
  @Req({"F-03", "F-04", "T-09"})
  void expandsTheSearchTemplateWithTwoKeywordsToASearchWithBothFilters() {
    Http.Response root = http.get(root(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);
    Link search = Link.of(JsonPath.<String>read(root.body(), "$._links.search.href"));

    Http.Response results =
        http.get(
            search.expand(Map.of("keyword", List.of("jardin", "metal"))).getHref(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE);

    assertThat(root.code()).isEqualTo(200);
    assertThat(JsonPath.<Boolean>read(root.body(), "$._links.search.templated")).isTrue();
    assertThat(search.getHref()).endsWith("{?q,zone,keyword*,condition,delivery}");
    assertThat(search.expand().getHref()).isEqualTo(http.url(contract.path("listings")));
    assertThat(results.code()).isEqualTo(200);
    assertThat(JsonPath.<List<String>>read(results.body(), "$._embedded.item[*]._links.self.href"))
        .contains(http.url(contract.path("listing", TestListings.TIE_HIGHER_ID)))
        .doesNotContain(http.url(contract.path("listing", TestListings.TIE_LOWER_ID)));
  }

  @Test
  @Req({"T-05", "T-09"})
  void returnsTheCurieWithThePublicHostWhenXForwardedHostIsSet() {
    UriComponentsBuilder publicHost =
        UriComponentsBuilder.newInstance().scheme("https").host("dons.example");

    Http.Response response =
        http.get(
            root(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic(),
            "X-Forwarded-Proto",
            "https",
            "X-Forwarded-Host",
            "dons.example");

    assertThat(response.code()).isEqualTo(200);
    assertThat(relationPageOfTheCurie(response, "me"))
        .hasToString(publicHost.cloneBuilder().path(contract.path("relation", "me")).toUriString());
    assertThat(JsonPath.<String>read(response.body(), "$._links['dons:me'].href"))
        .isEqualTo(publicHost.cloneBuilder().path(contract.path("me")).toUriString());
  }

  @Test
  @Req({"F-14", "H-07", "T-04"})
  void returnsTheLoginAndRegistrationLinksOnAPublicPageWithNoCsrfFieldForAnAnonymousBrowser() {
    Http.Response page = http.get(root(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("public, max-age=300");
    assertThat(page.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(page.body())
        .containsOnlyOnce("<a href=\"" + http.url(contract.path("login")) + "\">Se connecter</a>")
        .doesNotContain("_csrf", "<form", "Mon profil", "Se déconnecter");
    assertThat(Pages.main(page.body()))
        .containsOnlyOnce(
            "<a href=\"" + http.url(contract.path("user-create-form")) + "\">Créer un compte</a>");
  }

  @Test
  void offersTheListingsThenTheRegistrationToAVisitor() {
    Http.Response page = http.get(root(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.actions(page.body()))
        .containsExactly(
            "<p><a href=\"" + http.url(contract.path("listings")) + "\">Voir les annonces</a></p>",
            "<p><a href=\""
                + http.url(contract.path("user-create-form"))
                + "\">Créer un compte</a></p>");
  }

  @Test
  void offersTheListingsThenTheCreateFormToASignedInUser() {
    Http.Response page = asCamille(BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.actions(page.body()))
        .containsExactly(
            "<p><a href=\"" + http.url(contract.path("listings")) + "\">Voir les annonces</a></p>",
            "<p><a href=\""
                + http.url(contract.path("listing-create-form"))
                + "\">Publier une annonce</a></p>");
  }

  @Test
  void holdsTheLoginLinkInTheHeaderOnly() {
    Http.Response page = http.get(root(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(PageHeader.of(page.body()).html()).contains(">Se connecter</a>");
    assertThat(Pages.main(page.body())).doesNotContain("Se connecter");
  }

  @Test
  void holdsTheProfileLinkInTheHeaderOnly() {
    Http.Response page = asCamille(BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(PageHeader.of(page.body()).html()).contains(">Mon profil</a>");
    assertThat(Pages.main(page.body())).doesNotContain("Mon profil");
  }

  @Test
  void listsTheVocabulariesUnderAHeading() {
    Http.Response page = http.get(root(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.main(page.body()))
        .containsOnlyOnce(
            "<h2>Parcourir par critère</h2>\n<ul role=\"list\">\n<li><a href=\""
                + http.url(contract.path("keywords"))
                + "\">Mots-clés</a></li>\n");
  }

  @Test
  @Req({"F-14", "S-02", "H-10"})
  void returnsTheProfileLinkAndTheLogoutFormWithACsrfFieldForAnAuthenticatedBrowser() {
    Http.Response page = asCamille(BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-store");
    assertThat(page.body())
        .containsOnlyOnce(
            "<a href=\""
                + http.url(contract.path("user", TestUsers.CAMILLE_ID))
                + "\">Mon profil</a>")
        .containsOnlyOnce(
            "<form method=\"post\" action=\"" + http.url(contract.path("logout")) + "\">")
        .containsOnlyOnce("<button type=\"submit\">Se déconnecter</button>")
        .doesNotContain("Se connecter", "Créer un compte");
    Matcher field = TestUsers.CSRF_FIELD.matcher(page.body());
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(field.group(1)).isNotBlank();
    assertThat(page.headerValues(HttpHeaders.SET_COOKIE))
        .singleElement()
        .asString()
        .startsWith(Http.CSRF_COOKIE + "=");
  }

  @Test
  @Req({"F-14", "T-10"})
  void returnsTheTextsOfTheAccountLinksInEnglish() {
    Http.Response anonymous =
        http.get(root(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, "en");
    Http.Response authenticated =
        http.get(
            root(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(anonymous.code()).isEqualTo(200);
    assertThat(anonymous.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(anonymous.body()).contains(">Log in</a>", ">Create an account</a>");
    assertThat(authenticated.code()).isEqualTo(200);
    assertThat(authenticated.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(authenticated.body())
        .contains(">My profile</a>", "<button type=\"submit\">Log out</button>");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        BROWSER_ACCEPT,
        "application/prs.hal-forms+json",
        "application/hal+json",
        "application/json"
      })
  @Req("H-10")
  void returnsPrivateNoStoreForEachRepresentationWhenTheRequestCarriesACredential(String accept) {
    Http.Response response = asCamille(accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-store");
  }

  Http.Response asCamille(String accept) {
    return http.get(
        root(), HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());
  }

  /** Expands the URI template of the curie as a client does (RFC 6570, simple expansion). */
  static URI relationPageOfTheCurie(Http.Response response, String relation) {
    String template = JsonPath.read(response.body(), "$._links.curies[0].href");
    return new UriTemplate(template).expand(relation);
  }

  private void assertOneAlternateForEachRepresentation(Http.Response response) {
    List<String> links = response.headerValues(HttpHeaders.LINK);
    List<MediaType> representations = contract.resource("root").media();
    assertThat(links).hasSameSizeAs(representations);
    for (MediaType type : representations) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(root()) + ">", "rel=\"alternate\"", "type=\"" + type + "\""));
    }
  }

  private String root() {
    return contract.path("root");
  }

  private static String selfLink(Http.Response response) {
    return JsonPath.read(response.body(), "$._links.self.href");
  }
}
