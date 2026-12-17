package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** The two languages on every row of the contract, so that a new page or form is covered too. */
class LanguagesTest extends FunctionalTest {

  @Test
  @Req("T-10")
  void rendersEachPageInEnglishWhenAccepted() {
    for (Resource resource : readableRowsWith(MediaType.TEXT_HTML)) {
      Http.Response page =
          readAsTheOwner(
              resource, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, "en");

      assertPageIn("en", resource, page);
    }
  }

  @Test
  @Req("T-10")
  void rendersEachPageInFrenchByDefault() {
    for (Resource resource : readableRowsWith(MediaType.TEXT_HTML)) {
      Http.Response page = readAsTheOwner(resource, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

      assertPageIn("fr", resource, page);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"fr", "en"})
  @Req("T-10")
  void everyTemplatePropertyHasAPromptInBothLanguages(String language) {
    SoftAssertions prompts = new SoftAssertions();
    List<Object> checked = new ArrayList<>();
    for (Resource resource : readableRowsWith(MediaTypes.HAL_FORMS_JSON)) {
      Http.Response response =
          readAsTheOwner(
              resource,
              HttpHeaders.ACCEPT,
              MediaTypes.HAL_FORMS_JSON_VALUE,
              HttpHeaders.ACCEPT_LANGUAGE,
              language);

      assertThat(response.code()).as(resource.name()).isEqualTo(200);
      assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo(language);
      for (Map<String, Object> property :
          JsonPath.<List<Map<String, Object>>>read(
              response.body(), "$.._templates..properties[*]")) {
        checked.add(property.get("name"));
        prompts
            .assertThat(property.get("prompt"))
            .as("prompt of %s in %s", property.get("name"), resource.name())
            .isInstanceOf(String.class)
            .isNotEqualTo("");
      }
    }
    prompts.assertAll();
    assertThat(checked).contains("displayName", "given", "notify", "listings", "text");
  }

  private static void assertPageIn(String language, Resource resource, Http.Response page) {
    assertThat(page.code()).as(resource.name()).isEqualTo(200);
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).as(resource.name()).isEqualTo(language);
    assertThat(page.body()).as(resource.name()).contains("<html lang=\"" + language + "\">");
  }

  private List<Resource> readableRowsWith(MediaType type) {
    List<Resource> rows =
        contract.done().stream()
            .filter(row -> row.methods().contains(HttpMethod.GET))
            .filter(row -> row.media().contains(type))
            .toList();
    assertThat(rows).as("rows with %s", type).isNotEmpty();
    return rows;
  }

  private Http.Response readAsTheOwner(Resource resource, String... headers) {
    return http.get(contract.examplePath(resource), withOwnerCredentials(resource, true, headers));
  }
}
