package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PageHeader;
import fr.uca.dons.support.PageHeader.Link;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

/** The header that each HTML page shares: the site name and the sections of its reader. */
class HeaderTest extends FunctionalTest {

  @Test
  @Req("T-09")
  void everyPageHoldsTheLinksOfItsReader() {
    for (Resource resource : contract.readableRowsWith(MediaType.TEXT_HTML)) {
      Http.Response page = readAsTheOwner(resource, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

      assertThat(page.code()).as(resource.name()).isEqualTo(200);
      PageHeader header = PageHeader.of(page.body());
      assertThat(header.html()).as(resource.name()).contains("<nav aria-label=\"Rubriques\">");
      assertThat(header.linksWithoutTheirMark())
          .as(resource.name())
          .isEqualTo(linksOfAUser(ownerIdOf(resource)));
    }
  }

  @Test
  @Req("T-09")
  void everyPublicPageHoldsTheLinksOfAVisitor() {
    for (Resource resource : publicPages()) {
      Http.Response page =
          http.get(contract.examplePath(resource), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

      assertThat(page.code()).as(resource.name()).isEqualTo(200);
      assertThat(PageHeader.of(page.body()).linksWithoutTheirMark())
          .as(resource.name())
          .isEqualTo(linksOfAVisitor());
    }
  }

  @Test
  @Req("H-13")
  void theErrorPageHoldsTheHeaderOfAVisitor() {
    Http.Response page = http.get(contract.unknown(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(404);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(PageHeader.of(page.body()).links()).isEqualTo(linksOfAVisitor());
  }

  @ParameterizedTest
  @ValueSource(ints = {404, 403})
  @Req("H-13")
  void theErrorPageHoldsTheHeaderOfALoggedInUser(int status) {
    String cookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
    String path =
        status == 404
            ? contract.unknown()
            : contract.path("listing-edit-form", TestListings.MARKUP_ID);

    Http.Response page =
        http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, cookie);

    assertThat(page.code()).isEqualTo(status);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(PageHeader.of(page.body()).links()).isEqualTo(linksOfAUser(TestUsers.CAMILLE_ID));
  }

  @Test
  void theHeaderHoldsNoFormAndNoToken() {
    for (Resource resource : publicPages()) {
      Http.Response page =
          http.get(contract.examplePath(resource), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

      assertThat(page.code()).as(resource.name()).isEqualTo(200);
      assertThat(PageHeader.of(page.body()).html())
          .as(resource.name())
          .doesNotContain("<form")
          .doesNotContain("<input")
          .doesNotContain("<button");
    }
  }

  @Test
  @Req({"H-08", "H-10"})
  void returns200WhenTheTagOfTheVisitorMeetsASignedInReader() {
    String zones = contract.path("zones");
    Http.Response visitor = http.get(zones, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    Http.Response user =
        http.get(
            zones,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic(),
            HttpHeaders.IF_NONE_MATCH,
            visitor.header(HttpHeaders.ETAG));

    assertThat(user.code()).isEqualTo(200);
    assertThat(user.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(user.header(HttpHeaders.ETAG))
        .startsWith("W/\"")
        .isNotEqualTo(visitor.header(HttpHeaders.ETAG));
    assertThat(PageHeader.of(user.body()).links()).isEqualTo(linksOfAUser(TestUsers.CAMILLE_ID));
  }

  @ParameterizedTest
  @CsvSource({
    "listings, Annonces",
    "favorites, Favoris",
    "searches, Recherches enregistrées",
    "notifications, Notifications",
    "lots, Lots",
    "user-conversations, Conversations",
    "user, Mon profil"
  })
  void marksTheSectionAsTheCurrentPage(String name, String text) {
    Resource resource = contract.resource(name);

    Http.Response page = readAsTheOwner(resource, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(PageHeader.of(page.body()).markedLinks())
        .containsExactly(new Link(http.url(contract.examplePath(resource)), "page", text));
  }

  @ParameterizedTest
  @CsvSource({"login, Se connecter", "user-create-form, Créer un compte"})
  void marksTheAccountPageOfAVisitorAsTheCurrentPage(String name, String text) {
    Http.Response page = http.get(contract.path(name), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(PageHeader.of(page.body()).markedLinks())
        .containsExactly(new Link(http.url(contract.path(name)), "page", text));
  }

  @Test
  void marksTheListingsAsTheCurrentPageOfAFilteredSearch() {
    String search =
        UriComponentsBuilder.fromPath(contract.path("listings"))
            .queryParam("condition", "good")
            .toUriString();

    Http.Response page = http.get(search, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(PageHeader.of(page.body()).markedLinks())
        .containsExactly(new Link(http.url(contract.path("listings")), "page", "Annonces"));
  }

  @ParameterizedTest
  @CsvSource({
    "listing, listings, Annonces",
    "listing-create-form, listings, Annonces",
    "listing-edit-form, listings, Annonces",
    "favorite-form, favorites, Favoris",
    "search, searches, Recherches enregistrées",
    "search-create-form, searches, Recherches enregistrées",
    "search-edit-form, searches, Recherches enregistrées",
    "lot, lots, Lots",
    "lot-create-form, lots, Lots",
    "lot-edit-form, lots, Lots",
    "conversation, user-conversations, Conversations",
    "conversation-create-form, user-conversations, Conversations",
    "messages, user-conversations, Conversations",
    "message, user-conversations, Conversations",
    "message-create-form, user-conversations, Conversations"
  })
  void marksTheSectionAboveThePage(String name, String section, String text) {
    Http.Response page =
        readAsTheOwner(contract.resource(name), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    String url = http.url(contract.examplePath(contract.resource(section)));
    assertThat(PageHeader.of(page.body()).markedLinks())
        .containsExactly(new Link(url, "true", text));
  }

  @ParameterizedTest
  @ValueSource(strings = {"root", "zones", "keyword", "relation", "problem"})
  void marksNoSectionOutsideTheSections(String name) {
    Http.Response page =
        readAsTheOwner(contract.resource(name), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(PageHeader.of(page.body()).links()).isEqualTo(linksOfAUser(TestUsers.CAMILLE_ID));
  }

  @Test
  void marksNoSectionOnTheProfileOfAnotherUser() {
    Http.Response page = readAsCamille(contract.path("user", TestUsers.DOMINIQUE_ID));

    assertThat(page.code()).isEqualTo(200);
    assertThat(PageHeader.of(page.body()).links()).isEqualTo(linksOfAUser(TestUsers.CAMILLE_ID));
  }

  @Test
  void marksNoSectionOnAnErrorBelowASection() {
    Http.Response page = readAsCamille(contract.path("listing", TestListings.NO_SUCH_ID));

    assertThat(page.code()).isEqualTo(404);
    assertThat(PageHeader.of(page.body()).links()).isEqualTo(linksOfAUser(TestUsers.CAMILLE_ID));
  }

  @Test
  @Req("T-10")
  void namesTheSectionsOfAUserInEnglish() {
    Http.Response page = readAsCamille(contract.path("root"), HttpHeaders.ACCEPT_LANGUAGE, "en");

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    PageHeader header = PageHeader.of(page.body());
    assertThat(header.html()).contains("<nav aria-label=\"Sections\">");
    assertThat(header.links())
        .extracting(Link::text)
        .containsExactly(
            "Dons",
            "Listings",
            "Favourites",
            "Saved searches",
            "Notifications",
            "Lots",
            "Conversations",
            "My profile");
  }

  @Test
  @Req("T-10")
  void namesTheSectionsOfAVisitorInEnglish() {
    Http.Response page =
        http.get(
            contract.path("root"),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en");

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(PageHeader.of(page.body()).links())
        .extracting(Link::text)
        .containsExactly("Dons", "Listings", "Log in", "Create an account");
  }

  private Http.Response readAsCamille(String path, String... otherHeaders) {
    List<String> headers =
        new ArrayList<>(
            List.of(
                HttpHeaders.ACCEPT,
                BROWSER_ACCEPT,
                HttpHeaders.AUTHORIZATION,
                TestUsers.CAMILLE.basic()));
    headers.addAll(List.of(otherHeaders));
    return http.get(path, headers.toArray(String[]::new));
  }

  private List<Resource> publicPages() {
    List<Resource> pages =
        contract.readableRowsWith(MediaType.TEXT_HTML).stream()
            .filter(row -> row.anonymousCanRead(MediaType.TEXT_HTML))
            .toList();
    assertThat(pages)
        .extracting(Resource::name)
        .contains("root", "login", "user-create-form", "listings", "listing", "zones", "relation");
    return pages;
  }

  private String ownerIdOf(Resource resource) {
    return contract.exampleOwner(resource).equals(TestUsers.DOMINIQUE)
        ? TestUsers.DOMINIQUE_ID
        : TestUsers.CAMILLE_ID;
  }

  private List<Link> linksOfAVisitor() {
    return List.of(
        Link.to(http.url(contract.path("root")), "Dons"),
        Link.to(http.url(contract.path("listings")), "Annonces"),
        Link.to(http.url(contract.path("login")), "Se connecter"),
        Link.to(http.url(contract.path("user-create-form")), "Créer un compte"));
  }

  private List<Link> linksOfAUser(String id) {
    return List.of(
        Link.to(http.url(contract.path("root")), "Dons"),
        Link.to(http.url(contract.path("listings")), "Annonces"),
        Link.to(http.url(contract.path("favorites", id)), "Favoris"),
        Link.to(http.url(contract.path("searches", id)), "Recherches enregistrées"),
        Link.to(http.url(contract.path("notifications", id)), "Notifications"),
        Link.to(http.url(contract.path("lots", id)), "Lots"),
        Link.to(http.url(contract.path("user-conversations", id)), "Conversations"),
        Link.to(http.url(contract.path("user", id)), "Mon profil"));
  }
}
