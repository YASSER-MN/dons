package fr.uca.dons.support;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;

/** The inline options of a property in the default template of a HAL-FORMS document. */
public final class InlineOptions {

  private InlineOptions() {}

  public static Map<String, String> option(String value, String prompt) {
    return Map.of("value", value, "prompt", prompt);
  }

  /** The filter of JsonPath gives one list for each matching property. */
  public static List<Object> inlineOptions(Http.Response response, String property) {
    return JsonPath.read(
        response.body(),
        "$._templates.default.properties[?(@.name == '" + property + "')].options.inline");
  }
}
