package fr.uca.dons.support;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * Writes the rows of the resource contract as the AsciiDoc table of the report, in French, with the
 * request body types that the request mappings of the application accept.
 */
public final class ResourceTable {

  private static final String HEADER =
      """
      [%header,cols="24,10,13,13,14,16,10"]
      |===
      |URL
      |Méthodes
      |Représentations
      |Corps acceptés
      |Statuts
      |Cache (anonyme, puis connecté)
      |Accès (lecture, puis écriture)
      """;

  private static final String END = "|===\n";
  private static final String NOTHING = "–";

  private static final Map<MediaType, String> MEDIA_NAMES =
      Map.of(
          MediaType.TEXT_HTML,
          "HTML",
          Stylesheet.MEDIA_TYPE,
          "CSS",
          MediaTypes.HAL_FORMS_JSON,
          "HAL-FORMS",
          MediaTypes.HAL_JSON,
          "HAL",
          MediaType.APPLICATION_JSON,
          "JSON",
          MediaType.APPLICATION_ATOM_XML,
          "Atom",
          MediaType.parseMediaType(FunctionalTest.MERGE_PATCH),
          "merge-patch",
          MediaType.APPLICATION_FORM_URLENCODED,
          "formulaire");

  /**
   * The body types that one method of a resource accepts. A body that is not required may also be
   * absent.
   */
  public record AcceptedBody(HttpMethod method, Set<MediaType> types, boolean required) {}

  private ResourceTable() {}

  public static String of(
      List<Contract.Resource> resources, Function<Contract.Resource, List<AcceptedBody>> bodies) {
    return resources.stream()
        .map(resource -> row(resource, bodies.apply(resource)))
        .collect(Collectors.joining("", HEADER, END));
  }

  /**
   * The URL stands between plus signs: outside a passthrough, AsciiDoc replaces {@code {id}} with
   * the document attribute of that name when one is defined.
   */
  private static String row(Contract.Resource resource, List<AcceptedBody> bodies) {
    return String.join(
        "\n|",
        "\n|+" + resource.template() + "+",
        joined(resource.methods().stream().map(HttpMethod::name).toList()),
        joined(resource.media().stream().map(ResourceTable::mediaName).toList()),
        accepted(resource, bodies),
        joined(resource.statuses().stream().map(String::valueOf).toList()),
        cache(resource),
        access(resource) + "\n");
  }

  private static String joined(List<String> values) {
    return values.isEmpty() ? NOTHING : String.join(", ", values);
  }

  private static String mediaName(MediaType type) {
    String name = MEDIA_NAMES.get(type);
    if (name == null) {
      throw new IllegalArgumentException("No name for the media type " + type);
    }
    return name;
  }

  private static String accepted(Contract.Resource resource, List<AcceptedBody> bodies) {
    if (bodies.isEmpty()) {
      return NOTHING;
    }
    return bodies.stream()
        .sorted(Comparator.comparingInt(body -> resource.methods().indexOf(body.method())))
        .map(ResourceTable::accepted)
        .collect(Collectors.joining(" +\n"));
  }

  private static String accepted(AcceptedBody body) {
    String types = joined(body.types().stream().map(ResourceTable::mediaName).toList());
    return body.method().name() + " : " + types + (body.required() ? "" : " ou rien");
  }

  private static String cache(Contract.Resource resource) {
    String anonymous = resource.anonymousCache();
    return lines(anonymous.equals("none") ? NOTHING : anonymous, resource.authenticatedCache());
  }

  private static String access(Contract.Resource resource) {
    String read = audience(resource.publicRead(), resource.ownerRead());
    String write = audience(resource.publicWrite(), resource.ownerWrite());
    Predicate<HttpMethod> isRead = Contract.READS::contains;
    return lines(
        resource.methods().stream().anyMatch(isRead) ? read : NOTHING,
        resource.methods().stream().anyMatch(isRead.negate()) ? write : NOTHING);
  }

  private static String audience(boolean isPublic, boolean isOwner) {
    if (isPublic) {
      return "public";
    }
    return isOwner ? "propriétaire" : "connecté";
  }

  private static String lines(String first, String second) {
    return first.equals(second) ? first : first + " +\n" + second;
  }
}
