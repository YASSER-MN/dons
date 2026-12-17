package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.UriTemplate;

/**
 * The last rule of the security configuration permits every request, so that an unknown URL answers
 * 404 and an unsupported method 405. Each owned mapping therefore needs a rule of its own.
 */
class AccessRulesTest extends FunctionalTest {

  /**
   * The edit forms of a listing and of an offered lot. Another user may read both resources, so a
   * 404 would hide nothing: their forms answer 403.
   */
  private static final Set<String> FORMS_OF_VISIBLE_RESOURCES =
      Set.of("listing-edit-form", "lot-edit-form");

  private static final Pattern POST_FORM =
      Pattern.compile("<form\\b[^>]*\\bmethod=\"post\"[^>]*>.*?</form>", Pattern.DOTALL);

  private final RequestMappingHandlerMapping mappings;

  AccessRulesTest(
      @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
    this.mappings = mappings;
  }

  /** A method that the application maps for a row of the contract. */
  private record Mapped(Resource row, HttpMethod method) {

    boolean isRead() {
      return Contract.READS.contains(method);
    }

    boolean isOwned() {
      return !row.anonymousCanUse(method);
    }

    boolean takesForm() {
      return row.takesForm(method);
    }

    @Override
    public String toString() {
      return method + " " + row.name();
    }
  }

