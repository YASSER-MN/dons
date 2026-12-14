package fr.uca.dons.search.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.search.application.ConcurrentSearchWrite;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * Another write of the search commits after the form POST read it and before it saves or deletes.
 */
@Import(ConcurrentSearchWrite.class)
class SearchEditFormRaceTest extends FunctionalTest {

  private static final Pattern VERSION_FIELD =
      Pattern.compile("<input type=\"hidden\" name=\"version\" value=\"([^\"]*)\">");

  /**
   * The edit form sends the box on, which the stored search does not have, so the request reaches
   * the save. The page after the edit shows the box as sent; after the delete, as stored.
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "notifies | true   | Vérifiez la case, puis enregistrez de nouveau. | true",
        "action   | delete | Relisez-la avant de la supprimer.               | false"
      })
  @Req("F-08")
  void returns409WhenAnotherWriteCommitsBeforeTheSave(
      String field, String value, String advice, boolean checked) {
    String form =
        contract.path("search-edit-form", TestUsers.DOMINIQUE_ID, TestSearches.RACED_SEARCH_ID);
    String search = contract.path("search", TestUsers.DOMINIQUE_ID, TestSearches.RACED_SEARCH_ID);
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.DOMINIQUE));
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    String readVersion = version(open.page());

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields("_csrf", open.token(), "version", readVersion, field, value),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(answer.code()).isEqualTo(409);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Cette recherche a changé depuis l&#39;ouverture du formulaire. "
                + advice
                + "</li>\n"
                + "</ul>",
            "<input type=\"checkbox\" id=\"notifies\" name=\"notifies\" value=\"true\""
                + (checked ? " checked>" : ">"));
    assertThat(TestUsers.CSRF_FIELD.matcher(answer.body()).find())
        .as("the hidden CSRF field")
        .isTrue();
    String currentVersion =
        version(
            http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, authCookie)
                .body());
    assertThat(currentVersion).isNotEqualTo(readVersion);
    String currentField =
        "<input type=\"hidden\" name=\"version\" value=\"" + currentVersion + "\">";
    assertThat(answer.body())
        .containsSubsequence(currentField, currentField)
        .doesNotContain("<input type=\"hidden\" name=\"version\" value=\"" + readVersion + "\">");
    Http.Response after =
        http.get(
            search,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());
    assertThat(after.code()).isEqualTo(200);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isFalse();
  }

  private static String version(String page) {
    Matcher field = VERSION_FIELD.matcher(page);
    assertThat(field.find()).as("the hidden version field").isTrue();
    return field.group(1);
  }
}
