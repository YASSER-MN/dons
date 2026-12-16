package fr.uca.dons.shared.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.accept.ContentNegotiationManager;
import org.springframework.web.context.request.NativeWebRequest;

/**
 * Selects the media type of a response before the handler builds it, with the rule that Spring MVC
 * applies when it writes a body. A handler needs the type early: the entity tag depends on it.
 */
@Component
public class Representations {

  private static final List<MediaType> WITH_TEMPLATES =
      List.of(MediaTypes.HAL_FORMS_JSON, MediaTypes.HAL_JSON, MediaType.APPLICATION_JSON);
  private static final List<MediaType> WITHOUT_TEMPLATES =
      List.of(MediaTypes.HAL_JSON, MediaType.APPLICATION_JSON);

  private final ContentNegotiationManager negotiation;

  Representations(ContentNegotiationManager negotiation) {
    this.negotiation = negotiation;
  }

  /** The API type that an HTML page names as its alternate: the first that exists for this user. */
  public static MediaType pageAlternate(boolean hasTemplates) {
    return (hasTemplates ? WITH_TEMPLATES : WITHOUT_TEMPLATES).getFirst();
  }

  /**
   * Describes a private representation of a resource with no HTML page: it names the others that
   * exist for this user with the relation "alternate" (RFC 8288).
   */
  public static ResponseEntity.BodyBuilder describePrivateWithNoPage(
      ResponseEntity.BodyBuilder answer,
      Locale locale,
      String self,
      MediaType selected,
      boolean hasTemplates) {
    String[] alternates =
        (hasTemplates ? WITH_TEMPLATES : WITHOUT_TEMPLATES)
            .stream()
                .filter(type -> !type.equalsTypeAndSubtype(selected))
                .map(type -> RepresentationHeaders.alternate(self, type.toString()))
                .toArray(String[]::new);
    return answer
        .contentType(selected)
        .header(HttpHeaders.CACHE_CONTROL, Credentials.PRIVATE_POLICY)
        .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag())
        .header(HttpHeaders.LINK, alternates);
  }

  /**
   * Returns the API type that the request prefers. HAL-FORMS is a candidate only when the
   * representation holds a template for this request: a HAL-FORMS document has at least one entry
   * in {@code _templates}.
   */
  public Optional<MediaType> select(NativeWebRequest request, boolean hasTemplates) {
    return select(request, hasTemplates ? WITH_TEMPLATES : WITHOUT_TEMPLATES);
  }

  /**
   * Returns the API type that the request prefers, for a resource that also has other
   * representations, such as an HTML page. When no API type is left for this request, the refusal
   * names the representations that exist for it, the others included.
   */
  public MediaType selectBeside(
      NativeWebRequest request, boolean hasTemplates, List<MediaType> others)
      throws HttpMediaTypeNotAcceptableException {
    List<MediaType> api = hasTemplates ? WITH_TEMPLATES : WITHOUT_TEMPLATES;
    List<MediaType> existing = new ArrayList<>(others);
    existing.addAll(api);
    return select(request, api)
        .orElseThrow(() -> new HttpMediaTypeNotAcceptableException(existing));
  }

  /**
   * Returns the producible type that the request prefers, type and subtype only. Returns nothing
   * when the request accepts none of them or when its Accept header does not parse. The order of
   * the producible types breaks a tie.
   */
  public Optional<MediaType> select(NativeWebRequest request, List<MediaType> producible) {
    List<MediaType> acceptable;
    try {
      acceptable = negotiation.resolveMediaTypes(request);
    } catch (HttpMediaTypeNotAcceptableException e) {
      return Optional.empty();
    }
    List<MediaType> compatible = new ArrayList<>();
    for (MediaType range : acceptable) {
      for (MediaType candidate : producible) {
        // The ranges come best first, so the first range that fits a candidate decides its
        // quality. One entry for each candidate also keeps the list under the limit of the sort.
        if (range.isCompatibleWith(candidate)
            && compatible.stream().noneMatch(candidate::equalsTypeAndSubtype)) {
          compatible.add(candidate.copyQualityValue(range));
        }
      }
    }
    MimeTypeUtils.sortBySpecificity(compatible);
    return compatible.stream().findFirst().map(MediaType::removeQualityValue);
  }
}
