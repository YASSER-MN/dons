package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;

class RegistrationTemplateTest extends FunctionalTest {

  @Test
  @Req("T-09")
  void listsOnePropertyForEachComponentOfTheInputRecordInTheSameOrder() {
    Http.Response response =
        http.get(contract.path("root"), HttpHeaders.ACCEPT, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(
            JsonPath.<List<String>>read(response.body(), "$._templates.default.properties[*].name"))
        .isEqualTo(
            Arrays.stream(RegistrationInput.class.getRecordComponents())
                .map(RecordComponent::getName)
                .toList());
  }
}