  @Test
  @Req("H-12")
  void returns401ToAnonymousRequestOfEachOwnedMapping() {
    SoftAssertions softly = new SoftAssertions();
    for (Mapped mapped : mappedWhere(Mapped::isOwned)) {
      Http.Response response =
          http.send(
              mapped.method(),
              pathOf(mapped.row()),
              mapped.isRead() ? null : "{}",
              HttpHeaders.ACCEPT,
              MediaType.APPLICATION_JSON_VALUE,
              HttpHeaders.CONTENT_TYPE,
              MediaType.APPLICATION_JSON_VALUE);
      softly.assertThat(response.code()).as("%s", mapped).isEqualTo(401);
      softly
          .assertThat(response.headerValues(HttpHeaders.WWW_AUTHENTICATE))
          .as("WWW-Authenticate of %s", mapped)
          .isNotEmpty();
    }
    softly.assertAll();
  }

  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserToTheLoginFromEachOwnedRead() {
    SoftAssertions softly = new SoftAssertions();
    for (Mapped mapped : mappedWhere(candidate -> candidate.isOwned() && candidate.isRead())) {
      String path = pathOf(mapped.row());
      Http.Response answer =
          http.send(mapped.method(), path, null, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
      softly
          .assertThatCode(
              () -> Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), path))
          .as("%s", mapped)
          .doesNotThrowAnyException();
    }
    softly.assertAll();
  }

  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserToTheLoginFromEachOwnedFormPost() {
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    SoftAssertions softly = new SoftAssertions();
    for (Mapped mapped : mappedWhere(candidate -> candidate.isOwned() && candidate.takesForm())) {
      String path = pathOf(mapped.row());
      Http.Response answer =
          http.send(
              mapped.method(),
              path,
              TestUsers.fields("_csrf", open.token()),
              HttpHeaders.ACCEPT,
              BROWSER_ACCEPT,
              HttpHeaders.CONTENT_TYPE,
              MediaType.APPLICATION_FORM_URLENCODED_VALUE,
              HttpHeaders.COOKIE,
              open.cookie());
      softly
          .assertThatCode(
              () -> Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), path))
          .as("%s", mapped)
          .doesNotThrowAnyException();
    }
    softly.assertAll();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12"})
  void returns404ToAnotherUserForEachPrivateResource(String accept) {
    assertRefusedToAnotherUser(privateRowsFor(accept), accept, 404, "Non trouvé");
  }

  @Test
  @Req("H-12")
  void returns403ToAnotherUserForTheFormOfEachVisibleResource() {
    List<Resource> forms =
        FORMS_OF_VISIBLE_RESOURCES.stream().map(name -> contract.resource(name)).toList();

    assertRefusedToAnotherUser(forms, BROWSER_ACCEPT, 403, "Interdit");
  }

  private void assertRefusedToAnotherUser(
      List<Resource> rows, String accept, int status, String title) {
    String another = TestUsers.register(http, contract, "stranger").account().basic();
    SoftAssertions softly = new SoftAssertions();
    for (Resource row : rows) {
      String path = contract.examplePath(row);
      Http.Response owned =
          http.get(path, withOwnerCredentials(row, true, HttpHeaders.ACCEPT, accept));
      softly.assertThat(owned.code()).as("%s for its owner", row.name()).isEqualTo(200);

      Http.Response refused =
          http.get(path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, another);
      softly
          .assertThatCode(() -> Refusals.assertRefused(refused, accept, status, title))
          .as("%s for another user", row.name())
          .doesNotThrowAnyException();
    }
    softly.assertAll();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("S-02")
  void refusesEachWriteOfALoggedInBrowserWithoutAToken(String accept) {
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
    SoftAssertions softly = new SoftAssertions();
    for (Mapped mapped : mappedWhere(candidate -> !candidate.isRead())) {
      List<String> headers =
          new ArrayList<>(List.of(HttpHeaders.ACCEPT, accept, HttpHeaders.COOKIE, authCookie));
      MediaType consumed = mapped.row().consumes().get(mapped.method());
      if (consumed != null) {
        headers.addAll(List.of(HttpHeaders.CONTENT_TYPE, consumed.toString()));
      }
      Http.Response refused =
          http.send(
              mapped.method(),
              pathOf(mapped.row()),
              consumed == null ? null : "{}",
              headers.toArray(String[]::new));
      softly
          .assertThatCode(() -> Refusals.assertRefused(refused, accept, 403, "Interdit"))
          .as("%s", mapped)
          .doesNotThrowAnyException();
    }
    softly.assertAll();
  }

  @Test
  @Req("S-02")
  void everyPostFormCarriesTheToken() {
    SoftAssertions softly = new SoftAssertions();
    for (Mapped mapped : mappedWhere(AccessRulesTest::isPageRead)) {
      Resource row = mapped.row();
      Http.Response page =
          http.get(
              pagePathOf(row), withOwnerCredentials(row, true, HttpHeaders.ACCEPT, BROWSER_ACCEPT));
      softly.assertThat(page.code()).as(row.name()).isEqualTo(200);
      List<String> forms =
          POST_FORM.matcher(page.body()).results().map(form -> form.group()).toList();
      if (row.consumes().containsValue(MediaType.APPLICATION_FORM_URLENCODED)) {
        softly.assertThat(forms).as("POST forms of %s", row.name()).isNotEmpty();
      }
      softly
          .assertThat(forms)
          .as("POST forms of %s", row.name())
          .allMatch(form -> TestUsers.CSRF_FIELD.matcher(form).find(), "holds the token");
    }
    softly.assertAll();
  }

  private static boolean isPageRead(Mapped mapped) {
    return mapped.method().equals(HttpMethod.GET)
        && mapped.row().media().contains(MediaType.TEXT_HTML);
  }

  /** The page that starts a conversation shows its form only when the URL names a subject. */
  private String pagePathOf(Resource row) {
    return row.name().equals("conversation-create-form")
        ? MessagingRequests.formAbout(contract, "listing", TestListings.PERCENT_ID)
        : contract.examplePath(row);
  }

  private List<Resource> privateRowsFor(String accept) {
    MediaType first = MediaType.parseMediaTypes(accept).get(0);
    List<Resource> rows =
        contract.all().stream()
            .filter(Resource::ownerRead)
            .filter(row -> !FORMS_OF_VISIBLE_RESOURCES.contains(row.name()))
            .filter(row -> first.equals(MediaType.TEXT_HTML) || row.media().contains(first))
            .toList();
    assertThat(rows).as("private rows for %s", accept).isNotEmpty();
    return rows;
  }

  private List<Mapped> mappedWhere(Predicate<Mapped> condition) {
    Map<String, Set<String>> methodsByPattern = mappedMethods();
    List<Mapped> mapped = new ArrayList<>();
    for (Resource row : contract.all()) {
      for (String name : methodsByPattern.getOrDefault(Contract.pathPattern(row), Set.of())) {
        mapped.add(new Mapped(row, HttpMethod.valueOf(name)));
      }
    }
    mapped.removeIf(condition.negate());
    assertThat(mapped).as("mapped methods under test").isNotEmpty();
    return mapped;
  }

  /** The methods of each mapped pattern, as the contract writes the pattern; GET serves HEAD. */
  private Map<String, Set<String>> mappedMethods() {
    Map<String, Set<String>> methods = new LinkedHashMap<>();
    mappings
        .getHandlerMethods()
        .forEach((mapping, handler) -> {
          for (String mapped : mapping.getPatternValues()) {
            Set<String> names =
                methods.computeIfAbsent(Contract.withoutRegex(mapped), pattern -> new TreeSet<>());
            mapping.getMethodsCondition().getMethods().forEach(method -> names.add(method.name()));
            if (names.contains(HttpMethod.GET.name())) {
              names.add(HttpMethod.HEAD.name());
            }
          }
        });
    return methods;
  }

  /** A path of the row with camille in each variable: the filter decides before any lookup. */
  private String pathOf(Resource row) {
    int variables = new UriTemplate(Contract.pathPattern(row)).getVariableNames().size();
    return contract.path(
        row.name(), Collections.nCopies(variables, TestUsers.CAMILLE_ID).toArray());
  }
}
