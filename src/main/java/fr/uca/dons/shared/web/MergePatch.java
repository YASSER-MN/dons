package fr.uca.dons.shared.web;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/** A JSON merge patch, RFC 7396. */
public final class MergePatch {

  /** RFC 7396, section 4. */
  public static final String MEDIA_TYPE = "application/merge-patch+json";

  private MergePatch() {}

  /**
   * RFC 7396, section 2: a patch that is not an object replaces the whole target, and no resource
   * of this API takes a replacement through PATCH.
   */
  public static void requireObject(JsonNode patch) {
    if (!patch.isObject()) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
  }

  /** The input that the patch makes of the current input; a member of the wrong type is a 400. */
  public static <T> T patched(JsonMapper mapper, T current, JsonNode patch, Class<T> inputType) {
    JsonNode result = apply(mapper.valueToTree(current), patch);
    try {
      return mapper.treeToValue(result, inputType);
    } catch (JacksonException unreadable) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST, unreadable);
    }
  }

  /** The algorithm of RFC 7396, section 2; a null target is a member that the target lacks. */
  public static JsonNode apply(JsonNode target, JsonNode patch) {
    if (!patch.isObject()) {
      return patch;
    }
    ObjectNode result =
        target != null && target.isObject()
            ? (ObjectNode) target.deepCopy()
            : JsonNodeFactory.instance.objectNode();
    for (Map.Entry<String, JsonNode> member : patch.properties()) {
      if (member.getValue().isNull()) {
        result.remove(member.getKey());
      } else {
        result.set(member.getKey(), apply(result.get(member.getKey()), member.getValue()));
      }
    }
    return result;
  }
}
